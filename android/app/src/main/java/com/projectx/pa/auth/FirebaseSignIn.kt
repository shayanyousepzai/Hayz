package com.projectx.pa.auth

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseOptions
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.projectx.pa.BuildConfig
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/** What a sign-in attempt came to. [Proof] carries the Firebase ID token for the server: never log it. */
sealed interface AuthOutcome {
    data class Proof(val idToken: String) : AuthOutcome {
        override fun toString() = "Proof(hidden)"
    }

    /** An email account that still has to open the link Firebase sent to [email]. */
    data class VerifyEmail(val email: String) : AuthOutcome
    data object ResetSent : AuthOutcome
    data object Cancelled : AuthOutcome
    data object WrongDetails : AuthOutcome
    data object NoAccount : AuthOutcome
    data object EmailTaken : AuthOutcome
    data object WeakPassword : AuthOutcome
    data object NoGoogleAccount : AuthOutcome
    data object TooManyTries : AuthOutcome
    data object Offline : AuthOutcome
    data object NotSetUp : AuthOutcome
    data object Failed : AuthOutcome
}

/**
 * Sign-in with Google or with an email address, through Firebase Authentication (D-066). Firebase
 * keeps the passwords; this app never stores one. The result is a short-lived proof that the server
 * swaps for this phone's own key.
 */
object FirebaseSignIn {
    /** False in a build whose hayz.properties has no Firebase project, which offers pairing codes only. */
    val configured: Boolean
        get() = listOf(
            BuildConfig.FIREBASE_PROJECT_ID,
            BuildConfig.FIREBASE_API_KEY,
            BuildConfig.FIREBASE_APP_ID,
            BuildConfig.GOOGLE_WEB_CLIENT_ID,
        ).all { it.isNotBlank() }

    private fun auth(context: Context): FirebaseAuth {
        val app = synchronized(this) {
            FirebaseApp.getApps(context).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
                ?: FirebaseApp.initializeApp(
                    context.applicationContext,
                    FirebaseOptions.Builder()
                        .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                        .setApiKey(BuildConfig.FIREBASE_API_KEY)
                        .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                        .build(),
                )
        }
        return FirebaseAuth.getInstance(app)
    }

    /** Shows Google's own account picker. Needs the screen that is showing, not just the app. */
    suspend fun withGoogle(activity: Activity): AuthOutcome = guarded {
        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = try {
            CredentialManager.create(activity).getCredential(activity, request).credential
        } catch (_: GetCredentialCancellationException) {
            return@guarded AuthOutcome.Cancelled
        } catch (_: NoCredentialException) {
            return@guarded AuthOutcome.NoGoogleAccount
        } catch (_: GetCredentialException) {
            return@guarded AuthOutcome.Failed
        }
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return@guarded AuthOutcome.Failed
        }
        val google = GoogleIdTokenCredential.createFrom(credential.data)
        val firebase = auth(activity)
        firebase.signInWithCredential(GoogleAuthProvider.getCredential(google.idToken, null)).await()
        proof(firebase)
    }

    suspend fun withEmail(context: Context, email: String, password: String): AuthOutcome = guarded {
        val firebase = auth(context)
        firebase.signInWithEmailAndPassword(email.trim(), password).await()
        proof(firebase)
    }

    /** Makes an account and sends the link that proves the address is theirs. */
    suspend fun createAccount(context: Context, email: String, password: String): AuthOutcome = guarded {
        val firebase = auth(context)
        firebase.createUserWithEmailAndPassword(email.trim(), password).await()
        proof(firebase)
    }

    /** After the person opened the link: checks with Firebase again. */
    suspend fun checkVerified(context: Context): AuthOutcome = guarded {
        val firebase = auth(context)
        val user = firebase.currentUser ?: return@guarded AuthOutcome.Failed
        user.reload().await()
        proof(firebase)
    }

    suspend fun sendVerificationAgain(context: Context): AuthOutcome = guarded {
        val user = auth(context).currentUser ?: return@guarded AuthOutcome.Failed
        user.sendEmailVerification().await()
        AuthOutcome.VerifyEmail(user.email.orEmpty())
    }

    suspend fun resetPassword(context: Context, email: String): AuthOutcome = guarded {
        auth(context).sendPasswordResetEmail(email.trim()).await()
        AuthOutcome.ResetSent
    }

    /** Signs out of Firebase and forgets the chosen Google account on this phone. */
    suspend fun signOut(context: Context) {
        if (!configured) return
        try {
            auth(context).signOut()
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
            // Signing out of this phone's key already happened; this part is only tidying up.
        }
    }

    /** A fresh ID token, or a request to verify the email first (only Google accounts skip that). */
    private suspend fun proof(firebase: FirebaseAuth): AuthOutcome {
        val user = firebase.currentUser ?: return AuthOutcome.Failed
        val byEmail = user.providerData.none { it.providerId == GoogleAuthProvider.PROVIDER_ID }
        if (byEmail && !user.isEmailVerified) {
            user.sendEmailVerification().await()
            return AuthOutcome.VerifyEmail(user.email.orEmpty())
        }
        // Forced, so a just-verified address shows up in the token the server checks.
        val token = user.getIdToken(true).await().token ?: return AuthOutcome.Failed
        return AuthOutcome.Proof(token)
    }

    private suspend fun guarded(block: suspend () -> AuthOutcome): AuthOutcome {
        if (!configured) return AuthOutcome.NotSetUp
        return try {
            block()
        } catch (_: FirebaseAuthWeakPasswordException) {
            AuthOutcome.WeakPassword
        } catch (_: FirebaseAuthUserCollisionException) {
            AuthOutcome.EmailTaken
        } catch (_: FirebaseAuthInvalidUserException) {
            AuthOutcome.NoAccount
        } catch (_: FirebaseAuthInvalidCredentialsException) {
            AuthOutcome.WrongDetails
        } catch (_: FirebaseTooManyRequestsException) {
            AuthOutcome.TooManyTries
        } catch (_: FirebaseNetworkException) {
            AuthOutcome.Offline
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            AuthOutcome.Failed
        }
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        val error = task.exception
        if (task.isSuccessful) continuation.resume(task.result) else continuation.resumeWithException(error ?: IllegalStateException("task failed"))
    }
}
