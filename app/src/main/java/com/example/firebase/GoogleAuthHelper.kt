package com.example.firebase

import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.ui.theme.DeepNight
import com.example.ui.theme.SunsetGold
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

fun Context?.findActivity(): ComponentActivity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is ComponentActivity) return current
        current = current.baseContext
    }
    return null
}

class GoogleAuthHelper(private val appContext: Context) {
    private val auth: FirebaseAuth? = if (FirebaseApp.getApps(appContext).isNotEmpty()) {
        runCatching { FirebaseAuth.getInstance() }.getOrNull()
    } else {
        null
    }
    private val credentialManager: CredentialManager = CredentialManager.create(appContext)
    private val serverClientId: String = appContext.resources
        .getIdentifier("default_web_client_id", "string", appContext.packageName)
        .takeIf { it != 0 }
        ?.let { appContext.getString(it) }
        .orEmpty()

    private val _currentUser = MutableStateFlow(auth?.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        _currentUser.value = firebaseAuth.currentUser
    }

    init {
        auth?.addAuthStateListener(authListener)
    }

    fun release() {
        auth?.removeAuthStateListener(authListener)
    }

    suspend fun attemptAutoSignIn(activity: ComponentActivity): Boolean {
        val firebaseAuth = auth ?: return false
        if (firebaseAuth.currentUser != null) return true
        if (serverClientId.isBlank()) return false
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setServerClientId(serverClientId)
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val result = credentialManager.getCredential(activity, request)
            signInWithCredentialResult(result.credential)
        } catch (_: NoCredentialException) {
            false
        } catch (_: GetCredentialCancellationException) {
            false
        } catch (t: Throwable) {
            Log.w("GoogleAuthHelper", "Silent auto sign-in skipped", t)
            false
        }
    }

    suspend fun signInWithGoogle(activity: ComponentActivity): Result<FirebaseUser> {
        val firebaseAuth = auth
        if (firebaseAuth == null || serverClientId.isBlank()) {
            return Result.failure(
                IllegalStateException("Вхід через Google не налаштовано у цій збірці (додайте google-services.json)."),
            )
        }
        if (_isBusy.value) {
            return Result.failure(IllegalStateException("Вхід уже виконується..."))
        }
        _isBusy.value = true
        return try {
            val option = GetSignInWithGoogleOption.Builder(serverClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val cred = result.credential
            if (cred is CustomCredential &&
                cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val authResult = firebaseAuth.signInWithCredential(firebaseCred).await()
                val user = authResult.user
                    ?: return Result.failure(IllegalStateException("Не вдалося отримати акаунт."))
                _currentUser.value = user
                Result.success(user)
            } else {
                Result.failure(IllegalStateException("Непідтримуваний тип входу Google."))
            }
        } catch (_: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("Вхід скасовано."))
        } catch (t: Throwable) {
            Log.e("GoogleAuthHelper", "Interactive Google Sign-In failed", t)
            Result.failure(IllegalStateException("Не вдалося увійти через Google. Спробуйте ще раз."))
        } finally {
            _isBusy.value = false
        }
    }

    private suspend fun signInWithCredentialResult(cred: androidx.credentials.Credential): Boolean {
        val firebaseAuth = auth ?: return false
        if (cred is CustomCredential &&
            cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            val authResult = firebaseAuth.signInWithCredential(firebaseCred).await()
            _currentUser.value = authResult.user
            return authResult.user != null
        }
        return false
    }

    suspend fun signOut() {
        withContext(NonCancellable) {
            try {
                auth?.signOut()
                _currentUser.value = null
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (t: Throwable) {
                Log.w("GoogleAuthHelper", "signOut warning", t)
            }
        }
    }
}

@Composable
fun GoogleSignInButton(
    isBusy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = !isBusy,
        colors = ButtonDefaults.buttonColors(
            containerColor = SunsetGold,
            contentColor = DeepNight,
            disabledContainerColor = SunsetGold.copy(alpha = 0.5f),
            disabledContentColor = DeepNight.copy(alpha = 0.7f),
        ),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("google_sign_in_button"),
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                color = DeepNight,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("ВХІД...", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        } else {
            Icon(
                imageVector = Icons.Filled.AccountCircle,
                contentDescription = "Google",
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("УВІЙТИ ЧЕРЕЗ GOOGLE", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}
