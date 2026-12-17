package com.example

import com.example.auth.AdminAuthManager
import com.example.auth.AdminVerifyResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminAuthManagerTest {

    @Test
    fun `valid passphrase authenticates locally and starts session`() {
        val manager = AdminAuthManager()
        val result = manager.verifyAndStartSession("sector manager", nowMillis = 1_000L)
        assertTrue(result is AdminVerifyResult.Success)
        assertTrue(manager.sessionState.value.isAuthenticated)
        assertTrue(manager.checkSessionValidity(nowMillis = 60_000L))
    }

    @Test
    fun `invalid passphrase increments failures and triggers lockout`() {
        val manager = AdminAuthManager()
        for (attempt in 1..4) {
            val res = manager.verifyAndStartSession("wrong password", nowMillis = 1_000L)
            assertTrue(res is AdminVerifyResult.InvalidCredentials)
            assertEquals(5 - attempt, (res as AdminVerifyResult.InvalidCredentials).remainingAttempts)
        }
        val fifth = manager.verifyAndStartSession("wrong password", nowMillis = 1_000L)
        assertTrue(fifth is AdminVerifyResult.LockedOut)
        assertFalse(manager.sessionState.value.isAuthenticated)
    }

    @Test
    fun `session expires after configured timeout`() {
        val manager = AdminAuthManager()
        manager.setSessionTimeoutMinutes(2)
        manager.verifyAndStartSession("sector manager", nowMillis = 10_000L)
        assertTrue(manager.checkSessionValidity(nowMillis = 100_000L))
        assertFalse(manager.checkSessionValidity(nowMillis = 10_000L + 120_001L))
        assertFalse(manager.sessionState.value.isAuthenticated)
    }
}
