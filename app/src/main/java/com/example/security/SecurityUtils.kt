package com.example.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

sealed class ValidationResult {
    data object Valid : ValidationResult()
    data class Invalid(val reasonEs: String, val reasonEn: String) : ValidationResult()
}

object InputValidator {
    const val MIN_FREQ_MHZ = 50.0
    const val MAX_FREQ_MHZ = 6000.0
    const val MIN_DIAMETER_MM = 0.5
    const val MAX_DIAMETER_MM = 35.0
    const val MIN_CABLE_LENGTH_M = 0.1
    const val MAX_CABLE_LENGTH_M = 250.0

    fun validateFrequency(freqMHz: Double): ValidationResult {
        return if (freqMHz.isNaN() || freqMHz < MIN_FREQ_MHZ || freqMHz > MAX_FREQ_MHZ) {
            ValidationResult.Invalid(
                "Frecuencia fuera de rango ($MIN_FREQ_MHZ – $MAX_FREQ_MHZ MHz).",
                "Frequency out of valid range ($MIN_FREQ_MHZ – $MAX_FREQ_MHZ MHz)."
            )
        } else {
            ValidationResult.Valid
        }
    }

    fun validateConductorDiameter(diameterMm: Double): ValidationResult {
        return if (diameterMm.isNaN() || diameterMm < MIN_DIAMETER_MM || diameterMm > MAX_DIAMETER_MM) {
            ValidationResult.Invalid(
                "Diámetro de conductor debe estar entre $MIN_DIAMETER_MM mm y $MAX_DIAMETER_MM mm.",
                "Conductor diameter must be between $MIN_DIAMETER_MM mm and $MAX_DIAMETER_MM mm."
            )
        } else {
            ValidationResult.Valid
        }
    }

    fun validateCableLength(lengthMeters: Double): ValidationResult {
        return if (lengthMeters.isNaN() || lengthMeters < MIN_CABLE_LENGTH_M || lengthMeters > MAX_CABLE_LENGTH_M) {
            ValidationResult.Invalid(
                "Longitud de cable debe estar entre $MIN_CABLE_LENGTH_M m y $MAX_CABLE_LENGTH_M m.",
                "Cable length must be between $MIN_CABLE_LENGTH_M m and $MAX_CABLE_LENGTH_M m."
            )
        } else {
            ValidationResult.Valid
        }
    }

    fun validateLanHost(host: String): Boolean {
        val trimmed = host.trim()
        if (trimmed.isEmpty() || trimmed.length > 64) return false
        val ipv4 = Regex("""^(\d{1,3}\.){3}\d{1,3}$""")
        val localHostname = Regex("""^[a-zA-Z0-9.-]+$""")
        return ipv4.matches(trimmed) || localHostname.matches(trimmed)
    }

    fun validatePort(port: Int): Boolean = port in 1024..65535

    fun sanitizeProjectName(name: String): String {
        return name.trim().replace(Regex("[\\r\\n\\t<>\"']"), "").take(60)
    }
}

/**
 * Local AES-256-GCM encryption utility for offline project backups and encrypted LAN communication
 * with ZY ANTENNA LAB DESKTOP. No external servers or cloud keys required.
 */
object LocalCryptoManager {
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val TAG_BITS = 128
    private const val ITERATIONS = 10_000

    fun encrypt(plainBytes: ByteArray, passphrase: String): ByteArray {
        val salt = ByteArray(SALT_LEN).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val cipherText = cipher.doFinal(plainBytes)
        return salt + iv + cipherText
    }

    fun decrypt(payload: ByteArray, passphrase: String): ByteArray {
        require(payload.size > SALT_LEN + IV_LEN + 16) { "Payload cifrado inválido" }
        val salt = payload.copyOfRange(0, SALT_LEN)
        val iv = payload.copyOfRange(SALT_LEN, SALT_LEN + IV_LEN)
        val cipherText = payload.copyOfRange(SALT_LEN + IV_LEN, payload.size)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(cipherText)
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, 256)
        val secret = factory.generateSecret(spec).encoded
        return SecretKeySpec(secret, "AES")
    }
}
