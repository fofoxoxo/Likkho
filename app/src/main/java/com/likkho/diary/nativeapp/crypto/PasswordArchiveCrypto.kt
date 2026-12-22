package com.likkho.diary.nativeapp.crypto

import android.util.Base64
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.model.SavedPasswordItem
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class DecryptedPasswordArchive(
    val exportedAt: Long,
    val passwords: List<SavedPasswordItem>
)

/**
 * Encrypts and decrypts standalone Likkho password archive files (`.likkhopw`)
 * using the user's Backup Encryption Key with PBKDF2-HMAC-SHA256 + AES-256-GCM.
 *
 * File format (UTF-8):
 *   `LIKKHOPW1:<base64(salt16)>:<base64(iv12)>:<base64(ciphertext+tag)>`
 */
object PasswordArchiveCrypto {

    const val FILE_EXTENSION = "likkhopw"
    private const val MAGIC_HEADER = "LIKKHOPW1:"
    private const val FORMAT_ID = "likkho-passwords-v1"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BYTES = 32
    private const val GCM_TAG_BITS = 128

    fun hasValidHeader(rawContent: String): Boolean {
        return rawContent.trim().startsWith(MAGIC_HEADER)
    }

    fun encrypt(passwords: List<SavedPasswordItem>, passphrase: String): String {
        val cleanKey = passphrase.trim()
        require(cleanKey.isNotEmpty()) { "Encryption key cannot be empty." }

        val payload = JSONObject().apply {
            put("format", FORMAT_ID)
            put("exportedAt", System.currentTimeMillis())
            put("count", passwords.size)
            put("passwords", JSONArray().apply {
                passwords.forEach { put(it.toJson()) }
            })
        }

        val secureRandom = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val derivedKeyBytes = NativeVaultRepository.pbkdf2Hmac(
            passwordBytes = cleanKey.toByteArray(StandardCharsets.UTF_8),
            salt = salt,
            iterations = PBKDF2_ITERATIONS,
            keyLengthBytes = KEY_BYTES,
            hmacAlgorithm = "HmacSHA256"
        )

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(derivedKeyBytes, "AES"),
            GCMParameterSpec(GCM_TAG_BITS, iv)
        )
        val ciphertext = cipher.doFinal(payload.toString().toByteArray(StandardCharsets.UTF_8))

        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        return "$MAGIC_HEADER$saltB64:$ivB64:$ctB64"
    }

    fun decrypt(rawContent: String, passphrase: String): DecryptedPasswordArchive {
        val cleanRaw = rawContent.trim()
        if (!cleanRaw.startsWith(MAGIC_HEADER)) {
            throw IllegalArgumentException(
                "Invalid file. Only Likkho encrypted password files (.$FILE_EXTENSION) can be opened."
            )
        }
        val cleanKey = passphrase.trim()
        if (cleanKey.isEmpty()) {
            throw IllegalArgumentException("Please enter your backup encryption key.")
        }

        val parts = cleanRaw.removePrefix(MAGIC_HEADER).split(':')
        if (parts.size != 3) {
            throw IllegalArgumentException("Corrupted password archive file.")
        }

        val salt = try {
            Base64.decode(parts[0], Base64.NO_WRAP)
        } catch (_: Exception) {
            throw IllegalArgumentException("Corrupted password archive header.")
        }
        val iv = try {
            Base64.decode(parts[1], Base64.NO_WRAP)
        } catch (_: Exception) {
            throw IllegalArgumentException("Corrupted password archive IV.")
        }
        val ciphertext = try {
            Base64.decode(parts[2], Base64.NO_WRAP)
        } catch (_: Exception) {
            throw IllegalArgumentException("Corrupted password archive data.")
        }

        if (salt.size != SALT_BYTES || iv.size != IV_BYTES || ciphertext.size < 16) {
            throw IllegalArgumentException("Invalid password archive structure.")
        }

        val derivedKeyBytes = NativeVaultRepository.pbkdf2Hmac(
            passwordBytes = cleanKey.toByteArray(StandardCharsets.UTF_8),
            salt = salt,
            iterations = PBKDF2_ITERATIONS,
            keyLengthBytes = KEY_BYTES,
            hmacAlgorithm = "HmacSHA256"
        )

        val plaintext = try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(derivedKeyBytes, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, iv)
            )
            String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
        } catch (_: AEADBadTagException) {
            throw InvalidEncryptionKeyException(
                "Incorrect encryption key. Use the exact backup key that encrypted this file."
            )
        } catch (_: Exception) {
            throw InvalidEncryptionKeyException(
                "Unable to decrypt file. Verify your backup encryption key."
            )
        }

        val obj = try {
            JSONObject(plaintext)
        } catch (_: Exception) {
            throw IllegalArgumentException("Decrypted password archive is unreadable.")
        }

        if (obj.optString("format") != FORMAT_ID) {
            throw IllegalArgumentException("Unsupported password archive format.")
        }

        val arr = obj.optJSONArray("passwords") ?: JSONArray()
        val items = buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(SavedPasswordItem.fromJson(it)) }
            }
        }
        return DecryptedPasswordArchive(
            exportedAt = obj.optLong("exportedAt", 0L),
            passwords = items
        )
    }
}
