package com.likkho.diary.nativeapp.data

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.webkit.MimeTypeMap
import com.likkho.diary.nativeapp.model.DiaryLog
import com.likkho.diary.nativeapp.model.CustomFontItem
import com.likkho.diary.nativeapp.model.EncryptedVaultMetadata
import com.likkho.diary.nativeapp.model.MicRecordingSettings
import com.likkho.diary.nativeapp.model.PersonalDocument
import com.likkho.diary.nativeapp.model.QuickNote
import com.likkho.diary.nativeapp.model.RecurringTracker
import com.likkho.diary.nativeapp.model.SavedPasswordItem
import com.likkho.diary.nativeapp.model.SecretMediaType
import com.likkho.diary.nativeapp.model.SecretVaultMediaItem
import com.likkho.diary.nativeapp.model.StandaloneReminder
import com.likkho.diary.nativeapp.model.TodoItem
import com.likkho.diary.nativeapp.model.TrackerDayEntry
import com.likkho.diary.nativeapp.model.VaultConfig
import com.likkho.diary.nativeapp.model.VaultMode
import com.likkho.diary.nativeapp.ui.theme.AppDateTimeFont
import com.likkho.diary.nativeapp.ui.theme.AppThemeMode
import com.likkho.diary.nativeapp.ui.theme.resolveLikkhoPalette
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Calendar
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class PasscodeGuardState(
    val failedAttempts: Int = 0,
    val cooldownUntilMs: Long = 0L
)

data class PasscodeFailureResult(
    val failedAttempts: Int,
    val cooldownSeconds: Int,
    val cooldownUntilMs: Long
)

data class ImportedDocumentFile(
    val fileId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long
)

enum class SafLinkStatus {
    NOT_SELECTED,
    LINKED,
    PERMISSION_REVOKED
}

data class SafFolderLinkState(
    val status: SafLinkStatus,
    val treeUri: Uri?,
    val displayName: String,
    val isSharedFromPrimary: Boolean = false,
    val lastError: String? = null
)

enum class AutoBackupFrequency(
    val hours: Int,
    val displayLabel: String,
    val badgeLabel: String
) {
    EVERY_6_HOURS(6, "Every 6 hours", "6H"),
    EVERY_12_HOURS(12, "Every 12 hours", "12H"),
    DAILY(24, "Daily (Every 24 hours)", "DAILY"),
    EVERY_3_DAYS(72, "Every 3 days", "3 DAYS"),
    WEEKLY(168, "Weekly (Every 7 days)", "WEEKLY");

    companion object {
        fun fromHours(hours: Int): AutoBackupFrequency {
            return entries.firstOrNull { it.hours == hours } ?: DAILY
        }
    }
}

data class AutoBackupState(
    val enabled: Boolean = false,
    val frequency: AutoBackupFrequency = AutoBackupFrequency.DAILY,
    val lastRunAtMs: Long = 0L,
    val lastStatus: String = "",
    val lastWasError: Boolean = false,
    val hasAuthorizedPersonalKey: Boolean = false
)

data class VoiceAudioStorageStats(
    val localFileCount: Int = 0,
    val localTotalBytes: Long = 0L,
    val backupFolderLinked: Boolean = false,
    val backupFolderName: String = "",
    val backupFileCount: Int = 0,
    val backupTotalBytes: Long = 0L,
    val backupError: String? = null
) {
    val combinedTotalBytes: Long
        get() = localTotalBytes + backupTotalBytes
}

/**
 * Isolated Dual-Vault Local Repository (Primary vs Covert Decoy Vault)
 *
 * Security & Storage Guarantees:
 * - Zero cross-vault leakage: `likkho_vaults/primary/` vs `likkho_vaults/decoy/`.
 * - All sensitive vault JSON files & security config are encrypted at rest using an
 *   AndroidKeyStore AES-256-GCM key (`likkho_native_vault_master_v1`).
 * - App Passcodes (Primary & Decoy) are stored strictly as salted PBKDF2-HMAC-SHA256
 *   hashes verified via constant-time `MessageDigest.isEqual`.
 * - Atomic file writes (`.tmp` -> rename) prevent partial corruption on crash.
 * - Strict path-confinement helper for `likkho_media/` and `likkho_audio/`.
 */
class NativeVaultRepository(context: Context) {

    private val appContext: Context = context.applicationContext
    private val safPrefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureRandom = SecureRandom()
    private val securityLock = Any()

    @Volatile
    private var cachedSecurityJson: JSONObject? = null

    val mediaImagesDir: File
        get() = File(appContext.filesDir, MEDIA_IMAGES_DIR).apply { if (!exists()) mkdirs() }

    val mediaAudioDir: File
        get() = File(appContext.filesDir, MEDIA_AUDIO_DIR).apply { if (!exists()) mkdirs() }

    val mediaDocsDir: File
        get() = File(appContext.filesDir, MEDIA_DOCS_DIR).apply {
            if (!exists()) mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) {
                runCatching { nomedia.createNewFile() }
            }
        }

    val quickVoiceNotesDir: File
        get() = File(appContext.filesDir, QUICK_VOICE_NOTES_DIR).apply {
            if (!exists()) mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) {
                runCatching { nomedia.createNewFile() }
            }
        }

    val previewCacheDir: File
        get() = File(appContext.cacheDir, PREVIEW_CACHE_DIR).apply { if (!exists()) mkdirs() }

    fun vaultDir(mode: VaultMode): File {
        val cfg = VaultConfig.forMode(mode)
        return File(appContext.filesDir, "$VAULTS_ROOT_DIR/${cfg.internalFolderName}").apply {
            if (!exists()) mkdirs()
        }
    }

    // ==================== Path-Confined Media Resolution ====================

    fun normalizeMediaId(rawRef: String): String {
        val trimmed = rawRef.trim()
        return when {
            trimmed.startsWith(ASSET_MEDIA_PREFIX) -> trimmed.removePrefix(ASSET_MEDIA_PREFIX)
            trimmed.startsWith(ASSET_AUDIO_PREFIX) -> trimmed.removePrefix(ASSET_AUDIO_PREFIX)
            else -> trimmed
        }
    }

    fun sanitizeFileId(rawId: String): String {
        val normalized = normalizeMediaId(rawId)
        val cleaned = normalized.replace(SAFE_ID_REGEX, "_").trim('.')
        require(cleaned.isNotEmpty() && cleaned != "." && cleaned != "..") {
            "Invalid media identifier"
        }
        return cleaned.take(180)
    }

    fun resolveConfinedFile(baseDir: File, filename: String): File {
        if (!baseDir.exists()) baseDir.mkdirs()
        val safeName = sanitizeFileId(filename)
        val candidate = File(baseDir, safeName)
        val baseCanonical = baseDir.canonicalPath
        val targetCanonical = candidate.canonicalPath
        if (!targetCanonical.startsWith(baseCanonical + File.separator)) {
            throw SecurityException("Path traversal blocked for media file: $filename")
        }
        return candidate
    }

    fun resolveExistingImageFile(id: String): File? {
        return try {
            val safeName = sanitizeFileId(id)
            val direct = resolveConfinedFile(mediaImagesDir, safeName)
            if (direct.exists() && direct.isFile && direct.length() > 0L) return direct
            for (ext in IMAGE_EXTENSIONS) {
                val withExt = resolveConfinedFile(mediaImagesDir, "$safeName.$ext")
                if (withExt.exists() && withExt.isFile && withExt.length() > 0L) return withExt
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun resolveExistingAudioFile(id: String, preferredFormat: String? = null): File? {
        return try {
            val safeName = sanitizeFileId(id)
            val direct = resolveConfinedFile(mediaAudioDir, safeName)
            if (direct.exists() && direct.isFile && direct.length() > 0L) return direct

            if (!preferredFormat.isNullOrBlank()) {
                val cleanFmt = preferredFormat.lowercase().trim().removePrefix(".")
                val byFmt = resolveConfinedFile(mediaAudioDir, "$safeName.$cleanFmt")
                if (byFmt.exists() && byFmt.isFile && byFmt.length() > 0L) return byFmt
            }
            for (ext in AUDIO_EXTENSIONS) {
                val withExt = resolveConfinedFile(mediaAudioDir, "$safeName.$ext")
                if (withExt.exists() && withExt.isFile && withExt.length() > 0L) return withExt
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun createQuickVoiceAudioFile(fileId: String, format: String = "m4a"): File {
        val cleanFmt = format.lowercase().trim().removePrefix(".").ifBlank { "m4a" }
        val safeName = sanitizeFileId(fileId)
        val finalName = if (safeName.endsWith(".$cleanFmt", ignoreCase = true)) {
            safeName
        } else {
            "$safeName.$cleanFmt"
        }
        return resolveConfinedFile(quickVoiceNotesDir, finalName)
    }

    fun resolveQuickVoiceAudioFile(fileId: String?, preferredFormat: String? = "m4a"): File? {
        if (fileId.isNullOrBlank()) return null
        return try {
            val safeName = sanitizeFileId(fileId)
            val direct = resolveConfinedFile(quickVoiceNotesDir, safeName)
            if (direct.exists() && direct.isFile && direct.length() > 0L) return direct

            if (!preferredFormat.isNullOrBlank()) {
                val cleanFmt = preferredFormat.lowercase().trim().removePrefix(".")
                val byFmt = resolveConfinedFile(quickVoiceNotesDir, "$safeName.$cleanFmt")
                if (byFmt.exists() && byFmt.isFile && byFmt.length() > 0L) return byFmt
            }
            for (ext in AUDIO_EXTENSIONS) {
                val withExt = resolveConfinedFile(quickVoiceNotesDir, "$safeName.$ext")
                if (withExt.exists() && withExt.isFile && withExt.length() > 0L) return withExt
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun deleteQuickVoiceAudioFile(fileId: String?, preferredFormat: String? = "m4a"): Boolean {
        val target = resolveQuickVoiceAudioFile(fileId, preferredFormat) ?: return false
        return runCatching { target.delete() }.getOrDefault(false)
    }

    fun computeVoiceAudioStorageStats(mode: VaultMode = VaultMode.PRIMARY): VoiceAudioStorageStats {
        var localCount = 0
        var localBytes = 0L
        runCatching {
            quickVoiceNotesDir.listFiles()?.forEach { file ->
                if (file.isFile && file.name != ".nomedia" && !file.name.endsWith(".tmp")) {
                    localCount++
                    localBytes += file.length().coerceAtLeast(0L)
                }
            }
        }

        val safState = getSafFolderLinkState(mode)
        val treeUri = safState.treeUri
        if (treeUri == null) {
            return VoiceAudioStorageStats(
                localFileCount = localCount,
                localTotalBytes = localBytes,
                backupFolderLinked = false,
                backupFolderName = safState.displayName,
                backupError = if (safState.status == SafLinkStatus.PERMISSION_REVOKED) {
                    "Backup folder permission revoked"
                } else {
                    null
                }
            )
        }

        var backupCount = 0
        var backupBytes = 0L
        var backupErr: String? = null
        try {
            val cfg = VaultConfig.forMode(mode)
            val resolver = appContext.contentResolver
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val safFolderId = findSafChildDocId(resolver, treeUri, rootDocId, cfg.safFolderName)
            if (safFolderId != null) {
                val voiceDirId = findSafChildDocId(resolver, treeUri, safFolderId, VOICE_AUDIO_SAF_SUBFOLDER)
                if (voiceDirId != null) {
                    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, voiceDirId)
                    val projection = arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                        DocumentsContract.Document.COLUMN_SIZE
                    )
                    resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                        while (cursor.moveToNext()) {
                            val name = cursor.getString(1).orEmpty()
                            val mime = cursor.getString(2).orEmpty()
                            if (name.isBlank() ||
                                name == ".nomedia" ||
                                name.endsWith(".tmp") ||
                                mime == DocumentsContract.Document.MIME_TYPE_DIR
                            ) {
                                continue
                            }
                            var size = if (!cursor.isNull(3)) cursor.getLong(3) else 0L
                            if (size <= 0L) {
                                val docId = cursor.getString(0)
                                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                                runCatching {
                                    resolver.openAssetFileDescriptor(docUri, "r")?.use { afd ->
                                        if (afd.length > 0L) size = afd.length
                                    }
                                }
                            }
                            backupCount++
                            backupBytes += size.coerceAtLeast(0L)
                        }
                    }
                }
            }
        } catch (err: Exception) {
            backupErr = err.message ?: "Unable to read backup storage"
        }

        return VoiceAudioStorageStats(
            localFileCount = localCount,
            localTotalBytes = localBytes,
            backupFolderLinked = true,
            backupFolderName = "${safState.displayName.ifEmpty { "Selected Folder" }}/${VaultConfig.forMode(mode).safFolderName}",
            backupFileCount = backupCount,
            backupTotalBytes = backupBytes,
            backupError = backupErr
        )
    }

    private fun findSafChildDocId(
        resolver: android.content.ContentResolver,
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
                if (targetName == cursor.getString(1)) {
                    return cursor.getString(0)
                }
            }
        }
        return null
    }

    fun resolveExistingDocumentFile(id: String): File? {
        return try {
            val safeName = sanitizeFileId(id)
            val direct = resolveConfinedFile(mediaDocsDir, safeName)
            if (direct.exists() && direct.isFile && direct.length() > 0L) return direct
            for (ext in DOCUMENT_EXTENSIONS) {
                val withExt = resolveConfinedFile(mediaDocsDir, "$safeName.$ext")
                if (withExt.exists() && withExt.isFile && withExt.length() > 0L) return withExt
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun importDocumentFromUri(uri: Uri): ImportedDocumentFile? {
        return try {
            val resolver = appContext.contentResolver
            var displayName = ""
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    displayName = c.getString(0) ?: ""
                }
            }
            val mime = resolver.getType(uri)?.lowercase()?.trim()
                ?: MimeTypeMap.getFileExtensionFromUrl(displayName)
                    ?.lowercase()
                    ?.let { MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }
                ?: "application/octet-stream"

            val rawExt = displayName.substringAfterLast('.', "").lowercase()
                .takeIf { it.matches(Regex("[a-z0-9]{1,8}")) }
                ?: when {
                    mime == "application/pdf" -> "pdf"
                    mime == "image/png" -> "png"
                    mime == "image/webp" -> "webp"
                    mime.startsWith("image/") -> "jpg"
                    else -> "bin"
                }

            val fileId = "${DOCUMENT_ID_PREFIX}${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}.$rawExt"
            val destFile = resolveConfinedFile(mediaDocsDir, fileId)
            var totalBytes = 0L
            val input = resolver.openInputStream(uri) ?: return null
            BufferedInputStream(input, 32_768).use { bin ->
                BufferedOutputStream(FileOutputStream(destFile), 32_768).use { bout ->
                    val buf = ByteArray(32_768)
                    while (true) {
                        val read = bin.read(buf)
                        if (read == -1) break
                        bout.write(buf, 0, read)
                        totalBytes += read
                    }
                    bout.flush()
                }
            }
            if (totalBytes <= 0L) {
                destFile.delete()
                return null
            }
            ImportedDocumentFile(
                fileId = fileId,
                fileName = displayName.ifBlank { "Document.$rawExt" },
                mimeType = mime,
                sizeBytes = totalBytes
            )
        } catch (_: Exception) {
            null
        }
    }

    fun hasLegacyPrimaryLogs(): Boolean = loadLogs(VaultMode.PRIMARY).isNotEmpty()

    fun getLegacyPrimaryLogsCount(): Int = loadLogs(VaultMode.PRIMARY).size

    /**
     * Safely merges legacy Real Vault (`PRIMARY`) diaries into Secret Writing (`DECOY`)
     * without overwriting newer entries or losing any media references.
     */
    fun migrateLegacyPrimaryLogsToSecretVault(removeFromPrimary: Boolean = true): Int = synchronized(vaultIoLock) {
        val legacyLogs = loadLogs(VaultMode.PRIMARY)
        if (legacyLogs.isEmpty()) return@synchronized 0
        val decoyLogs = loadLogs(VaultMode.DECOY).toMutableList()
        val existingIds = decoyLogs.mapTo(HashSet()) { it.id }
        var addedCount = 0
        for (log in legacyLogs) {
            if (log.id !in existingIds) {
                decoyLogs.add(log)
                existingIds.add(log.id)
                addedCount++
            }
        }
        val sorted = decoyLogs.sortedWith(
            compareByDescending<DiaryLog> { it.pinned }.thenByDescending { it.updatedAt }
        )
        if (saveLogs(VaultMode.DECOY, sorted) && removeFromPrimary) {
            saveLogs(VaultMode.PRIMARY, emptyList())
        }
        addedCount
    }

    // ==================== Diary Logs ====================

    fun hasEncryptedLogsFile(mode: VaultMode): Boolean {
        val f = File(vaultDir(mode), FILE_LOGS)
        return f.exists() && f.isFile && f.length() > 0L
    }

    fun loadLogs(mode: VaultMode): List<DiaryLog> {
        val raw = readEncryptedText(File(vaultDir(mode), FILE_LOGS)) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(DiaryLog.fromJson(it)) }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveLogs(mode: VaultMode, logs: List<DiaryLog>): Boolean {
        val arr = JSONArray().apply { logs.forEach { put(it.toJson()) } }
        return writeEncryptedText(File(vaultDir(mode), FILE_LOGS), arr.toString())
    }

    fun upsertLog(mode: VaultMode, log: DiaryLog): List<DiaryLog> = synchronized(vaultIoLock) {
        val current = loadLogs(mode).toMutableList()
        val idx = current.indexOfFirst { it.id == log.id }
        if (idx >= 0) {
            current[idx] = log
        } else {
            current.add(0, log)
        }
        saveLogs(mode, current)
        current
    }

    fun deleteLog(mode: VaultMode, logId: String, pruneUnreferencedMedia: Boolean = true): List<DiaryLog> = synchronized(vaultIoLock) {
        val current = loadLogs(mode)
        val removed = current.firstOrNull { it.id == logId }
        val remaining = current.filterNot { it.id == logId }
        saveLogs(mode, remaining)
        if (pruneUnreferencedMedia && removed != null) {
            cleanupUnreferencedMediaForLog(
                removed = removed,
                otherMode = if (mode == VaultMode.PRIMARY) VaultMode.DECOY else VaultMode.PRIMARY,
                sameModeLogs = remaining
            )
        }
        remaining
    }

    private fun extractInlineHtmlAssetRefs(html: String): List<String> {
        if (html.isBlank()) return emptyList()
        return INLINE_IMG_SRC_REGEX.findAll(html)
            .mapNotNull { it.groupValues.getOrNull(1)?.trim() }
            .filter {
                it.isNotEmpty() &&
                    !it.startsWith("data:") &&
                    !it.startsWith("blob:") &&
                    (!it.startsWith("http") || it.startsWith(ASSET_MEDIA_PREFIX))
            }
            .toList()
    }

    private fun collectReferencedMediaIds(logs: List<DiaryLog>): Set<String> {
        val refs = HashSet<String>()
        for (log in logs) {
            listOfNotNull(log.pfpDataUrl, log.canvasBgDataUrl).forEach {
                if (!it.startsWith("data:") && !it.startsWith("blob:") &&
                    (!it.startsWith("http") || it.startsWith(ASSET_MEDIA_PREFIX))
                ) {
                    refs.add(normalizeMediaId(it))
                }
            }
            log.canvasImages.forEach { img ->
                if (!img.dataUrl.startsWith("data:") && !img.dataUrl.startsWith("blob:") &&
                    (!img.dataUrl.startsWith("http") || img.dataUrl.startsWith(ASSET_MEDIA_PREFIX))
                ) {
                    refs.add(normalizeMediaId(img.dataUrl))
                }
            }
            extractInlineHtmlAssetRefs(log.contentHtml).forEach { inlineRef ->
                refs.add(normalizeMediaId(inlineRef))
            }
            log.audioAttachments.forEach { aud ->
                if (aud.id.isNotBlank()) refs.add(aud.id)
                val uriRef = aud.audioUri?.takeIf { it.isNotBlank() }?.let { normalizeMediaId(it) }
                if (!uriRef.isNullOrBlank()) refs.add(uriRef)
            }
        }
        return refs
    }

    private fun cleanupUnreferencedMediaForLog(
        removed: DiaryLog,
        otherMode: VaultMode,
        sameModeLogs: List<DiaryLog>
    ) {
        val stillReferenced = collectReferencedMediaIds(sameModeLogs) +
            collectReferencedMediaIds(loadLogs(otherMode))

        val candidateImages = buildList {
            removed.pfpDataUrl?.let { add(it) }
            removed.canvasBgDataUrl?.let { add(it) }
            removed.canvasImages.forEach { add(it.dataUrl) }
            addAll(extractInlineHtmlAssetRefs(removed.contentHtml))
        }
        for (ref in candidateImages) {
            if (ref.startsWith("data:") || ref.startsWith("blob:") ||
                (ref.startsWith("http") && !ref.startsWith(ASSET_MEDIA_PREFIX))
            ) {
                continue
            }
            val clean = normalizeMediaId(ref)
            if (clean !in stillReferenced) {
                resolveExistingImageFile(clean)?.delete()
                try {
                    val prev = resolveConfinedFile(previewCacheDir, clean)
                    if (prev.exists()) prev.delete()
                } catch (_: Exception) {}
            }
        }
        for (aud in removed.audioAttachments) {
            val uriRef = aud.audioUri?.takeIf { it.isNotBlank() }?.let { normalizeMediaId(it) }
            if (aud.id.isNotBlank() && aud.id !in stillReferenced) {
                resolveExistingAudioFile(aud.id, aud.format)?.delete()
            }
            if (!uriRef.isNullOrBlank() && uriRef !in stillReferenced) {
                resolveExistingAudioFile(uriRef, aud.format)?.delete()
            }
        }
    }

    // ==================== Custom Fonts ====================

    fun loadCustomFonts(mode: VaultMode): List<CustomFontItem> {
        val raw = readEncryptedText(File(vaultDir(mode), FILE_CUSTOM_FONTS)) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(CustomFontItem.fromJson(it)) }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCustomFonts(mode: VaultMode, fonts: List<CustomFontItem>): Boolean {
        val arr = JSONArray().apply { fonts.forEach { put(it.toJson()) } }
        return writeEncryptedText(File(vaultDir(mode), FILE_CUSTOM_FONTS), arr.toString())
    }

    // ==================== Mic Settings ====================

    fun loadMicSettings(mode: VaultMode): MicRecordingSettings {
        val raw = readEncryptedText(File(vaultDir(mode), FILE_MIC_SETTINGS)) ?: return MicRecordingSettings()
        return try {
            MicRecordingSettings.fromJson(JSONObject(raw))
        } catch (_: Exception) {
            MicRecordingSettings()
        }
    }

    fun saveMicSettings(mode: VaultMode, settings: MicRecordingSettings): Boolean {
        return writeEncryptedText(File(vaultDir(mode), FILE_MIC_SETTINGS), settings.toJson().toString())
    }

    // ==================== Quick Notes ====================

    fun loadQuickNotes(mode: VaultMode): List<QuickNote> {
        val raw = readEncryptedText(File(vaultDir(mode), FILE_QUICK_NOTES)) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(QuickNote.fromJson(it)) }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveQuickNotes(mode: VaultMode, notes: List<QuickNote>): Boolean {
        val arr = JSONArray().apply { notes.forEach { put(it.toJson()) } }
        return writeEncryptedText(File(vaultDir(mode), FILE_QUICK_NOTES), arr.toString())
    }

    // ==================== Saved Passwords ====================

    fun loadSavedPasswords(mode: VaultMode): List<SavedPasswordItem> {
        val raw = readEncryptedText(File(vaultDir(mode), FILE_SAVED_PASSWORDS)) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(SavedPasswordItem.fromJson(it)) }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveSavedPasswords(mode: VaultMode, items: List<SavedPasswordItem>): Boolean {
        val arr = JSONArray().apply { items.forEach { put(it.toJson()) } }
        return writeEncryptedText(File(vaultDir(mode), FILE_SAVED_PASSWORDS), arr.toString())
    }

    // ==================== Calendar Recurring Trackers (v3.0) ====================

    fun loadTrackers(mode: VaultMode): List<RecurringTracker> {
        val raw = readEncryptedText(File(vaultDir(mode), FILE_TRACKERS)) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(RecurringTracker.fromJson(it)) }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveTrackers(mode: VaultMode, trackers: List<RecurringTracker>): Boolean {
        val arr = JSONArray().apply { trackers.forEach { put(it.toJson()) } }
        return writeEncryptedText(File(vaultDir(mode), FILE_TRACKERS), arr.toString())
    }

    fun upsertTracker(mode: VaultMode, tracker: RecurringTracker): List<RecurringTracker> = synchronized(vaultIoLock) {
        val current = loadTrackers(mode).toMutableList()
        val idx = current.indexOfFirst { it.id == tracker.id }
        if (idx >= 0) current[idx] = tracker else current.add(0, tracker)
        saveTrackers(mode, current)
        current
    }

    fun setTrackerDayEntry(
        mode: VaultMode,
        trackerId: String,
        dateKey: String,
        entry: TrackerDayEntry?
    ): List<RecurringTracker> = synchronized(vaultIoLock) {
        val current = loadTrackers(mode).toMutableList()
        val idx = current.indexOfFirst { it.id == trackerId }
        if (idx < 0) return@synchronized current
        val target = current[idx]
        val nextEntries = target.entries.toMutableMap()
        if (entry == null) {
            nextEntries.remove(dateKey)
        } else {
            nextEntries[dateKey] = entry
        }
        current[idx] = target.copy(
            entries = nextEntries,
            updatedAt = System.currentTimeMillis()
        )
        saveTrackers(mode, current)
        current
    }

    fun deleteTracker(mode: VaultMode, trackerId: String): List<RecurringTracker> = synchronized(vaultIoLock) {
        val remaining = loadTrackers(mode).filterNot { it.id == trackerId }
        saveTrackers(mode, remaining)
        remaining
    }

    // ==================== Standalone Reminders (v3.0) ====================

    fun loadReminders(mode: VaultMode): List<StandaloneReminder> {
        val raw = readEncryptedText(File(vaultDir(mode), FILE_REMINDERS)) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(StandaloneReminder.fromJson(it)) }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveReminders(mode: VaultMode, reminders: List<StandaloneReminder>): Boolean {
        val arr = JSONArray().apply { reminders.forEach { put(it.toJson()) } }
        return writeEncryptedText(File(vaultDir(mode), FILE_REMINDERS), arr.toString())
    }

    fun upsertReminder(mode: VaultMode, reminder: StandaloneReminder): List<StandaloneReminder> = synchronized(vaultIoLock) {
        val current = loadReminders(mode).toMutableList()
        val idx = current.indexOfFirst { it.id == reminder.id }
        if (idx >= 0) current[idx] = reminder else current.add(0, reminder)
        val sorted = current.sortedWith(
            compareBy<StandaloneReminder> { it.isCompleted }.thenBy { it.triggerAtMs }
        )
        saveReminders(mode, sorted)
        sorted
    }

    fun deleteReminder(mode: VaultMode, reminderId: String): List<StandaloneReminder> = synchronized(vaultIoLock) {
        val remaining = loadReminders(mode).filterNot { it.id == reminderId }
        saveReminders(mode, remaining)
        remaining
    }

    // ==================== Personal Documents Vault (v3.0) ====================

    fun loadDocuments(mode: VaultMode): List<PersonalDocument> {
        val raw = readEncryptedText(File(vaultDir(mode), FILE_DOCUMENTS)) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(PersonalDocument.fromJson(it)) }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveDocuments(mode: VaultMode, documents: List<PersonalDocument>): Boolean {
        val arr = JSONArray().apply { documents.forEach { put(it.toJson()) } }
        return writeEncryptedText(File(vaultDir(mode), FILE_DOCUMENTS), arr.toString())
    }

    fun upsertDocument(mode: VaultMode, document: PersonalDocument): List<PersonalDocument> = synchronized(vaultIoLock) {
        val current = loadDocuments(mode).toMutableList()
        val idx = current.indexOfFirst { it.id == document.id }
        if (idx >= 0) current[idx] = document else current.add(0, document)
        val sorted = current.sortedWith(
            compareByDescending<PersonalDocument> { it.pinned }.thenByDescending { it.updatedAt }
        )
        saveDocuments(mode, sorted)
        sorted
    }

    fun deleteDocument(mode: VaultMode, documentId: String, pruneFile: Boolean = true): List<PersonalDocument> = synchronized(vaultIoLock) {
        val current = loadDocuments(mode)
        val removed = current.firstOrNull { it.id == documentId }
        val remaining = current.filterNot { it.id == documentId }
        saveDocuments(mode, remaining)
        val removedFileId = removed?.fileId
        if (pruneFile && !removedFileId.isNullOrBlank()) {
            val otherMode = if (mode == VaultMode.PRIMARY) VaultMode.DECOY else VaultMode.PRIMARY
            val stillUsed = remaining.any { it.fileId == removedFileId } ||
                loadDocuments(otherMode).any { it.fileId == removedFileId }
            if (!stillUsed) {
                resolveExistingDocumentFile(removedFileId)?.delete()
            }
        }
        remaining
    }

    // ==================== Everyday To-Dos & Auto-Retention (v4.0) ====================

    fun getTodoRetentionDays(): Int = safPrefs.getInt(KEY_TODO_RETENTION_DAYS, DEFAULT_TODO_RETENTION_DAYS)

    fun setTodoRetentionDays(days: Int) {
        safPrefs.edit().putInt(KEY_TODO_RETENTION_DAYS, days.coerceAtLeast(0)).apply()
    }

    fun loadTodos(mode: VaultMode = VaultMode.PRIMARY): List<TodoItem> {
        val raw = readEncryptedText(File(vaultDir(mode), FILE_TODOS)) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(TodoItem.fromJson(it)) }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveTodos(mode: VaultMode = VaultMode.PRIMARY, todos: List<TodoItem>): Boolean {
        val arr = JSONArray().apply { todos.forEach { put(it.toJson()) } }
        return writeEncryptedText(File(vaultDir(mode), FILE_TODOS), arr.toString())
    }

    fun upsertTodo(mode: VaultMode = VaultMode.PRIMARY, todo: TodoItem): List<TodoItem> = synchronized(vaultIoLock) {
        val current = loadTodos(mode).toMutableList()
        val idx = current.indexOfFirst { it.id == todo.id }
        if (idx >= 0) current[idx] = todo else current.add(0, todo)
        val sorted = current.sortedWith(
            compareBy<TodoItem> { it.isCompleted }
                .thenByDescending { it.pinned }
                .thenByDescending { it.updatedAt }
        )
        saveTodos(mode, sorted)
        sorted
    }

    fun deleteTodo(mode: VaultMode = VaultMode.PRIMARY, todoId: String): List<TodoItem> = synchronized(vaultIoLock) {
        val remaining = loadTodos(mode).filterNot { it.id == todoId }
        saveTodos(mode, remaining)
        remaining
    }

    /**
     * Deletes unpinned To-Dos whose retention window has elapsed.
     * Retention of 0 days means Keep Forever.
     */
    fun pruneExpiredTodos(mode: VaultMode = VaultMode.PRIMARY): List<TodoItem> = synchronized(vaultIoLock) {
        val current = loadTodos(mode)
        val retentionDays = getTodoRetentionDays()
        if (retentionDays <= 0 || current.isEmpty()) return@synchronized current
        val cutoffMs = System.currentTimeMillis() - (retentionDays.toLong() * 86_400_000L)
        val retained = current.filter { item ->
            if (item.pinned) {
                true
            } else {
                val anchorTime = item.completedAt ?: maxOf(item.updatedAt, item.createdAt)
                anchorTime <= 0L || anchorTime >= cutoffMs
            }
        }
        if (retained.size != current.size) {
            saveTodos(mode, retained)
        }
        retained
    }

    // ==================== Second Space .nomedia Multimedia Sandbox (v4.0) ====================

    fun secretVaultMediaDir(mode: VaultMode = VaultMode.DECOY): File =
        File(vaultDir(mode), VAULT_MEDIA_DIR).apply {
            if (!exists()) mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) {
                runCatching { nomedia.createNewFile() }
            }
        }

    fun secretVaultThumbDir(mode: VaultMode = VaultMode.DECOY): File =
        File(vaultDir(mode), VAULT_MEDIA_THUMBS_DIR).apply {
            if (!exists()) mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) {
                runCatching { nomedia.createNewFile() }
            }
        }

    fun resolveSecretMediaFile(mode: VaultMode, fileId: String): File? {
        return try {
            val file = resolveConfinedFile(secretVaultMediaDir(mode), fileId)
            if (file.exists() && file.isFile && file.length() > 0L) file else null
        } catch (_: Exception) {
            null
        }
    }

    fun resolveSecretMediaThumbFile(mode: VaultMode, thumbnailFileId: String): File? {
        return try {
            val file = resolveConfinedFile(secretVaultThumbDir(mode), thumbnailFileId)
            if (file.exists() && file.isFile && file.length() > 0L) file else null
        } catch (_: Exception) {
            null
        }
    }

    fun loadSecretMediaItems(mode: VaultMode = VaultMode.DECOY): List<SecretVaultMediaItem> {
        val raw = readEncryptedText(File(vaultDir(mode), FILE_SECRET_MEDIA)) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(SecretVaultMediaItem.fromJson(it)) }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveSecretMediaItems(mode: VaultMode = VaultMode.DECOY, items: List<SecretVaultMediaItem>): Boolean {
        val arr = JSONArray().apply { items.forEach { put(it.toJson()) } }
        return writeEncryptedText(File(vaultDir(mode), FILE_SECRET_MEDIA), arr.toString())
    }

    fun upsertSecretMediaItem(mode: VaultMode = VaultMode.DECOY, item: SecretVaultMediaItem): List<SecretVaultMediaItem> =
        synchronized(vaultIoLock) {
            val current = loadSecretMediaItems(mode).toMutableList()
            val idx = current.indexOfFirst { it.id == item.id }
            if (idx >= 0) current[idx] = item else current.add(0, item)
            val sorted = current.sortedWith(
                compareByDescending<SecretVaultMediaItem> { it.pinned }.thenByDescending { it.updatedAt }
            )
            saveSecretMediaItems(mode, sorted)
            sorted
        }

    fun deleteSecretMediaItem(
        mode: VaultMode = VaultMode.DECOY,
        itemId: String,
        pruneFiles: Boolean = true
    ): List<SecretVaultMediaItem> = synchronized(vaultIoLock) {
        val current = loadSecretMediaItems(mode)
        val removed = current.firstOrNull { it.id == itemId }
        val remaining = current.filterNot { it.id == itemId }
        saveSecretMediaItems(mode, remaining)
        if (pruneFiles && removed != null) {
            removed.fileId?.takeIf { it.isNotBlank() }?.let { fid ->
                if (remaining.none { it.fileId == fid }) {
                    resolveSecretMediaFile(mode, fid)?.delete()
                }
            }
            removed.thumbnailFileId?.takeIf { it.isNotBlank() }?.let { tid ->
                if (remaining.none { it.thumbnailFileId == tid }) {
                    resolveSecretMediaThumbFile(mode, tid)?.delete()
                }
            }
        }
        remaining
    }

    /**
     * Non-destructively copies photos, videos, audio, text/code, or any other document/file from
     * the user's SAF/gallery URI into the isolated `.nomedia` Second Space sandbox.
     * Original phone files are NEVER deleted.
     */
    fun importSecretMediaFromUri(
        mode: VaultMode = VaultMode.DECOY,
        uri: Uri,
        mediaTypeHint: SecretMediaType? = null,
        preferTextIfReadable: Boolean = false
    ): SecretVaultMediaItem? {
        return try {
            val resolver = appContext.contentResolver
            var displayName = ""
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    displayName = c.getString(0) ?: ""
                }
            }
            val rawDisplayExt = displayName.substringAfterLast('.', "").lowercase()
                .takeIf { it.matches(Regex("[a-z0-9]{1,10}")) }
            val mime = resolver.getType(uri)?.lowercase()?.trim()
                ?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
                ?: rawDisplayExt?.let { MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }
                    ?.lowercase()?.trim()
                ?: MimeTypeMap.getFileExtensionFromUrl(displayName)
                    ?.lowercase()
                    ?.let { MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }
                    ?.lowercase()?.trim()
                ?: "application/octet-stream"

            val knownBinaryExts = setOf(
                "png", "jpg", "jpeg", "gif", "webp", "bmp", "heic", "heif", "ico", "tif", "tiff", "avif",
                "mp4", "mkv", "mov", "avi", "webm", "3gp", "flv", "wmv", "m4v",
                "mp3", "wav", "ogg", "flac", "m4a", "aac", "opus", "wma", "amr",
                "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "cab", "iso",
                "apk", "aab", "exe", "dll", "so", "dex", "class", "jar", "bin", "dmg", "msi",
                "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "epub", "mobi",
                "db", "sqlite", "sqlite3", "likkho", "likkhopw", "psd", "ai", "sketch", "fig", "ttf", "otf", "woff", "woff2"
            )

            val looksBinaryByMeta = mime.startsWith("image/") ||
                mime.startsWith("video/") ||
                mime.startsWith("audio/") ||
                mime == "application/pdf" ||
                mime.startsWith("application/vnd.") ||
                mime == "application/msword" ||
                mime == "application/zip" ||
                mime == "application/x-zip-compressed" ||
                mime == "application/x-rar-compressed" ||
                mime == "application/x-7z-compressed" ||
                mime == "application/gzip" ||
                mime == "application/epub+zip" ||
                (rawDisplayExt != null && rawDisplayExt in knownBinaryExts)

            val now = System.currentTimeMillis()

            // When preferTextIfReadable is true (or explicitly hinted TEXT), try inline UTF-8/UTF-16 text import first.
            val tryInlineText = mediaTypeHint == SecretMediaType.TEXT ||
                (preferTextIfReadable && !looksBinaryByMeta)

            if (tryInlineText) {
                val canBeInlineText = !looksBinaryByMeta
                if (canBeInlineText) {
                    val inlineCap = 2 * 1024 * 1024 // 2 MB cap for inline editable text/code
                    var exceededCap = false
                    val textBytes = resolver.openInputStream(uri)?.use { inp ->
                        val baos = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(16_384)
                        var total = 0
                        while (true) {
                            val read = inp.read(buf)
                            if (read == -1) break
                            if (total + read > inlineCap) {
                                exceededCap = true
                                break
                            }
                            baos.write(buf, 0, read)
                            total += read
                        }
                        if (exceededCap) null else baos.toByteArray()
                    }

                    if (textBytes != null && textBytes.isNotEmpty()) {
                        val hasUtf16BeBom = textBytes.size >= 2 &&
                            textBytes[0] == 0xFE.toByte() && textBytes[1] == 0xFF.toByte()
                        val hasUtf16LeBom = textBytes.size >= 2 &&
                            textBytes[0] == 0xFF.toByte() && textBytes[1] == 0xFE.toByte()

                        var hasNullByte = false
                        if (!hasUtf16BeBom && !hasUtf16LeBom) {
                            val probeLen = minOf(textBytes.size, 8192)
                            for (i in 0 until probeLen) {
                                if (textBytes[i] == 0.toByte()) {
                                    hasNullByte = true
                                    break
                                }
                            }
                        }

                        if (!hasNullByte) {
                            val cleanTitle = run {
                                val trimmed = displayName.trim()
                                if (trimmed.isEmpty()) {
                                    "Text File ${now % 10_000}"
                                } else if (trimmed.startsWith(".") && trimmed.indexOf('.', 1) < 0) {
                                    trimmed
                                } else {
                                    trimmed.substringBeforeLast('.', trimmed).ifBlank { trimmed }
                                }
                            }
                            val textBody = when {
                                hasUtf16BeBom -> String(textBytes, 2, textBytes.size - 2, Charsets.UTF_16BE)
                                hasUtf16LeBom -> String(textBytes, 2, textBytes.size - 2, Charsets.UTF_16LE)
                                textBytes.size >= 3 &&
                                    textBytes[0] == 0xEF.toByte() &&
                                    textBytes[1] == 0xBB.toByte() &&
                                    textBytes[2] == 0xBF.toByte() ->
                                    String(textBytes, 3, textBytes.size - 3, StandardCharsets.UTF_8)
                                else -> String(textBytes, StandardCharsets.UTF_8)
                            }
                            return SecretVaultMediaItem(
                                id = "${SECRET_MEDIA_ID_PREFIX}${now}_${java.util.UUID.randomUUID().toString().take(8)}",
                                title = cleanTitle,
                                mediaType = SecretMediaType.TEXT,
                                fileName = displayName.ifBlank { "$cleanTitle.txt" },
                                mimeType = mime.ifBlank { "text/plain" },
                                fileSizeBytes = textBytes.size.toLong(),
                                textContent = textBody,
                                isEncryptedText = true,
                                createdAt = now,
                                updatedAt = now
                            )
                        }
                    }
                }
                // Strict TEXT hint without fallback returns null for non-text files
                if (mediaTypeHint == SecretMediaType.TEXT && !preferTextIfReadable) {
                    return null
                }
            }

            val resolvedType = when {
                mediaTypeHint != null && mediaTypeHint != SecretMediaType.TEXT -> mediaTypeHint
                mime.startsWith("image/") -> SecretMediaType.PHOTO
                mime.startsWith("video/") -> SecretMediaType.VIDEO
                mime.startsWith("audio/") -> SecretMediaType.AUDIO
                else -> SecretMediaType.DOCUMENT
            }

            val cleanTitle = run {
                val trimmed = displayName.trim()
                if (trimmed.isEmpty()) {
                    "${resolvedType.displayLabel} ${now % 10_000}"
                } else if (trimmed.startsWith(".") && trimmed.indexOf('.', 1) < 0) {
                    trimmed
                } else {
                    trimmed.substringBeforeLast('.', trimmed).ifBlank { trimmed }
                }
            }

            val rawExt = rawDisplayExt
                ?: MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                    ?.lowercase()
                    ?.takeIf { it.matches(Regex("[a-z0-9]{1,10}")) }
                ?: when (resolvedType) {
                    SecretMediaType.PHOTO -> if (mime == "image/png") "png" else if (mime == "image/webp") "webp" else "jpg"
                    SecretMediaType.VIDEO -> if (mime == "video/webm") "webm" else "mp4"
                    SecretMediaType.AUDIO -> if (mime == "audio/mpeg") "mp3" else "m4a"
                    SecretMediaType.DOCUMENT -> if (mime == "application/pdf") "pdf" else "bin"
                    SecretMediaType.TEXT -> "txt"
                }

            val itemId = "${SECRET_MEDIA_ID_PREFIX}${now}_${java.util.UUID.randomUUID().toString().take(8)}"
            val fileId = "${itemId}.$rawExt"
            val destFile = resolveConfinedFile(secretVaultMediaDir(mode), fileId)
            var totalBytes = 0L
            val input = resolver.openInputStream(uri) ?: return null
            BufferedInputStream(input, 32_768).use { bin ->
                BufferedOutputStream(FileOutputStream(destFile), 32_768).use { bout ->
                    val buf = ByteArray(32_768)
                    while (true) {
                        val read = bin.read(buf)
                        if (read == -1) break
                        bout.write(buf, 0, read)
                        totalBytes += read
                    }
                    bout.flush()
                }
            }
            if (totalBytes <= 0L) {
                destFile.delete()
                return null
            }

            var thumbFileId: String? = null
            var durationMs = 0L

            when (resolvedType) {
                SecretMediaType.PHOTO -> {
                    thumbFileId = generateBoundedImageThumbnail(mode, destFile, "${itemId}_thumb.jpg")
                }
                SecretMediaType.VIDEO -> {
                    val videoMeta = extractVideoDurationAndThumb(mode, destFile, "${itemId}_thumb.jpg")
                    durationMs = videoMeta.first
                    thumbFileId = videoMeta.second
                }
                SecretMediaType.AUDIO -> {
                    durationMs = extractAudioDurationMs(destFile)
                }
                SecretMediaType.DOCUMENT,
                SecretMediaType.TEXT -> Unit
            }

            SecretVaultMediaItem(
                id = itemId,
                title = cleanTitle,
                mediaType = resolvedType,
                fileId = fileId,
                thumbnailFileId = thumbFileId,
                fileName = displayName.ifBlank { "$cleanTitle.$rawExt" },
                mimeType = mime,
                fileSizeBytes = totalBytes,
                durationMs = durationMs,
                isEncryptedText = false,
                createdAt = now,
                updatedAt = now
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun generateBoundedImageThumbnail(mode: VaultMode, sourceFile: File, thumbFileId: String): String? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourceFile.absolutePath, boundsOpts)
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            var sampleSize = 1
            while (srcW / sampleSize > 720 || srcH / sampleSize > 720) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts) ?: return null
            saveScaledThumbnailBitmap(mode, decoded, thumbFileId)
        } catch (_: Exception) {
            null
        }
    }

    private fun extractVideoDurationAndThumb(mode: VaultMode, videoFile: File, thumbFileId: String): Pair<Long, String?> {
        var duration = 0L
        var thumbId: String? = null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoFile.absolutePath)
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L)
            if (frame != null) {
                thumbId = saveScaledThumbnailBitmap(mode, frame, thumbFileId)
            }
        } catch (_: Exception) {
            // Leave metadata empty on unsupported codec
        } finally {
            runCatching { retriever.release() }
        }
        return duration to thumbId
    }

    private fun extractAudioDurationMs(audioFile: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(audioFile.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun saveScaledThumbnailBitmap(mode: VaultMode, bitmap: Bitmap, thumbFileId: String): String? {
        return try {
            val maxDim = 360
            val w = bitmap.width
            val h = bitmap.height
            val targetBitmap = if (w > maxDim || h > maxDim) {
                val ratio = minOf(maxDim.toFloat() / w.toFloat(), maxDim.toFloat() / h.toFloat())
                val dstW = maxOf(1, (w * ratio).toInt())
                val dstH = maxOf(1, (h * ratio).toInt())
                Bitmap.createScaledBitmap(bitmap, dstW, dstH, true).also {
                    if (it !== bitmap) bitmap.recycle()
                }
            } else {
                bitmap
            }
            val thumbFile = resolveConfinedFile(secretVaultThumbDir(mode), thumbFileId)
            FileOutputStream(thumbFile).use { fos ->
                targetBitmap.compress(Bitmap.CompressFormat.JPEG, 80, fos)
                fos.flush()
            }
            targetBitmap.recycle()
            if (thumbFile.exists() && thumbFile.length() > 0L) thumbFileId else null
        } catch (_: Exception) {
            runCatching { bitmap.recycle() }
            null
        }
    }

    // ==================== Saved Word Analyses (JSON preserved 1:1) ====================

    fun loadSavedWordAnalysesJson(mode: VaultMode): String {
        return readEncryptedText(File(vaultDir(mode), FILE_WORD_ANALYSES)) ?: "[]"
    }

    fun saveSavedWordAnalysesJson(mode: VaultMode, jsonArrayStr: String): Boolean {
        return writeEncryptedText(File(vaultDir(mode), FILE_WORD_ANALYSES), jsonArrayStr)
    }

    // ==================== Vault Backup Metadata & Encryption Key Hash ====================

    fun loadBackupMetadata(mode: VaultMode): EncryptedVaultMetadata {
        val cfg = VaultConfig.forMode(mode)
        val defaultPath = "SAF/${cfg.safFolderName}/${cfg.dbFilename}"
        val raw = readEncryptedText(File(vaultDir(mode), FILE_BACKUP_META))
            ?: return EncryptedVaultMetadata(
                exists = false,
                lastBackupAt = null,
                entryCount = 0,
                vaultPath = defaultPath,
                sizeBytes = 0L,
                keyHintHash = getEncryptionKeyHintHash(mode)
            )
        return try {
            val obj = JSONObject(raw)
            val failedArr = obj.optJSONArray("failedMediaIds")
            val failedIds = buildList {
                if (failedArr != null) {
                    for (i in 0 until failedArr.length()) {
                        failedArr.optString(i).takeIf { it.isNotEmpty() }?.let { add(it) }
                    }
                }
            }
            EncryptedVaultMetadata(
                exists = obj.optBoolean("exists", false),
                lastBackupAt = if (obj.has("lastBackupAt") && !obj.isNull("lastBackupAt")) obj.optLong("lastBackupAt") else null,
                entryCount = obj.optInt("entryCount", 0),
                vaultPath = obj.optString("vaultPath", defaultPath),
                sizeBytes = obj.optLong("sizeBytes", 0L),
                keyHintHash = obj.optString("keyHintHash").takeIf { it.isNotEmpty() && !obj.isNull("keyHintHash") }
                    ?: getEncryptionKeyHintHash(mode),
                failedMediaCount = obj.optInt("failedMediaCount", 0),
                failedMediaIds = failedIds,
                usesCustomKey = obj.optBoolean("usesCustomKey", true),
                formatVersion = obj.optInt("formatVersion", 2)
            )
        } catch (_: Exception) {
            EncryptedVaultMetadata(
                exists = false,
                lastBackupAt = null,
                entryCount = 0,
                vaultPath = defaultPath,
                sizeBytes = 0L,
                keyHintHash = getEncryptionKeyHintHash(mode)
            )
        }
    }

    fun saveBackupMetadata(mode: VaultMode, meta: EncryptedVaultMetadata): Boolean {
        val obj = JSONObject().apply {
            put("exists", meta.exists)
            put("lastBackupAt", meta.lastBackupAt ?: JSONObject.NULL)
            put("entryCount", meta.entryCount)
            put("vaultPath", meta.vaultPath)
            put("sizeBytes", meta.sizeBytes)
            put("keyHintHash", meta.keyHintHash ?: JSONObject.NULL)
            put("failedMediaCount", meta.failedMediaCount)
            put("failedMediaIds", JSONArray().apply { meta.failedMediaIds.forEach { put(it) } })
            put("usesCustomKey", meta.usesCustomKey)
            put("formatVersion", meta.formatVersion)
        }
        return writeEncryptedText(File(vaultDir(mode), FILE_BACKUP_META), obj.toString())
    }

    fun getEncryptionKeyHintHash(mode: VaultMode): String? {
        val raw = readEncryptedText(File(vaultDir(mode), FILE_KEY_HASH))?.trim()
        return raw?.takeIf { it.isNotEmpty() }
    }

    fun setEncryptionKeyPassphrase(mode: VaultMode, passphrase: String): String {
        val hash = hashPassphrase(passphrase.trim(), mode)
        val persisted = writeEncryptedText(File(vaultDir(mode), FILE_KEY_HASH), hash)
        if (!persisted) {
            throw java.io.IOException("Unable to persist updated encryption key.")
        }
        return hash
    }

    fun clearEncryptionKeyPassphrase(mode: VaultMode) = synchronized(vaultIoLock) {
        val file = File(vaultDir(mode), FILE_KEY_HASH)
        if (file.exists()) {
            runCatching { file.delete() }
        }
    }

    fun restorePreHashedEncryptionKeyHint(mode: VaultMode, existingHash: String) {
        val clean = existingHash.trim()
        if (clean.isNotEmpty()) {
            writeEncryptedText(File(vaultDir(mode), FILE_KEY_HASH), clean)
        }
    }

    fun verifyEncryptionKeyPassphrase(mode: VaultMode, passphrase: String): Boolean {
        val storedHash = getEncryptionKeyHintHash(mode) ?: return false
        val candidate = hashPassphrase(passphrase.trim(), mode)
        return MessageDigest.isEqual(
            storedHash.toByteArray(StandardCharsets.UTF_8),
            candidate.toByteArray(StandardCharsets.UTF_8)
        )
    }

    // ==================== App Passcode & Covert Decoy Passcode ====================

    private fun securityConfigFile(): File = File(appContext.filesDir, "$VAULTS_ROOT_DIR/$FILE_SECURITY")

    fun hasSecurityConfigFile(): Boolean {
        val f = securityConfigFile()
        return f.exists() && f.isFile && f.length() > 0L
    }

    /**
     * Fast startup hint backed by SharedPreferences + security file existence.
     * Returns false immediately when no passcode has ever been written.
     */
    fun isPasscodeProtectionFastHint(): Boolean {
        if (!hasSecurityConfigFile()) return false
        return if (safPrefs.contains(KEY_PASSCODE_PROTECTED)) {
            safPrefs.getBoolean(KEY_PASSCODE_PROTECTED, false)
        } else {
            isAppPasscodeProtectionEnabled()
        }
    }

    fun isStealthCoverToggleEnabled(): Boolean =
        safPrefs.getBoolean(KEY_STEALTH_COVER_ENABLED, true)

    fun setStealthCoverToggleEnabled(enabled: Boolean) {
        safPrefs.edit().putBoolean(KEY_STEALTH_COVER_ENABLED, enabled).apply()
    }

    fun isStealthGameCoverFastHint(): Boolean {
        if (!hasSecurityConfigFile()) return false
        if (!isStealthCoverToggleEnabled()) return false
        return if (safPrefs.contains(KEY_BOTH_PASSCODES_ACTIVE)) {
            safPrefs.getBoolean(KEY_BOTH_PASSCODES_ACTIVE, false)
        } else {
            val bothActive = isDualVaultPasscodeActive()
            safPrefs.edit().putBoolean(KEY_BOTH_PASSCODES_ACTIVE, bothActive).apply()
            bothActive
        }
    }

    private fun readSecurityJson(): JSONObject {
        synchronized(securityLock) {
            cachedSecurityJson?.let { cached ->
                return JSONObject(cached.toString())
            }
            val file = securityConfigFile()
            if (!file.exists() || !file.isFile || file.length() == 0L) {
                val empty = JSONObject()
                cachedSecurityJson = empty
                return JSONObject()
            }
            val raw = readEncryptedText(file)
            val parsed = try {
                if (!raw.isNullOrBlank()) JSONObject(raw) else JSONObject()
            } catch (_: Exception) {
                JSONObject()
            }
            cachedSecurityJson = parsed
            return JSONObject(parsed.toString())
        }
    }

    private fun writeSecurityJson(obj: JSONObject): Boolean {
        synchronized(securityLock) {
            val root = File(appContext.filesDir, VAULTS_ROOT_DIR).apply { if (!exists()) mkdirs() }
            val ok = writeEncryptedText(File(root, FILE_SECURITY), obj.toString())
            cachedSecurityJson = JSONObject(obj.toString())
            val hasPrimaryPin = obj.optString("primaryPinHash").isNotEmpty()
            val hasDecoyPin = obj.optString("decoyPinHash").isNotEmpty()
            val hasAnyPin = hasPrimaryPin || hasDecoyPin
            val hasBothPins = hasPrimaryPin && hasDecoyPin
            safPrefs.edit()
                .putBoolean(KEY_PASSCODE_PROTECTED, hasAnyPin)
                .putBoolean(KEY_BOTH_PASSCODES_ACTIVE, hasBothPins)
                .apply()
            return ok
        }
    }

    fun isAppPasscodeProtectionEnabled(): Boolean {
        val obj = readSecurityJson()
        return obj.optString("primaryPinHash").isNotEmpty() || obj.optString("decoyPinHash").isNotEmpty()
    }

    fun isDualVaultPasscodeActive(): Boolean {
        val obj = readSecurityJson()
        return obj.optString("primaryPinHash").isNotEmpty() && obj.optString("decoyPinHash").isNotEmpty()
    }

    fun shouldShowStealthCover(): Boolean {
        return isAppPasscodeProtectionEnabled() && isDualVaultPasscodeActive() && isStealthCoverToggleEnabled()
    }

    fun hasPrimaryPasscode(): Boolean = readSecurityJson().optString("primaryPinHash").isNotEmpty()

    fun hasDecoyPasscode(): Boolean = readSecurityJson().optString("decoyPinHash").isNotEmpty()

    fun setPrimaryPasscode(pin: String) {
        val clean = pin.trim()
        require(clean.length in 4..8) { "Passcode must be 4-8 digits" }
        val obj = readSecurityJson()
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val hashB64 = Base64.encodeToString(
            pbkdf2Hmac(clean.toByteArray(StandardCharsets.UTF_8), salt, PIN_KDF_ITERATIONS, 32, "HmacSHA256"),
            Base64.NO_WRAP
        )
        obj.put("primaryPinSalt", Base64.encodeToString(salt, Base64.NO_WRAP))
        obj.put("primaryPinHash", hashB64)
        obj.put("primaryPinPrefixHashes", buildPrefixHashArray(clean, salt))
        writeSecurityJson(obj)
    }

    fun setDecoyPasscode(pin: String) {
        val clean = pin.trim()
        require(clean.length in 4..8) { "Decoy passcode must be 4-8 digits" }
        val obj = readSecurityJson()
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val hashB64 = Base64.encodeToString(
            pbkdf2Hmac(clean.toByteArray(StandardCharsets.UTF_8), salt, PIN_KDF_ITERATIONS, 32, "HmacSHA256"),
            Base64.NO_WRAP
        )
        obj.put("decoyPinSalt", Base64.encodeToString(salt, Base64.NO_WRAP))
        obj.put("decoyPinHash", hashB64)
        obj.put("decoyPinPrefixHashes", buildPrefixHashArray(clean, salt))
        writeSecurityJson(obj)
    }

    fun clearPrimaryPasscode() {
        val obj = readSecurityJson()
        obj.remove("primaryPinSalt")
        obj.remove("primaryPinHash")
        obj.remove("primaryPinPrefixHashes")
        writeSecurityJson(obj)
    }

    fun clearDecoyPasscode() {
        val obj = readSecurityJson()
        obj.remove("decoyPinSalt")
        obj.remove("decoyPinHash")
        obj.remove("decoyPinPrefixHashes")
        writeSecurityJson(obj)
    }

    fun verifyPrimaryPasscode(pin: String): Boolean {
        val clean = pin.trim()
        val obj = readSecurityJson()
        val saltB64 = obj.optString("primaryPinSalt")
        val hashB64 = obj.optString("primaryPinHash")
        if (saltB64.isEmpty() || hashB64.isEmpty()) return false
        val ok = verifyPinHash(clean, saltB64, hashB64)
        if (ok && !obj.has("primaryPinPrefixHashes")) {
            runCatching {
                val salt = Base64.decode(saltB64, Base64.NO_WRAP)
                obj.put("primaryPinPrefixHashes", buildPrefixHashArray(clean, salt))
                writeSecurityJson(obj)
            }
        }
        return ok
    }

    fun verifyDecoyPasscode(pin: String): Boolean {
        val clean = pin.trim()
        val obj = readSecurityJson()
        val saltB64 = obj.optString("decoyPinSalt")
        val hashB64 = obj.optString("decoyPinHash")
        if (saltB64.isEmpty() || hashB64.isEmpty()) return false
        val ok = verifyPinHash(clean, saltB64, hashB64)
        if (ok && !obj.has("decoyPinPrefixHashes")) {
            runCatching {
                val salt = Base64.decode(saltB64, Base64.NO_WRAP)
                obj.put("decoyPinPrefixHashes", buildPrefixHashArray(clean, salt))
                writeSecurityJson(obj)
            }
        }
        return ok
    }

    fun doesPrimaryConflictWithCandidate(candidatePin: String): Boolean =
        doesPinConflictWithStored(
            candidatePin = candidatePin,
            saltKey = "primaryPinSalt",
            hashKey = "primaryPinHash",
            prefixArrayKey = "primaryPinPrefixHashes"
        )

    fun doesDecoyConflictWithCandidate(candidatePin: String): Boolean =
        doesPinConflictWithStored(
            candidatePin = candidatePin,
            saltKey = "decoyPinSalt",
            hashKey = "decoyPinHash",
            prefixArrayKey = "decoyPinPrefixHashes"
        )

    private fun doesPinConflictWithStored(
        candidatePin: String,
        saltKey: String,
        hashKey: String,
        prefixArrayKey: String
    ): Boolean {
        val clean = candidatePin.trim()
        if (clean.length < 4) return false
        val obj = readSecurityJson()
        val saltB64 = obj.optString(saltKey)
        val hashB64 = obj.optString(hashKey)
        if (saltB64.isEmpty() || hashB64.isEmpty()) return false

        // 1. Check if any 4..clean.length prefix of candidate equals the stored shorter PIN
        for (len in 4..clean.length) {
            if (verifyPinHash(clean.take(len), saltB64, hashB64)) {
                return true
            }
        }
        // 2. Check if candidate equals any stored prefix hash of a longer stored PIN
        val prefixArr = obj.optJSONArray(prefixArrayKey)
        if (prefixArr != null) {
            for (i in 0 until prefixArr.length()) {
                val expectedPrefixHash = prefixArr.optString(i)
                if (expectedPrefixHash.isNotEmpty() && verifyPinHash(clean, saltB64, expectedPrefixHash)) {
                    return true
                }
            }
        }
        return false
    }

    private fun buildPrefixHashArray(pin: String, salt: ByteArray): JSONArray {
        val arr = JSONArray()
        for (len in 4..pin.length) {
            val prefix = pin.take(len)
            val h = Base64.encodeToString(
                pbkdf2Hmac(prefix.toByteArray(StandardCharsets.UTF_8), salt, PIN_KDF_ITERATIONS, 32, "HmacSHA256"),
                Base64.NO_WRAP
            )
            arr.put(h)
        }
        return arr
    }

    /**
     * Evaluates an entered PIN and routes cleanly to Primary or Covert Decoy Vault.
     * Returns null if PIN does not match any configured passcode.
     */
    fun evaluatePasscode(pin: String): VaultMode? {
        if (verifyPrimaryPasscode(pin)) return VaultMode.PRIMARY
        if (verifyDecoyPasscode(pin)) return VaultMode.DECOY
        return null
    }

    private fun verifyPinHash(pin: String, saltB64: String, expectedHashB64: String): Boolean {
        return try {
            val salt = Base64.decode(saltB64, Base64.NO_WRAP)
            val expected = Base64.decode(expectedHashB64, Base64.NO_WRAP)
            val actual = pbkdf2Hmac(pin.toByteArray(StandardCharsets.UTF_8), salt, PIN_KDF_ITERATIONS, 32, "HmacSHA256")
            MessageDigest.isEqual(expected, actual)
        } catch (_: Exception) {
            false
        }
    }

    // ==================== Progressive Brute-Force Cooldown Manager ====================

    fun getPasscodeGuardState(): PasscodeGuardState {
        val obj = readSecurityJson()
        return PasscodeGuardState(
            failedAttempts = obj.optInt("guardFailedAttempts", 0),
            cooldownUntilMs = obj.optLong("guardCooldownUntilMs", 0L)
        )
    }

    fun getRemainingPasscodeCooldownSeconds(): Int {
        val diff = getPasscodeGuardState().cooldownUntilMs - System.currentTimeMillis()
        return if (diff > 0L) kotlin.math.ceil(diff / 1000.0).toInt() else 0
    }

    fun recordPasscodeFailure(): PasscodeFailureResult {
        val obj = readSecurityJson()
        val nextAttempts = obj.optInt("guardFailedAttempts", 0) + 1
        val cooldownSeconds = when {
            nextAttempts == 5 -> 30
            nextAttempts > 5 -> 30 * nextAttempts
            else -> 0
        }
        val cooldownUntilMs = if (cooldownSeconds > 0) {
            System.currentTimeMillis() + cooldownSeconds * 1000L
        } else {
            0L
        }
        obj.put("guardFailedAttempts", nextAttempts)
        obj.put("guardCooldownUntilMs", cooldownUntilMs)
        writeSecurityJson(obj)
        return PasscodeFailureResult(
            failedAttempts = nextAttempts,
            cooldownSeconds = cooldownSeconds,
            cooldownUntilMs = cooldownUntilMs
        )
    }

    fun resetPasscodeFailures() {
        val obj = readSecurityJson()
        if (obj.has("guardFailedAttempts") || obj.has("guardCooldownUntilMs")) {
            obj.remove("guardFailedAttempts")
            obj.remove("guardCooldownUntilMs")
            writeSecurityJson(obj)
        }
    }

    // ==================== Preferences (Biometrics, Theme, Fullscreen, SAF URIs) ====================

    fun isBiometricEnabled(): Boolean = safPrefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)

    fun setBiometricEnabled(enabled: Boolean) {
        safPrefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
    }

    fun isDarkTheme(): Boolean = getThemeMode().let { mode ->
        resolveLikkhoPalette(appContext, mode).isDark
    }

    fun setDarkTheme(isDark: Boolean) {
        setThemeMode(if (isDark) AppThemeMode.DARK else AppThemeMode.LIGHT)
    }

    fun getThemeMode(): AppThemeMode {
        val raw = safPrefs.getString(KEY_THEME_MODE, null)
        AppThemeMode.fromStorageKey(raw)?.let { return it }
        return if (safPrefs.getBoolean(KEY_DARK_THEME, false)) AppThemeMode.DARK else AppThemeMode.LIGHT
    }

    fun setThemeMode(mode: AppThemeMode) {
        val resolvedDark = resolveLikkhoPalette(appContext, mode).isDark
        safPrefs.edit()
            .putString(KEY_THEME_MODE, mode.storageKey)
            .putBoolean(KEY_DARK_THEME, resolvedDark)
            .putBoolean(KEY_DARK_ICONS_ON_LIGHT, !resolvedDark)
            .apply()
    }

    fun getDateTimeFont(): AppDateTimeFont = AppDateTimeFont.SPACE_MONO

    fun setDateTimeFont(font: AppDateTimeFont) {
        safPrefs.edit().putString(KEY_DATE_TIME_FONT, font.storageKey).apply()
    }

    fun isFullScreenEnabled(): Boolean = safPrefs.getBoolean(KEY_FULLSCREEN_ENABLED, false)

    fun setFullScreenEnabled(enabled: Boolean) {
        safPrefs.edit().putBoolean(KEY_FULLSCREEN_ENABLED, enabled).apply()
    }

    fun getPasswordSortMode(): String =
        safPrefs.getString(KEY_PASSWORD_SORT_MODE, "alphabetical") ?: "alphabetical"

    fun setPasswordSortMode(mode: String) {
        safPrefs.edit().putString(KEY_PASSWORD_SORT_MODE, mode).apply()
    }

    fun normalizeToLocalDayMidnight(epochMs: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = epochMs
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun getHomepageDateFormat(): String {
        val saved = safPrefs.getString(KEY_HOMEPAGE_DATE_FORMAT, DEFAULT_HOMEPAGE_DATE_FORMAT)
            ?.trim()
            .orEmpty()
        return saved.ifBlank { DEFAULT_HOMEPAGE_DATE_FORMAT }
    }

    fun setHomepageDateFormat(pattern: String) {
        val clean = pattern.trim().ifBlank { DEFAULT_HOMEPAGE_DATE_FORMAT }
        safPrefs.edit().putString(KEY_HOMEPAGE_DATE_FORMAT, clean).apply()
    }

    fun getHomepageTimeFormat(): String {
        val saved = safPrefs.getString(KEY_HOMEPAGE_TIME_FORMAT, DEFAULT_HOMEPAGE_TIME_FORMAT)
            ?.trim()
            .orEmpty()
        return if (saved == "HH:mm:ss" || saved == "hh:mm:ss a") saved else DEFAULT_HOMEPAGE_TIME_FORMAT
    }

    fun setHomepageTimeFormat(pattern: String) {
        val clean = if (pattern == "HH:mm:ss") "HH:mm:ss" else DEFAULT_HOMEPAGE_TIME_FORMAT
        safPrefs.edit().putString(KEY_HOMEPAGE_TIME_FORMAT, clean).apply()
    }

    fun isDaysCounterEnabled(): Boolean = safPrefs.getBoolean(KEY_DAYS_COUNTER_ENABLED, true)

    fun setDaysCounterEnabled(enabled: Boolean) {
        safPrefs.edit().putBoolean(KEY_DAYS_COUNTER_ENABLED, enabled).apply()
    }

    fun getDaysCounterMode(): String {
        val saved = safPrefs.getString(KEY_DAYS_COUNTER_MODE, DAYS_COUNTER_MODE_SINCE)
        return if (saved == DAYS_COUNTER_MODE_UNTIL) DAYS_COUNTER_MODE_UNTIL else DAYS_COUNTER_MODE_SINCE
    }

    fun setDaysCounterMode(mode: String) {
        val clean = if (mode == DAYS_COUNTER_MODE_UNTIL) DAYS_COUNTER_MODE_UNTIL else DAYS_COUNTER_MODE_SINCE
        safPrefs.edit().putString(KEY_DAYS_COUNTER_MODE, clean).apply()
    }

    fun getDaysCounterStartDateMs(): Long {
        val saved = safPrefs.getLong(KEY_DAYS_COUNTER_START_MS, 0L)
        if (saved > 0L) return normalizeToLocalDayMidnight(saved)
        val todayMid = normalizeToLocalDayMidnight(System.currentTimeMillis())
        safPrefs.edit().putLong(KEY_DAYS_COUNTER_START_MS, todayMid).apply()
        return todayMid
    }

    fun setDaysCounterStartDateMs(epochMs: Long) {
        val mid = normalizeToLocalDayMidnight(epochMs)
        safPrefs.edit().putLong(KEY_DAYS_COUNTER_START_MS, mid).apply()
    }

    fun getDaysCounterTargetDays(): Int =
        safPrefs.getInt(KEY_DAYS_COUNTER_TARGET_DAYS, DEFAULT_DAYS_COUNTER_TARGET).coerceIn(1, 36500)

    fun setDaysCounterTargetDays(days: Int) {
        safPrefs.edit().putInt(KEY_DAYS_COUNTER_TARGET_DAYS, days.coerceIn(1, 36500)).apply()
    }

    private fun parseSafUri(raw: String?): Uri? {
        return raw?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
    }

    fun hasPersistedSafPermission(treeUri: Uri): Boolean {
        val target = treeUri.toString()
        return runCatching {
            appContext.contentResolver.persistedUriPermissions.any { perm ->
                (perm.uri == treeUri || perm.uri.toString() == target) &&
                    perm.isReadPermission &&
                    perm.isWritePermission
            }
        }.getOrDefault(false)
    }

    fun hasExplicitSafTreeUri(mode: VaultMode): Boolean {
        val key = if (mode == VaultMode.DECOY) KEY_SAF_DECOY_TREE_URI else KEY_SAF_TREE_URI
        return !safPrefs.getString(key, null).isNullOrBlank()
    }

    private fun formatSafUriDisplayName(treeUri: Uri): String {
        return try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val colon = docId.indexOf(':')
            if (colon >= 0 && colon + 1 < docId.length) {
                val tail = docId.substring(colon + 1).trim('/')
                if (tail.isNotEmpty()) tail else "Internal Storage"
            } else {
                docId
            }
        } catch (_: Exception) {
            treeUri.lastPathSegment ?: "Selected Folder"
        }
    }

    fun getSafFolderLinkState(mode: VaultMode): SafFolderLinkState {
        val explicitKey = if (mode == VaultMode.DECOY) KEY_SAF_DECOY_TREE_URI else KEY_SAF_TREE_URI
        val explicitUri = parseSafUri(safPrefs.getString(explicitKey, null))
        if (explicitUri != null) {
            val granted = hasPersistedSafPermission(explicitUri)
            return SafFolderLinkState(
                status = if (granted) SafLinkStatus.LINKED else SafLinkStatus.PERMISSION_REVOKED,
                treeUri = if (granted) explicitUri else null,
                displayName = formatSafUriDisplayName(explicitUri),
                isSharedFromPrimary = false
            )
        }

        if (mode == VaultMode.DECOY) {
            val fallbackUri = parseSafUri(safPrefs.getString(KEY_SAF_TREE_URI, null))
            if (fallbackUri != null) {
                val granted = hasPersistedSafPermission(fallbackUri)
                return SafFolderLinkState(
                    status = if (granted) SafLinkStatus.LINKED else SafLinkStatus.PERMISSION_REVOKED,
                    treeUri = if (granted) fallbackUri else null,
                    displayName = formatSafUriDisplayName(fallbackUri),
                    isSharedFromPrimary = true
                )
            }
        }

        return SafFolderLinkState(
            status = SafLinkStatus.NOT_SELECTED,
            treeUri = null,
            displayName = "",
            isSharedFromPrimary = false
        )
    }

    fun getSafTreeUri(mode: VaultMode): Uri? {
        return getSafFolderLinkState(mode).treeUri
    }

    fun persistSafTreeUri(mode: VaultMode, treeUri: Uri): SafFolderLinkState {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        var grantError: String? = null
        try {
            appContext.contentResolver.takePersistableUriPermission(treeUri, flags)
        } catch (err: Exception) {
            grantError = err.message
        }

        if (!hasPersistedSafPermission(treeUri)) {
            val currentState = getSafFolderLinkState(mode)
            return currentState.copy(
                lastError = grantError?.takeIf { it.isNotBlank() }
                    ?: "Android did not grant persistent read/write access to this folder. Please select a folder inside Internal Storage (for example, Documents)."
            )
        }

        val key = if (mode == VaultMode.DECOY) KEY_SAF_DECOY_TREE_URI else KEY_SAF_TREE_URI
        val previousRaw = safPrefs.getString(key, null)
        safPrefs.edit().putString(key, treeUri.toString()).apply()

        if (!previousRaw.isNullOrBlank() && previousRaw != treeUri.toString()) {
            val otherKey = if (mode == VaultMode.DECOY) KEY_SAF_TREE_URI else KEY_SAF_DECOY_TREE_URI
            val otherRaw = safPrefs.getString(otherKey, null)
            if (otherRaw != previousRaw) {
                parseSafUri(previousRaw)?.let { oldUri ->
                    runCatching {
                        appContext.contentResolver.releasePersistableUriPermission(oldUri, flags)
                    }
                }
            }
        }

        return getSafFolderLinkState(mode)
    }

    fun unlinkSafTreeUri(mode: VaultMode): SafFolderLinkState {
        val key = if (mode == VaultMode.DECOY) KEY_SAF_DECOY_TREE_URI else KEY_SAF_TREE_URI
        val previousRaw = safPrefs.getString(key, null)
        safPrefs.edit().remove(key).apply()

        if (!previousRaw.isNullOrBlank()) {
            val otherKey = if (mode == VaultMode.DECOY) KEY_SAF_TREE_URI else KEY_SAF_DECOY_TREE_URI
            val otherRaw = safPrefs.getString(otherKey, null)
            if (otherRaw != previousRaw) {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                parseSafUri(previousRaw)?.let { oldUri ->
                    runCatching {
                        appContext.contentResolver.releasePersistableUriPermission(oldUri, flags)
                    }
                }
            }
        }

        return getSafFolderLinkState(mode)
    }

    fun getSafFolderDisplayName(mode: VaultMode): String {
        val state = getSafFolderLinkState(mode)
        return if (state.treeUri != null) state.displayName else ""
    }

    // ==================== Auto Backup Config & Hardware-Encrypted Key Slot ====================

    fun isAutoBackupEnabled(mode: VaultMode): Boolean =
        safPrefs.getBoolean("${KEY_AUTO_BACKUP_ENABLED_PREFIX}${mode.wireValue}", false)

    fun setAutoBackupEnabled(mode: VaultMode, enabled: Boolean) {
        safPrefs.edit()
            .putBoolean("${KEY_AUTO_BACKUP_ENABLED_PREFIX}${mode.wireValue}", enabled)
            .apply()
    }

    fun getAutoBackupFrequency(mode: VaultMode): AutoBackupFrequency {
        val hours = safPrefs.getInt(
            "${KEY_AUTO_BACKUP_FREQ_HOURS_PREFIX}${mode.wireValue}",
            AutoBackupFrequency.DAILY.hours
        )
        return AutoBackupFrequency.fromHours(hours)
    }

    fun setAutoBackupFrequency(mode: VaultMode, frequency: AutoBackupFrequency) {
        safPrefs.edit()
            .putInt("${KEY_AUTO_BACKUP_FREQ_HOURS_PREFIX}${mode.wireValue}", frequency.hours)
            .apply()
    }

    fun recordAutoBackupResult(
        mode: VaultMode,
        timestampMs: Long = System.currentTimeMillis(),
        status: String,
        isError: Boolean
    ) {
        safPrefs.edit()
            .putLong("${KEY_AUTO_BACKUP_LAST_RUN_PREFIX}${mode.wireValue}", timestampMs)
            .putString("${KEY_AUTO_BACKUP_LAST_STATUS_PREFIX}${mode.wireValue}", status)
            .putBoolean("${KEY_AUTO_BACKUP_LAST_ERROR_PREFIX}${mode.wireValue}", isError)
            .apply()
    }

    fun getAutoBackupState(mode: VaultMode): AutoBackupState {
        return AutoBackupState(
            enabled = isAutoBackupEnabled(mode),
            frequency = getAutoBackupFrequency(mode),
            lastRunAtMs = safPrefs.getLong("${KEY_AUTO_BACKUP_LAST_RUN_PREFIX}${mode.wireValue}", 0L),
            lastStatus = safPrefs.getString("${KEY_AUTO_BACKUP_LAST_STATUS_PREFIX}${mode.wireValue}", "").orEmpty(),
            lastWasError = safPrefs.getBoolean("${KEY_AUTO_BACKUP_LAST_ERROR_PREFIX}${mode.wireValue}", false),
            hasAuthorizedPersonalKey = hasAutoBackupPersonalKey(mode)
        )
    }

    fun saveAutoBackupPersonalKey(mode: VaultMode, passphrase: String): Boolean {
        val clean = passphrase.trim()
        if (clean.isEmpty()) return false
        return writeEncryptedText(File(vaultDir(mode), FILE_AUTO_BACKUP_KEY), clean)
    }

    fun loadAutoBackupPersonalKey(mode: VaultMode): String? {
        return readEncryptedText(File(vaultDir(mode), FILE_AUTO_BACKUP_KEY))
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    fun hasAutoBackupPersonalKey(mode: VaultMode): Boolean =
        loadAutoBackupPersonalKey(mode) != null

    fun clearAutoBackupPersonalKey(mode: VaultMode) = synchronized(vaultIoLock) {
        val file = File(vaultDir(mode), FILE_AUTO_BACKUP_KEY)
        if (file.exists()) {
            runCatching { file.delete() }
        }
    }

    // ==================== Clear All Data ====================

    fun clearAllVaultData() = synchronized(vaultIoLock) {
        synchronized(securityLock) {
            cachedSecurityJson = null
        }
        File(appContext.filesDir, VAULTS_ROOT_DIR).deleteRecursively()
        mediaImagesDir.deleteRecursively()
        mediaAudioDir.deleteRecursively()
        mediaDocsDir.deleteRecursively()
        quickVoiceNotesDir.deleteRecursively()
        previewCacheDir.deleteRecursively()
        File(appContext.filesDir, "likkho_internal_data").deleteRecursively()
        safPrefs.edit().clear().apply()
        appContext.getSharedPreferences("likkho_recording_prefs", Context.MODE_PRIVATE).edit().clear().apply()
    }

    // ==================== At-Rest Encryption Helpers (AndroidKeyStore AES-GCM) ====================

    private fun getOrCreateMasterKey(): SecretKey {
        cachedMasterKey?.let { return it }
        synchronized(masterKeyLock) {
            cachedMasterKey?.let { return it }
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) {
                cachedMasterKey = existing
                return existing
            }

            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            generator.init(spec)
            val created = generator.generateKey()
            cachedMasterKey = created
            return created
        }
    }

    private fun writeEncryptedText(targetFile: File, plaintext: String): Boolean = synchronized(vaultIoLock) {
        var tmpFile: File? = null
        try {
            targetFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
            val key = getOrCreateMasterKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
            val payload = "v1:${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(encrypted, Base64.NO_WRAP)}"

            tmpFile = File(targetFile.parentFile, "${targetFile.name}.${java.util.UUID.randomUUID().toString().take(6)}.tmp")
            tmpFile.writeText(payload, StandardCharsets.UTF_8)
            if (!tmpFile.renameTo(targetFile)) {
                targetFile.writeText(payload, StandardCharsets.UTF_8)
                tmpFile.delete()
            }
            true
        } catch (_: Exception) {
            runCatching { tmpFile?.delete() }
            false
        }
    }

    private fun readEncryptedText(targetFile: File): String? = synchronized(vaultIoLock) {
        if (!targetFile.exists() || !targetFile.isFile) return@synchronized null
        try {
            val raw = targetFile.readText(StandardCharsets.UTF_8).trim()
            if (raw.isEmpty()) return@synchronized null
            if (!raw.startsWith("v1:")) {
                return@synchronized raw
            }
            val parts = raw.split(':', limit = 3)
            if (parts.size != 3) return@synchronized null
            val iv = Base64.decode(parts[1], Base64.NO_WRAP)
            val ct = Base64.decode(parts[2], Base64.NO_WRAP)
            val key = getOrCreateMasterKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "likkho_saf_prefs"
        private const val KEY_SAF_TREE_URI = "saf_base_tree_uri"
        private const val KEY_SAF_DECOY_TREE_URI = "saf_decoy_base_tree_uri"
        private const val KEY_PASSCODE_PROTECTED = "app_passcode_protection_enabled"
        private const val KEY_BOTH_PASSCODES_ACTIVE = "app_both_passcodes_active"
        private const val KEY_STEALTH_COVER_ENABLED = "app_stealth_cover_enabled"
        private const val KEY_BIOMETRIC_ENABLED = "native_biometric_unlock_enabled"
        private const val KEY_DARK_THEME = "native_dark_theme_enabled"
        private const val KEY_THEME_MODE = "native_app_theme_mode"
        private const val KEY_DATE_TIME_FONT = "saved_date_time_font"
        private const val KEY_DARK_ICONS_ON_LIGHT = "saved_dark_icons_on_light"
        private const val KEY_FULLSCREEN_ENABLED = "saved_fullscreen_enabled"
        private const val KEY_PASSWORD_SORT_MODE = "passwords_sort_mode"
        private const val KEY_TODO_RETENTION_DAYS = "everyday_todo_retention_days"
        const val DEFAULT_TODO_RETENTION_DAYS = 7
        private const val KEY_HOMEPAGE_DATE_FORMAT = "homepage_date_format_pattern"
        private const val KEY_HOMEPAGE_TIME_FORMAT = "homepage_time_format_pattern"
        private const val KEY_DAYS_COUNTER_ENABLED = "homepage_days_counter_enabled"
        private const val KEY_DAYS_COUNTER_MODE = "homepage_days_counter_mode"
        private const val KEY_DAYS_COUNTER_START_MS = "homepage_days_counter_start_ms"
        private const val KEY_DAYS_COUNTER_TARGET_DAYS = "homepage_days_counter_target_days"
        const val DEFAULT_HOMEPAGE_DATE_FORMAT = "dd MMM yyyy"
        const val DEFAULT_HOMEPAGE_TIME_FORMAT = "hh:mm:ss a"
        const val DAYS_COUNTER_MODE_SINCE = "SINCE_DATE"
        const val DAYS_COUNTER_MODE_UNTIL = "UNTIL_DAYS"
        const val DEFAULT_DAYS_COUNTER_TARGET = 30

        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "likkho_native_vault_master_v1"
        private const val VAULTS_ROOT_DIR = "likkho_vaults"
        private const val VAULT_MEDIA_DIR = "vault_media"
        private const val VAULT_MEDIA_THUMBS_DIR = "vault_media_thumbs"
        private const val MEDIA_IMAGES_DIR = "likkho_media"
        private const val MEDIA_AUDIO_DIR = "likkho_audio"
        private const val MEDIA_DOCS_DIR = "likkho_docs"
        private const val QUICK_VOICE_NOTES_DIR = "likkho_voice_notes"
        const val VOICE_AUDIO_SAF_SUBFOLDER = "voice_notes"
        private const val PREVIEW_CACHE_DIR = "likkho_previews"
        const val DOCUMENT_ID_PREFIX = "lkdoc_"
        const val SECRET_MEDIA_ID_PREFIX = "lksec_"

        private const val KEY_AUTO_BACKUP_ENABLED_PREFIX = "auto_backup_enabled_"
        private const val KEY_AUTO_BACKUP_FREQ_HOURS_PREFIX = "auto_backup_freq_hours_"
        private const val KEY_AUTO_BACKUP_LAST_RUN_PREFIX = "auto_backup_last_run_ms_"
        private const val KEY_AUTO_BACKUP_LAST_STATUS_PREFIX = "auto_backup_last_status_"
        private const val KEY_AUTO_BACKUP_LAST_ERROR_PREFIX = "auto_backup_last_error_"

        private const val FILE_LOGS = "logs.enc"
        private const val FILE_CUSTOM_FONTS = "custom_fonts.enc"
        private const val FILE_MIC_SETTINGS = "mic_settings.enc"
        private const val FILE_QUICK_NOTES = "quick_notes.enc"
        private const val FILE_SAVED_PASSWORDS = "saved_passwords.enc"
        private const val FILE_TRACKERS = "trackers.enc"
        private const val FILE_REMINDERS = "reminders.enc"
        private const val FILE_DOCUMENTS = "documents.enc"
        private const val FILE_TODOS = "todos.enc"
        private const val FILE_SECRET_MEDIA = "secret_media.enc"
        private const val FILE_WORD_ANALYSES = "word_analyses.enc"
        private const val FILE_BACKUP_META = "backup_meta.enc"
        private const val FILE_KEY_HASH = "encryption_key_hash.enc"
        private const val FILE_AUTO_BACKUP_KEY = "auto_backup_key.enc"
        private const val FILE_SECURITY = "app_security.enc"

        private val vaultIoLock = Any()
        private val masterKeyLock = Any()
        @Volatile
        private var cachedMasterKey: SecretKey? = null

        private const val PIN_KDF_ITERATIONS = 50_000
        private const val ASSET_MEDIA_PREFIX = "https://appassets.androidplatform.net/likkho-media/"
        private const val ASSET_AUDIO_PREFIX = "https://appassets.androidplatform.net/likkho-audio/"
        private val SAFE_ID_REGEX = Regex("[^A-Za-z0-9._-]")
        private val INLINE_IMG_SRC_REGEX = Regex("<img[^>]+src=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
        private val IMAGE_EXTENSIONS = listOf("jpg", "jpeg", "png", "webp", "gif")
        private val AUDIO_EXTENSIONS = listOf("wav", "m4a", "mp3", "aac", "flac", "ogg", "webm")
        private val DOCUMENT_EXTENSIONS = listOf("pdf", "jpg", "jpeg", "png", "webp", "bin")

        /**
         * Exact 1:1 parity with `hashPassphrase(passphrase, vaultMode)` in `src/utils/cryptoVault.ts`.
         */
        fun hashPassphrase(passphrase: String, vaultMode: VaultMode = VaultMode.PRIMARY): String {
            val cfg = VaultConfig.forMode(vaultMode)
            val digest = MessageDigest.getInstance(cfg.kdfDigestName)
            val input = "${cfg.legacyEnvelopeContextSalt}HASH_SALT_$passphrase"
                .toByteArray(StandardCharsets.UTF_8)
            return Base64.encodeToString(digest.digest(input), Base64.NO_WRAP)
        }

        /**
         * RFC 2898 / PKCS#5 PBKDF2-HMAC using exact UTF-8 byte key material and `javax.crypto.Mac`.
         * Compatible across all Android versions from API 24+ (no API 26 PBKDF2WithHmacSHA256 restriction).
         */
        fun pbkdf2Hmac(
            passwordBytes: ByteArray,
            salt: ByteArray,
            iterations: Int,
            keyLengthBytes: Int,
            hmacAlgorithm: String
        ): ByteArray {
            val mac = Mac.getInstance(hmacAlgorithm)
            val safeKey = if (passwordBytes.isEmpty()) ByteArray(1) else passwordBytes
            mac.init(SecretKeySpec(safeKey, hmacAlgorithm))

            val hashLen = mac.macLength
            val blockCount = (keyLengthBytes + hashLen - 1) / hashLen
            val output = ByteArray(blockCount * hashLen)
            val intBlock = ByteArray(4)

            for (blockIndex in 1..blockCount) {
                intBlock[0] = ((blockIndex ushr 24) and 0xFF).toByte()
                intBlock[1] = ((blockIndex ushr 16) and 0xFF).toByte()
                intBlock[2] = ((blockIndex ushr 8) and 0xFF).toByte()
                intBlock[3] = (blockIndex and 0xFF).toByte()

                mac.reset()
                mac.update(salt)
                var u = mac.doFinal(intBlock)
                val t = u.copyOf()

                for (iter in 2..iterations) {
                    mac.reset()
                    u = mac.doFinal(u)
                    for (j in t.indices) {
                        t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
                    }
                }
                System.arraycopy(t, 0, output, (blockIndex - 1) * hashLen, hashLen)
            }
            return if (output.size == keyLengthBytes) output else output.copyOf(keyLengthBytes)
        }
    }
}
