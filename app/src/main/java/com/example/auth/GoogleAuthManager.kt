package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface AuthResultState {
    data class Success(val user: FirebaseUser) : AuthResultState
    data object Cancelled : AuthResultState
    data object NoCredential : AuthResultState
    data class Error(val message: String) : AuthResultState
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class GoogleAuthManager(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    suspend fun attemptAutoSignIn(context: Context): AuthResultState {
        val current = auth.currentUser
        if (current != null) return AuthResultState.Success(current)

        val activity = context.findActivity() ?: return AuthResultState.NoCredential
        val credentialManager = CredentialManager.create(context)
        val webClientId = context.getString(R.string.default_web_client_id)

        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        return executeCredentialRequest(credentialManager, activity, request)
    }

    suspend fun signInWithGoogle(context: Context): AuthResultState {
        val activity = context.findActivity()
            ?: return AuthResultState.Error("Unable to locate foreground screen for Google Sign-In.")
        val credentialManager = CredentialManager.create(context)
        val webClientId = context.getString(R.string.default_web_client_id)

        val option = GetSignInWithGoogleOption.Builder(webClientId)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        return executeCredentialRequest(credentialManager, activity, request)
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (_: Throwable) {
                // Best-effort clear of credential session
            }
            auth.signOut()
        }
    }

    private suspend fun executeCredentialRequest(
        credentialManager: CredentialManager,
        activity: Activity,
        request: GetCredentialRequest
    ): AuthResultState {
        return try {
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleToken = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleToken.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).await()
                val user = authResult.user
                if (user != null) {
                    AuthResultState.Success(user)
                } else {
                    AuthResultState.Error("Google sign-in returned no user profile.")
                }
            } else {
                AuthResultState.Error("Unsupported credential type returned.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            AuthResultState.Cancelled
        } catch (_: NoCredentialException) {
            AuthResultState.NoCredential
        } catch (e: GetCredentialException) {
            AuthResultState.Error(e.errorMessage?.toString() ?: e.message ?: "Google Sign-In failed.")
        } catch (e: Exception) {
            AuthResultState.Error(e.message ?: "Authentication failed.")
        }
    }
}
