package com.example.auth

import android.app.Activity
import android.content.Context
import android.util.Log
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
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

sealed interface VizmoAuthResult {
    data class Success(val user: FirebaseUser) : VizmoAuthResult
    data object Cancelled : VizmoAuthResult
    data class Error(val message: String) : VizmoAuthResult
}

sealed interface PhoneVerificationEvent {
    data class CodeSent(
        val verificationId: String,
        val resendToken: PhoneAuthProvider.ForceResendingToken
    ) : PhoneVerificationEvent

    data class AutoVerified(val user: FirebaseUser) : PhoneVerificationEvent
    data class Error(val message: String) : PhoneVerificationEvent
}

class VizmoAuthManager(private val appContext: Context) {

    private val auth: FirebaseAuth? by lazy {
        runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            FirebaseAuth.getInstance()
        }.onFailure { error ->
            Log.e("VizmoAuth", "FirebaseAuth unavailable during startup: ${error.message}", error)
        }.getOrNull()
    }
    private val credentialManager: CredentialManager by lazy { CredentialManager.create(appContext) }

    val authStateFlow: Flow<FirebaseUser?> = callbackFlow {
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val listener = FirebaseAuth.AuthStateListener { instance ->
            trySend(instance.currentUser)
        }
        trySend(firebaseAuth.currentUser)
        firebaseAuth.addAuthStateListener(listener)
        awaitClose {
            runCatching { firebaseAuth.removeAuthStateListener(listener) }
        }
    }

    fun currentUser(): FirebaseUser? = runCatching { auth?.currentUser }.getOrNull()

    private fun resolveWebClientId(): String? {
        return runCatching { appContext.getString(R.string.default_web_client_id).trim() }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    suspend fun trySilentSignIn(activityContext: Context): VizmoAuthResult {
        val firebaseAuth = auth ?: return VizmoAuthResult.Cancelled
        firebaseAuth.currentUser?.let { existingUser ->
            return VizmoAuthResult.Success(existingUser)
        }
        val webClientId = resolveWebClientId()
        if (webClientId == null) {
            Log.d("VizmoAuth", "Silent sign-in skipped: default_web_client_id not configured in google-services.json")
            return VizmoAuthResult.Cancelled
        }
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )
            exchangeGoogleCredential(result.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.d("VizmoAuth", "No cached Google credential available for silent sign-in")
            VizmoAuthResult.Cancelled
        } catch (e: GetCredentialCancellationException) {
            Log.w("VizmoAuth", "Silent credential prompt cancelled", e)
            VizmoAuthResult.Cancelled
        } catch (e: Exception) {
            Log.d("VizmoAuth", "Silent sign-in skipped: ${e.message}")
            VizmoAuthResult.Cancelled
        }
    }

    suspend fun signInInteractive(activityContext: Context): VizmoAuthResult {
        val webClientId = resolveWebClientId()
            ?: return VizmoAuthResult.Error(
                "Google Sign-In is not configured in google-services.json yet. Enable Google Sign-In and add your SHA-1 fingerprint in Firebase Console, then re-download google-services.json."
            )
        return try {
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )
            exchangeGoogleCredential(result.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w("VizmoAuth", "User cancelled Google Sign-In", e)
            VizmoAuthResult.Cancelled
        } catch (e: NoCredentialException) {
            Log.w("VizmoAuth", "No Google account found on device", e)
            VizmoAuthResult.Error("No Google account found on this device. Please sign in to a Google account in Settings.")
        } catch (e: GetCredentialException) {
            Log.e("VizmoAuth", "Credential Manager error during Google Sign-In", e)
            VizmoAuthResult.Error(e.errorMessage?.toString() ?: "Google Sign-In could not be completed.")
        } catch (e: Exception) {
            Log.e("VizmoAuth", "Unexpected Google Sign-In failure", e)
            VizmoAuthResult.Error(e.localizedMessage ?: "Sign-in failed. Please try again.")
        }
    }

    fun startPhoneVerification(
        activity: Activity,
        rawPhoneNumber: String,
        countryCode: String,
        resendToken: PhoneAuthProvider.ForceResendingToken? = null,
        onEvent: (PhoneVerificationEvent) -> Unit
    ) {
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            onEvent(PhoneVerificationEvent.Error("Firebase Authentication is initializing. Please try again."))
            return
        }
        val e164 = normalizePhoneNumberE164(rawPhoneNumber, countryCode)
        if (e164 == null) {
            onEvent(PhoneVerificationEvent.Error("Enter a valid phone number with country code (e.g. +91 9876543210)."))
            return
        }

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                firebaseAuth.signInWithCredential(credential)
                    .addOnSuccessListener { result ->
                        val signedUser = result.user
                        if (signedUser != null) {
                            onEvent(PhoneVerificationEvent.AutoVerified(signedUser))
                        } else {
                            onEvent(PhoneVerificationEvent.Error("Phone verified but no user returned."))
                        }
                    }
                    .addOnFailureListener { error ->
                        Log.e("VizmoAuth", "Auto phone credential sign-in failed", error)
                        onEvent(PhoneVerificationEvent.Error(error.localizedMessage ?: "Phone sign-in failed."))
                    }
            }

            override fun onVerificationFailed(e: FirebaseException) {
                Log.e("VizmoAuth", "Phone verification failed", e)
                val friendlyMessage = when (e) {
                    is FirebaseAuthInvalidCredentialsException ->
                        "Invalid phone number format or Phone Auth configuration. Check number & Firebase setup."
                    is FirebaseTooManyRequestsException ->
                        "Too many OTP attempts from this device. Please wait briefly and try again."
                    else ->
                        e.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Unable to send verification SMS. Ensure Phone sign-in is enabled in Firebase Console."
                }
                onEvent(PhoneVerificationEvent.Error(friendlyMessage))
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                onEvent(PhoneVerificationEvent.CodeSent(verificationId, token))
            }
        }

        val optionsBuilder = PhoneAuthOptions.newBuilder(firebaseAuth)
            .setPhoneNumber(e164)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
        if (resendToken != null) {
            optionsBuilder.setForceResendingToken(resendToken)
        }
        PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
    }

    suspend fun verifyPhoneOtpCode(
        verificationId: String,
        smsCode: String
    ): VizmoAuthResult {
        val firebaseAuth = auth
            ?: return VizmoAuthResult.Error("Firebase Authentication is currently unavailable. Please retry.")
        val cleanCode = smsCode.trim()
        if (cleanCode.length < 4) {
            return VizmoAuthResult.Error("Enter the 6-digit OTP code sent to your phone.")
        }
        return try {
            val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
            val authResult = firebaseAuth.signInWithCredential(credential).await()
            val firebaseUser = authResult.user
                ?: return VizmoAuthResult.Error("OTP verified but no Firebase user was returned.")
            VizmoAuthResult.Success(firebaseUser)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            VizmoAuthResult.Error("Incorrect verification code. Please check the SMS and retry.")
        } catch (e: Exception) {
            Log.e("VizmoAuth", "Phone OTP sign-in failed", e)
            VizmoAuthResult.Error(e.localizedMessage ?: "Could not verify OTP code.")
        }
    }

    private suspend fun exchangeGoogleCredential(
        credential: androidx.credentials.Credential
    ): VizmoAuthResult {
        val firebaseAuth = auth
            ?: return VizmoAuthResult.Error("Firebase Authentication is currently unavailable. Please restart the app.")
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleTokenCredential.idToken, null)
            val authResult = firebaseAuth.signInWithCredential(firebaseCredential).await()
            val firebaseUser = authResult.user
                ?: return VizmoAuthResult.Error("Authentication succeeded but no Firebase user was returned.")
            return VizmoAuthResult.Success(firebaseUser)
        }
        return VizmoAuthResult.Error("Unsupported credential type received.")
    }

    suspend fun signOut() = withContext(NonCancellable) {
        try {
            auth?.signOut()
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.e("VizmoAuth", "Error clearing credential state during sign-out", e)
        }
    }

    companion object {
        fun normalizePhoneNumberE164(
            rawPhone: String,
            defaultCountryCode: String = "+91"
        ): String? {
            val stripped = rawPhone.trim().replace(Regex("[\\s\\-().]"), "")
            if (stripped.isEmpty()) return null
            val candidate = if (stripped.startsWith("+")) {
                stripped
            } else {
                if (stripped.any { !it.isDigit() }) return null
                val cleanCc = defaultCountryCode.trim().let {
                    if (it.startsWith("+")) it else "+${it.filter(Char::isDigit)}"
                }
                val localDigits = stripped.trimStart('0')
                "$cleanCc$localDigits"
            }
            return if (isValidE164Phone(candidate)) candidate else null
        }

        fun isValidE164Phone(phone: String): Boolean {
            return phone.matches(Regex("^\\+[1-9][0-9]{7,14}$"))
        }
    }
}
