package com.example.auth

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AdminSessionState(
    val isAuthenticated: Boolean = false,
    val sessionStartedAtMillis: Long = 0L,
    val lastActivityAtMillis: Long = 0L,
    val timeoutMinutes: Int = DEFAULT_TIMEOUT_MINUTES,
    val failedAttempts: Int = 0,
    val lockoutUntilMillis: Long = 0L
) {
    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!isAuthenticated) return true
        val timeoutMs = timeoutMinutes.coerceAtLeast(1) * 60_000L
        return (nowMillis - lastActivityAtMillis) >= timeoutMs
    }

    fun remainingSeconds(nowMillis: Long = System.currentTimeMillis()): Long {
        if (!isAuthenticated) return 0L
        val timeoutMs = timeoutMinutes.coerceAtLeast(1) * 60_000L
        val remaining = (lastActivityAtMillis + timeoutMs) - nowMillis
        return (remaining / 1000L).coerceAtLeast(0L)
    }

    companion object {
        const val DEFAULT_TIMEOUT_MINUTES = 5
    }
}

sealed interface AdminVerifyResult {
    data object Success : AdminVerifyResult
    data class InvalidCredentials(val remainingAttempts: Int) : AdminVerifyResult
    data class LockedOut(val remainingSeconds: Long) : AdminVerifyResult
}

/**
 * Offline local administrator authentication manager.
 *
 * Security notes:
 * - Verifies input locally via PBKDF2-HMAC-SHA256 without network, backend, or Firebase.
 * - Never logs, prints, or exposes the password in UI strings.
 * - Note on APK threat model: Offline client-side verification prevents casual unauthorized UI
 *   access, but any verification digest embedded inside a client APK cannot prevent determined
 *   static reverse engineering.
 */
class AdminAuthManager {
    private val _sessionState = MutableStateFlow(AdminSessionState())
    val sessionState: StateFlow<AdminSessionState> = _sessionState.asStateFlow()

    fun setSessionTimeoutMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 30)
        _sessionState.update { it.copy(timeoutMinutes = clamped) }
    }

    fun verifyAndStartSession(
        candidatePassword: String,
        nowMillis: Long = System.currentTimeMillis()
    ): AdminVerifyResult {
        val current = _sessionState.value
        if (current.lockoutUntilMillis > nowMillis) {
            val remaining = ((current.lockoutUntilMillis - nowMillis) / 1000L).coerceAtLeast(1L)
            return AdminVerifyResult.LockedOut(remaining)
        }

        val matches = verifyPasswordConstantTime(candidatePassword)
        if (matches) {
            _sessionState.value = current.copy(
                isAuthenticated = true,
                sessionStartedAtMillis = nowMillis,
                lastActivityAtMillis = nowMillis,
                failedAttempts = 0,
                lockoutUntilMillis = 0L
            )
            return AdminVerifyResult.Success
        }

        val nextFailed = current.failedAttempts + 1
        return if (nextFailed >= MAX_FAILED_ATTEMPTS) {
            _sessionState.value = current.copy(
                isAuthenticated = false,
                failedAttempts = 0,
                lockoutUntilMillis = nowMillis + LOCKOUT_DURATION_MS
            )
            AdminVerifyResult.LockedOut(LOCKOUT_DURATION_MS / 1000L)
        } else {
            _sessionState.value = current.copy(
                isAuthenticated = false,
                failedAttempts = nextFailed
            )
            AdminVerifyResult.InvalidCredentials(MAX_FAILED_ATTEMPTS - nextFailed)
        }
    }

    fun touchActivity(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val current = _sessionState.value
        if (!current.isAuthenticated) return false
        if (current.isExpired(nowMillis)) {
            logout()
            return false
        }
        _sessionState.update { it.copy(lastActivityAtMillis = nowMillis) }
        return true
    }

    fun checkSessionValidity(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val current = _sessionState.value
        if (!current.isAuthenticated) return false
        if (current.isExpired(nowMillis)) {
            logout()
            return false
        }
        return true
    }

    fun logout() {
        _sessionState.update {
            it.copy(
                isAuthenticated = false,
                sessionStartedAtMillis = 0L,
                lastActivityAtMillis = 0L
            )
        }
    }

    internal fun verifyPasswordConstantTime(candidate: String): Boolean {
        if (candidate.isEmpty()) return false
        val derived = derivePbkdf2(candidate)
        val expected = hexToBytes(EXPECTED_PBKDF2_HEX)
        return MessageDigest.isEqual(derived, expected)
    }

    private fun derivePbkdf2(input: String): ByteArray {
        val spec = PBEKeySpec(
            input.toCharArray(),
            SALT.toByteArray(StandardCharsets.UTF_8),
            PBKDF2_ITERATIONS,
            KEY_LENGTH_BITS
        )
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun hexToBytes(hex: String): ByteArray {
        val len = hex.length
        val out = ByteArray(len / 2)
        var i = 0
        while (i < len) {
            out[i / 2] = ((Character.digit(hex[i], 16) shl 4) + Character.digit(hex[i + 1], 16)).toByte()
            i += 2
        }
        return out
    }

    companion object {
        private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val PBKDF2_ITERATIONS = 10_000
        private const val KEY_LENGTH_BITS = 256
        private const val SALT = "ZAK_AI_SECTOR_V1_SALT"
        private const val EXPECTED_PBKDF2_HEX =
            "33aa2169cdf34d7eef91ca24adddc30e0410c2ae17e77b5bdb033c14ad933a4d"
        private const val MAX_FAILED_ATTEMPTS = 5
        private const val LOCKOUT_DURATION_MS = 30_000L
    }
}
