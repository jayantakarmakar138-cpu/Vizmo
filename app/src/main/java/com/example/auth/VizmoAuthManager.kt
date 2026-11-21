package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

    private val signInMutex = Mutex()

    private val auth: FirebaseAuth? by lazy {
        runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            FirebaseAuth.getInstance()
        }.onFailure { error ->
            Log.e(TAG, "FirebaseAuth unavailable during startup: ${error.message}", error)
        }.getOrNull()
    }

    private val credentialManager: CredentialManager? by lazy {
        runCatching { CredentialManager.create(appContext) }
            .onFailure { error ->
                Log.e(TAG, "CredentialManager unavailable on device: ${error.message}", error)
            }
            .getOrNull()
    }

    val authStateFlow: Flow<FirebaseUser?> = callbackFlow {
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val listener = FirebaseAuth.AuthStateListener { instance ->
            trySend(runCatching { instance.currentUser }.getOrNull())
        }
        trySend(runCatching { firebaseAuth.currentUser }.getOrNull())
        runCatching { firebaseAuth.addAuthStateListener(listener) }
            .onFailure { error -> Log.e(TAG, "Failed to attach AuthStateListener", error) }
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

    private fun resolveUiContext(context: Context): Context {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return context
    }

    suspend fun trySilentSignIn(activityContext: Context): VizmoAuthResult {
        val firebaseAuth = auth ?: return VizmoAuthResult.Cancelled
        runCatching { firebaseAuth.currentUser }.getOrNull()?.let { existingUser ->
            return VizmoAuthResult.Success(existingUser)
        }
        val manager = credentialManager ?: return VizmoAuthResult.Cancelled
        val webClientId = resolveWebClientId()
        if (webClientId == null) {
            Log.d(TAG, "Silent sign-in skipped: default_web_client_id not configured in google-services.json")
            return VizmoAuthResult.Cancelled
        }
        if (!signInMutex.tryLock()) {
            return VizmoAuthResult.Cancelled
        }
        return try {
            val uiContext = resolveUiContext(activityContext)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = manager.getCredential(
                request = request,
                context = uiContext
            )
            exchangeGoogleCredential(result.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.d(TAG, "No cached Google credential available for silent sign-in")
            VizmoAuthResult.Cancelled
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Silent credential prompt cancelled", e)
            VizmoAuthResult.Cancelled
        } catch (t: Throwable) {
            Log.d(TAG, "Silent sign-in skipped safely: ${t::class.java.simpleName}: ${t.message}")
            VizmoAuthResult.Cancelled
        } finally {
            signInMutex.unlock()
        }
    }

    suspend fun signInInteractive(activityContext: Context): VizmoAuthResult {
        val webClientId = resolveWebClientId()
            ?: return VizmoAuthResult.Error(
                "[CONFIG_MISSING] default_web_client_id is missing from google-services.json. Enable Google Sign-In and add your APK SHA-1 fingerprint in Firebase Console (vizmo-fa12f), then re-download google-services.json."
            )
        val manager = credentialManager
            ?: return VizmoAuthResult.Error(
                "[CREDENTIAL_MANAGER_UNAVAILABLE] Google Play Services / Android Credential Manager is unavailable on this device. Please update Google Play Services and retry."
            )
        val uiContext = resolveUiContext(activityContext)
        if (uiContext !is Activity) {
            return VizmoAuthResult.Error(
                "[ACTIVITY_CONTEXT_REQUIRED] Could not attach Google Sign-In dialog to the active screen. Please reopen Vizmo and tap Continue with Google again."
            )
        }
        return signInMutex.withLock {
            try {
                val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
                    .build()

                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(signInWithGoogleOption)
                    .build()

                val result = manager.getCredential(
                    request = request,
                    context = uiContext
                )
                exchangeGoogleCredential(result.credential)
            } catch (e: CancellationException) {
                throw e
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "User cancelled Google Sign-In", e)
                VizmoAuthResult.Cancelled
            } catch (t: Throwable) {
                Log.e(TAG, "Google Sign-In failed: ${t::class.java.name}: ${t.message}", t)
                VizmoAuthResult.Error(formatAuthException(t))
            }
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
                        Log.e(TAG, "Auto phone credential sign-in failed", error)
                        onEvent(PhoneVerificationEvent.Error(formatAuthException(error)))
                    }
            }

            override fun onVerificationFailed(e: FirebaseException) {
                Log.e(TAG, "Phone verification failed", e)
                val friendlyMessage = when (e) {
                    is FirebaseAuthInvalidCredentialsException ->
                        "Invalid phone number format or Phone Auth configuration. Check number & Firebase setup."
                    is FirebaseTooManyRequestsException ->
                        "Too many OTP attempts from this device. Please wait briefly and try again."
                    else -> formatAuthException(e)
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

        runCatching {
            val optionsBuilder = PhoneAuthOptions.newBuilder(firebaseAuth)
                .setPhoneNumber(e164)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(callbacks)
            if (resendToken != null) {
                optionsBuilder.setForceResendingToken(resendToken)
            }
            PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
        }.onFailure { error ->
            onEvent(PhoneVerificationEvent.Error(formatAuthException(error)))
        }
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
            VizmoAuthResult.Error("Incorrect verification code (${e.errorCode}). Please check the SMS and retry.")
        } catch (t: Throwable) {
            Log.e(TAG, "Phone OTP sign-in failed", t)
            VizmoAuthResult.Error(formatAuthException(t))
        }
    }

    private suspend fun exchangeGoogleCredential(
        credential: Credential
    ): VizmoAuthResult {
        val firebaseAuth = auth
            ?: return VizmoAuthResult.Error(
                "[FIREBASE_AUTH_UNAVAILABLE] Firebase Authentication is not initialized. Verify google-services.json and restart Vizmo."
            )
        return try {
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return VizmoAuthResult.Error(
                    "[UNSUPPORTED_CREDENTIAL] Received unexpected credential type: ${credential.type}"
                )
            }

            val googleTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val idToken = googleTokenCredential.idToken.trim()
            if (idToken.isBlank()) {
                return VizmoAuthResult.Error(
                    "[EMPTY_ID_TOKEN] Google returned an empty ID token. Verify your APK SHA-1 fingerprint is added in Firebase Console (vizmo-fa12f) and Google Sign-In is enabled."
                )
            }

            val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = firebaseAuth.signInWithCredential(firebaseCredential).await()
            val firebaseUser = authResult.user
                ?: return VizmoAuthResult.Error(
                    "[NULL_FIREBASE_USER] Google authentication succeeded, but FirebaseAuth returned no user session. Please try again."
                )
            VizmoAuthResult.Success(firebaseUser)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "Failed exchanging Google ID token with FirebaseAuth", t)
            VizmoAuthResult.Error(formatAuthException(t))
        }
    }

    suspend fun signOut() = withContext(NonCancellable) {
        try {
            auth?.signOut()
            credentialManager?.clearCredentialState(ClearCredentialStateRequest())
        } catch (t: Throwable) {
            Log.e(TAG, "Error clearing credential state during sign-out", t)
        }
    }

    companion object {
        private const val TAG = "VizmoAuth"

        /**
         * Converts any Google Credential Manager, Google Play Services ApiException,
         * ID token parsing failure, or FirebaseAuth exception into a clear diagnostic
         * message showing the exact error type/code and remediation hint.
         */
        fun formatAuthException(throwable: Throwable): String {
            val chain = generateSequence(throwable) { it.cause }.take(6).toList()

            val apiException = chain.firstOrNull { it is ApiException } as? ApiException
            if (apiException != null) {
                val statusCode = apiException.statusCode
                val statusName = runCatching { CommonStatusCodes.getStatusCodeString(statusCode) }
                    .getOrDefault("CODE_$statusCode")
                val rawDetail = apiException.statusMessage?.takeIf { it.isNotBlank() }
                    ?: apiException.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Google Play Services rejected the sign-in request."
                val hint = when {
                    statusCode == CommonStatusCodes.DEVELOPER_ERROR ||
                        statusCode == 28444 ||
                        rawDetail.contains("28444") ||
                        rawDetail.contains("Developer console", ignoreCase = true) ->
                        " Add this APK's SHA-1 fingerprint to Firebase Console -> Project settings -> Your apps (com.aistudio.vizmo.qxrktm), then update google-services.json."
                    statusCode == CommonStatusCodes.NETWORK_ERROR ->
                        " Check your internet connection and retry."
                    statusCode == 12500 ->
                        " Verify Google Sign-In is enabled in Firebase Console -> Authentication -> Sign-in method, Support email is set, and APK SHA-1 is added."
                    statusCode == 12501 ->
                        " Sign-in was cancelled before completion."
                    else -> ""
                }
                return "[ApiException code=$statusCode ($statusName)] $rawDetail$hint"
            }

            val firebaseAuthException = chain.firstOrNull { it is FirebaseAuthException } as? FirebaseAuthException
            if (firebaseAuthException != null) {
                val code = firebaseAuthException.errorCode.ifBlank { "FIREBASE_AUTH_ERROR" }
                val detail = firebaseAuthException.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Firebase Authentication failed."
                val hint = when (code) {
                    "ERROR_OPERATION_NOT_ALLOWED" ->
                        " Enable the Google sign-in provider in Firebase Console -> Authentication -> Sign-in method."
                    "ERROR_INVALID_CREDENTIAL" ->
                        " Verify the Web Client ID and APK SHA-1 in Firebase Console match google-services.json."
                    "ERROR_USER_DISABLED" ->
                        " This Google account is disabled in Firebase Auth."
                    else -> ""
                }
                return "[FirebaseAuth $code] $detail$hint"
            }

            val networkException = chain.firstOrNull { it is FirebaseNetworkException } as? FirebaseNetworkException
            if (networkException != null) {
                val detail = networkException.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Network error while contacting Firebase."
                return "[FirebaseNetworkException] $detail Check internet connectivity and retry."
            }

            val parsingException = chain.firstOrNull { it is GoogleIdTokenParsingException } as? GoogleIdTokenParsingException
            if (parsingException != null) {
                val detail = parsingException.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Invalid Google ID token bundle."
                return "[GoogleIdTokenParsingException] $detail"
            }

            val credentialException = chain.firstOrNull { it is GetCredentialException } as? GetCredentialException
            if (credentialException != null) {
                val shortType = credentialException.type.substringAfterLast('.').ifBlank {
                    credentialException::class.java.simpleName
                }
                val rawMessage = credentialException.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                    ?: credentialException.message?.takeIf { it.isNotBlank() }
                    ?: "Google Sign-In could not be completed."
                val hint = when {
                    credentialException is NoCredentialException ->
                        " Make sure a Google account is signed in on this Android device and that this APK's SHA-1 fingerprint is registered in Firebase Console."
                    credentialException is GetCredentialProviderConfigurationException ->
                        " Update Google Play Services on this device and retry."
                    credentialException is GetCredentialUnsupportedException ->
                        " Credential Manager is not supported or Play Services is outdated on this device."
                    rawMessage.contains("28444") ||
                        rawMessage.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                        rawMessage.contains("Developer console", ignoreCase = true) ||
                        rawMessage.contains("Cannot find a matching credential", ignoreCase = true) ||
                        rawMessage.contains("reauth failed", ignoreCase = true) ->
                        " Add this APK's SHA-1 fingerprint to Firebase Console -> Project settings -> Your apps (com.aistudio.vizmo.qxrktm), then update google-services.json."
                    else -> ""
                }
                return "[$shortType] $rawMessage$hint"
            }

            val className = throwable::class.java.simpleName.ifBlank { "AuthError" }
            val message = throwable.localizedMessage?.takeIf { it.isNotBlank() }
                ?: throwable.message?.takeIf { it.isNotBlank() }
                ?: "Unexpected sign-in error. Please try again."
            return "[$className] $message"
        }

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
