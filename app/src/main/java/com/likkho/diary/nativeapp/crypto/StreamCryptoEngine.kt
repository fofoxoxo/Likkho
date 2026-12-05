package com.likkho.diary.nativeapp.crypto

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.util.Base64
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.model.CanvasAudioAttachment
import com.likkho.diary.nativeapp.model.CustomFontItem
import com.likkho.diary.nativeapp.model.DiaryLog
import com.likkho.diary.nativeapp.model.EncryptedVaultMetadata
import com.likkho.diary.nativeapp.model.MicRecordingSettings
import com.likkho.diary.nativeapp.model.PersonalDocument
import com.likkho.diary.nativeapp.model.QuickNote
import com.likkho.diary.nativeapp.model.RecurringTracker
import com.likkho.diary.nativeapp.model.SavedPasswordItem
import com.likkho.diary.nativeapp.model.SecretMediaType
import com.likkho.diary.nativeapp.model.SecretVaultMediaItem
import com.likkho.diary.nativeapp.model.StandaloneReminder
import com.likkho.diary.nativeapp.model.VaultBackupBundle
import com.likkho.diary.nativeapp.model.VaultConfig
import com.likkho.diary.nativeapp.model.VaultMode
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.AEADBadTagException
import javax.crypto.BadPaddingException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class StreamBackupResult(
    val totalBytes: Long,
    val entryCount: Int,
    val failedMediaCount: Int,
    val failedMediaIds: List<String>,
    val vaultPath: String,
    val usesCustomKey: Boolean = false,
    val formatVersion: Int = 3
)

data class SafBackupInspectResult(
    val exists: Boolean,
    val formatVersion: Int = 0,
    val requiresCustomKey: Boolean = false,
    val hasAppSlot: Boolean = false,
    val fileSizeBytes: Long = -1L,
    val fileName: String = ""
)

private data class PendingMediaItem(
    val id: String,
    val isAudio: Boolean,
    val audioAttachment: CanvasAudioAttachment? = null,
    val isDocument: Boolean = false,
    val docMimeType: String? = null,
    val isSecretMedia: Boolean = false,
    val isSecretThumb: Boolean = false,
    val secretMimeType: String? = null
)

private data class MultiChunkTracker(
    val totalChunks: Int,
    val mimeType: String,
    val receivedIndices: MutableSet<Int> = HashSet()
)

class InvalidEncryptionKeyException(message: String = "Incorrect Encryption Key.") : Exception(message)

class IncompleteBackupException(message: String) : Exception(message)

/**
 * Native Streaming Chunked Binary Encryption & Storage Engine (`LKSTRM02` / `LKSTRM01` + Legacy `WIKILOG_VAULT_V1`)
 *
 * Byte-for-byte compatible with `src/utils/chunkedVaultStream.ts` and `src/utils/cryptoVault.ts`:
 * - Streams 1.5 MB AES-256-GCM chunks directly to/from disk and Android SAF `Uri`s (~2-4 MB peak RAM).
 * - Preserves Primary (`PBKDF2-SHA256`, 100,000 iters, `real_vault.db`) and Covert Decoy
 *   (`PBKDF2-SHA512`, 210,000 iters, `decoy_vault.db`) domain separation.
 * - Verifies per-chunk IV (`baseIv[0..7] + uint32BE(counter)`), AAD (`recordType + chunkIndex + totalChunks + id`),
 *   128-bit GCM auth tag, and `0xFF` EOF record integrity.
 */
class StreamCryptoEngine(
    context: Context,
    private val repository: NativeVaultRepository
) {
    private val appContext: Context = context.applicationContext
    private val secureRandom = SecureRandom()

    // ==================== Key Derivation (1:1 WebCrypto Match) ====================

    private fun deriveAesKey(
        fullPassword: String,
        salt: ByteArray,
        iterations: Int,
        hashDigestName: String
    ): SecretKey {
        val isSha512 = hashDigestName.equals("SHA-512", ignoreCase = true)
        val rawKeyBytes: ByteArray = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && fullPassword.all { it.code < 128 }) {
            val kdfAlg = if (isSha512) "PBKDF2WithHmacSHA512" else "PBKDF2WithHmacSHA256"
            val chars = fullPassword.toCharArray()
            val spec = PBEKeySpec(chars, salt, iterations, 256)
            try {
                SecretKeyFactory.getInstance(kdfAlg).generateSecret(spec).encoded
            } catch (_: Exception) {
                NativeVaultRepository.pbkdf2Hmac(
                    fullPassword.toByteArray(StandardCharsets.UTF_8),
                    salt,
                    iterations,
                    32,
                    if (isSha512) "HmacSHA512" else "HmacSHA256"
                )
            } finally {
                spec.clearPassword()
                Arrays.fill(chars, '\u0000')
            }
        } else {
            NativeVaultRepository.pbkdf2Hmac(
                fullPassword.toByteArray(StandardCharsets.UTF_8),
                salt,
                iterations,
                32,
                if (isSha512) "HmacSHA512" else "HmacSHA256"
            )
        }
        return try {
            SecretKeySpec(rawKeyBytes, "AES")
        } finally {
            Arrays.fill(rawKeyBytes, 0.toByte())
        }
    }

    private fun deriveStreamAesKey(
        passphrase: String,
        salt: ByteArray,
        vaultMode: VaultMode,
        customIterations: Int? = null,
        customDigestName: String? = null
    ): SecretKey {
        val cfg = VaultConfig.forMode(vaultMode)
        val iterations = (customIterations ?: cfg.kdfIterations).coerceAtLeast(1)
        val digest = customDigestName ?: cfg.kdfDigestName
        return deriveAesKey("${cfg.streamKdfContextPrefix}$passphrase", salt, iterations, digest)
    }

    private fun deriveLegacyEnvelopeAesKey(
        passphrase: String,
        salt: ByteArray,
        vaultMode: VaultMode
    ): SecretKey {
        val cfg = VaultConfig.forMode(vaultMode)
        return deriveAesKey("${cfg.legacyEnvelopeContextSalt}$passphrase", salt, cfg.kdfIterations, cfg.kdfDigestName)
    }

    private fun deriveLegacyRawPrimaryAesKey(
        passphrase: String,
        salt: ByteArray
    ): SecretKey {
        return deriveAesKey(passphrase, salt, 100_000, "SHA-256")
    }

    /**
     * App-Managed Hybrid Envelope wrapping key. Allows 1-tap encrypted backups
     * that remain unreadable binary garbage outside Likkho, while supporting
     * instant post-backup Personal Encryption Key slot re-wrapping.
     */
    private fun deriveAppEnvelopeAesKey(
        salt: ByteArray,
        vaultMode: VaultMode
    ): SecretKey {
        val cfg = VaultConfig.forMode(vaultMode)
        val secretSeed = "${cfg.streamKdfContextPrefix}${APP_ENVELOPE_PEPPER}_${vaultMode.wireValue}"
        return deriveAesKey(secretSeed, salt, APP_ENVELOPE_KDF_ITERATIONS, cfg.kdfDigestName)
    }

    private fun appSlotAad(vaultMode: VaultMode): ByteArray {
        val cfg = VaultConfig.forMode(vaultMode)
        return "LKSTRM03_APP_SLOT_V1|${cfg.streamKdfContextPrefix}".toByteArray(StandardCharsets.UTF_8)
    }

    private fun userSlotAad(vaultMode: VaultMode): ByteArray {
        val cfg = VaultConfig.forMode(vaultMode)
        return "LKSTRM03_USER_SLOT_V1|${cfg.streamKdfContextPrefix}".toByteArray(StandardCharsets.UTF_8)
    }

    private fun buildV3EnvelopeHeader(
        vaultMode: VaultMode,
        fmkBytes: ByteArray,
        payloadBaseIv: ByteArray,
        personalPassphrase: String
    ): ByteArray {
        val cfg = VaultConfig.forMode(vaultMode)
        val trimmedKey = personalPassphrase.trim()
        val usePersonalKey = trimmedKey.isNotEmpty()

        val header = ByteArray(HEADER_V3_SIZE)
        val buf = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN)
        buf.put(MAGIC_V3) // 0..7
        buf.putShort(3.toShort()) // 8..9

        val slotFlags: Int = if (usePersonalKey) FLAG_USER_SLOT_ACTIVE else FLAG_APP_SLOT_ACTIVE
        buf.put(slotFlags.toByte()) // 10
        buf.put(if (vaultMode == VaultMode.DECOY) DOMAIN_ID_DECOY else DOMAIN_ID_PRIMARY) // 11

        // Slot 1: App-Managed Slot (bytes 12..87)
        val appSalt = ByteArray(16)
        val appIv = ByteArray(12)
        val appWrappedFmk = ByteArray(48)
        if (!usePersonalKey) {
            secureRandom.nextBytes(appSalt)
            secureRandom.nextBytes(appIv)
            val appWrapKey = deriveAppEnvelopeAesKey(appSalt, vaultMode)
            val cipher = encryptGcmFrameData(appWrapKey, appIv, appSlotAad(vaultMode), fmkBytes)
            System.arraycopy(cipher, 0, appWrappedFmk, 0, minOf(cipher.size, 48))
        }
        buf.put(appSalt) // 12..27
        buf.put(appIv) // 28..39
        buf.put(appWrappedFmk) // 40..87

        // Slot 2: Personal Key Slot (bytes 88..169)
        val userSalt = ByteArray(16)
        val userIv = ByteArray(12)
        val userWrappedFmk = ByteArray(48)
        val userIterations = cfg.kdfIterations
        val userHashId: Byte = if (cfg.kdfDigestName.equals("SHA-512", ignoreCase = true)) 2.toByte() else 1.toByte()
        if (usePersonalKey) {
            secureRandom.nextBytes(userSalt)
            secureRandom.nextBytes(userIv)
            val userWrapKey = deriveStreamAesKey(trimmedKey, userSalt, vaultMode, userIterations, cfg.kdfDigestName)
            val cipher = encryptGcmFrameData(userWrapKey, userIv, userSlotAad(vaultMode), fmkBytes)
            System.arraycopy(cipher, 0, userWrappedFmk, 0, minOf(cipher.size, 48))
        }
        buf.put(userSalt) // 88..103
        buf.putInt(userIterations) // 104..107
        buf.put(userHashId) // 108
        buf.put(0.toByte()) // 109 reserved
        buf.put(userIv) // 110..121
        buf.put(userWrappedFmk) // 122..169

        // Payload base IV (bytes 170..181)
        buf.put(payloadBaseIv, 0, 12)
        return header
    }

    private fun unwrapFmkFromV3Header(
        header: ByteArray,
        vaultMode: VaultMode,
        passphrase: String
    ): Pair<ByteArray, ByteArray> {
        if (header.size < HEADER_V3_SIZE) {
            throw IncompleteBackupException("Backup file header is truncated.")
        }
        val buf = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN)
        buf.position(10)
        val slotFlags = buf.get().toInt() and 0xFF
        val domainId = buf.get()
        val expectedDomain = if (vaultMode == VaultMode.DECOY) DOMAIN_ID_DECOY else DOMAIN_ID_PRIMARY
        if (domainId != expectedDomain) {
            throw InvalidEncryptionKeyException("This backup belongs to a different vault space.")
        }

        val appSalt = ByteArray(16).also { buf.get(it) }
        val appIv = ByteArray(12).also { buf.get(it) }
        val appWrapped = ByteArray(48).also { buf.get(it) }

        val userSalt = ByteArray(16).also { buf.get(it) }
        val userIterations = buf.int.let { if (it > 0) it else VaultConfig.forMode(vaultMode).kdfIterations }
        val userHashId = buf.get().toInt() and 0xFF
        buf.get() // reserved
        val userIv = ByteArray(12).also { buf.get(it) }
        val userWrapped = ByteArray(48).also { buf.get(it) }
        val payloadBaseIv = ByteArray(12).also { buf.get(it) }

        val hasAppSlot = (slotFlags and FLAG_APP_SLOT_ACTIVE) != 0
        val hasUserSlot = (slotFlags and FLAG_USER_SLOT_ACTIVE) != 0
        val trimmedKey = passphrase.trim()

        if (hasUserSlot) {
            if (trimmedKey.isNotEmpty()) {
                val digestName = if (userHashId == 2) "SHA-512" else "SHA-256"
                val userKey = deriveStreamAesKey(trimmedKey, userSalt, vaultMode, userIterations, digestName)
                val fmk = decryptGcmFrameData(userKey, userIv, userSlotAad(vaultMode), userWrapped)
                return fmk to payloadBaseIv
            }
            if (!hasAppSlot) {
                throw InvalidEncryptionKeyException("Personal Encryption Key required to unlock this backup.")
            }
        }

        if (hasAppSlot) {
            val appKey = deriveAppEnvelopeAesKey(appSalt, vaultMode)
            val fmk = decryptGcmFrameData(appKey, appIv, appSlotAad(vaultMode), appWrapped)
            return fmk to payloadBaseIv
        }

        throw IncompleteBackupException("Backup header contains no valid key slot.")
    }

    // ==================== IV, AAD & Frame Helpers ====================

    private fun deriveChunkIv(baseIv: ByteArray, counter: Int): ByteArray {
        val iv = ByteArray(12)
        System.arraycopy(baseIv, 0, iv, 0, 8)
        iv[8] = ((counter ushr 24) and 0xFF).toByte()
        iv[9] = ((counter ushr 16) and 0xFF).toByte()
        iv[10] = ((counter ushr 8) and 0xFF).toByte()
        iv[11] = (counter and 0xFF).toByte()
        return iv
    }

    private fun buildChunkAad(
        recordType: Byte,
        chunkIndex: Int,
        totalChunks: Int,
        idBytes: ByteArray
    ): ByteArray {
        val buf = ByteBuffer.allocate(1 + 4 + 4 + idBytes.size).order(ByteOrder.BIG_ENDIAN)
        buf.put(recordType)
        buf.putInt(chunkIndex)
        buf.putInt(totalChunks)
        buf.put(idBytes)
        return buf.array()
    }

    private fun encryptGcmFrameData(
        aesKey: SecretKey,
        iv: ByteArray,
        aad: ByteArray,
        plaintext: ByteArray,
        plaintextLength: Int = plaintext.size
    ): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        cipher.updateAAD(aad)
        return cipher.doFinal(plaintext, 0, plaintextLength)
    }

    private fun decryptGcmFrameData(
        aesKey: SecretKey,
        iv: ByteArray,
        aad: ByteArray?,
        cipherBytes: ByteArray
    ): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        if (aad != null) {
            cipher.updateAAD(aad)
        }
        return try {
            cipher.doFinal(cipherBytes)
        } catch (_: AEADBadTagException) {
            throw InvalidEncryptionKeyException()
        } catch (_: BadPaddingException) {
            throw InvalidEncryptionKeyException()
        }
    }

    private fun writeRecordFrame(
        out: OutputStream,
        recordType: Byte,
        id: String,
        chunkIndex: Int,
        totalChunks: Int,
        mimeType: String,
        iv: ByteArray,
        cipherData: ByteArray
    ): Long {
        val idBytes = id.toByteArray(StandardCharsets.UTF_8)
        val mimeBytes = mimeType.toByteArray(StandardCharsets.UTF_8)
        require(idBytes.size <= 0xFFFF) { "Record id too long" }
        require(mimeBytes.size <= 0xFFFF) { "MIME type too long" }

        val headerLen = 1 + 2 + idBytes.size + 4 + 4 + 2 + mimeBytes.size + 12 + 4
        val buf = ByteBuffer.allocate(headerLen).order(ByteOrder.BIG_ENDIAN)
        buf.put(recordType)
        buf.putShort(idBytes.size.toShort())
        buf.put(idBytes)
        buf.putInt(chunkIndex)
        buf.putInt(totalChunks)
        buf.putShort(mimeBytes.size.toShort())
        buf.put(mimeBytes)
        buf.put(iv, 0, 12)
        buf.putInt(cipherData.size)

        out.write(buf.array())
        out.write(cipherData)
        return headerLen.toLong() + cipherData.size.toLong()
    }

    // ==================== Streaming Backup ====================

    fun backupVaultToSafTree(
        bundle: VaultBackupBundle,
        passphrase: String = "",
        vaultMode: VaultMode,
        treeUri: Uri? = repository.getSafTreeUri(vaultMode),
        onProgress: ((currentItem: Int, totalItems: Int, bytesWritten: Long) -> Unit)? = null
    ): StreamBackupResult {
        require(treeUri != null) {
            "Backup folder is not selected. Please choose a backup folder first."
        }
        val cfg = VaultConfig.forMode(vaultMode)
        val resolver = appContext.contentResolver
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val backupDirDocId = getOrCreateChildDirectory(resolver, treeUri, rootDocId, cfg.safFolderName)
        ensureNomediaInSafFolder(resolver, treeUri, backupDirDocId)

        val tmpFilename = "${cfg.dbFilename}.tmp"
        findChildDocumentId(resolver, treeUri, backupDirDocId, tmpFilename)?.let { oldTmpId ->
            runCatching {
                DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(treeUri, oldTmpId))
            }
        }

        val backupDirUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, backupDirDocId)
        val tmpUri = DocumentsContract.createDocument(
            resolver,
            backupDirUri,
            "application/octet-stream",
            tmpFilename
        ) ?: throw IOException("Unable to create temporary backup file in SAF folder.")

        val streamResult: StreamBackupResult
        try {
            val rawOut = resolver.openOutputStream(tmpUri, "wt")
                ?: throw IOException("Failed to open SAF output stream for backup.")
            streamResult = BufferedOutputStream(rawOut, IO_BUFFER_SIZE).use { bufferedOut ->
                backupVaultToOutputStream(
                    bundle = bundle,
                    passphrase = passphrase,
                    vaultMode = vaultMode,
                    outputStream = bufferedOut,
                    vaultPath = "SAF/${cfg.safFolderName}/${cfg.dbFilename}",
                    onProgress = onProgress
                )
            }
        } catch (err: Throwable) {
            runCatching { DocumentsContract.deleteDocument(resolver, tmpUri) }
            throw err
        }

        // Atomic swap: existing -> .bak, .tmp -> final, delete .bak
        val bakFilename = "${cfg.dbFilename}.bak"
        findChildDocumentId(resolver, treeUri, backupDirDocId, bakFilename)?.let { oldBakId ->
            runCatching {
                DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(treeUri, oldBakId))
            }
        }

        var bakUri: Uri? = null
        try {
            findChildDocumentId(resolver, treeUri, backupDirDocId, cfg.dbFilename)?.let { existingId ->
                val existingUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, existingId)
                bakUri = DocumentsContract.renameDocument(resolver, existingUri, bakFilename)
            }
            val finalUri = DocumentsContract.renameDocument(resolver, tmpUri, cfg.dbFilename)
                ?: throw IOException("Failed to rename temporary backup to ${cfg.dbFilename}.")
            if (bakUri != null) {
                runCatching { DocumentsContract.deleteDocument(resolver, bakUri!!) }
            }
            if (vaultMode == VaultMode.PRIMARY) {
                val quickNotesToSync = bundle.quickNotes.ifEmpty { repository.loadQuickNotes(vaultMode) }
                syncEncryptedQuickVoiceNotesToSaf(
                    resolver = resolver,
                    treeUri = treeUri,
                    backupDirDocId = backupDirDocId,
                    quickNotes = quickNotesToSync,
                    passphrase = passphrase,
                    vaultMode = vaultMode
                )
            }
            val trimmedPassphrase = passphrase.trim()
            val keyHintHash = if (trimmedPassphrase.isNotEmpty()) {
                NativeVaultRepository.hashPassphrase(trimmedPassphrase, vaultMode)
            } else {
                null
            }
            repository.saveBackupMetadata(
                vaultMode,
                EncryptedVaultMetadata(
                    exists = true,
                    lastBackupAt = System.currentTimeMillis(),
                    entryCount = streamResult.entryCount,
                    vaultPath = streamResult.vaultPath,
                    sizeBytes = streamResult.totalBytes,
                    keyHintHash = keyHintHash,
                    failedMediaCount = streamResult.failedMediaCount,
                    failedMediaIds = streamResult.failedMediaIds,
                    usesCustomKey = trimmedPassphrase.isNotEmpty(),
                    formatVersion = 3
                )
            )
            finalUri.toString()
            return streamResult
        } catch (swapErr: Throwable) {
            if (bakUri != null) {
                runCatching { DocumentsContract.renameDocument(resolver, bakUri!!, cfg.dbFilename) }
            }
            runCatching { DocumentsContract.deleteDocument(resolver, tmpUri) }
            throw swapErr
        }
    }

    /**
     * Re-wraps the 256-byte LKSTRM03 envelope header to lock an existing App-Managed backup
     * with a Personal Encryption Key (or rotate an existing Personal Key) without rewriting gigabytes of media.
     * Also upgrades legacy LKSTRM01/LKSTRM02 backups to LKSTRM03 when rotating keys.
     */
    fun applyPersonalKeyToExistingBackup(
        vaultMode: VaultMode,
        newPassphrase: String,
        currentPassphrase: String = "",
        treeUri: Uri? = repository.getSafTreeUri(vaultMode)
    ): EncryptedVaultMetadata {
        val cleanNew = newPassphrase.trim()
        require(cleanNew.length >= 4) { "Personal Encryption Key must be at least 4 characters." }
        require(treeUri != null) { "Backup folder is not selected." }

        val resolver = appContext.contentResolver
        val fileUri = resolveSafBackupFileUri(resolver, treeUri, vaultMode)
            ?: throw IncompleteBackupException("No backup file found to lock.")

        val probeHeader = ByteArray(HEADER_V3_SIZE)
        val probeRead = resolver.openInputStream(fileUri)?.use { inp ->
            readExactUpTo(inp, probeHeader)
        } ?: throw IOException("Unable to open backup file.")

        if (probeRead < 16 || !isChunkedStreamMagic(probeHeader, probeRead)) {
            throw IncompleteBackupException(
                "This backup uses a legacy JSON format. Tap Backup Now once to upgrade to Hybrid Encryption."
            )
        }

        val finalFileUri: Uri = if (isV3Magic(probeHeader, probeRead)) {
            if (probeRead < HEADER_V3_SIZE) {
                throw IncompleteBackupException("Backup file header is truncated.")
            }
            val (fmkBytes, payloadBaseIv) = unwrapFmkFromV3Header(probeHeader, vaultMode, currentPassphrase)
            val newHeader = try {
                buildV3EnvelopeHeader(vaultMode, fmkBytes, payloadBaseIv, cleanNew)
            } finally {
                Arrays.fill(fmkBytes, 0.toByte())
            }

            // Fast path: 256-byte in-place header overwrite + strict read-back verification
            val inPlaceSucceeded = runCatching {
                val pfd = resolver.openFileDescriptor(fileUri, "rw") ?: return@runCatching false
                pfd.use { descriptor ->
                    FileOutputStream(descriptor.fileDescriptor).channel.use { ch ->
                        ch.position(0L)
                        val bb = ByteBuffer.wrap(newHeader)
                        while (bb.hasRemaining()) {
                            ch.write(bb)
                        }
                        runCatching { ch.force(true) }
                    }
                }
                val verifyBuf = ByteArray(HEADER_V3_SIZE)
                val verifyRead = resolver.openInputStream(fileUri)?.use { inp ->
                    readExactUpTo(inp, verifyBuf)
                } ?: 0
                if (verifyRead < HEADER_V3_SIZE || !Arrays.equals(verifyBuf, newHeader)) {
                    return@runCatching false
                }
                val (checkFmk, _) = unwrapFmkFromV3Header(verifyBuf, vaultMode, cleanNew)
                Arrays.fill(checkFmk, 0.toByte())
                true
            }.getOrDefault(false)

            if (inPlaceSucceeded) {
                verifySafBackupUnlocksWithKey(resolver, treeUri, vaultMode, cleanNew)
            } else {
                // Safe fallback for SAF providers without reliable random-access "rw":
                // stream payload untouched into temp doc, then atomically swap using .bak
                val cfg = VaultConfig.forMode(vaultMode)
                val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val backupDirDocId = getOrCreateChildDirectory(resolver, treeUri, rootDocId, cfg.safFolderName)
                ensureNomediaInSafFolder(resolver, treeUri, backupDirDocId)
                val tmpName = "${cfg.dbFilename}.rekey.tmp"
                findChildDocumentId(resolver, treeUri, backupDirDocId, tmpName)?.let { oldId ->
                    runCatching {
                        DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(treeUri, oldId))
                    }
                }
                val backupDirUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, backupDirDocId)
                val tmpUri = DocumentsContract.createDocument(resolver, backupDirUri, "application/octet-stream", tmpName)
                    ?: throw IOException("Unable to create temporary re-key file.")
                try {
                    resolver.openInputStream(fileUri)?.use { rawIn ->
                        val skipBuf = ByteArray(HEADER_V3_SIZE)
                        val skipped = readExactUpTo(rawIn, skipBuf)
                        if (skipped < HEADER_V3_SIZE) throw IncompleteBackupException("Truncated backup header.")
                        val rawOut = resolver.openOutputStream(tmpUri, "wt")
                            ?: throw IOException("Unable to open temporary output.")
                        BufferedOutputStream(rawOut, IO_BUFFER_SIZE).use { bout ->
                            bout.write(newHeader)
                            val buf = ByteArray(IO_BUFFER_SIZE)
                            while (true) {
                                val r = rawIn.read(buf)
                                if (r == -1) break
                                bout.write(buf, 0, r)
                            }
                            bout.flush()
                        }
                    } ?: throw IOException("Unable to read source backup.")

                    swapRekeyedTempIntoSaf(
                        resolver = resolver,
                        treeUri = treeUri,
                        backupDirDocId = backupDirDocId,
                        sourceFileUri = fileUri,
                        tmpUri = tmpUri,
                        targetFilename = cfg.dbFilename
                    )
                    verifySafBackupUnlocksWithKey(resolver, treeUri, vaultMode, cleanNew)
                } catch (err: Throwable) {
                    runCatching { DocumentsContract.deleteDocument(resolver, tmpUri) }
                    throw err
                }
            }
        } else {
            // Upgrade legacy LKSTRM01 / LKSTRM02 stream directly to LKSTRM03 with the new Personal Key
            val cleanOld = currentPassphrase.trim()
            if (cleanOld.isEmpty()) {
                throw InvalidEncryptionKeyException("Current Encryption Key required to update this backup.")
            }
            upgradeLegacyStreamPassphraseToV3(
                resolver = resolver,
                treeUri = treeUri,
                sourceFileUri = fileUri,
                vaultMode = vaultMode,
                currentPassphrase = cleanOld,
                newPassphrase = cleanNew
            )
            verifySafBackupUnlocksWithKey(resolver, treeUri, vaultMode, cleanNew)
        }

        if (vaultMode == VaultMode.PRIMARY) {
            rekeyQuickVoiceNotesInSaf(
                resolver = resolver,
                treeUri = treeUri,
                vaultMode = vaultMode,
                oldPassphrase = currentPassphrase,
                newPassphrase = cleanNew
            )
        }

        val keyHash = repository.setEncryptionKeyPassphrase(vaultMode, cleanNew)
        val existingMeta = repository.loadBackupMetadata(vaultMode)
        val fileSize = queryUriSize(resolver, finalFileUri).takeIf { it > 0L } ?: existingMeta.sizeBytes
        val updatedMeta = existingMeta.copy(
            exists = true,
            sizeBytes = fileSize,
            keyHintHash = keyHash,
            usesCustomKey = true,
            formatVersion = 3
        )
        repository.saveBackupMetadata(vaultMode, updatedMeta)
        return updatedMeta
    }

    private fun swapRekeyedTempIntoSaf(
        resolver: ContentResolver,
        treeUri: Uri,
        backupDirDocId: String,
        sourceFileUri: Uri,
        tmpUri: Uri,
        targetFilename: String
    ): Uri {
        val bakFilename = "$targetFilename.bak"
        findChildDocumentId(resolver, treeUri, backupDirDocId, bakFilename)?.let { oldBakId ->
            runCatching {
                DocumentsContract.deleteDocument(
                    resolver,
                    DocumentsContract.buildDocumentUriUsingTree(treeUri, oldBakId)
                )
            }
        }

        val existingInDirId = findChildDocumentId(resolver, treeUri, backupDirDocId, targetFilename)
        val existingInDirUri = existingInDirId?.let {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, it)
        }
        var bakUri: Uri? = null
        try {
            if (existingInDirUri != null) {
                bakUri = DocumentsContract.renameDocument(resolver, existingInDirUri, bakFilename)
                if (bakUri == null) {
                    val deleted = runCatching { DocumentsContract.deleteDocument(resolver, existingInDirUri) }
                        .getOrDefault(false)
                    if (!deleted) {
                        throw IOException("Unable to replace existing backup file in SAF folder.")
                    }
                }
            }

            if (sourceFileUri != existingInDirUri) {
                val deletedSource = runCatching { DocumentsContract.deleteDocument(resolver, sourceFileUri) }
                    .getOrDefault(false)
                if (!deletedSource) {
                    throw IOException("Unable to remove previous backup file in SAF folder.")
                }
            }

            val finalUri = DocumentsContract.renameDocument(resolver, tmpUri, targetFilename)
                ?: throw IOException("Failed to finalize re-keyed backup.")
            val actualName = queryDisplayName(resolver, finalUri)
            if (actualName != null && actualName != targetFilename) {
                runCatching { DocumentsContract.deleteDocument(resolver, finalUri) }
                throw IOException("Existing backup file blocked key update rename ($actualName).")
            }

            if (bakUri != null) {
                runCatching { DocumentsContract.deleteDocument(resolver, bakUri!!) }
            }
            return finalUri
        } catch (err: Throwable) {
            if (bakUri != null) {
                runCatching { DocumentsContract.renameDocument(resolver, bakUri!!, targetFilename) }
            }
            throw err
        }
    }

    private fun verifySafBackupUnlocksWithKey(
        resolver: ContentResolver,
        treeUri: Uri,
        vaultMode: VaultMode,
        passphrase: String
    ): Uri {
        val verifiedUri = resolveSafBackupFileUri(resolver, treeUri, vaultMode)
            ?: throw IOException("Backup file could not be located after key update.")
        val verifyHeader = ByteArray(HEADER_V3_SIZE)
        resolver.openInputStream(verifiedUri)?.use { inp ->
            val read = readExactUpTo(inp, verifyHeader)
            if (read < HEADER_V3_SIZE || !isV3Magic(verifyHeader, read)) {
                throw IOException("Backup header verification failed after key update.")
            }
        } ?: throw IOException("Unable to verify updated backup file.")
        val (checkFmk, _) = unwrapFmkFromV3Header(verifyHeader, vaultMode, passphrase)
        Arrays.fill(checkFmk, 0.toByte())
        return verifiedUri
    }

    private fun upgradeLegacyStreamPassphraseToV3(
        resolver: ContentResolver,
        treeUri: Uri,
        sourceFileUri: Uri,
        vaultMode: VaultMode,
        currentPassphrase: String,
        newPassphrase: String
    ) {
        val cfg = VaultConfig.forMode(vaultMode)
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val backupDirDocId = getOrCreateChildDirectory(resolver, treeUri, rootDocId, cfg.safFolderName)
        ensureNomediaInSafFolder(resolver, treeUri, backupDirDocId)
        val tmpName = "${cfg.dbFilename}.rekey.tmp"
        findChildDocumentId(resolver, treeUri, backupDirDocId, tmpName)?.let { oldId ->
            runCatching {
                DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(treeUri, oldId))
            }
        }
        val backupDirUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, backupDirDocId)
        val tmpUri = DocumentsContract.createDocument(resolver, backupDirUri, "application/octet-stream", tmpName)
            ?: throw IOException("Unable to create temporary re-key file.")

        val newFmkBytes = ByteArray(32).also { secureRandom.nextBytes(it) }
        val newPayloadBaseIv = ByteArray(12).also { secureRandom.nextBytes(it) }
        val newAesKey = SecretKeySpec(newFmkBytes, "AES")

        try {
            val rawIn = resolver.openInputStream(sourceFileUri)
                ?: throw IOException("Unable to read source backup.")
            rawIn.use { stream ->
                val dataIn = DataInputStream(BufferedInputStream(stream, IO_BUFFER_SIZE))
                val first42 = ByteArray(42)
                try {
                    dataIn.readFully(first42)
                } catch (_: EOFException) {
                    throw IncompleteBackupException("Backup header is truncated.")
                }
                val version = ((first42[8].toInt() and 0xFF) shl 8) or (first42[9].toInt() and 0xFF)
                val isV1 = version == 1 || first42[7] == 0x31.toByte()
                val salt = first42.copyOfRange(10, 26)
                val iterationsRaw = ByteBuffer.wrap(first42, 26, 4).order(ByteOrder.BIG_ENDIAN).int
                val iterations = if (iterationsRaw > 0) iterationsRaw else 100_000
                val digestName = if (isV1) {
                    "SHA-256"
                } else {
                    dataIn.readFully(ByteArray(2))
                    if ((first42[30].toInt() and 0xFF) == 2) "SHA-512" else "SHA-256"
                }
                val oldAesKey = deriveStreamAesKey(
                    passphrase = currentPassphrase,
                    salt = salt,
                    vaultMode = vaultMode,
                    customIterations = iterations,
                    customDigestName = digestName
                )

                val newHeader = buildV3EnvelopeHeader(vaultMode, newFmkBytes, newPayloadBaseIv, newPassphrase)
                val rawOut = resolver.openOutputStream(tmpUri, "wt")
                    ?: throw IOException("Unable to open temporary output.")
                var chunkCounter = 0
                var eofSeen = false

                BufferedOutputStream(rawOut, IO_BUFFER_SIZE).use { bout ->
                    bout.write(newHeader)
                    while (true) {
                        val firstByte = dataIn.read()
                        if (firstByte == -1) break
                        val recordType = firstByte.toByte()

                        val idLen = dataIn.readUnsignedShort()
                        if (idLen > MAX_HEADER_STR_BYTES) {
                            throw IncompleteBackupException("Backup frame header corrupted.")
                        }
                        val idBytes = ByteArray(idLen).also { dataIn.readFully(it) }
                        val id = String(idBytes, StandardCharsets.UTF_8)
                        val chunkIndex = dataIn.readInt()
                        val totalChunks = dataIn.readInt()
                        val mimeLen = dataIn.readUnsignedShort()
                        if (mimeLen > MAX_HEADER_STR_BYTES) {
                            throw IncompleteBackupException("Backup frame header corrupted.")
                        }
                        val mimeBytes = ByteArray(mimeLen).also { dataIn.readFully(it) }
                        val mimeType = String(mimeBytes, StandardCharsets.UTF_8)
                        val chunkIv = ByteArray(12).also { dataIn.readFully(it) }
                        val cipherLen = dataIn.readInt()
                        if (cipherLen < 16 || cipherLen > MAX_FRAME_CIPHER_BYTES) {
                            throw IncompleteBackupException("Backup frame corrupted.")
                        }
                        val cipherBytes = ByteArray(cipherLen).also { dataIn.readFully(it) }
                        val aad = buildChunkAad(recordType, chunkIndex, totalChunks, idBytes)
                        val plainFrame = decryptGcmFrameData(oldAesKey, chunkIv, aad, cipherBytes)

                        val newIv = deriveChunkIv(newPayloadBaseIv, chunkCounter++)
                        val reEncrypted = encryptGcmFrameData(newAesKey, newIv, aad, plainFrame)
                        writeRecordFrame(
                            out = bout,
                            recordType = recordType,
                            id = id,
                            chunkIndex = chunkIndex,
                            totalChunks = totalChunks,
                            mimeType = mimeType,
                            iv = newIv,
                            cipherData = reEncrypted
                        )
                        if (recordType == RECORD_TYPE_EOF) {
                            eofSeen = true
                            break
                        }
                    }
                    if (!eofSeen) {
                        throw IncompleteBackupException("Backup file is truncated: missing EOF marker.")
                    }
                    bout.flush()
                }
            }

            swapRekeyedTempIntoSaf(
                resolver = resolver,
                treeUri = treeUri,
                backupDirDocId = backupDirDocId,
                sourceFileUri = sourceFileUri,
                tmpUri = tmpUri,
                targetFilename = cfg.dbFilename
            )
        } catch (err: Throwable) {
            runCatching { DocumentsContract.deleteDocument(resolver, tmpUri) }
            throw err
        } finally {
            Arrays.fill(newFmkBytes, 0.toByte())
        }
    }

    /**
     * Verifies a candidate Personal Encryption Key against an existing SAF backup file
     * (supports Hybrid v3 header slot, legacy v1/v2 stream first frame, and legacy JSON envelope)
     * without extracting or modifying any vault media.
     */
    fun verifyExistingBackupPassphrase(
        vaultMode: VaultMode,
        passphrase: String,
        treeUri: Uri? = repository.getSafTreeUri(vaultMode)
    ) {
        val cleanKey = passphrase.trim()
        require(treeUri != null) { "Backup folder is not selected." }
        val resolver = appContext.contentResolver
        val fileUri = resolveSafBackupFileUri(resolver, treeUri, vaultMode)
            ?: throw IncompleteBackupException("No backup file found.")

        val rawStream = resolver.openInputStream(fileUri)
            ?: throw IOException("Unable to open backup file.")
        rawStream.use { stream ->
            val buffered = BufferedInputStream(stream, IO_BUFFER_SIZE)
            val pushback = PushbackInputStream(buffered, HEADER_V3_SIZE + 16)
            val probe = ByteArray(44)
            val probeLen = readExactUpTo(pushback, probe)
            if (probeLen <= 0) {
                throw IncompleteBackupException("Backup file is empty.")
            }
            pushback.unread(probe, 0, probeLen)

            if (isV3Magic(probe, probeLen)) {
                if (cleanKey.isEmpty()) {
                    throw InvalidEncryptionKeyException("Personal Encryption Key required.")
                }
                val header = ByteArray(HEADER_V3_SIZE)
                DataInputStream(pushback).readFully(header)
                val (fmkBytes, _) = unwrapFmkFromV3Header(header, vaultMode, cleanKey)
                Arrays.fill(fmkBytes, 0.toByte())
                return
            }

            if (isChunkedStreamMagic(probe, probeLen)) {
                if (cleanKey.isEmpty()) {
                    throw InvalidEncryptionKeyException("Encryption Key required to unlock this backup.")
                }
                val dataIn = DataInputStream(pushback)
                val first42 = ByteArray(42)
                try {
                    dataIn.readFully(first42)
                } catch (_: EOFException) {
                    throw IncompleteBackupException("Backup header is truncated.")
                }
                val version = ((first42[8].toInt() and 0xFF) shl 8) or (first42[9].toInt() and 0xFF)
                val isV1 = version == 1 || first42[7] == 0x31.toByte()
                val salt = first42.copyOfRange(10, 26)
                val iterationsRaw = ByteBuffer.wrap(first42, 26, 4).order(ByteOrder.BIG_ENDIAN).int
                val iterations = if (iterationsRaw > 0) iterationsRaw else 100_000
                val digestName = if (isV1) {
                    "SHA-256"
                } else {
                    dataIn.readFully(ByteArray(2))
                    if ((first42[30].toInt() and 0xFF) == 2) "SHA-512" else "SHA-256"
                }
                val aesKey = deriveStreamAesKey(
                    passphrase = cleanKey,
                    salt = salt,
                    vaultMode = vaultMode,
                    customIterations = iterations,
                    customDigestName = digestName
                )
                val firstByte = dataIn.read()
                if (firstByte == -1) {
                    throw IncompleteBackupException("Backup file contains no encrypted records.")
                }
                val recordType = firstByte.toByte()
                val idLen = dataIn.readUnsignedShort()
                if (idLen > MAX_HEADER_STR_BYTES) {
                    throw IncompleteBackupException("Backup frame header corrupted.")
                }
                val idBytes = ByteArray(idLen).also { dataIn.readFully(it) }
                val chunkIndex = dataIn.readInt()
                val totalChunks = dataIn.readInt()
                val mimeLen = dataIn.readUnsignedShort()
                if (mimeLen > MAX_HEADER_STR_BYTES) {
                    throw IncompleteBackupException("Backup frame header corrupted.")
                }
                dataIn.readFully(ByteArray(mimeLen))
                val chunkIv = ByteArray(12).also { dataIn.readFully(it) }
                val cipherLen = dataIn.readInt()
                if (cipherLen < 16 || cipherLen > MAX_FRAME_CIPHER_BYTES) {
                    throw IncompleteBackupException("Backup frame corrupted.")
                }
                val cipherBytes = ByteArray(cipherLen).also { dataIn.readFully(it) }
                val aad = buildChunkAad(recordType, chunkIndex, totalChunks, idBytes)
                decryptGcmFrameData(aesKey, chunkIv, aad, cipherBytes)
                return
            }

            if (cleanKey.isEmpty()) {
                throw InvalidEncryptionKeyException("Personal Encryption Key required for legacy backup.")
            }
            val rawJson = String(pushback.readBytes(), StandardCharsets.UTF_8)
            decryptLegacyEnvelopeBundle(
                rawEnvelope = rawJson,
                passphrase = cleanKey,
                vaultMode = vaultMode,
                writeMediaToDisk = false,
                targetImageDir = repository.mediaImagesDir,
                targetAudioDir = repository.mediaAudioDir
            )
        }
    }

    fun backupVaultToOutputStream(
        bundle: VaultBackupBundle,
        passphrase: String = "",
        vaultMode: VaultMode,
        outputStream: OutputStream,
        vaultPath: String = "SAF/${VaultConfig.forMode(vaultMode).safFolderName}/${VaultConfig.forMode(vaultMode).dbFilename}",
        onProgress: ((currentItem: Int, totalItems: Int, bytesWritten: Long) -> Unit)? = null
    ): StreamBackupResult {
        val cfg = VaultConfig.forMode(vaultMode)
        val trimmedKey = passphrase.trim()
        val fmkBytes = ByteArray(32).also { secureRandom.nextBytes(it) }
        val payloadBaseIv = ByteArray(12).also { secureRandom.nextBytes(it) }
        val aesKey = SecretKeySpec(fmkBytes, "AES")

        var totalBytesWritten = 0L
        var chunkCounter = 0
        val failedMediaIds = ArrayList<String>()

        try {
            // 1. Write 256-byte LKSTRM03 Hybrid Envelope header
            val headerBytes = buildV3EnvelopeHeader(vaultMode, fmkBytes, payloadBaseIv, trimmedKey)
            outputStream.write(headerBytes)
            totalBytesWritten += headerBytes.size

            // 2. Collect Selective Scope per Vault Mode
            val effectiveSavedPasswords = bundle.savedPasswords.ifEmpty { repository.loadSavedPasswords(vaultMode) }
            val effectiveQuickNotes = bundle.quickNotes.ifEmpty { repository.loadQuickNotes(vaultMode) }
            val effectiveTrackers = bundle.trackers.ifEmpty { repository.loadTrackers(vaultMode) }
            val rawReminders = bundle.reminders.ifEmpty { repository.loadReminders(vaultMode) }
            // Main Space backs up habit-linked reminders only (transient standalone alarms & To-Dos stay local)
            val effectiveReminders = if (vaultMode == VaultMode.PRIMARY) {
                rawReminders.filter { !it.linkedTrackerId.isNullOrBlank() }
            } else {
                rawReminders
            }
            val effectiveDocuments = bundle.documents.ifEmpty { repository.loadDocuments(vaultMode) }
            val effectiveSecretMedia = if (vaultMode == VaultMode.DECOY) {
                bundle.secretMediaItems.ifEmpty { repository.loadSecretMediaItems(vaultMode) }
            } else {
                emptyList()
            }

            val manifestObj = JSONObject().apply {
                put("magic", "WIKILOG_STREAM_V1")
                put("dbTarget", cfg.dbFilename)
                put("exportedAt", System.currentTimeMillis())
                put("logs", JSONArray().apply { bundle.logs.forEach { put(it.toJson()) } })
                put("customFonts", JSONArray().apply { bundle.customFonts.forEach { put(it.toJson()) } })
                put("micSettings", bundle.micSettings.toJson())
                put("savedPasswords", JSONArray().apply { effectiveSavedPasswords.forEach { put(it.toJson()) } })
                put("quickNotes", JSONArray().apply { effectiveQuickNotes.forEach { put(it.toJson()) } })
                put("trackers", JSONArray().apply { effectiveTrackers.forEach { put(it.toJson()) } })
                put("reminders", JSONArray().apply { effectiveReminders.forEach { put(it.toJson()) } })
                put("documents", JSONArray().apply { effectiveDocuments.forEach { put(it.toJson()) } })
                put("secretMediaItems", JSONArray().apply { effectiveSecretMedia.forEach { put(it.toJson()) } })
            }
            val manifestPlainBytes = manifestObj.toString().toByteArray(StandardCharsets.UTF_8)
            val manifestId = "manifest"
            val manifestIv = deriveChunkIv(payloadBaseIv, chunkCounter++)
            val manifestAad = buildChunkAad(RECORD_TYPE_MANIFEST, 0, 1, manifestId.toByteArray(StandardCharsets.UTF_8))
            val encryptedManifest = encryptGcmFrameData(aesKey, manifestIv, manifestAad, manifestPlainBytes)
            totalBytesWritten += writeRecordFrame(
                out = outputStream,
                recordType = RECORD_TYPE_MANIFEST,
                id = manifestId,
                chunkIndex = 0,
                totalChunks = 1,
                mimeType = "application/json",
                iv = manifestIv,
                cipherData = encryptedManifest
            )

            // 3. Collect unique media, personal documents & Second Space multimedia vault items
            val mediaQueue = ArrayList<PendingMediaItem>()
            val seenIds = HashSet<String>()
            for (log in bundle.logs) {
                val imageRefs = buildList {
                    log.pfpDataUrl?.let { add(it) }
                    log.canvasBgDataUrl?.let { add(it) }
                    log.canvasImages.forEach { add(it.dataUrl) }
                }
                for (rawRef in imageRefs) {
                    val clean = repository.normalizeMediaId(rawRef)
                    if (
                        clean.isNotEmpty() &&
                        !clean.startsWith("data:") &&
                        !clean.startsWith("blob:") &&
                        !clean.startsWith("http") &&
                        seenIds.add(clean)
                    ) {
                        mediaQueue.add(PendingMediaItem(id = clean, isAudio = false))
                    }
                }
                for (att in log.audioAttachments) {
                    if (att.id.isNotBlank() && seenIds.add(att.id)) {
                        mediaQueue.add(PendingMediaItem(id = att.id, isAudio = true, audioAttachment = att))
                    }
                }
            }
            for (doc in effectiveDocuments) {
                val fileId = doc.fileId?.trim().orEmpty()
                if (fileId.isNotEmpty() && seenIds.add(fileId)) {
                    mediaQueue.add(
                        PendingMediaItem(
                            id = fileId,
                            isAudio = false,
                            isDocument = true,
                            docMimeType = doc.mimeType
                        )
                    )
                }
            }
            for (secItem in effectiveSecretMedia) {
                if (secItem.mediaType == SecretMediaType.TEXT) continue
                val secFileId = secItem.fileId?.trim().orEmpty()
                if (secFileId.isNotEmpty() && seenIds.add(secFileId)) {
                    mediaQueue.add(
                        PendingMediaItem(
                            id = secFileId,
                            isAudio = secItem.mediaType == SecretMediaType.AUDIO,
                            isSecretMedia = true,
                            isSecretThumb = false,
                            secretMimeType = secItem.mimeType
                        )
                    )
                }
                val thumbId = secItem.thumbnailFileId?.trim().orEmpty()
                if (thumbId.isNotEmpty() && seenIds.add(thumbId)) {
                    mediaQueue.add(
                        PendingMediaItem(
                            id = thumbId,
                            isAudio = false,
                            isSecretMedia = true,
                            isSecretThumb = true,
                            secretMimeType = "image/jpeg"
                        )
                    )
                }
            }

            // 4. Stream each media file chunk-by-chunk (1.5 MB slices)
            val readBuf = ByteArray(DEFAULT_CHUNK_SIZE)
            mediaQueue.forEachIndexed { idx, item ->
                onProgress?.invoke(idx + 1, mediaQueue.size, totalBytesWritten)
                try {
                    val resolved = openMediaInputAndSize(item, vaultMode)
                    if (resolved == null || resolved.second <= 0L) {
                        failedMediaIds.add(item.id)
                        resolved?.first?.close()
                        return@forEachIndexed
                    }
                    val (inputStream, fileSizeBytes) = resolved
                    val mimeType = resolveMimeTypeForMedia(item)
                    val totalChunks = maxOf(1, ((fileSizeBytes + DEFAULT_CHUNK_SIZE - 1L) / DEFAULT_CHUNK_SIZE).toInt())
                    val idBytes = item.id.toByteArray(StandardCharsets.UTF_8)

                    inputStream.use { stream ->
                        for (cIdx in 0 until totalChunks) {
                            val bytesRead = readExactUpTo(stream, readBuf)
                            if (bytesRead <= 0) {
                                throw IOException("Unexpected EOF while reading media ${item.id} at chunk $cIdx")
                            }
                            val chunkIv = deriveChunkIv(payloadBaseIv, chunkCounter++)
                            val aad = buildChunkAad(RECORD_TYPE_MEDIA_CHUNK, cIdx, totalChunks, idBytes)
                            val encryptedChunk = encryptGcmFrameData(aesKey, chunkIv, aad, readBuf, bytesRead)
                            totalBytesWritten += writeRecordFrame(
                                out = outputStream,
                                recordType = RECORD_TYPE_MEDIA_CHUNK,
                                id = item.id,
                                chunkIndex = cIdx,
                                totalChunks = totalChunks,
                                mimeType = mimeType,
                                iv = chunkIv,
                                cipherData = encryptedChunk
                            )
                        }
                    }
                } catch (_: Exception) {
                    if (item.id !in failedMediaIds) {
                        failedMediaIds.add(item.id)
                    }
                }
            }

            // 5. Write EOF Record (0xFF)
            val eofId = "eof"
            val eofIv = deriveChunkIv(payloadBaseIv, chunkCounter++)
            val eofAad = buildChunkAad(RECORD_TYPE_EOF, 0, 1, eofId.toByteArray(StandardCharsets.UTF_8))
            val encryptedEof = encryptGcmFrameData(aesKey, eofIv, eofAad, "EOF".toByteArray(StandardCharsets.UTF_8))
            totalBytesWritten += writeRecordFrame(
                out = outputStream,
                recordType = RECORD_TYPE_EOF,
                id = eofId,
                chunkIndex = 0,
                totalChunks = 1,
                mimeType = "text/plain",
                iv = eofIv,
                cipherData = encryptedEof
            )

            outputStream.flush()
            val computedEntryCount = if (vaultMode == VaultMode.DECOY) {
                bundle.logs.size + effectiveSecretMedia.size
            } else {
                effectiveTrackers.size +
                    effectiveReminders.size +
                    effectiveDocuments.size +
                    effectiveQuickNotes.size +
                    effectiveSavedPasswords.size
            }
            return StreamBackupResult(
                totalBytes = totalBytesWritten,
                entryCount = computedEntryCount,
                failedMediaCount = failedMediaIds.size,
                failedMediaIds = failedMediaIds,
                vaultPath = vaultPath,
                usesCustomKey = trimmedKey.isNotEmpty(),
                formatVersion = 3
            )
        } finally {
            Arrays.fill(fmkBytes, 0.toByte())
        }
    }

    private fun openMediaInputAndSize(item: PendingMediaItem, vaultMode: VaultMode): Pair<InputStream, Long>? {
        if (item.isSecretMedia) {
            val secFile = if (item.isSecretThumb) {
                repository.resolveSecretMediaThumbFile(vaultMode, item.id)
            } else {
                repository.resolveSecretMediaFile(vaultMode, item.id)
            }
            if (secFile != null && secFile.exists() && secFile.length() > 0L) {
                return BufferedInputStream(FileInputStream(secFile), IO_BUFFER_SIZE) to secFile.length()
            }
            return null
        }
        if (item.isDocument) {
            val docFile = repository.resolveExistingDocumentFile(item.id)
            if (docFile != null && docFile.exists() && docFile.length() > 0L) {
                return BufferedInputStream(FileInputStream(docFile), IO_BUFFER_SIZE) to docFile.length()
            }
            return null
        }
        if (!item.isAudio) {
            val imgFile = repository.resolveExistingImageFile(item.id)
            if (imgFile != null && imgFile.exists() && imgFile.length() > 0L) {
                return BufferedInputStream(FileInputStream(imgFile), IO_BUFFER_SIZE) to imgFile.length()
            }
            return null
        }

        val att = item.audioAttachment
        val audioFile = repository.resolveExistingAudioFile(item.id, att?.format)
            ?: att?.audioUri?.takeIf { it.isNotBlank() }?.let {
                repository.resolveExistingAudioFile(repository.normalizeMediaId(it), att.format)
            }
        if (audioFile != null && audioFile.exists() && audioFile.length() > 0L) {
            return BufferedInputStream(FileInputStream(audioFile), IO_BUFFER_SIZE) to audioFile.length()
        }

        val rawUri = att?.audioUri?.takeIf { it.isNotBlank() }
        if (rawUri != null) {
            if (rawUri.startsWith("/") || rawUri.startsWith("file://")) {
                val localPath = if (rawUri.startsWith("file://")) Uri.parse(rawUri).path else rawUri
                if (!localPath.isNullOrBlank()) {
                    val f = File(localPath)
                    if (f.exists() && f.isFile && f.length() > 0L) {
                        return BufferedInputStream(FileInputStream(f), IO_BUFFER_SIZE) to f.length()
                    }
                }
            } else if (rawUri.startsWith("content://")) {
                val uri = Uri.parse(rawUri)
                val size = queryUriSize(appContext.contentResolver, uri)
                val stream = appContext.contentResolver.openInputStream(uri)
                if (stream != null && size > 0L) {
                    return BufferedInputStream(stream, IO_BUFFER_SIZE) to size
                }
                stream?.close()
            }
        }
        return null
    }

    private fun resolveMimeTypeForMedia(item: PendingMediaItem): String {
        if (item.isSecretMedia) {
            return item.secretMimeType?.trim().takeIf { !it.isNullOrEmpty() }
                ?: if (item.isSecretThumb) "image/jpeg" else "application/octet-stream"
        }
        if (item.isDocument) {
            val explicit = item.docMimeType?.trim().orEmpty()
            if (explicit.isNotEmpty()) return explicit
            val file = repository.resolveExistingDocumentFile(item.id)
            return when (file?.extension?.lowercase()) {
                "pdf" -> "application/pdf"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "jpg", "jpeg" -> "image/jpeg"
                else -> "application/octet-stream"
            }
        }
        if (!item.isAudio) {
            val file = repository.resolveExistingImageFile(item.id)
            return when (file?.extension?.lowercase()) {
                "png" -> "image/png"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                else -> "image/jpeg"
            }
        }
        val fmt = (item.audioAttachment?.format ?: "").lowercase().trim()
        return when (fmt) {
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "aac" -> "audio/aac"
            "flac" -> "audio/flac"
            "ogg" -> "audio/ogg"
            "webm" -> "audio/webm"
            else -> if (fmt.isNotEmpty()) "audio/$fmt" else "audio/wav"
        }
    }

    private fun readExactUpTo(stream: InputStream, buffer: ByteArray): Int {
        var totalRead = 0
        while (totalRead < buffer.size) {
            val read = stream.read(buffer, totalRead, buffer.size - totalRead)
            if (read == -1) break
            totalRead += read
        }
        return totalRead
    }

    // ==================== Streaming Restore (LKSTRM02 / LKSTRM01 / Legacy JSON) ====================

    fun restoreFromSafTree(
        passphrase: String = "",
        vaultMode: VaultMode,
        treeUri: Uri? = repository.getSafTreeUri(vaultMode),
        writeMediaToDisk: Boolean = true,
        targetImageDir: File = repository.mediaImagesDir,
        targetAudioDir: File = repository.mediaAudioDir,
        targetDocsDir: File = repository.mediaDocsDir
    ): VaultBackupBundle {
        require(treeUri != null) { "Backup folder is not selected." }
        val fileUri = resolveSafBackupFileUri(appContext.contentResolver, treeUri, vaultMode)
            ?: throw IncompleteBackupException("No backup found to restore.")
        val bundle = restoreFromUri(
            uri = fileUri,
            passphrase = passphrase,
            vaultMode = vaultMode,
            writeMediaToDisk = writeMediaToDisk,
            targetImageDir = targetImageDir,
            targetAudioDir = targetAudioDir,
            targetDocsDir = targetDocsDir
        )
        if (vaultMode == VaultMode.PRIMARY && writeMediaToDisk) {
            restoreQuickVoiceNotesFromSaf(
                resolver = appContext.contentResolver,
                treeUri = treeUri,
                vaultMode = vaultMode,
                quickNotes = bundle.quickNotes,
                passphrase = passphrase
            )
        }
        return bundle
    }

    fun restoreFromUri(
        uri: Uri,
        passphrase: String = "",
        vaultMode: VaultMode,
        writeMediaToDisk: Boolean = true,
        targetImageDir: File = repository.mediaImagesDir,
        targetAudioDir: File = repository.mediaAudioDir,
        targetDocsDir: File = repository.mediaDocsDir
    ): VaultBackupBundle {
        val rawStream = appContext.contentResolver.openInputStream(uri)
            ?: throw IOException("Unable to open backup file.")
        return rawStream.use { stream ->
            restoreFromInputStream(
                inputStream = stream,
                passphrase = passphrase,
                vaultMode = vaultMode,
                writeMediaToDisk = writeMediaToDisk,
                targetImageDir = targetImageDir,
                targetAudioDir = targetAudioDir,
                targetDocsDir = targetDocsDir
            )
        }
    }

    fun restoreFromInputStream(
        inputStream: InputStream,
        passphrase: String = "",
        vaultMode: VaultMode,
        writeMediaToDisk: Boolean = true,
        targetImageDir: File = repository.mediaImagesDir,
        targetAudioDir: File = repository.mediaAudioDir,
        targetDocsDir: File = repository.mediaDocsDir
    ): VaultBackupBundle {
        val buffered = BufferedInputStream(inputStream, IO_BUFFER_SIZE)
        val pushback = PushbackInputStream(buffered, HEADER_V3_SIZE + 16)

        val probe = ByteArray(44)
        val probeLen = readExactUpTo(pushback, probe)
        if (probeLen <= 0) {
            throw IncompleteBackupException("Backup file is empty.")
        }
        pushback.unread(probe, 0, probeLen)

        if (isChunkedStreamMagic(probe, probeLen)) {
            return restoreChunkedStream(
                stream = pushback,
                passphrase = passphrase.trim(),
                vaultMode = vaultMode,
                writeMediaToDisk = writeMediaToDisk,
                targetImageDir = targetImageDir,
                targetAudioDir = targetAudioDir,
                targetDocsDir = targetDocsDir
            )
        }

        // Legacy single-envelope JSON format (`WIKILOG_VAULT_V1`)
        if (passphrase.trim().isEmpty()) {
            throw InvalidEncryptionKeyException("Personal Encryption Key required for legacy backup.")
        }
        val allBytes = pushback.readBytes()
        val rawJson = String(allBytes, StandardCharsets.UTF_8)
        return decryptLegacyEnvelopeBundle(
            rawEnvelope = rawJson,
            passphrase = passphrase.trim(),
            vaultMode = vaultMode,
            writeMediaToDisk = writeMediaToDisk,
            targetImageDir = targetImageDir,
            targetAudioDir = targetAudioDir
        )
    }

    private fun restoreChunkedStream(
        stream: InputStream,
        passphrase: String,
        vaultMode: VaultMode,
        writeMediaToDisk: Boolean,
        targetImageDir: File,
        targetAudioDir: File,
        targetDocsDir: File
    ): VaultBackupBundle {
        val dataIn = DataInputStream(stream)
        val first42 = ByteArray(42)
        try {
            dataIn.readFully(first42)
        } catch (_: EOFException) {
            throw IncompleteBackupException("Backup file adhoori hai: truncated stream header.")
        }

        val aesKey: SecretKey
        if (isV3Magic(first42, 42)) {
            val restOfHeader = ByteArray(HEADER_V3_SIZE - 42)
            try {
                dataIn.readFully(restOfHeader)
            } catch (_: EOFException) {
                throw IncompleteBackupException("Backup file adhoori hai: truncated LKSTRM03 header.")
            }
            val fullHeader = ByteArray(HEADER_V3_SIZE)
            System.arraycopy(first42, 0, fullHeader, 0, 42)
            System.arraycopy(restOfHeader, 0, fullHeader, 42, restOfHeader.size)
            val (fmkBytes, _) = unwrapFmkFromV3Header(fullHeader, vaultMode, passphrase)
            aesKey = try {
                SecretKeySpec(fmkBytes, "AES")
            } finally {
                Arrays.fill(fmkBytes, 0.toByte())
            }
        } else {
            if (passphrase.isBlank()) {
                throw InvalidEncryptionKeyException("Encryption Key required to unlock this backup.")
            }
            val version = ((first42[8].toInt() and 0xFF) shl 8) or (first42[9].toInt() and 0xFF)
            val isV1 = version == 1 || first42[7] == 0x31.toByte()

            val salt = first42.copyOfRange(10, 26)
            val iterationsRaw = ByteBuffer.wrap(first42, 26, 4).order(ByteOrder.BIG_ENDIAN).int
            val iterations = if (iterationsRaw > 0) iterationsRaw else 100_000
            val digestName: String

            if (isV1) {
                digestName = "SHA-256"
            } else {
                val extra2 = ByteArray(2)
                try {
                    dataIn.readFully(extra2)
                } catch (_: EOFException) {
                    throw IncompleteBackupException("Backup file adhoori hai: truncated v2 header.")
                }
                val hashId = first42[30].toInt() and 0xFF
                digestName = if (hashId == 2) "SHA-512" else "SHA-256"
            }

            aesKey = deriveStreamAesKey(
                passphrase = passphrase,
                salt = salt,
                vaultMode = vaultMode,
                customIterations = iterations,
                customDigestName = digestName
            )
        }

        val tempDir = File(appContext.cacheDir, "likkho_restore_tmp_${System.nanoTime()}").apply {
            if (!exists()) mkdirs()
        }
        val multiChunkTrackers = HashMap<String, MultiChunkTracker>()
        val savedAudioIds = HashSet<String>()

        var manifestObj: JSONObject? = null
        var eofSeen = false

        try {
            while (true) {
                val firstByte = dataIn.read()
                if (firstByte == -1) break
                val recordType = firstByte.toByte()

                val idLen = dataIn.readUnsignedShort()
                if (idLen > MAX_HEADER_STR_BYTES) {
                    throw IncompleteBackupException("Backup frame header corrupted: idLen=$idLen")
                }
                val idBytes = ByteArray(idLen).also { dataIn.readFully(it) }
                val id = String(idBytes, StandardCharsets.UTF_8)

                val chunkIndex = dataIn.readInt()
                val totalChunks = dataIn.readInt()

                val mimeLen = dataIn.readUnsignedShort()
                if (mimeLen > MAX_HEADER_STR_BYTES) {
                    throw IncompleteBackupException("Backup frame header corrupted: mimeLen=$mimeLen")
                }
                val mimeBytes = ByteArray(mimeLen).also { dataIn.readFully(it) }
                val mimeType = String(mimeBytes, StandardCharsets.UTF_8)

                val chunkIv = ByteArray(12).also { dataIn.readFully(it) }
                val cipherLen = dataIn.readInt()
                if (cipherLen < 16 || cipherLen > MAX_FRAME_CIPHER_BYTES) {
                    throw IncompleteBackupException("Backup frame corrupted: cipherLen=$cipherLen")
                }

                val cipherBytes = ByteArray(cipherLen).also { dataIn.readFully(it) }
                val aad = buildChunkAad(recordType, chunkIndex, totalChunks, idBytes)
                val decrypted = decryptGcmFrameData(aesKey, chunkIv, aad, cipherBytes)

                when (recordType) {
                    RECORD_TYPE_MANIFEST -> {
                        val jsonStr = String(decrypted, StandardCharsets.UTF_8)
                        manifestObj = JSONObject(jsonStr)
                    }

                    RECORD_TYPE_MEDIA_CHUNK -> {
                        if (writeMediaToDisk) {
                            val safeId = repository.sanitizeFileId(id)
                            val isDoc = safeId.startsWith(NativeVaultRepository.DOCUMENT_ID_PREFIX)
                            val isSecret = safeId.startsWith(NativeVaultRepository.SECRET_MEDIA_ID_PREFIX)
                            val isSecretThumb = isSecret && safeId.endsWith("_thumb.jpg")
                            val isAudio = !isDoc && !isSecret && mimeType.startsWith("audio/")
                            val destDir = when {
                                isDoc -> targetDocsDir
                                isSecretThumb -> repository.secretVaultThumbDir(vaultMode)
                                isSecret -> repository.secretVaultMediaDir(vaultMode)
                                isAudio -> targetAudioDir
                                else -> targetImageDir
                            }

                            if (totalChunks <= 1) {
                                val outFile = repository.resolveConfinedFile(destDir, safeId)
                                FileOutputStream(outFile).use { fos ->
                                    fos.write(decrypted)
                                    fos.flush()
                                }
                                if (isAudio) savedAudioIds.add(id)
                            } else {
                                if (chunkIndex < 0 || chunkIndex >= totalChunks) {
                                    throw IncompleteBackupException(
                                        "Backup frame chunk index invalid: $chunkIndex/$totalChunks"
                                    )
                                }
                                val tracker = multiChunkTrackers.getOrPut(id) {
                                    MultiChunkTracker(totalChunks = totalChunks, mimeType = mimeType)
                                }
                                if (tracker.totalChunks != totalChunks) {
                                    throw IncompleteBackupException(
                                        "Backup frame chunk count mismatch for $id: ${tracker.totalChunks} vs $totalChunks"
                                    )
                                }
                                val chunkFile = repository.resolveConfinedFile(tempDir, "${safeId}_chunk_$chunkIndex")
                                FileOutputStream(chunkFile).use { fos ->
                                    fos.write(decrypted)
                                }
                                tracker.receivedIndices.add(chunkIndex)

                                if (tracker.receivedIndices.size == totalChunks) {
                                    val finalFile = repository.resolveConfinedFile(destDir, safeId)
                                    assembleChunksOnDisk(tempDir, safeId, totalChunks, finalFile)
                                    deleteTempChunks(tempDir, safeId, totalChunks)
                                    multiChunkTrackers.remove(id)
                                    if (isAudio) {
                                        savedAudioIds.add(id)
                                    }
                                }
                            }
                        }
                    }

                    RECORD_TYPE_EOF -> {
                        eofSeen = true
                        break
                    }
                }
            }

            if (!eofSeen) {
                throw IncompleteBackupException("Backup file adhoori hai: missing EOF record marker.")
            }

            val skippedMediaIds = multiChunkTrackers.keys.toList()
            val manifest = manifestObj
                ?: throw IncompleteBackupException("Backup file adhoori hai: missing manifest.")
            val logsArr = manifest.optJSONArray("logs")
                ?: throw IncompleteBackupException("Backup file adhoori hai: invalid or missing logs manifest.")

            val logs = parseAndCleanLogs(logsArr, savedAudioIds)
            val customFonts = parseCustomFonts(manifest.optJSONArray("customFonts"))
            val micSettings = MicRecordingSettings.fromJson(manifest.optJSONObject("micSettings"))
            val savedPasswords = parseSavedPasswords(manifest.optJSONArray("savedPasswords"))
            val quickNotes = parseQuickNotes(manifest.optJSONArray("quickNotes"))
            val trackers = parseTrackers(manifest.optJSONArray("trackers"))
            val reminders = parseReminders(manifest.optJSONArray("reminders"))
            val documents = parseDocuments(manifest.optJSONArray("documents"))
            val secretMediaItems = parseSecretMediaItems(manifest.optJSONArray("secretMediaItems"))

            return VaultBackupBundle(
                logs = logs,
                customFonts = customFonts,
                micSettings = micSettings,
                savedPasswords = savedPasswords,
                quickNotes = quickNotes,
                trackers = trackers,
                reminders = reminders,
                documents = documents,
                skippedMediaCount = skippedMediaIds.size,
                skippedMediaIds = skippedMediaIds,
                secretMediaItems = secretMediaItems
            )
        } catch (_: EOFException) {
            throw IncompleteBackupException("Backup file adhoori hai: corrupted or truncated stream frame.")
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun decryptLegacyEnvelopeBundle(
        rawEnvelope: String,
        passphrase: String,
        vaultMode: VaultMode,
        writeMediaToDisk: Boolean,
        targetImageDir: File,
        targetAudioDir: File
    ): VaultBackupBundle {
        val envelope = try {
            JSONObject(rawEnvelope)
        } catch (_: Exception) {
            throw IncompleteBackupException("Corrupted backup format.")
        }
        val saltStr = envelope.optString("salt")
        val ivStr = envelope.optString("iv")
        val ctStr = envelope.optString("ct")
        if (saltStr.isEmpty() || ivStr.isEmpty() || ctStr.isEmpty()) {
            throw IncompleteBackupException("Invalid backup file.")
        }

        val salt = Base64.decode(saltStr, Base64.DEFAULT)
        val iv = Base64.decode(ivStr, Base64.DEFAULT)
        val ctBytes = Base64.decode(ctStr, Base64.DEFAULT)
        val tagStr = envelope.optString("tag")
        val combined = if (tagStr.isNotEmpty()) {
            val tagBytes = Base64.decode(tagStr, Base64.DEFAULT)
            ByteArray(ctBytes.size + tagBytes.size).also {
                System.arraycopy(ctBytes, 0, it, 0, ctBytes.size)
                System.arraycopy(tagBytes, 0, it, ctBytes.size, tagBytes.size)
            }
        } else {
            ctBytes
        }

        val candidates = buildList {
            add(deriveLegacyEnvelopeAesKey(passphrase, salt, vaultMode))
            if (vaultMode == VaultMode.PRIMARY) {
                add(deriveLegacyRawPrimaryAesKey(passphrase, salt))
            }
        }

        for (candidateKey in candidates) {
            try {
                val plainBytes = decryptGcmFrameData(candidateKey, iv, null, combined)
                val parsed = JSONObject(String(plainBytes, StandardCharsets.UTF_8))
                if (parsed.optString("magic") != "WIKILOG_VAULT_V1") continue
                val logsArr = parsed.optJSONArray("logs") ?: continue

                val savedAudioIds = HashSet<String>()
                val mediaArr = parsed.optJSONArray("mediaArchive")
                if (writeMediaToDisk && mediaArr != null) {
                    for (i in 0 until mediaArr.length()) {
                        val item = mediaArr.optJSONObject(i) ?: continue
                        val id = item.optString("id")
                        val type = item.optString("type")
                        val b64 = item.optString("base64")
                        if (id.isEmpty() || b64.isEmpty()) continue
                        try {
                            val bytes = Base64.decode(b64, Base64.DEFAULT)
                            val isAudio = type == "audio"
                            val outFile = repository.resolveConfinedFile(
                                if (isAudio) targetAudioDir else targetImageDir,
                                id
                            )
                            FileOutputStream(outFile).use { fos ->
                                fos.write(bytes)
                            }
                            if (isAudio) savedAudioIds.add(id)
                        } catch (_: Exception) {
                            // Continue extracting remaining items
                        }
                    }
                }

                return VaultBackupBundle(
                    logs = parseAndCleanLogs(logsArr, savedAudioIds),
                    customFonts = parseCustomFonts(parsed.optJSONArray("customFonts")),
                    micSettings = MicRecordingSettings.fromJson(parsed.optJSONObject("micSettings")),
                    savedPasswords = parseSavedPasswords(parsed.optJSONArray("savedPasswords")),
                    quickNotes = parseQuickNotes(parsed.optJSONArray("quickNotes"))
                )
            } catch (_: InvalidEncryptionKeyException) {
                // Try next key candidate
            } catch (_: Exception) {
                // Try next key candidate
            }
        }
        throw InvalidEncryptionKeyException()
    }

    private fun assembleChunksOnDisk(tempDir: File, safeId: String, totalChunks: Int, finalFile: File) {
        val copyBuf = ByteArray(IO_BUFFER_SIZE)
        BufferedOutputStream(FileOutputStream(finalFile), IO_BUFFER_SIZE).use { out ->
            for (i in 0 until totalChunks) {
                val part = repository.resolveConfinedFile(tempDir, "${safeId}_chunk_$i")
                if (!part.exists()) {
                    throw IncompleteBackupException("Missing chunk $i for media $safeId.")
                }
                FileInputStream(part).use { inp ->
                    while (true) {
                        val r = inp.read(copyBuf)
                        if (r == -1) break
                        out.write(copyBuf, 0, r)
                    }
                }
            }
            out.flush()
        }
    }

    private fun deleteTempChunks(tempDir: File, safeId: String, totalChunks: Int) {
        for (i in 0 until totalChunks) {
            runCatching {
                repository.resolveConfinedFile(tempDir, "${safeId}_chunk_$i").delete()
            }
        }
    }

    private fun parseAndCleanLogs(arr: JSONArray, savedAudioIds: Set<String>): List<DiaryLog> {
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val parsed = DiaryLog.fromJson(obj)
                val cleanedAudio = parsed.audioAttachments.map { att ->
                    if (att.id in savedAudioIds) att.copy(audioUri = null) else att
                }
                add(parsed.copy(audioAttachments = cleanedAudio))
            }
        }
    }

    private fun parseCustomFonts(arr: JSONArray?): List<CustomFontItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(CustomFontItem.fromJson(it)) }
            }
        }
    }

    private fun parseSavedPasswords(arr: JSONArray?): List<SavedPasswordItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(SavedPasswordItem.fromJson(it)) }
            }
        }
    }

    private fun parseQuickNotes(arr: JSONArray?): List<QuickNote> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(QuickNote.fromJson(it)) }
            }
        }
    }

    private fun parseTrackers(arr: JSONArray?): List<RecurringTracker> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(RecurringTracker.fromJson(it)) }
            }
        }
    }

    private fun parseReminders(arr: JSONArray?): List<StandaloneReminder> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(StandaloneReminder.fromJson(it)) }
            }
        }
    }

    private fun parseDocuments(arr: JSONArray?): List<PersonalDocument> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(PersonalDocument.fromJson(it)) }
            }
        }
    }

    private fun parseSecretMediaItems(arr: JSONArray?): List<SecretVaultMediaItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(SecretVaultMediaItem.fromJson(it)) }
            }
        }
    }

    // ==================== SAF Document Helpers ====================

    fun hasSafBackupFile(vaultMode: VaultMode, treeUri: Uri? = repository.getSafTreeUri(vaultMode)): Boolean {
        treeUri ?: return false
        return resolveSafBackupFileUri(appContext.contentResolver, treeUri, vaultMode) != null
    }

    fun getSafBackupFileSize(vaultMode: VaultMode, treeUri: Uri? = repository.getSafTreeUri(vaultMode)): Long {
        treeUri ?: return -1L
        val fileUri = resolveSafBackupFileUri(appContext.contentResolver, treeUri, vaultMode) ?: return -1L
        return queryUriSize(appContext.contentResolver, fileUri)
    }

    fun inspectSafBackup(
        vaultMode: VaultMode,
        treeUri: Uri? = repository.getSafTreeUri(vaultMode)
    ): SafBackupInspectResult {
        treeUri ?: return SafBackupInspectResult(exists = false)
        val resolver = appContext.contentResolver
        val fileUri = resolveSafBackupFileUri(resolver, treeUri, vaultMode)
            ?: return SafBackupInspectResult(exists = false)
        val size = queryUriSize(resolver, fileUri)
        val name = queryDisplayName(resolver, fileUri).orEmpty()
        val probe = ByteArray(16)
        val len = runCatching {
            resolver.openInputStream(fileUri)?.use { inp -> readExactUpTo(inp, probe) } ?: 0
        }.getOrDefault(0)
        if (len <= 0) {
            return SafBackupInspectResult(exists = false)
        }
        return if (isV3Magic(probe, len)) {
            val slotFlags = probe[10].toInt() and 0xFF
            val hasAppSlot = (slotFlags and FLAG_APP_SLOT_ACTIVE) != 0
            val hasUserSlot = (slotFlags and FLAG_USER_SLOT_ACTIVE) != 0
            SafBackupInspectResult(
                exists = true,
                formatVersion = 3,
                requiresCustomKey = !hasAppSlot && hasUserSlot,
                hasAppSlot = hasAppSlot,
                fileSizeBytes = size,
                fileName = name
            )
        } else if (isChunkedStreamMagic(probe, len)) {
            val ver = if (probe[7] == 0x31.toByte()) 1 else 2
            SafBackupInspectResult(
                exists = true,
                formatVersion = ver,
                requiresCustomKey = true,
                hasAppSlot = false,
                fileSizeBytes = size,
                fileName = name
            )
        } else {
            SafBackupInspectResult(
                exists = true,
                formatVersion = 0,
                requiresCustomKey = true,
                hasAppSlot = false,
                fileSizeBytes = size,
                fileName = name
            )
        }
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? {
        return runCatching {
            resolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment
    }

    private fun resolveSafBackupFileUri(
        resolver: ContentResolver,
        treeUri: Uri,
        vaultMode: VaultMode
    ): Uri? {
        val cfg = VaultConfig.forMode(vaultMode)
        val candidates = (listOf(cfg.dbFilename) + cfg.legacyDbFilenames).distinct()
        return try {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val stealthDirDocId = findChildDocumentId(resolver, treeUri, rootDocId, cfg.safFolderName)
            val legacyDirDocId = findChildDocumentId(resolver, treeUri, rootDocId, cfg.legacySafFolderName)
            val searchDirs = listOfNotNull(stealthDirDocId, legacyDirDocId, rootDocId).distinct()
            for (dirId in searchDirs) {
                for (name in candidates) {
                    val fileDocId = findChildDocumentId(resolver, treeUri, dirId, name)
                    if (fileDocId != null) {
                        return DocumentsContract.buildDocumentUriUsingTree(treeUri, fileDocId)
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun findChildDocumentId(
        resolver: ContentResolver,
        treeUri: Uri,
        parentDocId: String,
        targetName: String
    ): String? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val docId = cursor.getString(0)
                val name = cursor.getString(1)
                if (targetName == name) {
                    return docId
                }
            }
        }
        return null
    }

    private fun getOrCreateChildDirectory(
        resolver: ContentResolver,
        treeUri: Uri,
        parentDocId: String,
        folderName: String
    ): String {
        findChildDocumentId(resolver, treeUri, parentDocId, folderName)?.let { return it }
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val created = DocumentsContract.createDocument(
            resolver,
            parentUri,
            DocumentsContract.Document.MIME_TYPE_DIR,
            folderName
        ) ?: throw IOException("Could not create folder $folderName in SAF storage.")
        return DocumentsContract.getDocumentId(created)
    }

    private fun ensureNomediaInSafFolder(
        resolver: ContentResolver,
        treeUri: Uri,
        folderDocId: String
    ) {
        if (findChildDocumentId(resolver, treeUri, folderDocId, ".nomedia") != null) return
        val folderUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, folderDocId)
        runCatching {
            val nomediaUri = DocumentsContract.createDocument(
                resolver,
                folderUri,
                "application/octet-stream",
                ".nomedia"
            )
            nomediaUri?.let { uri ->
                resolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(ByteArray(0))
                }
            }
        }
    }

    private fun deriveFastVoiceKeyAndTag(vaultMode: VaultMode, passphrase: String): Pair<ByteArray, ByteArray> {
        val clean = passphrase.trim()
        val secretInput = if (clean.isNotEmpty()) {
            "LKVN01_USER:${vaultMode.name}:$clean"
        } else {
            "LKVN01_APP:${vaultMode.name}:$APP_ENVELOPE_PEPPER"
        }
        val digest = MessageDigest.getInstance("SHA-256")
        val keyBytes = digest.digest(secretInput.toByteArray(StandardCharsets.UTF_8))
        digest.reset()
        digest.update("LKVN01_TAG_V1".toByteArray(StandardCharsets.US_ASCII))
        digest.update(keyBytes)
        val keyTag = digest.digest().copyOf(16)
        return keyBytes to keyTag
    }

    private fun voiceBackupBaseName(fileId: String): String {
        val safe = repository.sanitizeFileId(fileId)
        val knownExts = listOf("m4a", "mp3", "aac", "wav", "ogg", "3gp", VOICE_ENCRYPTED_EXT)
        for (ext in knownExts) {
            if (safe.endsWith(".$ext", ignoreCase = true) && safe.length > ext.length + 1) {
                return safe.dropLast(ext.length + 1)
            }
        }
        return safe
    }

    private fun readVoiceHeaderTagIfEncrypted(resolver: ContentResolver, uri: Uri): ByteArray? {
        return runCatching {
            resolver.openInputStream(uri)?.use { inp ->
                val header = ByteArray(VOICE_HEADER_SIZE)
                val readLen = readExactUpTo(inp, header)
                if (readLen < VOICE_HEADER_SIZE) return@runCatching null
                for (i in VOICE_MAGIC.indices) {
                    if (header[i] != VOICE_MAGIC[i]) return@runCatching null
                }
                header.copyOfRange(22, VOICE_HEADER_SIZE)
            }
        }.getOrNull()
    }

    private fun writeEncryptedVoiceStreamToSaf(
        localFile: File,
        destOut: OutputStream,
        keyBytes: ByteArray,
        keyTag: ByteArray,
        copyBuf: ByteArray,
        cipherBuf: ByteArray
    ) {
        val iv = ByteArray(16).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/CTR/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(iv))
        }
        BufferedInputStream(FileInputStream(localFile), IO_BUFFER_SIZE).use { bin ->
            BufferedOutputStream(destOut, IO_BUFFER_SIZE).use { bout ->
                bout.write(VOICE_MAGIC)
                bout.write(iv)
                bout.write(keyTag)
                while (true) {
                    val r = bin.read(copyBuf)
                    if (r == -1) break
                    val encLen = cipher.update(copyBuf, 0, r, cipherBuf, 0)
                    if (encLen > 0) {
                        bout.write(cipherBuf, 0, encLen)
                    }
                }
                val finalBytes = cipher.doFinal()
                if (finalBytes != null && finalBytes.isNotEmpty()) {
                    bout.write(finalBytes)
                }
                bout.flush()
            }
        }
    }

    private fun syncEncryptedQuickVoiceNotesToSaf(
        resolver: ContentResolver,
        treeUri: Uri,
        backupDirDocId: String,
        quickNotes: List<QuickNote>,
        passphrase: String,
        vaultMode: VaultMode
    ) {
        runCatching {
            val voiceNotes = quickNotes.filter { it.isVoiceNote }
            val existingVoiceDirId = findChildDocumentId(
                resolver,
                treeUri,
                backupDirDocId,
                NativeVaultRepository.VOICE_AUDIO_SAF_SUBFOLDER
            )
            if (voiceNotes.isEmpty() && existingVoiceDirId == null) return

            val voiceDirDocId = existingVoiceDirId ?: getOrCreateChildDirectory(
                resolver = resolver,
                treeUri = treeUri,
                parentDocId = backupDirDocId,
                folderName = NativeVaultRepository.VOICE_AUDIO_SAF_SUBFOLDER
            )
            ensureNomediaInSafFolder(resolver, treeUri, voiceDirDocId)

            val existingChildren = HashMap<String, Pair<String, Long>>()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, voiceDirDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_SIZE
            )
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val size = if (!cursor.isNull(2)) cursor.getLong(2) else -1L
                    existingChildren[name] = docId to size
                }
            }

            val (keyBytes, keyTag) = deriveFastVoiceKeyAndTag(vaultMode, passphrase)
            try {
                val desiredFilenames = HashSet<String>()
                val voiceDirUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, voiceDirDocId)
                val copyBuf = ByteArray(IO_BUFFER_SIZE)
                val cipherBuf = ByteArray(IO_BUFFER_SIZE)

                for (note in voiceNotes) {
                    val fileId = note.audioFileId ?: continue
                    val localFile = repository.resolveQuickVoiceAudioFile(fileId, note.audioFormat) ?: continue
                    if (!localFile.exists() || localFile.length() <= 0L) continue
                    val targetName = "${voiceBackupBaseName(fileId)}.$VOICE_ENCRYPTED_EXT"
                    desiredFilenames.add(targetName)

                    val expectedEncryptedSize = VOICE_HEADER_SIZE.toLong() + localFile.length()
                    val existingEntry = existingChildren[targetName]
                    if (existingEntry != null && existingEntry.second == expectedEncryptedSize) {
                        val existingUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, existingEntry.first)
                        val existingTag = readVoiceHeaderTagIfEncrypted(resolver, existingUri)
                        if (existingTag != null && Arrays.equals(existingTag, keyTag)) {
                            continue
                        }
                    }

                    if (existingEntry != null) {
                        runCatching {
                            DocumentsContract.deleteDocument(
                                resolver,
                                DocumentsContract.buildDocumentUriUsingTree(treeUri, existingEntry.first)
                            )
                        }
                    }

                    val destUri = DocumentsContract.createDocument(
                        resolver,
                        voiceDirUri,
                        "application/octet-stream",
                        targetName
                    ) ?: continue
                    val out = resolver.openOutputStream(destUri, "wt")
                    if (out == null) {
                        runCatching { DocumentsContract.deleteDocument(resolver, destUri) }
                        continue
                    }
                    try {
                        writeEncryptedVoiceStreamToSaf(
                            localFile = localFile,
                            destOut = out,
                            keyBytes = keyBytes,
                            keyTag = keyTag,
                            copyBuf = copyBuf,
                            cipherBuf = cipherBuf
                        )
                    } catch (_: Exception) {
                        runCatching { DocumentsContract.deleteDocument(resolver, destUri) }
                    }
                }

                // Prune deleted notes and any legacy plain .m4a files from .lk_store/voice_notes/
                for ((name, info) in existingChildren) {
                    if (name == ".nomedia" || name in desiredFilenames) continue
                    runCatching {
                        DocumentsContract.deleteDocument(
                            resolver,
                            DocumentsContract.buildDocumentUriUsingTree(treeUri, info.first)
                        )
                    }
                }
            } finally {
                Arrays.fill(keyBytes, 0.toByte())
            }
        }
    }

    private fun rekeyQuickVoiceNotesInSaf(
        resolver: ContentResolver,
        treeUri: Uri,
        vaultMode: VaultMode,
        oldPassphrase: String,
        newPassphrase: String
    ) {
        runCatching {
            val cfg = VaultConfig.forMode(vaultMode)
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val backupDirDocId = findChildDocumentId(resolver, treeUri, rootDocId, cfg.safFolderName) ?: return
            val voiceDirDocId = findChildDocumentId(
                resolver,
                treeUri,
                backupDirDocId,
                NativeVaultRepository.VOICE_AUDIO_SAF_SUBFOLDER
            ) ?: return
            val voiceDirUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, voiceDirDocId)

            val existingFiles = ArrayList<Pair<String, String>>()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, voiceDirDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val mime = cursor.getString(2).orEmpty()
                    if (name == ".nomedia" ||
                        name.endsWith(".tmp") ||
                        name.endsWith(".bak") ||
                        mime == DocumentsContract.Document.MIME_TYPE_DIR
                    ) {
                        continue
                    }
                    existingFiles.add(docId to name)
                }
            }
            if (existingFiles.isEmpty()) return

            val (newKeyBytes, newKeyTag) = deriveFastVoiceKeyAndTag(vaultMode, newPassphrase)
            val oldKeyPair = if (oldPassphrase.trim().isNotEmpty()) {
                deriveFastVoiceKeyAndTag(vaultMode, oldPassphrase)
            } else {
                null
            }
            val appKeyPair = deriveFastVoiceKeyAndTag(vaultMode, "")

            try {
                val readBuf = ByteArray(IO_BUFFER_SIZE)
                val decBuf = ByteArray(IO_BUFFER_SIZE)
                val encBuf = ByteArray(IO_BUFFER_SIZE)

                for ((docId, name) in existingFiles) {
                    val srcUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    val targetName = "${voiceBackupBaseName(name)}.$VOICE_ENCRYPTED_EXT"
                    val tmpName = "$targetName.tmp"
                    findChildDocumentId(resolver, treeUri, voiceDirDocId, tmpName)?.let { staleId ->
                        runCatching {
                            DocumentsContract.deleteDocument(
                                resolver,
                                DocumentsContract.buildDocumentUriUsingTree(treeUri, staleId)
                            )
                        }
                    }

                    val existingTag = readVoiceHeaderTagIfEncrypted(resolver, srcUri)
                    if (existingTag != null && Arrays.equals(existingTag, newKeyTag)) {
                        continue
                    }

                    val matchingLocal = repository.resolveQuickVoiceAudioFile(voiceBackupBaseName(name))
                    if (matchingLocal != null && matchingLocal.exists() && matchingLocal.length() > 0L) {
                        val tmpUri = DocumentsContract.createDocument(
                            resolver,
                            voiceDirUri,
                            "application/octet-stream",
                            tmpName
                        ) ?: continue
                        try {
                            val out = resolver.openOutputStream(tmpUri, "wt")
                                ?: throw IOException("Unable to open temp voice backup output.")
                            writeEncryptedVoiceStreamToSaf(
                                localFile = matchingLocal,
                                destOut = out,
                                keyBytes = newKeyBytes,
                                keyTag = newKeyTag,
                                copyBuf = readBuf,
                                cipherBuf = encBuf
                            )
                            swapRekeyedTempIntoSaf(
                                resolver = resolver,
                                treeUri = treeUri,
                                backupDirDocId = voiceDirDocId,
                                sourceFileUri = srcUri,
                                tmpUri = tmpUri,
                                targetFilename = targetName
                            )
                        } catch (_: Exception) {
                            runCatching { DocumentsContract.deleteDocument(resolver, tmpUri) }
                        }
                        continue
                    }

                    // Fallback when local file isn't on disk: stream re-encrypt directly on SAF
                    val tmpUri = DocumentsContract.createDocument(
                        resolver,
                        voiceDirUri,
                        "application/octet-stream",
                        tmpName
                    ) ?: continue
                    try {
                        val rawIn = resolver.openInputStream(srcUri)
                            ?: throw IOException("Unable to open source voice backup.")
                        rawIn.use { stream ->
                            val pushback = PushbackInputStream(BufferedInputStream(stream, IO_BUFFER_SIZE), VOICE_HEADER_SIZE + 8)
                            val probe = ByteArray(VOICE_HEADER_SIZE)
                            val probeLen = readExactUpTo(pushback, probe)
                            val isHeaderPresent = probeLen == VOICE_HEADER_SIZE &&
                                VOICE_MAGIC.indices.all { probe[it] == VOICE_MAGIC[it] }

                            var decryptCipher: Cipher? = null
                            if (isHeaderPresent) {
                                val srcIv = probe.copyOfRange(6, 22)
                                val srcTag = probe.copyOfRange(22, VOICE_HEADER_SIZE)
                                val srcKeyBytes = when {
                                    oldKeyPair != null && Arrays.equals(srcTag, oldKeyPair.second) -> oldKeyPair.first
                                    Arrays.equals(srcTag, appKeyPair.second) -> appKeyPair.first
                                    else -> throw InvalidEncryptionKeyException("Key mismatch for $name")
                                }
                                decryptCipher = Cipher.getInstance("AES/CTR/NoPadding").apply {
                                    init(Cipher.DECRYPT_MODE, SecretKeySpec(srcKeyBytes, "AES"), IvParameterSpec(srcIv))
                                }
                            } else if (probeLen > 0) {
                                pushback.unread(probe, 0, probeLen)
                            }

                            val newIv = ByteArray(16).also { secureRandom.nextBytes(it) }
                            val encryptCipher = Cipher.getInstance("AES/CTR/NoPadding").apply {
                                init(Cipher.ENCRYPT_MODE, SecretKeySpec(newKeyBytes, "AES"), IvParameterSpec(newIv))
                            }
                            val rawOut = resolver.openOutputStream(tmpUri, "wt")
                                ?: throw IOException("Unable to open rekey temp output.")
                            BufferedOutputStream(rawOut, IO_BUFFER_SIZE).use { bout ->
                                bout.write(VOICE_MAGIC)
                                bout.write(newIv)
                                bout.write(newKeyTag)
                                while (true) {
                                    val r = pushback.read(readBuf)
                                    if (r == -1) break
                                    if (decryptCipher != null) {
                                        val decLen = decryptCipher.update(readBuf, 0, r, decBuf, 0)
                                        if (decLen > 0) {
                                            val encLen = encryptCipher.update(decBuf, 0, decLen, encBuf, 0)
                                            if (encLen > 0) bout.write(encBuf, 0, encLen)
                                        }
                                    } else {
                                        val encLen = encryptCipher.update(readBuf, 0, r, encBuf, 0)
                                        if (encLen > 0) bout.write(encBuf, 0, encLen)
                                    }
                                }
                                decryptCipher?.doFinal()?.let { decTail ->
                                    if (decTail.isNotEmpty()) {
                                        val encTail = encryptCipher.update(decTail)
                                        if (encTail != null && encTail.isNotEmpty()) bout.write(encTail)
                                    }
                                }
                                encryptCipher.doFinal()?.let { tail ->
                                    if (tail.isNotEmpty()) bout.write(tail)
                                }
                                bout.flush()
                            }
                        }
                        swapRekeyedTempIntoSaf(
                            resolver = resolver,
                            treeUri = treeUri,
                            backupDirDocId = voiceDirDocId,
                            sourceFileUri = srcUri,
                            tmpUri = tmpUri,
                            targetFilename = targetName
                        )
                    } catch (_: Exception) {
                        runCatching { DocumentsContract.deleteDocument(resolver, tmpUri) }
                    }
                }
            } finally {
                Arrays.fill(newKeyBytes, 0.toByte())
                oldKeyPair?.let { Arrays.fill(it.first, 0.toByte()) }
                Arrays.fill(appKeyPair.first, 0.toByte())
            }
        }
    }

    private fun restoreQuickVoiceNotesFromSaf(
        resolver: ContentResolver,
        treeUri: Uri,
        vaultMode: VaultMode,
        quickNotes: List<QuickNote>,
        passphrase: String
    ) {
        runCatching {
            val voiceNotes = quickNotes.filter { it.isVoiceNote }
            if (voiceNotes.isEmpty()) return

            val cfg = VaultConfig.forMode(vaultMode)
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val backupDirDocId = findChildDocumentId(resolver, treeUri, rootDocId, cfg.safFolderName)
                ?: findChildDocumentId(resolver, treeUri, rootDocId, cfg.legacySafFolderName)
                ?: return
            val voiceDirDocId = findChildDocumentId(
                resolver,
                treeUri,
                backupDirDocId,
                NativeVaultRepository.VOICE_AUDIO_SAF_SUBFOLDER
            )
            val searchDirs = listOfNotNull(voiceDirDocId, backupDirDocId)

            val userKeyPair = if (passphrase.trim().isNotEmpty()) {
                deriveFastVoiceKeyAndTag(vaultMode, passphrase)
            } else {
                null
            }
            val appKeyPair = deriveFastVoiceKeyAndTag(vaultMode, "")

            try {
                val copyBuf = ByteArray(IO_BUFFER_SIZE)
                val decBuf = ByteArray(IO_BUFFER_SIZE)

                for (note in voiceNotes) {
                    val fileId = note.audioFileId ?: continue
                    val existingLocal = repository.resolveQuickVoiceAudioFile(fileId, note.audioFormat)
                    if (existingLocal != null && existingLocal.exists() && existingLocal.length() > 0L) {
                        continue
                    }

                    val safeId = repository.sanitizeFileId(fileId)
                    val baseId = voiceBackupBaseName(fileId)
                    val cleanFmt = note.audioFormat.lowercase().trim().removePrefix(".").ifBlank { "m4a" }
                    val candidateNames = listOf(
                        "$baseId.$VOICE_ENCRYPTED_EXT",
                        safeId,
                        if (safeId.endsWith(".$cleanFmt", ignoreCase = true)) safeId else "$safeId.$cleanFmt",
                        "$safeId.m4a"
                    ).distinct()

                    var matchedUri: Uri? = null
                    for (dirId in searchDirs) {
                        for (candidate in candidateNames) {
                            val docId = findChildDocumentId(resolver, treeUri, dirId, candidate)
                            if (docId != null) {
                                matchedUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                                break
                            }
                        }
                        if (matchedUri != null) break
                    }

                    val srcUri = matchedUri ?: continue
                    val localDest = repository.createQuickVoiceAudioFile(fileId, cleanFmt)
                    val inp = resolver.openInputStream(srcUri) ?: continue
                    try {
                        inp.use { stream ->
                            val pushback = PushbackInputStream(BufferedInputStream(stream, IO_BUFFER_SIZE), VOICE_HEADER_SIZE + 8)
                            val probe = ByteArray(VOICE_HEADER_SIZE)
                            val probeLen = readExactUpTo(pushback, probe)
                            val isEncryptedHeader = probeLen == VOICE_HEADER_SIZE &&
                                VOICE_MAGIC.indices.all { probe[it] == VOICE_MAGIC[it] }

                            if (isEncryptedHeader) {
                                val iv = probe.copyOfRange(6, 22)
                                val fileTag = probe.copyOfRange(22, VOICE_HEADER_SIZE)
                                val keyBytes = when {
                                    userKeyPair != null && Arrays.equals(fileTag, userKeyPair.second) -> userKeyPair.first
                                    Arrays.equals(fileTag, appKeyPair.second) -> appKeyPair.first
                                    else -> throw InvalidEncryptionKeyException("Unable to unlock voice note backup.")
                                }
                                val cipher = Cipher.getInstance("AES/CTR/NoPadding").apply {
                                    init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(iv))
                                }
                                BufferedOutputStream(FileOutputStream(localDest), IO_BUFFER_SIZE).use { fos ->
                                    while (true) {
                                        val r = pushback.read(copyBuf)
                                        if (r == -1) break
                                        val decLen = cipher.update(copyBuf, 0, r, decBuf, 0)
                                        if (decLen > 0) {
                                            fos.write(decBuf, 0, decLen)
                                        }
                                    }
                                    val finalBytes = cipher.doFinal()
                                    if (finalBytes != null && finalBytes.isNotEmpty()) {
                                        fos.write(finalBytes)
                                    }
                                    fos.flush()
                                }
                            } else {
                                if (probeLen > 0) {
                                    pushback.unread(probe, 0, probeLen)
                                }
                                BufferedOutputStream(FileOutputStream(localDest), IO_BUFFER_SIZE).use { fos ->
                                    while (true) {
                                        val r = pushback.read(copyBuf)
                                        if (r == -1) break
                                        fos.write(copyBuf, 0, r)
                                    }
                                    fos.flush()
                                }
                            }
                        }
                    } catch (_: Exception) {
                        runCatching { localDest.delete() }
                    }
                }
            } finally {
                userKeyPair?.let { Arrays.fill(it.first, 0.toByte()) }
                Arrays.fill(appKeyPair.first, 0.toByte())
            }
        }
    }

    private fun queryUriSize(resolver: ContentResolver, uri: Uri): Long {
        runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length > 0L) return afd.length
            }
        }
        runCatching {
            resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                if (pfd.statSize > 0L) return pfd.statSize
            }
        }
        runCatching {
            resolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) {
                    val s = c.getLong(0)
                    if (s > 0L) return s
                }
            }
        }
        return -1L
    }

    companion object {
        const val DEFAULT_CHUNK_SIZE: Int = 1_572_864 // 1.5 MB exact match with chunkedVaultStream.ts
        private const val IO_BUFFER_SIZE: Int = 65_536
        private const val MAX_HEADER_STR_BYTES: Int = 4096
        private const val MAX_FRAME_CIPHER_BYTES: Int = 32 * 1024 * 1024

        private const val VOICE_ENCRYPTED_EXT: String = "lkvn"
        private const val VOICE_HEADER_SIZE: Int = 38 // 6 magic + 16 IV + 16 keyTag
        private val VOICE_MAGIC = "LKVN01".toByteArray(StandardCharsets.US_ASCII)

        private const val HEADER_V3_SIZE: Int = 256
        private const val FLAG_APP_SLOT_ACTIVE: Int = 0x01
        private const val FLAG_USER_SLOT_ACTIVE: Int = 0x02
        private const val DOMAIN_ID_PRIMARY: Byte = 0x01
        private const val DOMAIN_ID_DECOY: Byte = 0x02
        private const val APP_ENVELOPE_KDF_ITERATIONS: Int = 60_000
        private const val APP_ENVELOPE_PEPPER: String = "LK_HYBRID_ENVELOPE_SEAL_9E4B7A2F1C"

        private const val RECORD_TYPE_MANIFEST: Byte = 0x01
        private const val RECORD_TYPE_MEDIA_CHUNK: Byte = 0x02
        private val RECORD_TYPE_EOF: Byte = 0xFF.toByte()

        private val MAGIC_V1 = "LKSTRM01".toByteArray(StandardCharsets.US_ASCII)
        private val MAGIC_V2 = "LKSTRM02".toByteArray(StandardCharsets.US_ASCII)
        private val MAGIC_V3 = "LKSTRM03".toByteArray(StandardCharsets.US_ASCII)

        fun isV3Magic(bytes: ByteArray, length: Int = bytes.size): Boolean {
            if (length < 8 || bytes.size < 8) return false
            for (i in 0 until 8) {
                if (bytes[i] != MAGIC_V3[i]) return false
            }
            return true
        }

        fun isChunkedStreamMagic(bytes: ByteArray, length: Int = bytes.size): Boolean {
            if (length < 8 || bytes.size < 8) return false
            var matchV1 = true
            var matchV2 = true
            var matchV3 = true
            for (i in 0 until 8) {
                if (bytes[i] != MAGIC_V1[i]) matchV1 = false
                if (bytes[i] != MAGIC_V2[i]) matchV2 = false
                if (bytes[i] != MAGIC_V3[i]) matchV3 = false
            }
            return matchV1 || matchV2 || matchV3
        }
    }
}
