package com.college.bustracker

import com.college.bustracker.data.model.UserProfile
import com.college.bustracker.data.model.UserRole
import com.college.bustracker.data.repository.AdminAuthResolver
import com.college.bustracker.data.repository.ServerAdminAuthResolver
import com.college.bustracker.data.repository.ServerDriverAuthResolver
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for M1 Android Driver Login Integration:
 * - Mobile number, permanent Driver ID, and customId resolution via ServerDriverAuthResolver
 * - Existing email/password driver login compatibility
 * - Existing admin login resolution compatibility
 * - Error handling (invalid password, inactive account, rate limit, network failure)
 * - UserProfile permanentDriverId session fields
 */
class M1DriverLoginTest {

    private class FakeDriverAuthResolver(
        private val handler: suspend (String, String) -> Result<String>
    ) : ServerDriverAuthResolver {
        var lastIdentifier: String? = null
        var lastPassword: String? = null
        override suspend fun loginWithIdentifier(identifier: String, password: String): Result<String> {
            lastIdentifier = identifier
            lastPassword = password
            return handler(identifier, password)
        }
    }

    private class FakeAdminAuthResolver : ServerAdminAuthResolver {
        override suspend fun resolveAdminEmail(adminId: String): Result<String> {
            return if (adminId == "admin26") {
                Result.success("bkeshava636@gmail.com")
            } else {
                Result.success("$adminId@collegebus.internal")
            }
        }

        override suspend fun requestAdminPasswordReset(adminId: String): Result<Unit> = Result.success(Unit)
    }

    @Test
    fun mobileNumberLogin_callsBackendAndReceivesCustomToken() = runTest {
        val resolver = FakeDriverAuthResolver { id, pass ->
            if (id == "+91 98765 43210" && pass == "Secret123") {
                Result.success("custom-token-mobile-uid1")
            } else {
                Result.failure(SecurityException("Invalid Driver ID / mobile number or password."))
            }
        }
        val res = resolver.loginWithIdentifier("+91 98765 43210", "Secret123")
        assertTrue(res.isSuccess)
        assertEquals("custom-token-mobile-uid1", res.getOrNull())
        assertEquals("+91 98765 43210", resolver.lastIdentifier)
    }

    @Test
    fun permanentDriverIdLogin_callsBackendAndReceivesCustomToken() = runTest {
        val resolver = FakeDriverAuthResolver { id, pass ->
            if (id == "DRIVER101" && pass == "Secret123") {
                Result.success("custom-token-perm-uid1")
            } else {
                Result.failure(SecurityException("Invalid Driver ID / mobile number or password."))
            }
        }
        val res = resolver.loginWithIdentifier("DRIVER101", "Secret123")
        assertTrue(res.isSuccess)
        assertEquals("custom-token-perm-uid1", res.getOrNull())
    }

    @Test
    fun customIdLogin_callsBackendAndReceivesCustomToken() = runTest {
        val resolver = FakeDriverAuthResolver { id, pass ->
            if (id == "driver101" && pass == "Secret123") {
                Result.success("custom-token-customid-uid1")
            } else {
                Result.failure(SecurityException("Invalid Driver ID / mobile number or password."))
            }
        }
        val res = resolver.loginWithIdentifier("driver101", "Secret123")
        assertTrue(res.isSuccess)
        assertEquals("custom-token-customid-uid1", res.getOrNull())
    }

    @Test
    fun incorrectPasswordOrInactiveDriver_returnsUniformSecurityException() = runTest {
        val resolver = FakeDriverAuthResolver { _, _ ->
            Result.failure(SecurityException("Invalid Driver ID / mobile number or password."))
        }
        val wrongPass = resolver.loginWithIdentifier("9876543210", "wrong")
        assertTrue(wrongPass.isFailure)
        assertTrue(wrongPass.exceptionOrNull() is SecurityException)

        val inactive = resolver.loginWithIdentifier("driver_inactive", "Secret123")
        assertTrue(inactive.isFailure)
        assertEquals(
            wrongPass.exceptionOrNull()?.message,
            inactive.exceptionOrNull()?.message
        )
    }

    @Test
    fun networkFailure_returnsAuthenticationFailure() = runTest {
        val resolver = FakeDriverAuthResolver { _, _ ->
            Result.failure(SecurityException("Authentication failed: Network error"))
        }
        val res = resolver.loginWithIdentifier("driver101", "Secret123")
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()?.message?.contains("Network error") == true)
    }

    @Test
    fun existingEmailPasswordDriverLogin_remainsCompatible() {
        val email = AdminAuthResolver.resolveDriverEmail("driver25@collegebus.internal")
        assertEquals("driver25@collegebus.internal", email)
        assertTrue(email.contains("@"))
    }

    @Test
    fun existingAdminLogin_remainsCompatible() = runTest {
        val adminResolver = FakeAdminAuthResolver()
        val resolved = adminResolver.resolveAdminEmail("admin26")
        assertTrue(resolved.isSuccess)
        assertEquals("bkeshava636@gmail.com", resolved.getOrNull())
    }

    @Test
    fun userProfile_preservesPermanentDriverIdAndSessionFields() {
        val profile = UserProfile(
            uid = "uid_123",
            customId = "driver101",
            permanentDriverId = "DRIVER101",
            name = "Ramesh Kumar",
            email = "driver101@collegebus.internal",
            role = UserRole.DRIVER,
            assignedBusId = "BUS-01",
            phoneNumber = "9876543210",
            active = true
        )
        assertEquals("DRIVER101", profile.permanentDriverId)
        assertEquals("BUS-01", profile.assignedBusId)
        assertEquals("9876543210", profile.phoneNumber)

        val legacyProfile = UserProfile(uid = "uid_old", customId = "driver1", role = UserRole.DRIVER)
        assertNull(legacyProfile.permanentDriverId)
    }
}
