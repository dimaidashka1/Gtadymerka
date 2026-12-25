package com.example.game

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ConnectException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.NoRouteToHostException
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

data class LanRoomListing(
    val code: String,
    val hostIp: String,
    val tcpPort: Int,
    val hostNickname: String,
    val playerCount: Int,
    val maxPlayers: Int,
    val status: String,
    val memberNames: List<String>,
    val lastSeenMs: Long,
)

data class LanMember(
    val clientId: String,
    val nickname: String,
    val assignedHeroId: Int,
    val isHost: Boolean,
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val yaw: Float = 0f,
    val inVehicle: Boolean = false,
    val hasTransform: Boolean = false,
)

data class LanUiState(
    val isConnected: Boolean = false,
    val isHost: Boolean = false,
    val isBusy: Boolean = false,
    val roomCode: String? = null,
    val status: String = "lobby", // "lobby" | "playing"
    val myClientId: String = "",
    val myNickname: String = "",
    val localIp: String = "",
    val tcpPort: Int = LanMultiplayerManager.DEFAULT_TCP_PORT,
    val members: List<LanMember> = emptyList(),
    val discoveredRooms: List<LanRoomListing> = emptyList(),
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val startSignalId: Long = 0L,
)

/**
 * Real peer-to-peer LAN multiplayer manager (Wi-Fi router or Android hotspot).
 * Uses UDP broadcast/discovery for automatic 4-digit room lookup and TCP (TCP_NODELAY)
 * for reliable lobby state, unique nickname enforcement, host hero assignment, and
 * low-latency player transform replication.
 */
class LanMultiplayerManager(private val appContext: Context) {

    companion object {
        private const val TAG = "LanMultiplayer"
        const val DEFAULT_TCP_PORT = 45678
        const val DISCOVERY_UDP_PORT = 45679
        const val MAX_PLAYERS = 4
        private const val BEACON_PREFIX = "DYMERKA_LAN_BEACON"
        private const val DISCOVER_MSG = "DYMERKA_LAN_DISCOVER"
        private const val ROOM_EXPIRE_MS = 4500L
        private const val BEACON_INTERVAL_MS = 750L
    }

    val myClientId: String = UUID.randomUUID().toString().replace("-", "").take(12)

    private val _state = MutableStateFlow(LanUiState(myClientId = myClientId, localIp = findLocalIpv4() ?: ""))
    val state: StateFlow<LanUiState> = _state.asStateFlow()

    private val startSeq = AtomicLong(0L)
    private val running = AtomicBoolean(false)
    private val discoveryRunning = AtomicBoolean(false)

    private val ioExecutor = Executors.newCachedThreadPool { r ->
        Thread(r, "lan-mp-worker").apply { isDaemon = true }
    }
    // Single-threaded latest-only sender prevents unbounded thread spawning on slow Wi-Fi
    private val posSendExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "lan-mp-pos-tx").apply { isDaemon = true }
    }
    private val pendingGuestPos = AtomicReference<String?>(null)
    private val posSendScheduled = AtomicBoolean(false)

    private var multicastLock: WifiManager.MulticastLock? = null
    private var serverSocket: ServerSocket? = null
    private var discoverySocket: DatagramSocket? = null
    private var hostBeaconThread: Thread? = null
    private var hostAcceptThread: Thread? = null
    private var discoveryListenThread: Thread? = null

    private val discoveredMap = ConcurrentHashMap<String, LanRoomListing>()
    // Live remote transforms kept outside Compose StateFlow to avoid 36Hz recomposition storms
    private val remotePositions = ConcurrentHashMap<String, LanMember>()

    // Host state
    private val hostMembersLock = Any()
    private val hostMembers = mutableListOf<LanMember>()
    private val hostClients = CopyOnWriteArrayList<ClientConnection>()
    @Volatile private var hostRoomCode: String? = null
    @Volatile private var hostTcpPort: Int = DEFAULT_TCP_PORT
    @Volatile private var hostStatus: String = "lobby"

    // Guest state
    @Volatile private var guestSocket: Socket? = null
    @Volatile private var guestWriter: BufferedWriter? = null
    private val guestWriteLock = Any()

    // Callback invoked on IO thread when remote player transform arrives
    @Volatile var onRemotePositionsUpdated: ((List<LanMember>) -> Unit)? = null
    @Volatile var onRoomClosedByHost: ((String) -> Unit)? = null

    private class ClientConnection(
        val socket: Socket,
        val writer: BufferedWriter,
        @Volatile var clientId: String = "",
        val writeLock: Any = Any(),
    )

    fun startDiscovery() {
        updateLocalIp()
        if (discoveryRunning.getAndSet(true)) {
            sendDiscoverProbe()
            return
        }
        acquireMulticastLock()
        discoveryListenThread = Thread({
            var sock: DatagramSocket? = null
            try {
                sock = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    soTimeout = 1000
                    bind(InetSocketAddress(DISCOVERY_UDP_PORT))
                }
                discoverySocket = sock
                sendDiscoverProbe()
                val buf = ByteArray(1024)
                var lastCleanup = System.currentTimeMillis()
                while (discoveryRunning.get()) {
                    try {
                        val packet = DatagramPacket(buf, buf.size)
                        sock.receive(packet)
                        val msg = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                        val senderIp = packet.address.hostAddress ?: continue
                        if (msg == DISCOVER_MSG) {
                            // If hosting, respond directly with our beacon immediately
                            if (hostRoomCode != null && running.get()) {
                                val beacon = buildBeaconPayload() ?: continue
                                val bytes = beacon.toByteArray(Charsets.UTF_8)
                                try {
                                    val reply = DatagramPacket(bytes, bytes.size, packet.address, DISCOVERY_UDP_PORT)
                                    sock.send(reply)
                                } catch (_: Throwable) {
                                }
                            }
                        } else if (msg.startsWith("$BEACON_PREFIX|")) {
                            handleBeaconPacket(msg, senderIp)
                        }
                    } catch (_: SocketTimeoutException) {
                        // Periodic cleanup below
                    } catch (t: Throwable) {
                        if (discoveryRunning.get()) {
                            Log.w(TAG, "UDP receive warning", t)
                        }
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastCleanup > 1200L) {
                        lastCleanup = now
                        pruneExpiredRooms(now)
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Discovery socket failed", t)
            } finally {
                try {
                    sock?.close()
                } catch (_: Throwable) {
                }
                if (discoverySocket === sock) discoverySocket = null
                discoveryRunning.set(false)
            }
        }, "lan-udp-discovery").apply { isDaemon = true }
        discoveryListenThread?.start()
    }

    fun stopDiscovery() {
        discoveryRunning.set(false)
        try {
            discoverySocket?.close()
        } catch (_: Throwable) {
        }
        discoverySocket = null
        if (!running.get()) {
            releaseMulticastLock()
        }
    }

    fun refreshRooms() {
        updateLocalIp()
        if (!discoveryRunning.get()) {
            startDiscovery()
        } else {
            pruneExpiredRooms(System.currentTimeMillis())
            sendDiscoverProbe()
        }
    }

    fun clearMessages() {
        _state.value = _state.value.copy(errorMessage = null, infoMessage = null)
    }

    /**
     * Checks whether a nickname is already taken by another player discovered on LAN.
     * Note: Allows keeping your own nickname if you are already using it.
     */
    fun findLanNicknameConflict(desiredRaw: String): String? {
        val nick = sanitizeNickname(desiredRaw)
        if (nick.isEmpty()) return "Введіть ім'я гравця!"
        val currentState = _state.value
        if (currentState.isConnected && currentState.members.any {
                it.clientId != myClientId && it.nickname.equals(nick, ignoreCase = true)
            }
        ) {
            return "Ім'я «$nick» вже зайняте в кімнаті!"
        }
        val now = System.currentTimeMillis()
        for (room in discoveredMap.values) {
            if (now - room.lastSeenMs > ROOM_EXPIRE_MS) continue
            if (room.code == currentState.roomCode && currentState.isHost) continue
            if (room.memberNames.any { it.equals(nick, ignoreCase = true) }) {
                return "Ім'я «$nick» вже зайняте у LAN-кімнаті #${room.code}!"
            }
        }
        return null
    }

    fun createRoom(rawNickname: String) {
        val nick = sanitizeNickname(rawNickname)
        if (nick.isEmpty()) {
            _state.value = _state.value.copy(errorMessage = "Введіть ім'я гравця!")
            return
        }
        val conflict = findLanNicknameConflict(nick)
        if (conflict != null) {
            _state.value = _state.value.copy(errorMessage = conflict)
            return
        }

        _state.value = _state.value.copy(isBusy = true, errorMessage = null, infoMessage = null)
        ioExecutor.execute {
            leaveRoomInternal(notifyRemote = true, clearUi = false)
            acquireMulticastLock()
            val ip = findLocalIpv4()
            if (ip.isNullOrEmpty()) {
                _state.value = _state.value.copy(
                    isBusy = false,
                    errorMessage = "Увімкніть Wi-Fi або точку доступу для гри по LAN!",
                )
                return@execute
            }

            // Pick a 4-digit code that isn't already visible on the LAN
            val usedCodes = discoveredMap.values.map { it.code }.toSet()
            var code = (1000 + (Math.random() * 9000).toInt().coerceAtMost(8999)).toString()
            var attempts = 0
            while (code in usedCodes && attempts < 20) {
                code = (1000 + (Math.random() * 9000).toInt().coerceAtMost(8999)).toString()
                attempts++
            }

            val srv = try {
                ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(InetAddress.getByName("0.0.0.0"), DEFAULT_TCP_PORT))
                }
            } catch (_: Throwable) {
                try {
                    ServerSocket().apply {
                        reuseAddress = true
                        bind(InetSocketAddress(InetAddress.getByName("0.0.0.0"), 0))
                    }
                } catch (e: Throwable) {
                    _state.value = _state.value.copy(
                        isBusy = false,
                        errorMessage = "Не вдалося відкрити LAN-сервер. Перевірте Wi-Fi або точку доступу.",
                    )
                    return@execute
                }
            }

            serverSocket = srv
            hostTcpPort = srv.localPort
            hostRoomCode = code
            hostStatus = "lobby"
            running.set(true)

            synchronized(hostMembersLock) {
                hostMembers.clear()
                hostMembers.add(
                    LanMember(
                        clientId = myClientId,
                        nickname = nick,
                        assignedHeroId = 0,
                        isHost = true,
                    ),
                )
            }

            updateHostStateUi(
                isBusy = false,
                infoMessage = "LAN-кімнату #$code створено! Чекаємо гравців (Wi-Fi / точка доступу).",
            )
            startDiscovery()
            startHostAcceptLoop(srv)
            startHostBeaconLoop()
        }
    }

    fun joinRoom(rawCode: String, rawNickname: String, manualHostIp: String? = null) {
        val code = rawCode.filter { it.isDigit() }.take(4)
        val nick = sanitizeNickname(rawNickname)
        if (nick.isEmpty()) {
            _state.value = _state.value.copy(errorMessage = "Введіть ім'я гравця!")
            return
        }
        if (code.length != 4) {
            _state.value = _state.value.copy(errorMessage = "Введіть рівно 4 цифри коду кімнати!")
            return
        }

        _state.value = _state.value.copy(
            isBusy = true,
            errorMessage = null,
            infoMessage = "Пошук кімнати #$code у мережі LAN...",
        )

        ioExecutor.execute {
            leaveRoomInternal(notifyRemote = true, clearUi = false)
            acquireMulticastLock()
            if (!discoveryRunning.get()) {
                startDiscovery()
            } else {
                sendDiscoverProbe()
            }

            var targetIp: String? = manualHostIp
                ?.filter { it.isDigit() || it == '.' || it == ':' }
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            var targetPort: Int = DEFAULT_TCP_PORT
            val usedManualIp = targetIp != null

            if (targetIp == null) {
                // Check already discovered rooms first; otherwise probe up to ~2.4 seconds
                val deadline = System.currentTimeMillis() + 2400L
                var nextProbe = System.currentTimeMillis() + 650L
                while (targetIp == null && System.currentTimeMillis() < deadline) {
                    val found = discoveredMap.values.firstOrNull { it.code == code }
                    if (found != null) {
                        targetIp = found.hostIp
                        targetPort = found.tcpPort
                        break
                    }
                    if (System.currentTimeMillis() >= nextProbe) {
                        sendDiscoverProbe()
                        nextProbe = System.currentTimeMillis() + 650L
                    }
                    try {
                        Thread.sleep(100L)
                    } catch (_: InterruptedException) {
                        break
                    }
                }
            } else if (targetIp.contains(":")) {
                val parts = targetIp.split(":")
                targetIp = parts[0].trim()
                targetPort = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 65535) ?: DEFAULT_TCP_PORT
            }

            if (targetIp.isNullOrEmpty()) {
                _state.value = _state.value.copy(
                    isBusy = false,
                    errorMessage = "LAN-кімнату #$code не знайдено. Перевірте спільний Wi-Fi або введіть IP хоста.",
                    infoMessage = null,
                )
                return@execute
            }

            val myIp = findLocalIpv4()
            if (!myIp.isNullOrEmpty() && targetIp == myIp) {
                _state.value = _state.value.copy(
                    isBusy = false,
                    errorMessage = "Ти ввів свій власний IP ($targetIp). Введи IP телефона-хоста.",
                    infoMessage = null,
                )
                return@execute
            }

            var sock: Socket? = null
            var lastError: Throwable? = null
            try {
                val connectResult = tryConnectWithFallback(targetIp, targetPort)
                sock = connectResult.first
                lastError = connectResult.second

                // If unreachable/timed out, clear stale beacon and try rediscovering host IP once
                if (sock == null && (lastError is NoRouteToHostException || lastError is SocketTimeoutException || lastError is ConnectException)) {
                    val staleIp = targetIp
                    discoveredMap.entries.removeIf { it.value.code == code && it.value.hostIp == staleIp }
                    publishDiscoveredRooms()

                    if (!usedManualIp) {
                        _state.value = _state.value.copy(
                            infoMessage = "Повторний пошук кімнати #$code у мережі LAN...",
                        )
                    }
                    sendDiscoverProbe()
                    val retryDeadline = System.currentTimeMillis() + 1800L
                    var rediscovered: LanRoomListing? = null
                    while (rediscovered == null && System.currentTimeMillis() < retryDeadline) {
                        val candidate = discoveredMap.values.firstOrNull {
                            it.code == code && (it.hostIp != staleIp || it.tcpPort != targetPort)
                        }
                        if (candidate != null) {
                            rediscovered = candidate
                            break
                        }
                        try {
                            Thread.sleep(120L)
                        } catch (_: InterruptedException) {
                            break
                        }
                    }
                    if (rediscovered != null && rediscovered.hostIp != myIp) {
                        targetIp = rediscovered.hostIp
                        targetPort = rediscovered.tcpPort
                        val retryResult = tryConnectWithFallback(targetIp, targetPort)
                        sock = retryResult.first
                        lastError = retryResult.second
                    }
                }

                if (sock == null) {
                    throw lastError ?: NoRouteToHostException("unreachable")
                }

                sock.soTimeout = 0
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))

                writer.write("JOIN|$myClientId|$nick|$code\n")
                writer.flush()

                sock.soTimeout = 4000
                val response = reader.readLine()
                    ?: throw IllegalStateException("Хост закрив з'єднання.")
                sock.soTimeout = 0

                if (response.startsWith("JOIN_ERR|")) {
                    val reason = response.removePrefix("JOIN_ERR|")
                    try { sock.close() } catch (_: Throwable) {}
                    _state.value = _state.value.copy(
                        isBusy = false,
                        errorMessage = reason,
                        infoMessage = null,
                    )
                    return@execute
                }
                if (!response.startsWith("JOIN_OK|")) {
                    try { sock.close() } catch (_: Throwable) {}
                    _state.value = _state.value.copy(
                        isBusy = false,
                        errorMessage = "Невірна відповідь від хоста.",
                        infoMessage = null,
                    )
                    return@execute
                }

                val parts = response.split("|")
                val confirmedCode = parts.getOrNull(2) ?: code
                val assignedHeroId = parts.getOrNull(3)?.toIntOrNull()?.coerceIn(0, 3) ?: 1

                guestSocket = sock
                guestWriter = writer
                running.set(true)

                _state.value = _state.value.copy(
                    isConnected = true,
                    isHost = false,
                    isBusy = false,
                    roomCode = confirmedCode,
                    status = "lobby",
                    myNickname = nick,
                    tcpPort = targetPort,
                    localIp = findLocalIpv4() ?: "",
                    members = listOf(
                        LanMember(
                            clientId = myClientId,
                            nickname = nick,
                            assignedHeroId = assignedHeroId,
                            isHost = false,
                        ),
                    ),
                    errorMessage = null,
                    infoMessage = "Підключено до кімнати #$confirmedCode! Очікуємо вибір героя від хоста.",
                )

                startGuestReadLoop(sock, reader)
            } catch (t: Throwable) {
                try { sock?.close() } catch (_: Throwable) {}
                _state.value = _state.value.copy(
                    isBusy = false,
                    errorMessage = formatLanError(t, targetIp, targetPort, code),
                    infoMessage = null,
                )
            }
        }
    }

    private fun tryConnectWithFallback(ip: String, port: Int): Pair<Socket?, Throwable?> {
        var lastError: Throwable? = null
        // Attempt 1: prefer explicit Wi-Fi network socket (bypasses mobile data/VPN)
        // Attempt 2: after short pause (Wi-Fi power-save wake), try default socket (supports hotspot/AP)
        for (attempt in 0..1) {
            var candidate: Socket? = null
            try {
                candidate = if (attempt == 0) createWifiBoundSocket() else Socket()
                candidate.tcpNoDelay = true
                candidate.connect(InetSocketAddress(ip, port), 4000)
                return candidate to null
            } catch (t: Throwable) {
                lastError = t
                try { candidate?.close() } catch (_: Throwable) {}
                if (t is UnknownHostException) break
                if (attempt == 0) {
                    try { Thread.sleep(350L) } catch (_: InterruptedException) { break }
                }
            }
        }
        return null to lastError
    }

    private fun createWifiBoundSocket(): Socket {
        try {
            val cm = appContext.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            if (cm != null) {
                @Suppress("DEPRECATION")
                val networks = cm.allNetworks
                for (net in networks) {
                    val caps = cm.getNetworkCapabilities(net) ?: continue
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                        !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                    ) {
                        return net.socketFactory.createSocket()
                    }
                }
            }
        } catch (_: Throwable) {
        }
        return Socket()
    }

    private fun formatLanError(t: Throwable, ip: String, port: Int, code: String): String {
        val msg = t.message.orEmpty()
        return when {
            t is NoRouteToHostException || msg.contains("EHOSTUNREACH", ignoreCase = true) ->
                "Немає доступу до хоста $ip (кімната #$code). Переконайтесь, що обидва телефони в одному Wi-Fi / точці доступу та вимкнено VPN."
            t is UnknownHostException ->
                "Невірна IP-адреса хоста ($ip). Введіть IP з екрана створювача."
            t is ConnectException || msg.contains("ECONNREFUSED", ignoreCase = true) ->
                "Кімнату #$code на $ip:$port не знайдено. Можливо, хост її вже закрив."
            t is SocketTimeoutException || msg.contains("timed out", ignoreCase = true) ->
                "Час очікування підключення до $ip вийшов. Перевірте спільну мережу Wi-Fi або точку доступу."
            t is IllegalStateException && msg.isNotBlank() && !msg.contains("failed to connect", ignoreCase = true) ->
                msg
            else ->
                "Не вдалося підключитись до $ip:$port. Перевірте спільний Wi-Fi або точку доступу."
        }
    }

    /**
     * Only the room creator (host) can assign hero roles to everyone (including self).
     * Automatically swaps heroes if another player already has the target hero.
     */
    fun assignRole(targetClientId: String, heroId: Int) {
        val cleanHero = heroId.coerceIn(0, 3)
        if (!running.get() || !_state.value.isHost) return
        synchronized(hostMembersLock) {
            val targetIdx = hostMembers.indexOfFirst { it.clientId == targetClientId }
            if (targetIdx < 0) return
            val target = hostMembers[targetIdx]
            val previousHero = target.assignedHeroId
            if (previousHero == cleanHero) return
            val swapIdx = hostMembers.indexOfFirst { it.clientId != targetClientId && it.assignedHeroId == cleanHero }
            if (swapIdx >= 0) {
                hostMembers[swapIdx] = hostMembers[swapIdx].copy(assignedHeroId = previousHero)
            }
            hostMembers[targetIdx] = target.copy(assignedHeroId = cleanHero)
        }
        broadcastHostRoster()
        updateHostStateUi(isBusy = false, infoMessage = null)
    }

    fun startGameForRoom() {
        if (!running.get() || !_state.value.isHost) return
        hostStatus = "playing"
        broadcastHostRoster()
        broadcastToAllClients("START|${hostRoomCode.orEmpty()}")
        val nextSig = startSeq.incrementAndGet()
        _state.value = _state.value.copy(status = "playing", startSignalId = nextSig)
    }

    fun sendLocalPosition(
        heroId: Int,
        x: Float,
        y: Float,
        z: Float,
        yaw: Float,
        inVehicle: Boolean,
    ) {
        if (!running.get() || !_state.value.isConnected) return
        val vehFlag = if (inVehicle) 1 else 0
        if (_state.value.isHost) {
            val snapshot: List<LanMember>
            synchronized(hostMembersLock) {
                val idx = hostMembers.indexOfFirst { it.clientId == myClientId }
                if (idx >= 0) {
                    hostMembers[idx] = hostMembers[idx].copy(
                        assignedHeroId = heroId.coerceIn(0, 3),
                        x = x,
                        y = y,
                        z = z,
                        yaw = yaw,
                        inVehicle = inVehicle,
                        hasTransform = true,
                    )
                }
                snapshot = hostMembers.toList()
            }
            broadcastToAllClients(formatPosMessage(myClientId, heroId.coerceIn(0, 3), x, y, z, yaw, vehFlag))
            onRemotePositionsUpdated?.invoke(snapshot.filter { it.clientId != myClientId && it.hasTransform })
        } else {
            val msg = formatPosMessage(myClientId, heroId.coerceIn(0, 3), x, y, z, yaw, vehFlag)
            pendingGuestPos.set(msg)
            if (posSendScheduled.compareAndSet(false, true)) {
                try {
                    posSendExecutor.execute {
                        try {
                            while (running.get()) {
                                val next = pendingGuestPos.getAndSet(null) ?: break
                                writeGuestLine(next)
                            }
                        } finally {
                            posSendScheduled.set(false)
                            if (running.get() && pendingGuestPos.get() != null && posSendScheduled.compareAndSet(false, true)) {
                                try {
                                    posSendExecutor.execute {
                                        try {
                                            val trailing = pendingGuestPos.getAndSet(null)
                                            if (trailing != null && running.get()) writeGuestLine(trailing)
                                        } finally {
                                            posSendScheduled.set(false)
                                        }
                                    }
                                } catch (_: Throwable) {
                                    posSendScheduled.set(false)
                                }
                            }
                        }
                    }
                } catch (_: Throwable) {
                    posSendScheduled.set(false)
                }
            }
        }
    }

    fun leaveRoom() {
        ioExecutor.execute {
            leaveRoomInternal(notifyRemote = true, clearUi = true)
        }
    }

    fun release() {
        discoveryRunning.set(false)
        leaveRoomInternal(notifyRemote = true, clearUi = true)
        try {
            discoverySocket?.close()
        } catch (_: Throwable) {
        }
        discoverySocket = null
        releaseMulticastLock()
        try {
            posSendExecutor.shutdownNow()
        } catch (_: Throwable) {
        }
        try {
            ioExecutor.shutdownNow()
        } catch (_: Throwable) {
        }
    }

    private fun leaveRoomInternal(notifyRemote: Boolean, clearUi: Boolean) {
        val wasHost = _state.value.isHost
        if (notifyRemote && running.get()) {
            if (wasHost) {
                broadcastToAllClients("ROOM_CLOSED|Хост закрив кімнату.")
            } else {
                writeGuestLine("LEAVE|$myClientId")
            }
        }
        running.set(false)
        hostRoomCode = null
        hostStatus = "lobby"

        for (c in hostClients) {
            try { c.socket.close() } catch (_: Throwable) {}
        }
        hostClients.clear()
        remotePositions.clear()
        pendingGuestPos.set(null)
        synchronized(hostMembersLock) { hostMembers.clear() }

        try { serverSocket?.close() } catch (_: Throwable) {}
        serverSocket = null

        try { guestSocket?.close() } catch (_: Throwable) {}
        guestSocket = null
        guestWriter = null

        if (clearUi) {
            _state.value = _state.value.copy(
                isConnected = false,
                isHost = false,
                isBusy = false,
                roomCode = null,
                status = "lobby",
                members = emptyList(),
                errorMessage = null,
                infoMessage = null,
            )
            if (!discoveryRunning.get()) {
                releaseMulticastLock()
            }
        }
    }

    private fun startHostAcceptLoop(srv: ServerSocket) {
        hostAcceptThread = Thread({
            while (running.get() && !srv.isClosed) {
                try {
                    val clientSock = srv.accept()
                    clientSock.tcpNoDelay = true
                    ioExecutor.execute { handleIncomingClient(clientSock) }
                } catch (_: Throwable) {
                    if (running.get()) {
                        Log.w(TAG, "Accept loop ended")
                    }
                    break
                }
            }
        }, "lan-tcp-accept").apply { isDaemon = true }
        hostAcceptThread?.start()
    }

    private fun handleIncomingClient(clientSock: Socket) {
        var conn: ClientConnection? = null
        try {
            val reader = BufferedReader(InputStreamReader(clientSock.getInputStream(), Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(clientSock.getOutputStream(), Charsets.UTF_8))
            clientSock.soTimeout = 5000
            val joinLine = reader.readLine() ?: return
            clientSock.soTimeout = 0

            if (!joinLine.startsWith("JOIN|")) {
                writeClientLine(writer, Any(), "JOIN_ERR|Невірний запит.")
                return
            }
            val parts = joinLine.split("|")
            val cid = parts.getOrNull(1)?.trim().orEmpty()
            val nick = sanitizeNickname(parts.getOrNull(2).orEmpty())
            val reqCode = parts.getOrNull(3)?.trim().orEmpty()
            val currentCode = hostRoomCode

            if (currentCode == null || !running.get()) {
                writeClientLine(writer, Any(), "JOIN_ERR|Кімната вже закрита.")
                return
            }
            if (reqCode != currentCode) {
                writeClientLine(writer, Any(), "JOIN_ERR|Невірний код кімнати.")
                return
            }
            if (cid.isEmpty() || nick.isEmpty()) {
                writeClientLine(writer, Any(), "JOIN_ERR|Ім'я не може бути порожнім!")
                return
            }

            val assignedHero: Int
            val errReason: String?
            synchronized(hostMembersLock) {
                val existingIdx = hostMembers.indexOfFirst { it.clientId == cid }
                if (existingIdx >= 0) {
                    // Clean reconnect from the same clientId: keep their assigned hero slot
                    val prev = hostMembers[existingIdx]
                    assignedHero = prev.assignedHeroId.coerceIn(0, 3)
                    hostMembers[existingIdx] = prev.copy(nickname = nick)
                    hostClients.filter { it.clientId == cid }.forEach { old ->
                        try { old.socket.close() } catch (_: Throwable) {}
                        hostClients.remove(old)
                    }
                    errReason = null
                } else if (hostMembers.size >= MAX_PLAYERS) {
                    assignedHero = -1
                    errReason = "Кімната вже заповнена (макс. $MAX_PLAYERS гравці)!"
                } else if (hostMembers.any { it.nickname.equals(nick, ignoreCase = true) }) {
                    assignedHero = -1
                    errReason = "Ім'я «$nick» вже зайняте в цій кімнаті! Оберіть інше."
                } else {
                    val usedHeroes = hostMembers.map { it.assignedHeroId }.toSet()
                    assignedHero = listOf(0, 1, 2, 3).firstOrNull { it !in usedHeroes } ?: hostMembers.size.coerceAtMost(3)
                    hostMembers.add(
                        LanMember(
                            clientId = cid,
                            nickname = nick,
                            assignedHeroId = assignedHero,
                            isHost = false,
                        ),
                    )
                    errReason = null
                }
            }

            if (errReason != null) {
                writeClientLine(writer, Any(), "JOIN_ERR|$errReason")
                return
            }

            conn = ClientConnection(socket = clientSock, writer = writer, clientId = cid)
            hostClients.add(conn)

            writeClientLine(conn.writer, conn.writeLock, "JOIN_OK|$cid|$currentCode|$assignedHero")
            broadcastHostRoster()
            if (hostStatus == "playing") {
                writeClientLine(conn.writer, conn.writeLock, "START|$currentCode")
            }
            updateHostStateUi(isBusy = false, infoMessage = "$nick приєднався до кімнати!")

            while (running.get() && !clientSock.isClosed) {
                val line = reader.readLine() ?: break
                when {
                    line.startsWith("POS|") -> handleHostPosUpdate(conn, line)
                    line.startsWith("LEAVE|") -> break
                }
            }
        } catch (_: Throwable) {
            // Client disconnected
        } finally {
            if (conn != null) {
                hostClients.remove(conn)
                if (conn.clientId.isNotEmpty()) {
                    synchronized(hostMembersLock) {
                        hostMembers.removeAll { it.clientId == conn.clientId }
                    }
                    if (running.get()) {
                        broadcastHostRoster()
                        updateHostStateUi(isBusy = false, infoMessage = null)
                    }
                }
            }
            try { clientSock.close() } catch (_: Throwable) {}
        }
    }

    private fun handleHostPosUpdate(sender: ClientConnection, line: String) {
        val parts = line.split("|")
        if (parts.size < 8) return
        val cid = parts[1]
        if (cid != sender.clientId) return
        val x = parts[3].toFloatOrNull()?.takeIf { it.isFinite() } ?: return
        val y = parts[4].toFloatOrNull()?.takeIf { it.isFinite() } ?: return
        val z = parts[5].toFloatOrNull()?.takeIf { it.isFinite() } ?: return
        val yaw = parts[6].toFloatOrNull()?.takeIf { it.isFinite() } ?: return
        val limit = DymerkaWorldData.WORLD_HALF - 5f
        val safeX = x.coerceIn(-limit, limit)
        val safeY = y.coerceIn(-10f, 900f)
        val safeZ = z.coerceIn(-limit, limit)
        val inVeh = parts[7] == "1"

        val heroId: Int
        val remoteSnapshot: List<LanMember>
        synchronized(hostMembersLock) {
            val idx = hostMembers.indexOfFirst { it.clientId == cid }
            if (idx < 0) return
            heroId = hostMembers[idx].assignedHeroId
            hostMembers[idx] = hostMembers[idx].copy(x = safeX, y = safeY, z = safeZ, yaw = yaw, inVehicle = inVeh, hasTransform = true)
            remoteSnapshot = hostMembers.filter { it.clientId != myClientId && it.hasTransform }
        }
        onRemotePositionsUpdated?.invoke(remoteSnapshot)

        val relay = formatPosMessage(cid, heroId, safeX, safeY, safeZ, yaw, if (inVeh) 1 else 0)
        val deadClients = mutableListOf<ClientConnection>()
        for (client in hostClients) {
            if (client.clientId != cid) {
                if (!writeClientLine(client.writer, client.writeLock, relay)) {
                    deadClients.add(client)
                }
            }
        }
        if (deadClients.isNotEmpty()) {
            val droppedIds = deadClients.mapNotNull { c ->
                try { c.socket.close() } catch (_: Throwable) {}
                hostClients.remove(c)
                c.clientId.takeIf { it.isNotEmpty() }
            }
            if (droppedIds.isNotEmpty() && running.get()) {
                synchronized(hostMembersLock) { hostMembers.removeAll { it.clientId in droppedIds } }
                broadcastHostRoster()
                updateHostStateUi(isBusy = false, infoMessage = null)
            }
        }
    }

    private fun startGuestReadLoop(sock: Socket, reader: BufferedReader) {
        ioExecutor.execute {
            try {
                while (running.get() && !sock.isClosed) {
                    val line = reader.readLine() ?: break
                    when {
                        line.startsWith("ROSTER|") -> applyGuestRoster(line)
                        line.startsWith("START|") -> {
                            val nextSig = startSeq.incrementAndGet()
                            _state.value = _state.value.copy(
                                status = "playing",
                                startSignalId = nextSig,
                                infoMessage = null,
                            )
                        }
                        line.startsWith("POS|") -> applyGuestPos(line)
                        line.startsWith("ROOM_CLOSED|") -> {
                            val msg = line.removePrefix("ROOM_CLOSED|").ifBlank { "Хост закрив кімнату." }
                            leaveRoomInternal(notifyRemote = false, clearUi = true)
                            _state.value = _state.value.copy(errorMessage = msg)
                            onRoomClosedByHost?.invoke(msg)
                            return@execute
                        }
                    }
                }
                if (running.get()) {
                    val msg = "Втрачено зв'язок із хостом."
                    leaveRoomInternal(notifyRemote = false, clearUi = true)
                    _state.value = _state.value.copy(errorMessage = msg)
                    onRoomClosedByHost?.invoke(msg)
                }
            } catch (_: Throwable) {
                if (running.get()) {
                    val msg = "Втрачено зв'язок із хостом."
                    leaveRoomInternal(notifyRemote = false, clearUi = true)
                    _state.value = _state.value.copy(errorMessage = msg)
                    onRoomClosedByHost?.invoke(msg)
                }
            }
        }
    }

    private fun applyGuestRoster(line: String) {
        // ROSTER|roomCode|status|cid:nick:heroId:isHost;cid2:nick2:heroId2:isHost2
        val parts = line.split("|")
        if (parts.size < 4) return
        val code = parts[1]
        val status = parts[2]
        val oldById = _state.value.members.associateBy { it.clientId }
        val parsed = parts[3].split(";").mapNotNull { entry ->
            if (entry.isBlank()) return@mapNotNull null
            val fields = entry.split(":")
            if (fields.size < 4) return@mapNotNull null
            val cid = fields[0]
            val prev = oldById[cid]
            LanMember(
                clientId = cid,
                nickname = fields[1],
                assignedHeroId = fields[2].toIntOrNull()?.coerceIn(0, 3) ?: 0,
                isHost = fields[3] == "1",
                x = prev?.x ?: 0f,
                y = prev?.y ?: 0f,
                z = prev?.z ?: 0f,
                yaw = prev?.yaw ?: 0f,
                inVehicle = prev?.inVehicle ?: false,
                hasTransform = prev?.hasTransform ?: false,
            )
        }
        val validIds = parsed.map { it.clientId }.toSet()
        remotePositions.keys.removeAll { it !in validIds }
        for (m in parsed) {
            if (m.clientId != myClientId) {
                val live = remotePositions[m.clientId]
                if (live != null) {
                    remotePositions[m.clientId] = live.copy(
                        nickname = m.nickname,
                        assignedHeroId = m.assignedHeroId,
                        isHost = m.isHost,
                    )
                } else {
                    remotePositions[m.clientId] = m
                }
            }
        }
        val prevStatus = _state.value.status
        val nextSig = if (status == "playing" && prevStatus != "playing") {
            startSeq.incrementAndGet()
        } else {
            _state.value.startSignalId
        }
        _state.value = _state.value.copy(
            roomCode = code,
            status = status,
            members = parsed,
            startSignalId = nextSig,
            errorMessage = null,
        )
    }

    private fun applyGuestPos(line: String) {
        val parts = line.split("|")
        if (parts.size < 8) return
        val cid = parts[1]
        if (cid == myClientId) return
        val heroId = parts[2].toIntOrNull()?.coerceIn(0, 3) ?: return
        val x = parts[3].toFloatOrNull()?.takeIf { it.isFinite() } ?: return
        val y = parts[4].toFloatOrNull()?.takeIf { it.isFinite() } ?: return
        val z = parts[5].toFloatOrNull()?.takeIf { it.isFinite() } ?: return
        val yaw = parts[6].toFloatOrNull()?.takeIf { it.isFinite() } ?: return
        val limit = DymerkaWorldData.WORLD_HALF - 5f
        val inVeh = parts[7] == "1"

        val base = remotePositions[cid] ?: _state.value.members.firstOrNull { it.clientId == cid } ?: return
        val updated = base.copy(
            assignedHeroId = heroId,
            x = x.coerceIn(-limit, limit),
            y = y.coerceIn(-10f, 900f),
            z = z.coerceIn(-limit, limit),
            yaw = yaw,
            inVehicle = inVeh,
            hasTransform = true,
        )
        remotePositions[cid] = updated
        // Push directly to simulation without triggering Compose _state churn at 36Hz
        onRemotePositionsUpdated?.invoke(remotePositions.values.filter { it.clientId != myClientId && it.hasTransform })
    }

    private fun startHostBeaconLoop() {
        hostBeaconThread = Thread({
            var sock: DatagramSocket? = null
            try {
                sock = DatagramSocket().apply { broadcast = true }
                while (running.get() && hostRoomCode != null) {
                    val payload = buildBeaconPayload()
                    if (payload != null) {
                        val bytes = payload.toByteArray(Charsets.UTF_8)
                        for (addr in getBroadcastAddresses()) {
                            try {
                                sock.send(DatagramPacket(bytes, bytes.size, addr, DISCOVERY_UDP_PORT))
                            } catch (_: Throwable) {
                            }
                        }
                    }
                    try {
                        Thread.sleep(BEACON_INTERVAL_MS)
                    } catch (_: InterruptedException) {
                        break
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Beacon loop warning", t)
            } finally {
                try { sock?.close() } catch (_: Throwable) {}
            }
        }, "lan-udp-beacon").apply { isDaemon = true }
        hostBeaconThread?.start()
    }

    private fun buildBeaconPayload(): String? {
        val code = hostRoomCode ?: return null
        val membersSnapshot = synchronized(hostMembersLock) { hostMembers.toList() }
        val hostNick = membersSnapshot.firstOrNull { it.isHost }?.nickname ?: "Host"
        val namesCsv = membersSnapshot.joinToString(",") { sanitizeNickname(it.nickname) }
        return "$BEACON_PREFIX|$code|$hostNick|${membersSnapshot.size}|$MAX_PLAYERS|$hostTcpPort|$hostStatus|$namesCsv"
    }

    private fun sendDiscoverProbe() {
        ioExecutor.execute {
            var sock: DatagramSocket? = null
            try {
                sock = DatagramSocket().apply { broadcast = true }
                val bytes = DISCOVER_MSG.toByteArray(Charsets.UTF_8)
                for (addr in getBroadcastAddresses()) {
                    try {
                        sock.send(DatagramPacket(bytes, bytes.size, addr, DISCOVERY_UDP_PORT))
                    } catch (_: Throwable) {
                    }
                }
            } catch (_: Throwable) {
            } finally {
                try { sock?.close() } catch (_: Throwable) {}
            }
        }
    }

    private fun handleBeaconPacket(msg: String, senderIp: String) {
        val parts = msg.split("|")
        if (parts.size < 8) return
        val code = parts[1]
        if (code.length != 4) return
        val hostNick = parts[2]
        val playerCount = parts[3].toIntOrNull() ?: 1
        val maxPlayers = parts[4].toIntOrNull() ?: MAX_PLAYERS
        val tcpPort = parts[5].toIntOrNull() ?: DEFAULT_TCP_PORT
        val status = parts[6]
        val names = parts[7].split(",").filter { it.isNotBlank() }

        // Ignore our own host beacon
        if (_state.value.isHost && code == hostRoomCode) return

        val key = "$code@$senderIp"
        discoveredMap[key] = LanRoomListing(
            code = code,
            hostIp = senderIp,
            tcpPort = tcpPort,
            hostNickname = hostNick,
            playerCount = playerCount,
            maxPlayers = maxPlayers,
            status = status,
            memberNames = names,
            lastSeenMs = System.currentTimeMillis(),
        )
        publishDiscoveredRooms()
    }

    private fun pruneExpiredRooms(now: Long) {
        var removed = false
        val iter = discoveredMap.entries.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            if (now - e.value.lastSeenMs > ROOM_EXPIRE_MS) {
                iter.remove()
                removed = true
            }
        }
        if (removed) publishDiscoveredRooms()
    }

    private fun publishDiscoveredRooms() {
        val sorted = discoveredMap.values.sortedWith(compareBy<LanRoomListing> { it.playerCount >= it.maxPlayers }.thenBy { it.code })
        _state.value = _state.value.copy(discoveredRooms = sorted)
    }

    private fun broadcastHostRoster() {
        val code = hostRoomCode ?: return
        val membersSnapshot = synchronized(hostMembersLock) { hostMembers.toList() }
        val encoded = membersSnapshot.joinToString(";") { m ->
            "${m.clientId}:${sanitizeNickname(m.nickname)}:${m.assignedHeroId}:${if (m.isHost) 1 else 0}"
        }
        broadcastToAllClients("ROSTER|$code|$hostStatus|$encoded")
    }

    private fun updateHostStateUi(isBusy: Boolean, infoMessage: String?) {
        val snapshot = synchronized(hostMembersLock) { hostMembers.toList() }
        val hostNick = snapshot.firstOrNull { it.isHost }?.nickname ?: _state.value.myNickname
        _state.value = _state.value.copy(
            isConnected = true,
            isHost = true,
            isBusy = isBusy,
            roomCode = hostRoomCode,
            status = hostStatus,
            myNickname = hostNick,
            localIp = findLocalIpv4() ?: _state.value.localIp,
            tcpPort = hostTcpPort,
            members = snapshot,
            errorMessage = null,
            infoMessage = infoMessage ?: _state.value.infoMessage,
        )
    }

    private fun broadcastToAllClients(message: String) {
        val droppedIds = mutableListOf<String>()
        for (client in hostClients) {
            if (!writeClientLine(client.writer, client.writeLock, message)) {
                try { client.socket.close() } catch (_: Throwable) {}
                hostClients.remove(client)
                if (client.clientId.isNotEmpty()) {
                    droppedIds.add(client.clientId)
                }
            }
        }
        if (droppedIds.isNotEmpty()) {
            var changed = false
            synchronized(hostMembersLock) {
                changed = hostMembers.removeAll { it.clientId in droppedIds }
            }
            if (changed && running.get()) {
                val code = hostRoomCode ?: return
                val membersSnapshot = synchronized(hostMembersLock) { hostMembers.toList() }
                val encoded = membersSnapshot.joinToString(";") { m ->
                    "${m.clientId}:${sanitizeNickname(m.nickname)}:${m.assignedHeroId}:${if (m.isHost) 1 else 0}"
                }
                val rosterMsg = "ROSTER|$code|$hostStatus|$encoded"
                for (c in hostClients) {
                    writeClientLine(c.writer, c.writeLock, rosterMsg)
                }
                updateHostStateUi(isBusy = false, infoMessage = null)
            }
        }
    }

    private fun writeClientLine(writer: BufferedWriter, lock: Any, message: String): Boolean = try {
        synchronized(lock) {
            writer.write(message)
            writer.write("\n")
            writer.flush()
        }
        true
    } catch (_: Throwable) {
        false
    }

    private fun writeGuestLine(message: String): Boolean {
        val w = guestWriter ?: return false
        return try {
            synchronized(guestWriteLock) {
                w.write(message)
                w.write("\n")
                w.flush()
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun formatPosMessage(
        cid: String,
        heroId: Int,
        x: Float,
        y: Float,
        z: Float,
        yaw: Float,
        inVehicleFlag: Int,
    ): String {
        val rx = (x * 100f).toInt() / 100f
        val ry = (y * 100f).toInt() / 100f
        val rz = (z * 100f).toInt() / 100f
        val ryaw = (yaw * 10f).toInt() / 10f
        return "POS|$cid|$heroId|$rx|$ry|$rz|$ryaw|$inVehicleFlag"
    }

    private fun sanitizeNickname(raw: String): String =
        raw.trim()
            .replace("|", "")
            .replace(",", "")
            .replace(";", "")
            .replace(":", "")
            .replace("\r", "")
            .replace("\n", "")
            .take(16)

    private fun updateLocalIp() {
        val ip = findLocalIpv4() ?: ""
        if (ip != _state.value.localIp) {
            _state.value = _state.value.copy(localIp = ip)
        }
    }

    private fun findLocalIpv4(): String? = try {
        var fallback: String? = null
        val interfaces = NetworkInterface.getNetworkInterfaces()
        while (interfaces.hasMoreElements()) {
            val iface = interfaces.nextElement()
            if (!iface.isUp || iface.isLoopback) continue
            val name = iface.name.lowercase()
            if (name.startsWith("tun") || name.startsWith("ppp") || name.startsWith("dummy")) continue
            val isWifiOrHotspot = name.contains("wlan") || name.contains("ap") || name.contains("swlan") || name.contains("eth")
            val addrs = iface.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    val ip = addr.hostAddress ?: continue
                    if (isWifiOrHotspot) return ip
                    if (fallback == null) fallback = ip
                }
            }
        }
        fallback
    } catch (_: Throwable) {
        null
    }

    private fun getBroadcastAddresses(): List<InetAddress> {
        val result = linkedSetOf<InetAddress>()
        try {
            result.add(InetAddress.getByName("255.255.255.255"))
        } catch (_: Throwable) {
        }
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                for (ia in iface.interfaceAddresses) {
                    val bc = ia.broadcast
                    if (bc is Inet4Address) {
                        result.add(bc)
                    }
                }
            }
        } catch (_: Throwable) {
        }
        return result.toList()
    }

    private fun acquireMulticastLock() {
        try {
            if (multicastLock == null) {
                val wm = appContext.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                multicastLock = wm?.createMulticastLock("dymerka_lan_lock")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) {
                multicastLock?.acquire()
            }
        } catch (_: Throwable) {
        }
    }

    private fun releaseMulticastLock() {
        try {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        } catch (_: Throwable) {
        }
    }
}
