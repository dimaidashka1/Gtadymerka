package com.example.firebase

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nickname: String = "",
    val lastRoomCode: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RoomDoc(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val status: String = "waiting",
    val memberUids: List<String> = emptyList(),
    val maxPlayers: Int = 3,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RoomMemberDoc(
    @DocumentId val id: String = "",
    val uid: String = "",
    val roomCode: String = "",
    val nickname: String = "",
    val assignedHeroId: Int = 0,
    @field:JvmField val isHost: Boolean = false,
    val x: Double = 0.0,
    val y: Double = 0.0,
    val z: Double = 0.0,
    val yaw: Double = 0.0,
    val activity: String = "У лобі",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

class MultiplayerRepository(context: Context) {
    private val databaseId: String = context.getString(R.string.firestore_database_id)
    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(databaseId)
    }
    private val auth: FirebaseAuth by lazy {
        FirebaseAuth.getInstance()
    }

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Спочатку увійдіть через Google.")

    suspend fun saveUserProfile(nickname: String, lastRoomCode: String = ""): Result<Unit> = runCatching {
        val uid = requireUid()
        val cleanNick = nickname.trim().ifEmpty { "Гравець" }.take(24)
        val cleanRoom = if (lastRoomCode.matches(Regex("^[0-9]{4}$"))) lastRoomCode else ""
        val docRef = db.collection("users").document(uid)
        val existing = docRef.get().await()
        if (existing.exists()) {
            docRef.update(
                mapOf(
                    "nickname" to cleanNick,
                    "lastRoomCode" to cleanRoom,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } else {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "nickname" to cleanNick,
                    "lastRoomCode" to cleanRoom,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        }
        Unit
    }.onFailure {
        handleFirestoreError(it, OperationType.WRITE, "users/${auth.currentUser?.uid}")
    }

    suspend fun createRoom(
        nickname: String,
        x: Float,
        y: Float,
        z: Float,
        yaw: Float,
    ): Result<String> = runCatching {
        val uid = requireUid()
        val cleanNick = nickname.trim().ifEmpty { "Козак_Діма" }.take(24)
        var chosenCode: String? = null
        repeat(6) {
            if (chosenCode != null) return@repeat
            val candidate = Random.nextInt(1000, 10000).toString()
            val roomRef = db.collection("rooms").document(candidate)
            val snap = roomRef.get().await()
            if (!snap.exists()) {
                val memberRef = roomRef.collection("members").document(uid)
                val batch = db.batch()
                batch.set(
                    roomRef,
                    mapOf(
                        "hostUid" to uid,
                        "status" to "waiting",
                        "memberUids" to listOf(uid),
                        "maxPlayers" to 3,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                batch.set(
                    memberRef,
                    mapOf(
                        "uid" to uid,
                        "roomCode" to candidate,
                        "nickname" to cleanNick,
                        "assignedHeroId" to 0,
                        "isHost" to true,
                        "x" to x.toDouble().coerceIn(-25990.0, 25990.0),
                        "y" to y.toDouble().coerceIn(-490.0, 1990.0),
                        "z" to z.toDouble().coerceIn(-25990.0, 25990.0),
                        "yaw" to yaw.toDouble().coerceIn(-719.0, 719.0),
                        "activity" to "У лобі",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                batch.commit().await()
                chosenCode = candidate
            }
        }
        val finalCode = chosenCode ?: throw IllegalStateException("Не вдалося згенерувати вільний код. Спробуйте ще раз.")
        saveUserProfile(cleanNick, finalCode)
        finalCode
    }.onFailure {
        handleFirestoreError(it, OperationType.CREATE, "rooms")
    }

    suspend fun joinRoom(
        roomCode: String,
        nickname: String,
        x: Float,
        y: Float,
        z: Float,
        yaw: Float,
    ): Result<RoomDoc> = runCatching {
        val uid = requireUid()
        val code = roomCode.trim()
        if (!code.matches(Regex("^[0-9]{4}$"))) {
            throw IllegalArgumentException("Введіть рівно 4 цифри коду кімнати.")
        }
        val cleanNick = nickname.trim().ifEmpty { "Гравець" }.take(24)
        val roomRef = db.collection("rooms").document(code)
        val snap = roomRef.get().await()
        if (!snap.exists()) {
            throw IllegalStateException("Кімнату #$code не знайдено.")
        }
        val room = snap.toObject(RoomDoc::class.java)
            ?: throw IllegalStateException("Помилка читання кімнати #$code.")
        if (room.status == "closed") {
            throw IllegalStateException("Кімната #$code уже закрита.")
        }

        if (uid in room.memberUids) {
            saveUserProfile(cleanNick, code)
            return@runCatching room
        }
        if (room.memberUids.size >= 3) {
            throw IllegalStateException("Кімната вже заповнена (максимум 3 гравці).")
        }

        val membersSnap = roomRef.collection("members")
        // Do not read members before joining (blocked by security rules). Pick default slot by index.
        val assignedHero = room.memberUids.size.coerceIn(0, 2)
        val newMembers = room.memberUids + uid

        val batch = db.batch()
        batch.update(
            roomRef,
            mapOf(
                "memberUids" to newMembers,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.set(
            membersSnap.document(uid),
            mapOf(
                "uid" to uid,
                "roomCode" to code,
                "nickname" to cleanNick,
                "assignedHeroId" to assignedHero,
                "isHost" to false,
                "x" to x.toDouble().coerceIn(-25990.0, 25990.0),
                "y" to y.toDouble().coerceIn(-490.0, 1990.0),
                "z" to z.toDouble().coerceIn(-25990.0, 25990.0),
                "yaw" to yaw.toDouble().coerceIn(-719.0, 719.0),
                "activity" to "Приєднався",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.commit().await()
        saveUserProfile(cleanNick, code)
        room.copy(memberUids = newMembers)
    }.onFailure {
        handleFirestoreError(it, OperationType.UPDATE, "rooms/$roomCode")
    }

    suspend fun assignRole(roomCode: String, targetUid: String, heroId: Int): Result<Unit> = runCatching {
        requireUid()
        db.collection("rooms")
            .document(roomCode)
            .collection("members")
            .document(targetUid)
            .update(
                mapOf(
                    "assignedHeroId" to heroId.coerceIn(0, 2),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            .await()
        Unit
    }.onFailure {
        handleFirestoreError(it, OperationType.UPDATE, "rooms/$roomCode/members/$targetUid")
    }

    suspend fun updateRoomStatus(roomCode: String, status: String): Result<Unit> = runCatching {
        requireUid()
        val safeStatus = when (status) {
            "waiting", "playing", "closed" -> status
            else -> "waiting"
        }
        db.collection("rooms")
            .document(roomCode)
            .update(
                mapOf(
                    "status" to safeStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            .await()
        Unit
    }.onFailure {
        handleFirestoreError(it, OperationType.UPDATE, "rooms/$roomCode")
    }

    suspend fun updateMyTransform(
        roomCode: String,
        x: Float,
        y: Float,
        z: Float,
        yaw: Float,
        activity: String,
        nickname: String,
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val normalizedYaw = ((yaw % 360f) + 360f) % 360f
        db.collection("rooms")
            .document(roomCode)
            .collection("members")
            .document(uid)
            .update(
                mapOf(
                    "x" to x.toDouble().coerceIn(-25990.0, 25990.0),
                    "y" to y.toDouble().coerceIn(-490.0, 1990.0),
                    "z" to z.toDouble().coerceIn(-25990.0, 25990.0),
                    "yaw" to normalizedYaw.toDouble().coerceIn(-719.0, 719.0),
                    "activity" to activity.take(64),
                    "nickname" to nickname.trim().ifEmpty { "Гравець" }.take(24),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            .await()
        Unit
    }.onFailure {
        handleFirestoreError(it, OperationType.UPDATE, "rooms/$roomCode/members/${auth.currentUser?.uid}")
    }

    suspend fun leaveRoom(roomCode: String, isHost: Boolean): Result<Unit> = runCatching {
        val uid = requireUid()
        val roomRef = db.collection("rooms").document(roomCode)
        val snap = roomRef.get().await()
        if (!snap.exists()) return@runCatching
        val room = snap.toObject(RoomDoc::class.java) ?: return@runCatching
        val memberRef = roomRef.collection("members").document(uid)
        if (isHost && room.hostUid == uid) {
            val batch = db.batch()
            batch.delete(memberRef)
            batch.delete(roomRef)
            batch.commit().await()
        } else if (uid in room.memberUids) {
            val remaining = room.memberUids.filterNot { it == uid }
            val batch = db.batch()
            batch.update(
                roomRef,
                mapOf(
                    "memberUids" to remaining,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.delete(memberRef)
            batch.commit().await()
        }
    }.onFailure {
        handleFirestoreError(it, OperationType.DELETE, "rooms/$roomCode")
    }

    fun observeRoom(roomCode: String): Flow<RoomDoc?> = callbackFlow {
        val registration = db.collection("rooms")
            .document(roomCode)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, "rooms/$roomCode")
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    trySend(snapshot.toObject(RoomDoc::class.java))
                } else {
                    trySend(null)
                }
            }
        awaitClose { registration.remove() }
    }

    fun observeMembers(roomCode: String): Flow<List<RoomMemberDoc>> = callbackFlow {
        val registration = db.collection("rooms")
            .document(roomCode)
            .collection("members")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "rooms/$roomCode/members")
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents
                    ?.mapNotNull { it.toObject(RoomMemberDoc::class.java) }
                    ?.sortedWith(compareByDescending<RoomMemberDoc> { it.isHost }.thenBy { it.uid })
                    ?: emptyList()
                trySend(items)
            }
        awaitClose { registration.remove() }
    }
}
