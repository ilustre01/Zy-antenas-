package com.example.security

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.core.AppLogger
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONObject

interface ActivationClock {
    fun currentTimeMillis(): Long
    fun elapsedRealtime(): Long
}

object SystemActivationClock : ActivationClock {
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
    override fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()
}

data class TrialActivationStatus(
    val installationId: String,
    val firstLaunchWallMs: Long,
    val accumulatedUsedMs: Long,
    val remainingTrialMs: Long,
    val isPermanentlyUnlocked: Boolean,
    val isTrialActive: Boolean,
    val isTrialExpired: Boolean,
    val isAccessGranted: Boolean,
    val failedAttempts: Int,
    val lockoutRemainingSeconds: Long,
    val keystoreBacked: Boolean,
    val clockRollbackDetected: Boolean,
    val integrityVerified: Boolean
)

sealed class UnlockAttemptResult {
    data object Success : UnlockAttemptResult()
    data class InvalidPin(val failedCount: Int, val lockoutSeconds: Long) : UnlockAttemptResult()
    data class LockedOut(val remainingSeconds: Long) : UnlockAttemptResult()
}

/**
 * Manages the 24-hour free trial starting at first launch and permanent offline unlock.
 *
 * Security notes and documented architectural limitations:
 * - The unlock PIN is never stored in plaintext in UI, logs, Room DB, or SharedPreferences.
 * - Verification uses PBKDF2-HMAC-SHA256 against XOR-masked digest bytes and constant-time comparison.
 * - Activation state is AES-GCM encrypted (Android Keystore when available, local AES-GCM + HMAC fallback
 *   under non-hardware environments) and integrity-tagged with HMAC-SHA256 bound to installationId + package.
 * - Limitation 1 (offline fixed PIN): Because validation must work 100% offline without a licensing server,
 *   a local binary can always be subject to reverse engineering or brute-force on rooted devices; code
 *   obfuscation raises effort but is not absolute cryptographic protection against client modification.
 * - Limitation 2 (reinstall / data wipe): Without a remote activation server or external account, uninstalling
 *   the app or clearing app storage deletes app-private files and Keystore entries, resetting local state.
 */
class TrialActivationManager(
    context: Context,
    private val clock: ActivationClock = SystemActivationClock
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val stateFile = File(appContext.filesDir, STATE_FILE_NAME)

    companion object {
        const val TRIAL_DURATION_MS: Long = 24L * 60L * 60L * 1000L
        private const val PREFS_NAME = "zy_act_vault_prefs"
        private const val PREF_KEY_BLOB = "vault_blob_v1"
        private const val PREF_KEY_INSTALL_ID = "inst_id_v1"
        private const val STATE_FILE_NAME = "zy_act_vault.dat"
        private const val KEYSTORE_ALIAS = "zy_antenna_lab_act_aes_v1"
        private const val PBKDF2_ITERATIONS = 12_000
        private const val MASK_BYTE = 0xA7
        private const val CLOCK_ROLLBACK_TOLERANCE_MS = 120_000L

        private val MASKED_SALT = byteArrayOf(
            (0xdd).toByte(), (0xde).toByte(), (0xf8).toByte(), (0xc6).toByte(),
            (0xc9).toByte(), (0xd3).toByte(), (0xc2).toByte(), (0xc9).toByte(),
            (0xc9).toByte(), (0xc6).toByte(), (0xf8).toByte(), (0xcb).toByte(),
            (0xc6).toByte(), (0xc5).toByte(), (0xf8).toByte(), (0xd4).toByte(),
            (0xc6).toByte(), (0xcb).toByte(), (0xd3).toByte(), (0xf8).toByte(),
            (0xd1).toByte(), (0x96).toByte(), (0xf8).toByte(), (0x95).toByte(),
            (0x97).toByte(), (0x95).toByte(), (0x91).toByte()
        )

        private val MASKED_DIGEST = byteArrayOf(
            (0x54).toByte(), (0xb3).toByte(), (0x20).toByte(), (0x0d).toByte(),
            (0x85).toByte(), (0xaa).toByte(), (0x97).toByte(), (0x9a).toByte(),
            (0x6a).toByte(), (0xfd).toByte(), (0xc7).toByte(), (0xdb).toByte(),
            (0x2d).toByte(), (0xf1).toByte(), (0x12).toByte(), (0xe6).toByte(),
            (0x84).toByte(), (0x1d).toByte(), (0xcd).toByte(), (0x92).toByte(),
            (0x8e).toByte(), (0xec).toByte(), (0xce).toByte(), (0x30).toByte(),
            (0x70).toByte(), (0x53).toByte(), (0x3b).toByte(), (0x6b).toByte(),
            (0x09).toByte(), (0x60).toByte(), (0xdc).toByte(), (0x9d).toByte()
        )

        fun formatRemainingTime(remainingMs: Long): String {
            if (remainingMs <= 0L) return "0m"
            val totalSeconds = remainingMs / 1000L
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return when {
                hours > 0 -> "${hours}h ${minutes}m"
                minutes > 0 -> "${minutes}m ${seconds}s"
                else -> "${seconds}s"
            }
        }
    }

    private data class InternalVaultState(
        val installationId: String,
        val firstLaunchWallMs: Long,
        val lastSeenWallMs: Long,
        val lastBootElapsedMs: Long,
        val accumulatedUsedMs: Long,
        val isPermanentlyUnlocked: Boolean,
        val failedAttempts: Int,
        val lockoutUntilWallMs: Long,
        val clockRollbackDetected: Boolean,
        val integrityVerified: Boolean = true,
        val keystoreBacked: Boolean = false
    )

    @Synchronized
    fun evaluateStatus(): TrialActivationStatus {
        val nowWall = clock.currentTimeMillis()
        val nowElapsed = clock.elapsedRealtime()
        val existing = loadVaultState()

        val updated: InternalVaultState = if (existing == null) {
            val installId = prefs.getString(PREF_KEY_INSTALL_ID, null) ?: UUID.randomUUID().toString()
            prefs.edit().putString(PREF_KEY_INSTALL_ID, installId).apply()
            AppLogger.info("Activation", "Período de prueba inicializado (24h · ID ${installId.take(8)})")
            InternalVaultState(
                installationId = installId,
                firstLaunchWallMs = nowWall,
                lastSeenWallMs = nowWall,
                lastBootElapsedMs = nowElapsed,
                accumulatedUsedMs = 0L,
                isPermanentlyUnlocked = false,
                failedAttempts = 0,
                lockoutUntilWallMs = 0L,
                clockRollbackDetected = false,
                integrityVerified = true
            )
        } else {
            advanceMonotonicTime(existing, nowWall, nowElapsed)
        }

        val savedKeystoreBacked = saveVaultState(updated)
        val remainingTrial = if (updated.isPermanentlyUnlocked) {
            TRIAL_DURATION_MS
        } else {
            (TRIAL_DURATION_MS - updated.accumulatedUsedMs).coerceAtLeast(0L)
        }
        val lockoutRemSec = ((updated.lockoutUntilWallMs - nowWall).coerceAtLeast(0L) + 999L) / 1000L

        return TrialActivationStatus(
            installationId = updated.installationId,
            firstLaunchWallMs = updated.firstLaunchWallMs,
            accumulatedUsedMs = updated.accumulatedUsedMs,
            remainingTrialMs = remainingTrial,
            isPermanentlyUnlocked = updated.isPermanentlyUnlocked,
            isTrialActive = !updated.isPermanentlyUnlocked && remainingTrial > 0L,
            isTrialExpired = !updated.isPermanentlyUnlocked && remainingTrial <= 0L,
            isAccessGranted = updated.isPermanentlyUnlocked || remainingTrial > 0L,
            failedAttempts = updated.failedAttempts,
            lockoutRemainingSeconds = lockoutRemSec,
            keystoreBacked = savedKeystoreBacked || updated.keystoreBacked,
            clockRollbackDetected = updated.clockRollbackDetected,
            integrityVerified = updated.integrityVerified
        )
    }

    @Synchronized
    fun attemptUnlock(candidatePin: String): UnlockAttemptResult {
        val nowWall = clock.currentTimeMillis()
        val nowElapsed = clock.elapsedRealtime()
        val current = advanceMonotonicTime(
            loadVaultState() ?: return UnlockAttemptResult.InvalidPin(1, 0L),
            nowWall,
            nowElapsed
        )

        if (current.isPermanentlyUnlocked) {
            return UnlockAttemptResult.Success
        }

        if (current.lockoutUntilWallMs > nowWall) {
            val remSec = ((current.lockoutUntilWallMs - nowWall) + 999L) / 1000L
            return UnlockAttemptResult.LockedOut(remSec)
        }

        val cleanPin = candidatePin.trim()
        if (cleanPin.isNotEmpty() && verifyPinDigest(cleanPin)) {
            val unlocked = current.copy(
                isPermanentlyUnlocked = true,
                failedAttempts = 0,
                lockoutUntilWallMs = 0L,
                lastSeenWallMs = maxOf(current.lastSeenWallMs, nowWall),
                lastBootElapsedMs = nowElapsed
            )
            saveVaultState(unlocked)
            AppLogger.info("Activation", "ZY ANTENNA LAB desbloqueado permanentemente")
            return UnlockAttemptResult.Success
        }

        val nextFailed = current.failedAttempts + 1
        val cooldownSec = calculateProgressiveLockoutSeconds(nextFailed)
        val lockoutUntil = if (cooldownSec > 0L) nowWall + cooldownSec * 1000L else 0L
        val failedState = current.copy(
            failedAttempts = nextFailed,
            lockoutUntilWallMs = lockoutUntil,
            lastSeenWallMs = maxOf(current.lastSeenWallMs, nowWall),
            lastBootElapsedMs = nowElapsed
        )
        saveVaultState(failedState)
        AppLogger.warn("Activation", "Intento de activación incorrecto (#$nextFailed)")
        return UnlockAttemptResult.InvalidPin(nextFailed, cooldownSec)
    }

    private fun calculateProgressiveLockoutSeconds(failedCount: Int): Long = when {
        failedCount < 3 -> 0L
        failedCount == 3 -> 10L
        failedCount == 4 -> 30L
        failedCount == 5 -> 60L
        else -> (60L shl (failedCount - 5).coerceAtMost(4)).coerceAtMost(900L)
    }

    private fun advanceMonotonicTime(
        state: InternalVaultState,
        nowWall: Long,
        nowElapsed: Long
    ): InternalVaultState {
        if (state.isPermanentlyUnlocked) {
            val safeWall = maxOf(state.lastSeenWallMs, nowWall)
            return state.copy(lastSeenWallMs = safeWall, lastBootElapsedMs = nowElapsed)
        }

        var rollbackDetected = state.clockRollbackDetected
        val deltaMs: Long = if (nowElapsed >= state.lastBootElapsedMs && state.lastBootElapsedMs > 0L) {
            // Same boot session: immune to wall-clock manipulation
            val monotonicDelta = nowElapsed - state.lastBootElapsedMs
            val wallDelta = (nowWall - state.lastSeenWallMs).coerceAtLeast(0L)
            if (state.lastSeenWallMs - nowWall > CLOCK_ROLLBACK_TOLERANCE_MS) {
                rollbackDetected = true
            }
            maxOf(monotonicDelta, wallDelta)
        } else {
            // Reboot occurred (elapsedRealtime reset) or first sample
            if (state.lastSeenWallMs - nowWall > CLOCK_ROLLBACK_TOLERANCE_MS) {
                rollbackDetected = true
                // Anti-rollback penalty on reboot if user turned clock backwards
                nowElapsed.coerceAtLeast(0L) + 60_000L
            } else {
                val wallDiff = (nowWall - state.lastSeenWallMs).coerceAtLeast(0L)
                maxOf(wallDiff, nowElapsed.coerceAtLeast(0L))
            }
        }

        val nextUsed = (state.accumulatedUsedMs + deltaMs).coerceAtLeast(state.accumulatedUsedMs)
        return state.copy(
            lastSeenWallMs = maxOf(state.lastSeenWallMs, nowWall),
            lastBootElapsedMs = nowElapsed,
            accumulatedUsedMs = nextUsed,
            clockRollbackDetected = rollbackDetected
        )
    }

    private fun verifyPinDigest(pin: String): Boolean {
        val salt = ByteArray(MASKED_SALT.size) { i -> (MASKED_SALT[i].toInt() xor MASK_BYTE).toByte() }
        val expected = ByteArray(MASKED_DIGEST.size) { i -> (MASKED_DIGEST[i].toInt() xor MASK_BYTE).toByte() }
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val actual = factory.generateSecret(spec).encoded
        return MessageDigest.isEqual(actual, expected)
    }

    private fun loadVaultState(): InternalVaultState? {
        val fileBlob = runCatching { if (stateFile.exists()) stateFile.readText(StandardCharsets.UTF_8) else null }.getOrNull()
        val prefBlob = prefs.getString(PREF_KEY_BLOB, null)
        val candidates = listOfNotNull(fileBlob, prefBlob).distinct()
        if (candidates.isEmpty()) return null

        for (blob in candidates) {
            val decoded = decryptAndVerifyBlob(blob)
            if (decoded != null) return decoded
        }

        // Tamper or corruption fallback: never crash and never grant permanent unlock
        val installId = prefs.getString(PREF_KEY_INSTALL_ID, null) ?: UUID.randomUUID().toString()
        val nowWall = clock.currentTimeMillis()
        AppLogger.warn("Activation", "Integridad del almacenamiento alterada; se solicita PIN de activación")
        return InternalVaultState(
            installationId = installId,
            firstLaunchWallMs = nowWall - TRIAL_DURATION_MS,
            lastSeenWallMs = nowWall,
            lastBootElapsedMs = clock.elapsedRealtime(),
            accumulatedUsedMs = TRIAL_DURATION_MS,
            isPermanentlyUnlocked = false,
            failedAttempts = 0,
            lockoutUntilWallMs = 0L,
            clockRollbackDetected = false,
            integrityVerified = false
        )
    }

    private fun saveVaultState(state: InternalVaultState): Boolean {
        val payloadJson = JSONObject().apply {
            put("iid", state.installationId)
            put("fl", state.firstLaunchWallMs)
            put("lw", state.lastSeenWallMs)
            put("le", state.lastBootElapsedMs)
            put("au", state.accumulatedUsedMs)
            put("ul", state.isPermanentlyUnlocked)
            put("fa", state.failedAttempts)
            put("lu", state.lockoutUntilWallMs)
            put("rb", state.clockRollbackDetected)
        }.toString()

        val macHex = computeIntegrityHmac(payloadJson, state.installationId)
        val plainBytes = JSONObject().apply {
            put("p", payloadJson)
            put("m", macHex)
        }.toString().toByteArray(StandardCharsets.UTF_8)

        var usedKeystore = false
        val wrapper = runCatching {
            val ksKey = getOrCreateKeystoreAesKey()
            if (ksKey != null) {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, ksKey)
                val iv = cipher.iv
                val ct = cipher.doFinal(plainBytes)
                usedKeystore = true
                JSONObject().apply {
                    put("ks", true)
                    put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
                    put("ct", Base64.encodeToString(ct, Base64.NO_WRAP))
                }.toString()
            } else null
        }.getOrNull() ?: run {
            val enc = LocalCryptoManager.encrypt(plainBytes, fallbackSecret(state.installationId))
            JSONObject().apply {
                put("ks", false)
                put("iid", state.installationId)
                put("ct", Base64.encodeToString(enc, Base64.NO_WRAP))
            }.toString()
        }

        runCatching { stateFile.writeText(wrapper, StandardCharsets.UTF_8) }
        prefs.edit()
            .putString(PREF_KEY_INSTALL_ID, state.installationId)
            .putString(PREF_KEY_BLOB, wrapper)
            .apply()
        return usedKeystore
    }

    private fun decryptAndVerifyBlob(blob: String): InternalVaultState? {
        return runCatching {
            val outer = JSONObject(blob)
            val ksUsed = outer.optBoolean("ks", false)
            val plainBytes: ByteArray = if (ksUsed) {
                val ksKey = getExistingKeystoreAesKey() ?: return null
                val iv = Base64.decode(outer.getString("iv"), Base64.NO_WRAP)
                val ct = Base64.decode(outer.getString("ct"), Base64.NO_WRAP)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, ksKey, GCMParameterSpec(128, iv))
                cipher.doFinal(ct)
            } else {
                val installId = outer.optString("iid").ifBlank {
                    prefs.getString(PREF_KEY_INSTALL_ID, "") ?: ""
                }
                val ct = Base64.decode(outer.getString("ct"), Base64.NO_WRAP)
                LocalCryptoManager.decrypt(ct, fallbackSecret(installId))
            }

            val inner = JSONObject(String(plainBytes, StandardCharsets.UTF_8))
            val payloadJson = inner.getString("p")
            val expectedMac = inner.getString("m")
            val obj = JSONObject(payloadJson)
            val installId = obj.getString("iid")
            val actualMac = computeIntegrityHmac(payloadJson, installId)
            if (!MessageDigest.isEqual(
                    expectedMac.toByteArray(StandardCharsets.UTF_8),
                    actualMac.toByteArray(StandardCharsets.UTF_8)
                )
            ) {
                return null
            }

            InternalVaultState(
                installationId = installId,
                firstLaunchWallMs = obj.getLong("fl"),
                lastSeenWallMs = obj.getLong("lw"),
                lastBootElapsedMs = obj.getLong("le"),
                accumulatedUsedMs = obj.getLong("au"),
                isPermanentlyUnlocked = obj.getBoolean("ul"),
                failedAttempts = obj.optInt("fa", 0),
                lockoutUntilWallMs = obj.optLong("lu", 0L),
                clockRollbackDetected = obj.optBoolean("rb", false),
                integrityVerified = true,
                keystoreBacked = ksUsed
            )
        }.getOrNull()
    }

    private fun computeIntegrityHmac(payloadJson: String, installationId: String): String {
        val secretBytes = "zy-hmac-${appContext.packageName}-$installationId".toByteArray(StandardCharsets.UTF_8)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secretBytes, "HmacSHA256"))
        return mac.doFinal(payloadJson.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    private fun fallbackSecret(installationId: String): String =
        "zy-vault-${appContext.packageName}-${installationId.take(12)}-act"

    private fun getExistingKeystoreAesKey(): SecretKey? {
        return runCatching {
            val ks = KeyStore.getInstance("AndroidKeyStore")
            ks.load(null)
            ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        }.getOrNull()
    }

    private fun getOrCreateKeystoreAesKey(): SecretKey? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return null
        return runCatching {
            val ks = KeyStore.getInstance("AndroidKeyStore")
            ks.load(null)
            (ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey)?.let { return@runCatching it }
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        }.getOrNull()
    }
}
