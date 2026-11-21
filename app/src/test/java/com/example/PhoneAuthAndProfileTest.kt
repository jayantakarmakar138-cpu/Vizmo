package com.example

import com.example.auth.VizmoAuthManager
import com.example.data.FirestoreUserCreator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneAuthAndProfileTest {

    @Test
    fun normalizePhoneNumberE164_prependsCountryCodeWhenMissingPlus() {
        assertEquals("+919876543210", VizmoAuthManager.normalizePhoneNumberE164("98765 43210", "+91"))
        assertEquals("+14155552671", VizmoAuthManager.normalizePhoneNumberE164("(415) 555-2671", "1"))
        assertEquals("+8801712345678", VizmoAuthManager.normalizePhoneNumberE164("01712-345678", "+880"))
    }

    @Test
    fun normalizePhoneNumberE164_keepsExplicitE164AndRejectsMalformed() {
        assertEquals("+447911123456", VizmoAuthManager.normalizePhoneNumberE164("+44 7911 123456", "+91"))
        assertNull(VizmoAuthManager.normalizePhoneNumberE164("", "+91"))
        assertNull(VizmoAuthManager.normalizePhoneNumberE164("12345", "+91"))
        assertNull(VizmoAuthManager.normalizePhoneNumberE164("+91abc98765", "+91"))
    }

    @Test
    fun isValidE164Phone_validatesInternationalBounds() {
        assertTrue(VizmoAuthManager.isValidE164Phone("+919876543210"))
        assertTrue(VizmoAuthManager.isValidE164Phone("+14155552671"))
        assertFalse(VizmoAuthManager.isValidE164Phone("9876543210"))
        assertFalse(VizmoAuthManager.isValidE164Phone("+012345678"))
        assertFalse(VizmoAuthManager.isValidE164Phone("+9112345"))
    }

    @Test
    fun firestoreUserCreator_toCreateMap_omitsNullOptionalCustomizationFields() {
        val bareCreator = FirestoreUserCreator(
            userId = "u_123",
            displayName = "Aarav Tech",
            handle = "@aarav_tech",
            avatarInitials = "AT",
            bio = null,
            avatarPhotoUri = null,
            coverPhotoUri = null
        )
        val bareMap = bareCreator.toCreateMap()
        assertFalse(bareMap.containsKey("bio"))
        assertFalse(bareMap.containsKey("avatarPhotoUri"))
        assertFalse(bareMap.containsKey("coverPhotoUri"))

        val customizedCreator = bareCreator.copy(
            bio = "Android creator & camera reviews",
            avatarPhotoUri = "file:///data/user/0/app/files/profile_media/avatar_1.jpg",
            coverPhotoUri = "file:///data/user/0/app/files/profile_media/cover_1.jpg"
        )
        val fullMap = customizedCreator.toCreateMap()
        assertEquals("Android creator & camera reviews", fullMap["bio"])
        assertEquals("file:///data/user/0/app/files/profile_media/avatar_1.jpg", fullMap["avatarPhotoUri"])
        assertEquals("file:///data/user/0/app/files/profile_media/cover_1.jpg", fullMap["coverPhotoUri"])
    }

    @Test
    fun formatAuthException_includesStatusCodeAndSha1HintForDeveloperError() {
        val apiError = com.google.android.gms.common.api.ApiException(
            com.google.android.gms.common.api.Status(
                com.google.android.gms.common.api.CommonStatusCodes.DEVELOPER_ERROR,
                "Developer console is not set up correctly"
            )
        )
        val formatted = VizmoAuthManager.formatAuthException(apiError)
        assertTrue(formatted.contains("code=10"))
        assertTrue(formatted.contains("SHA-1"))
        assertTrue(formatted.contains("com.aistudio.vizmo.qxrktm"))
    }

    @Test
    fun formatAuthException_includesSignInFailedAndParsingDiagnostics() {
        val signInFailed = com.google.android.gms.common.api.ApiException(
            com.google.android.gms.common.api.Status(12500, "Sign-in failed")
        )
        val failedMsg = VizmoAuthManager.formatAuthException(signInFailed)
        assertTrue(failedMsg.contains("code=12500"))
        assertTrue(failedMsg.contains("Sign-in method"))
        assertTrue(failedMsg.contains("SHA-1"))

        val parseError = com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException(
            IllegalArgumentException("Missing idToken field")
        )
        val parseMsg = VizmoAuthManager.formatAuthException(parseError)
        assertTrue(parseMsg.contains("GoogleIdTokenParsingException"))
    }

    @Test
    fun formatAuthException_formatsCredentialManagerAndGenericExceptionsSafely() {
        val noCred = androidx.credentials.exceptions.NoCredentialException("No credentials available")
        val noCredMsg = VizmoAuthManager.formatAuthException(noCred)
        assertTrue(noCredMsg.contains("SHA-1"))

        val unknownCred = androidx.credentials.exceptions.GetCredentialUnknownException(
            "[28444] Developer console is not set up correctly"
        )
        val unknownMsg = VizmoAuthManager.formatAuthException(unknownCred)
        assertTrue(unknownMsg.contains("28444"))
        assertTrue(unknownMsg.contains("SHA-1"))

        val unexpected = IllegalStateException("Simulated null token failure")
        val unexpectedMsg = VizmoAuthManager.formatAuthException(unexpected)
        assertTrue(unexpectedMsg.contains("IllegalStateException"))
        assertTrue(unexpectedMsg.contains("Simulated null token failure"))
    }
}
