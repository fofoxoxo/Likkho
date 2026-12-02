package com.likkho.diary.nativeapp.backup

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.likkho.diary.nativeapp.crypto.InvalidEncryptionKeyException
import com.likkho.diary.nativeapp.crypto.StreamCryptoEngine
import com.likkho.diary.nativeapp.data.AutoBackupFrequency
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.data.SafLinkStatus
import com.likkho.diary.nativeapp.model.VaultBackupBundle
import com.likkho.diary.nativeapp.model.VaultMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AutoBackupRunResult(
    val success: Boolean,
    val message: String,
    val transientFailure: Boolean = false
)

/**
 * Silent per-space background Auto Backup worker backed by AndroidX WorkManager.
 *
 * Security & Isolation Guarantees:
 * - Primary (`likkho_auto_backup_primary`) and Second Space (`likkho_auto_backup_decoy`)
 *   run completely independently with their own SAF tree URIs, scopes, and key slots.
 * - Produces zero OS notifications so Second Space stays completely covert and Main Space
 *   remains calm and uncluttered.
 * - Never downgrades or overwrites a Personal-Key backup with App-Managed empty key; if a
 *   Personal Encryption Key is active without hardware-encrypted authorization, it aborts
 *   cleanly and records a clear status prompt for Settings.
 */
class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val rawMode = inputData.getString(AutoBackupScheduler.KEY_VAULT_MODE)
        val vaultMode = VaultMode.fromWireValue(rawMode)
        val outcome = AutoBackupScheduler.runAutoBackupNow(
            context = applicationContext,
            mode = vaultMode,
            requireEnabled = true
        )
        return when {
            outcome.success -> Result.success()
            outcome.transientFailure && runAttemptCount < 2 -> Result.retry()
            else -> Result.success()
        }
    }
}

object AutoBackupScheduler {

    const val KEY_VAULT_MODE = "vault_mode"
    private const val WORK_NAME_PRIMARY = "likkho_auto_backup_primary"
    private const val WORK_NAME_DECOY = "likkho_auto_backup_decoy"

    private val backupExecutionMutex = Mutex()

    private fun uniqueWorkName(mode: VaultMode): String =
        if (mode == VaultMode.DECOY) WORK_NAME_DECOY else WORK_NAME_PRIMARY

    fun scheduleSpace(
        context: Context,
        mode: VaultMode,
        frequency: AutoBackupFrequency,
        replaceExisting: Boolean = true
    ) {
        val appContext = context.applicationContext
        val constraints = Constraints.Builder()
            .setRequiresStorageNotLow(true)
            .build()

        val intervalHours = frequency.hours.toLong().coerceAtLeast(6L)
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(intervalHours, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setInputData(workDataOf(KEY_VAULT_MODE to mode.wireValue))
            .build()

        val policy = if (replaceExisting) {
            ExistingPeriodicWorkPolicy.UPDATE
        } else {
            ExistingPeriodicWorkPolicy.KEEP
        }
        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            uniqueWorkName(mode),
            policy,
            request
        )
    }

    fun cancelSpace(context: Context, mode: VaultMode) {
        WorkManager.getInstance(context.applicationContext)
            .cancelUniqueWork(uniqueWorkName(mode))
    }

    fun cancelAll(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        wm.cancelUniqueWork(WORK_NAME_PRIMARY)
        wm.cancelUniqueWork(WORK_NAME_DECOY)
    }

    fun resyncSpace(context: Context, mode: VaultMode, repository: NativeVaultRepository? = null) {
        val appContext = context.applicationContext
        val repo = repository ?: NativeVaultRepository(appContext)
        if (repo.isAutoBackupEnabled(mode)) {
            scheduleSpace(
                context = appContext,
                mode = mode,
                frequency = repo.getAutoBackupFrequency(mode),
                replaceExisting = false
            )
        } else {
            cancelSpace(appContext, mode)
        }
    }

    fun resyncAll(context: Context, repository: NativeVaultRepository? = null) {
        val appContext = context.applicationContext
        val repo = repository ?: NativeVaultRepository(appContext)
        resyncSpace(appContext, VaultMode.PRIMARY, repo)
        resyncSpace(appContext, VaultMode.DECOY, repo)
    }

    suspend fun runAutoBackupNow(
        context: Context,
        mode: VaultMode,
        requireEnabled: Boolean = false
    ): AutoBackupRunResult = backupExecutionMutex.withLock {
        withContext(Dispatchers.IO) {
            val appContext = context.applicationContext
            val repository = NativeVaultRepository(appContext)
            val streamCryptoEngine = StreamCryptoEngine(appContext, repository)

            if (requireEnabled && !repository.isAutoBackupEnabled(mode)) {
                return@withContext AutoBackupRunResult(
                    success = true,
                    message = "Auto Backup is turned off."
                )
            }

            val safLinkState = repository.getSafFolderLinkState(mode)
            val treeUri = safLinkState.treeUri
            if (treeUri == null) {
                val msg = if (safLinkState.status == SafLinkStatus.PERMISSION_REVOKED) {
                    "Folder permission revoked — re-link Backup Folder."
                } else {
                    "No Backup Folder linked — select a folder in Backup & Restore."
                }
                repository.recordAutoBackupResult(mode = mode, status = msg, isError = true)
                return@withContext AutoBackupRunResult(success = false, message = msg)
            }

            val inspect = runCatching {
                streamCryptoEngine.inspectSafBackup(mode, treeUri)
            }.getOrElse { err ->
                if (err is SecurityException || err.cause is SecurityException) {
                    val msg = "Folder access unavailable — re-link Backup Folder."
                    repository.recordAutoBackupResult(mode = mode, status = msg, isError = true)
                    return@withContext AutoBackupRunResult(success = false, message = msg)
                }
                null
            }

            val hasSavedPersonalKey = !repository.getEncryptionKeyHintHash(mode).isNullOrBlank()
            val requiresCustomKey = (inspect?.exists == true && inspect.requiresCustomKey) || hasSavedPersonalKey

            val effectivePassphrase: String = if (requiresCustomKey) {
                val authorizedKey = repository.loadAutoBackupPersonalKey(mode)?.trim().orEmpty()
                if (authorizedKey.isEmpty()) {
                    val msg = "Personal Encryption Key needed — open Auto Backup settings to authorize."
                    repository.recordAutoBackupResult(mode = mode, status = msg, isError = true)
                    return@withContext AutoBackupRunResult(success = false, message = msg)
                }
                if (hasSavedPersonalKey && !repository.verifyEncryptionKeyPassphrase(mode, authorizedKey)) {
                    val msg = "Personal Encryption Key changed — re-authorize in Auto Backup settings."
                    repository.recordAutoBackupResult(mode = mode, status = msg, isError = true)
                    return@withContext AutoBackupRunResult(success = false, message = msg)
                }
                if (inspect?.exists == true && inspect.requiresCustomKey) {
                    val unlocksExisting = try {
                        streamCryptoEngine.verifyExistingBackupPassphrase(
                            vaultMode = mode,
                            passphrase = authorizedKey,
                            treeUri = treeUri
                        )
                        true
                    } catch (_: InvalidEncryptionKeyException) {
                        val msg = "Authorized key does not unlock folder backup — update in Auto Backup settings."
                        repository.recordAutoBackupResult(mode = mode, status = msg, isError = true)
                        return@withContext AutoBackupRunResult(success = false, message = msg)
                    } catch (err: Throwable) {
                        if (err is SecurityException || err.cause is SecurityException) {
                            val msg = "Folder permission revoked — re-link Backup Folder."
                            repository.recordAutoBackupResult(mode = mode, status = msg, isError = true)
                            return@withContext AutoBackupRunResult(success = false, message = msg)
                        }
                        false
                    }
                    if (!unlocksExisting) {
                        val msg = "Unable to verify existing folder backup."
                        repository.recordAutoBackupResult(mode = mode, status = msg, isError = true)
                        return@withContext AutoBackupRunResult(
                            success = false,
                            message = msg,
                            transientFailure = true
                        )
                    }
                }
                authorizedKey
            } else {
                ""
            }

            return@withContext try {
                val logs = repository.loadLogs(mode)
                val customFonts = repository.loadCustomFonts(mode)
                val micSettings = repository.loadMicSettings(mode)
                val savedPasswords = repository.loadSavedPasswords(mode)
                val quickNotes = repository.loadQuickNotes(mode)
                val trackers = repository.loadTrackers(mode)
                val allReminders = repository.loadReminders(mode)
                val reminders = if (mode == VaultMode.PRIMARY) {
                    allReminders.filter { !it.linkedTrackerId.isNullOrBlank() }
                } else {
                    allReminders
                }
                val documents = repository.loadDocuments(mode)
                val secretMedia = if (mode == VaultMode.DECOY) {
                    repository.loadSecretMediaItems(mode)
                } else {
                    emptyList()
                }

                val bundle = VaultBackupBundle(
                    logs = logs,
                    customFonts = customFonts,
                    micSettings = micSettings,
                    savedPasswords = savedPasswords,
                    quickNotes = quickNotes,
                    trackers = trackers,
                    reminders = reminders,
                    documents = documents,
                    secretMediaItems = secretMedia
                )

                val result = streamCryptoEngine.backupVaultToSafTree(
                    bundle = bundle,
                    passphrase = effectivePassphrase,
                    vaultMode = mode,
                    treeUri = treeUri
                )

                val countNoun = if (mode == VaultMode.PRIMARY) "items" else "entries"
                val sizeLabel = formatReadableSize(result.totalBytes)
                val statusMsg = if (result.failedMediaCount > 0) {
                    "Backed up ${result.entryCount} $countNoun (${result.failedMediaCount} attachments skipped)"
                } else {
                    "Backed up ${result.entryCount} $countNoun · $sizeLabel"
                }
                repository.recordAutoBackupResult(
                    mode = mode,
                    status = statusMsg,
                    isError = result.failedMediaCount > 0
                )
                AutoBackupRunResult(success = true, message = statusMsg)
            } catch (err: Throwable) {
                if (err is SecurityException || err.cause is SecurityException) {
                    val msg = "Folder permission revoked — re-link Backup Folder."
                    repository.recordAutoBackupResult(mode = mode, status = msg, isError = true)
                    AutoBackupRunResult(success = false, message = msg, transientFailure = false)
                } else {
                    val msg = err.message?.takeIf { it.isNotBlank() } ?: "Auto backup failed."
                    repository.recordAutoBackupResult(mode = mode, status = msg, isError = true)
                    AutoBackupRunResult(
                        success = false,
                        message = msg,
                        transientFailure = err is IOException
                    )
                }
            }
        }
    }

    private fun formatReadableSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }
}
