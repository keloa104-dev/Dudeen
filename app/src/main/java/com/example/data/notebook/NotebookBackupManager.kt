package com.example.data.notebook

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.ExternalHistoryStorage
import com.example.data.local.WordHistoryEntity
import com.example.util.ExportSharingManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

data class BackupFolder(
    val uriString: String,
    val displayName: String,
    val isPrimary: Boolean = false,
    val isReachable: Boolean = true,
    val lastBackupTimestamp: Long = 0L,
    val lastErrorMessage: String? = null
) {
    val uri: Uri get() = Uri.parse(uriString)
}

data class BackupResult(
    val totalWritten: Int,
    val successfulFolders: Int,
    val totalFolders: Int,
    val primarySucceeded: Boolean = true,
    val hasSavedNotebooks: Boolean = true,
    val failedDestinationLabels: List<String> = emptyList()
)

data class ExternalCombinedShieldRecord(
    val fileName: String,
    val lastModified: Long,
    val rawText: String,
    val sourceLabel: String,
    val sourceFolderUri: String?
)

data class ExternalCombinedShieldDescriptor(
    val fileName: String,
    val lastModified: Long,
    val fileSize: Long,
    val sourceLabel: String,
    val sourceFolderUri: String?,
    val readTextLazy: () -> String?
)

data class VersionedBackupScan(
    val snapshot: BackupScanSnapshot,
    val startVersion: Long,
    val isStaleAfterScan: Boolean
)

/**
 * Manages multiple backup folders for all notebooks as JSON files.
 * Provides automatic mirror backups on notebook modifications and manual "Jetzt sichern".
 */
class NotebookBackupManager(
    private val context: Context,
    private val notebookRepository: NotebookRepository
) {
    companion object {
        private const val TAG = "NotebookBackupManager"
        private const val PREFS_NAME = "notebook_backup_folders_prefs"
        private const val KEY_FOLDERS_JSON = "registered_backup_folders_json"
        private const val KEY_APP_OWNED_GRANTED_ROOT_PATH = "deletion_permission_app_owned_root_path"
        private const val KEY_EXTERNAL_SAF_GRANTED_TREE_URI = "deletion_permission_external_saf_tree_uri"
        private const val KEY_CACHED_FOLDER_ENTRIES_JSON = "cached_external_folder_entries_v1"
        private const val KEY_ACKNOWLEDGED_DISCOVERY_KEYS = "acknowledged_discovery_keys_v1"
        private const val KEY_ACKNOWLEDGED_SEEDED = "acknowledged_discovery_seeded_v1"

        fun formatBackupTimestamp(timestamp: Long, appLanguage: String = "de"): String {
            if (timestamp <= 0L) {
                return when (appLanguage.lowercase().trim()) {
                    "en" -> "Not backed up yet"
                    "ar" -> "لم يتم النسخ الاحتياطي بعد"
                    else -> "Noch nicht gesichert"
                }
            }
            val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.GERMAN)
            val dateStr = sdf.format(Date(timestamp))
            return when (appLanguage.lowercase().trim()) {
                "en" -> "Last backed up: $dateStr"
                "ar" -> "آخر نسخ احتياطي: $dateStr"
                else -> "Zuletzt gesichert: $dateStr"
            }
        }

        fun shortenPathMiddle(path: String, maxLength: Int = 30): String {
            val clean = path.trim()
            if (clean.length <= maxLength) return clean
            val partLen = (maxLength - 3) / 2
            return clean.take(partLen) + "..." + clean.takeLast(partLen)
        }
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _backupFolders = MutableStateFlow<List<BackupFolder>>(emptyList())
    val backupFolders: StateFlow<List<BackupFolder>> = _backupFolders.asStateFlow()

    private val _isBackingUp = MutableStateFlow(false)
    val isBackingUp: StateFlow<Boolean> = _isBackingUp.asStateFlow()

    private val notebookDebounceJobs = ConcurrentHashMap<String, Job>()
    private var allBackupDebounceJob: Job? = null
    private val fullSyncMutex = Mutex()
    private val folderMembershipMutex = Mutex()
    private val foldersLock = Any()
    private val backupIoLock = Any()
    private val cacheEpochLock = Any()
    private val ackLock = Any()
    private val backupMutationVersion = AtomicLong(0L)
    private val folderConfigEpoch = AtomicLong(0L)
    private val deletedExternalKeysInSession = HashSet<String>()
    private val removedFolderUrisInSession = HashSet<String>()

    sealed interface ExternalPrimaryReadResult {
        data class Reached(val items: List<WordHistoryEntity>) : ExternalPrimaryReadResult
        object ReachedNotFound : ExternalPrimaryReadResult
        object NotConfigured : ExternalPrimaryReadResult
        data class Unreachable(val reason: String? = null) : ExternalPrimaryReadResult
    }

    private data class CachedParsedExternalFile(
        val lastModified: Long,
        val fileSize: Long,
        val folderLabel: String,
        val entry: BackupNotebookEntry?,
        val embeddedDisplayName: String = ""
    )

    internal data class SafChildMeta(
        val documentId: String,
        val uri: Uri,
        val name: String,
        val isDirectory: Boolean,
        val lastModified: Long,
        val fileSize: Long
    )

    private data class ParsedExternalMetaResult(
        val entry: BackupNotebookEntry?,
        val embeddedDisplayName: String
    )

    private val parsedExternalFileCache = ConcurrentHashMap<String, CachedParsedExternalFile>()

    init {
        loadFoldersFromPrefs()
    }

    fun getBackupMutationVersion(): Long = backupMutationVersion.get()

    fun getFolderConfigEpoch(): Long = folderConfigEpoch.get()

    fun hasConfiguredPrimaryFolder(): Boolean = hasExternalPrimaryFolder()

    fun getConfiguredPrimaryFolderKey(): String {
        val extPrimary = readFoldersSnapshot().find { it.isPrimary }
        return if (extPrimary != null) "external:${extPrimary.uriString}" else "internal"
    }

    fun readFoldersSnapshotPublic(): List<BackupFolder> = readFoldersSnapshot()

    fun getRegisteredFolderUris(): List<String> = readFoldersSnapshot().map { it.uriString }

    fun findFolderByUri(uriString: String): BackupFolder? =
        readFoldersSnapshot().find { it.uriString == uriString }

    private fun clearParsedCacheForFolder(folderUri: String) {
        val prefix = "$folderUri::"
        parsedExternalFileCache.keys.forEach { key ->
            if (key.startsWith(prefix)) {
                parsedExternalFileCache.remove(key)
            }
        }
    }

    private fun readFoldersSnapshot(): List<BackupFolder> =
        synchronized(foldersLock) { _backupFolders.value }

    private fun loadFoldersFromPrefs() {
        val rawJson = prefs.getString(KEY_FOLDERS_JSON, null)
        if (rawJson.isNullOrBlank()) {
            synchronized(foldersLock) {
                _backupFolders.value = emptyList()
            }
            return
        }
        try {
            val jsonArray = JSONArray(rawJson)
            val list = mutableListOf<BackupFolder>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val uriStr = obj.optString("uriString")
                if (uriStr.isNotBlank()) {
                    list.add(
                        BackupFolder(
                            uriString = uriStr,
                            displayName = obj.optString("displayName", "Backup-Ordner"),
                            isPrimary = obj.optBoolean("isPrimary", false),
                            isReachable = obj.optBoolean("isReachable", true),
                            lastBackupTimestamp = obj.optLong("lastBackupTimestamp", 0L),
                            lastErrorMessage = if (obj.has("lastErrorMessage")) obj.optString("lastErrorMessage") else null
                        )
                    )
                }
            }
            synchronized(foldersLock) {
                _backupFolders.value = list
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load backup folders from prefs", e)
            synchronized(foldersLock) {
                _backupFolders.value = emptyList()
            }
        }
    }

    private fun saveFoldersToPrefsLocked(folders: List<BackupFolder>) {
        try {
            val jsonArray = JSONArray()
            folders.forEach { f ->
                val obj = JSONObject().apply {
                    put("uriString", f.uriString)
                    put("displayName", f.displayName)
                    put("isPrimary", f.isPrimary)
                    put("isReachable", f.isReachable)
                    put("lastBackupTimestamp", f.lastBackupTimestamp)
                    if (f.lastErrorMessage != null) put("lastErrorMessage", f.lastErrorMessage)
                }
                jsonArray.put(obj)
            }
            prefs.edit().putString(KEY_FOLDERS_JSON, jsonArray.toString()).commit()
            _backupFolders.value = folders
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save backup folders to prefs", e)
        }
    }

    private inline fun mutateFolderMembership(
        crossinline transform: (List<BackupFolder>) -> List<BackupFolder>
    ): List<BackupFolder> = synchronized(foldersLock) {
        val updated = transform(_backupFolders.value)
        saveFoldersToPrefsLocked(updated)
        folderConfigEpoch.incrementAndGet()
        updated
    }

    private fun updateFolderStatusesByUri(
        updatesByUri: Map<String, (BackupFolder) -> BackupFolder>
    ) {
        if (updatesByUri.isEmpty()) return
        synchronized(foldersLock) {
            val current = _backupFolders.value
            var changed = false
            val merged = current.map { existing ->
                val updater = updatesByUri[existing.uriString]
                if (updater != null) {
                    val candidate = updater(existing)
                    if (candidate != existing) {
                        changed = true
                        candidate
                    } else {
                        existing
                    }
                } else {
                    existing
                }
            }
            if (changed) {
                saveFoldersToPrefsLocked(merged)
            }
        }
    }

    /**
     * Resolves a clean, user-friendly display name from a Document tree URI.
     */
    fun resolveFolderDisplayName(uri: Uri): String {
        val docFile = try {
            DocumentFile.fromTreeUri(context, uri)
        } catch (e: Exception) {
            null
        }

        val treeDocId = try {
            DocumentsContract.getTreeDocumentId(uri)
        } catch (e: Exception) {
            null
        }

        return when {
            treeDocId != null && treeDocId.contains(":") -> {
                val parts = treeDocId.split(":", limit = 2)
                val volume = if (parts[0].equals("primary", ignoreCase = true)) "" else "/${parts[0]}"
                val subPath = parts[1].trimStart('/')
                val result = if (volume.isEmpty()) "/$subPath" else "$volume/$subPath"
                result.ifBlank { docFile?.name?.let { "/$it" } ?: "/Backup" }
            }
            !docFile?.name.isNullOrBlank() -> "/${docFile!!.name}"
            else -> uri.lastPathSegment?.let { "/$it" } ?: "/Backup"
        }
    }

    /**
     * Adds a new backup folder, takes persistable URI permissions, commits membership atomically,
     * and immediately triggers an initial backup.
     */
    suspend fun addFolder(uri: Uri): BackupFolder = withContext(Dispatchers.IO) {
        val uriStr = uri.toString()

        // Take persistent read/write permissions outside locks
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to take persistable URI permission for $uri", e)
        }

        val resolvedName = resolveFolderDisplayName(uri)
        val newDocId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
        val reachable = runCatching {
            val doc = getDocumentDirReadOnly(context, uri)
            doc != null && doc.exists() && doc.isDirectory && doc.canRead()
        }.getOrDefault(true)

        var previousUriStr: String? = null
        var addedFolder: BackupFolder? = null

        folderMembershipMutex.withLock {
            mutateFolderMembership { current ->
                val mutable = current.toMutableList()
                // Deduplicate by exact URI string OR matching SAF authority + tree document ID so reselecting
                // an unavailable folder restores access in-place without creating a duplicate entry.
                val existingIndex = mutable.indexOfFirst { existing ->
                    existing.uriString == uriStr || (
                        newDocId != null &&
                            existing.uri.scheme == uri.scheme &&
                            existing.uri.authority == uri.authority &&
                            runCatching { DocumentsContract.getTreeDocumentId(existing.uri) == newDocId }.getOrDefault(false)
                        )
                }
                previousUriStr = if (existingIndex >= 0) mutable[existingIndex].uriString else null
                val folder = if (existingIndex >= 0) {
                    val existing = mutable[existingIndex]
                    existing.copy(
                        uriString = uriStr,
                        displayName = resolvedName,
                        isReachable = reachable,
                        lastErrorMessage = if (reachable) null else existing.lastErrorMessage
                    )
                } else {
                    BackupFolder(
                        uriString = uriStr,
                        displayName = resolvedName,
                        isPrimary = false,
                        isReachable = reachable,
                        lastBackupTimestamp = 0L,
                        lastErrorMessage = null
                    )
                }
                addedFolder = folder
                if (existingIndex >= 0) {
                    mutable[existingIndex] = folder
                } else {
                    mutable.add(folder)
                }
                mutable
            }

            val prevUri = previousUriStr
            synchronized(cacheEpochLock) {
                removedFolderUrisInSession.remove(uriStr)
                if (prevUri != null) removedFolderUrisInSession.remove(prevUri)
                if (prevUri != null && prevUri != uriStr) {
                    val map = loadCachedFolderEntriesMap()
                    val oldEntries = map.remove(prevUri)
                    if (oldEntries != null) {
                        map[uriStr] = oldEntries.map { entry ->
                            entry.copy(
                                uniqueKey = entry.uniqueKey.replaceFirst(
                                    "folder::$prevUri::",
                                    "folder::$uriStr::"
                                ),
                                sourceFolderUri = uriStr
                            )
                        }
                        saveCachedFolderEntriesMap(map, commitSync = true)
                    }
                    clearParsedCacheForFolder(prevUri)
                }
                backupMutationVersion.incrementAndGet()
            }
            if (prevUri != null && prevUri != uriStr) {
                synchronized(ackLock) {
                    val ackKeys = loadAcknowledgedKeys()
                    val oldPrefix = "folder::$prevUri::"
                    val newPrefix = "folder::$uriStr::"
                    if (ackKeys.any { it.startsWith(oldPrefix) }) {
                        val migratedAck = ackKeys.map { k ->
                            if (k.startsWith(oldPrefix)) newPrefix + k.removePrefix(oldPrefix) else k
                        }.toSet()
                        saveAcknowledgedKeys(migratedAck)
                    }
                }
                if (prefs.getString(KEY_EXTERNAL_SAF_GRANTED_TREE_URI, null) == prevUri) {
                    prefs.edit().putString(KEY_EXTERNAL_SAF_GRANTED_TREE_URI, uriStr).commit()
                }
            }
        }

        val committedFolder = addedFolder!!
        // Perform initial backup of all existing saved notebooks to this folder
        backupFolderInternal(committedFolder)
        readFoldersSnapshot().find { it.uriString == uriStr } ?: committedFolder
    }

    /**
     * Designates a specific folder as the Primary storage location (Fresh Baseline Rule).
     * All other locations remain backup locations. Changing Primary always revokes any
     * previously granted device deletion permission so the user must re-confirm scope.
     */
    fun setPrimaryFolder(uriString: String) {
        clearDeletionPermission()
        clearParsedCacheForFolder(uriString)
        removeCachedEntriesForFolder(uriString)
        notebookRepository.invalidatePrimaryCachesForFolderChange()
        val updated = mutateFolderMembership { currentList ->
            currentList.map { folder ->
                folder.copy(isPrimary = (folder.uriString == uriString))
            }
        }

        val newPrimary = updated.find { it.isPrimary } ?: return
        if (!isFolderReachable(newPrimary)) return

        val allNotebooks = notebookRepository.listAllNotebooks()
        val statusUpdates = LinkedHashMap<String, (BackupFolder) -> BackupFolder>()

        for (nb in allNotebooks) {
            try {
                val fileName = ExportSharingManager.buildNotebookFileName(nb.name, defaultName = "Notizbuch")
                val promotedWords = readNotebookWordsFromFolder(newPrimary, fileName)

                val baselineWords = if (promotedWords != null) {
                    notebookRepository.saveNotebookHistoryLocalOnly(nb.id, promotedWords)
                    val primaryJson = notebookRepository.buildNotebookJsonString(nb.id, promotedWords)
                    writeNotebookJsonToFolder(newPrimary, fileName, primaryJson)
                    promotedWords
                } else {
                    val localWords = notebookRepository.loadNotebookHistoryLocalOnly(nb.id)
                    val primaryJson = notebookRepository.buildNotebookJsonString(nb.id, localWords)
                    writeNotebookJsonToFolder(newPrimary, fileName, primaryJson)
                    localWords
                }

                // Sync baseline cumulatively into Reserve Shield Backup
                notebookRepository.saveSystemBackupHistory(nb.id, baselineWords)

                // Sync baseline cumulatively into all non-primary Backup folders
                val latestFolders = readFoldersSnapshot()
                for (folder in latestFolders) {
                    if (folder.uriString == newPrimary.uriString || folder.isPrimary) {
                        val ts = System.currentTimeMillis()
                        statusUpdates[folder.uriString] = { existing ->
                            existing.copy(
                                isReachable = true,
                                lastBackupTimestamp = maxOf(existing.lastBackupTimestamp, ts),
                                lastErrorMessage = null
                            )
                        }
                        continue
                    }
                    if (!isFolderReachable(folder)) continue
                    val backupJson = notebookRepository.buildNotebookJsonString(nb.id, baselineWords)
                    if (writeNotebookJsonToFolder(folder, fileName, backupJson)) {
                        val ts = System.currentTimeMillis()
                        statusUpdates[folder.uriString] = { existing ->
                            existing.copy(
                                isReachable = true,
                                lastBackupTimestamp = maxOf(existing.lastBackupTimestamp, ts),
                                lastErrorMessage = null
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error promoting baseline for notebook ${nb.name}: ${e.message}")
            }
        }

        updateFolderStatusesByUri(statusUpdates)
    }

    /**
     * Unregisters a backup folder and releases persistable URI permissions.
     * Never auto-promotes another backup folder to Primary.
     */
    fun removeFolder(uriString: String) {
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.releasePersistableUriPermission(Uri.parse(uriString), flags)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to release persistable URI permission for $uriString", e)
        }

        var removedWasPrimary = false
        mutateFolderMembership { current ->
            removedWasPrimary = current.any { it.uriString == uriString && it.isPrimary }
            current.filterNot { it.uriString == uriString }
        }
        if (removedWasPrimary) {
            clearDeletionPermission()
            notebookRepository.invalidatePrimaryCachesForFolderChange()
        }
        synchronized(cacheEpochLock) {
            removedFolderUrisInSession.add(uriString)
            val map = loadCachedFolderEntriesMap()
            if (map.remove(uriString) != null) {
                saveCachedFolderEntriesMap(map, commitSync = true)
            }
            clearParsedCacheForFolder(uriString)
            backupMutationVersion.incrementAndGet()
        }
    }

    fun clearDeletionPermission() {
        prefs.edit()
            .remove(KEY_APP_OWNED_GRANTED_ROOT_PATH)
            .remove(KEY_EXTERNAL_SAF_GRANTED_TREE_URI)
            .commit()
    }

    fun hasExternalPrimaryFolder(): Boolean = readFoldersSnapshot().any { it.isPrimary }

    fun getDeletionPermissionState(): DeletionPermissionState {
        val activePrimary = readFoldersSnapshot().find { it.isPrimary }
        if (activePrimary == null) {
            val isGranted = notebookRepository.isDefaultPrimaryStorageWritable()
            return DeletionPermissionState(
                isGranted = isGranted,
                storageType = PrimaryStorageType.APP_OWNED,
                primaryDisplayPath = notebookRepository.getBaseDeklinationDirectory().absolutePath,
                expectedRootUriString = null
            )
        }

        val hasPersistedGrant = if (activePrimary.uri.scheme == "file") {
            true
        } else {
            runCatching {
                context.contentResolver.persistedUriPermissions.any {
                    it.uri == activePrimary.uri && it.isReadPermission && it.isWritePermission
                }
            }.getOrDefault(false)
        }
        val reachable = isFolderReachableReadOnly(activePrimary, requireWrite = true)
        val isGranted = hasPersistedGrant && reachable
        return DeletionPermissionState(
            isGranted = isGranted,
            storageType = PrimaryStorageType.EXTERNAL_SAF,
            primaryDisplayPath = activePrimary.displayName,
            expectedRootUriString = activePrimary.uriString
        )
    }

    fun grantAppOwnedDeletionPermission(): DeletionPermissionState {
        if (readFoldersSnapshot().any { it.isPrimary }) {
            return getDeletionPermissionState()
        }
        val rootPath = notebookRepository.getRootDirectory().absolutePath
        prefs.edit()
            .putString(KEY_APP_OWNED_GRANTED_ROOT_PATH, rootPath)
            .remove(KEY_EXTERNAL_SAF_GRANTED_TREE_URI)
            .commit()
        return getDeletionPermissionState()
    }

    fun grantExternalPrimaryDeletionPermission(treeUri: Uri): Boolean {
        val activePrimary = readFoldersSnapshot().find { it.isPrimary } ?: return false
        if (treeUri.scheme == "content") {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(treeUri, flags)
            } catch (e: Exception) {
                Log.w(TAG, "Failed taking persistable permission for primary deletion grant: $treeUri", e)
            }
        }

        val exactMatch = treeUri.toString() == activePrimary.uriString || runCatching {
            treeUri.authority == activePrimary.uri.authority &&
                DocumentsContract.getTreeDocumentId(treeUri) == DocumentsContract.getTreeDocumentId(activePrimary.uri)
        }.getOrDefault(false)
        if (!exactMatch) {
            return false
        }

        val writable = runCatching {
            if (treeUri.scheme == "file") {
                val f = java.io.File(treeUri.path ?: return@runCatching false)
                f.exists() && f.canWrite()
            } else {
                val doc = DocumentFile.fromTreeUri(context, treeUri)
                doc != null && doc.exists() && doc.canWrite()
            }
        }.getOrDefault(false)
        if (!writable) return false

        val newUriStr = treeUri.toString()
        mutateFolderMembership { current ->
            current.map { folder ->
                if (folder.isPrimary) {
                    folder.copy(
                        uriString = newUriStr,
                        isReachable = true,
                        lastErrorMessage = null
                    )
                } else {
                    folder
                }
            }
        }

        prefs.edit()
            .putString(KEY_EXTERNAL_SAF_GRANTED_TREE_URI, newUriStr)
            .remove(KEY_APP_OWNED_GRANTED_ROOT_PATH)
            .commit()
        return true
    }

    /**
     * Physically deletes ONLY the live notebook file(s) matching immutable [notebookId]
     * inside the configured external Primary folder (`Notebooks/` or root).
     * Never matches by display name, never deletes `Deklo_Shield_Backup.json`,
     * never deletes the folder itself or any other notebook.
     */
    fun deletePrimaryNotebookInExternalFolderWithStatus(notebookId: String): DeleteNotebookResult {
        val primary = _backupFolders.value.find { it.isPrimary } ?: return DeleteNotebookResult.Success
        val permState = getDeletionPermissionState()
        if (!permState.isGranted) {
            return DeleteNotebookResult.PermissionRequired(permState)
        }

        return try {
            if (primary.uri.scheme == "file") {
                val dir = java.io.File(primary.uri.path ?: return DeleteNotebookResult.Failure("Ungültiger Primärpfad"))
                if (!dir.exists() || !dir.isDirectory || !dir.canWrite()) {
                    return DeleteNotebookResult.PermissionRequired(permState.copy(isGranted = false))
                }
                val nbSub = java.io.File(dir, ExportSharingManager.SUBFOLDER_NOTEBOOKS)
                for (scanDir in listOf(nbSub, dir)) {
                    if (!scanDir.exists() || !scanDir.isDirectory) continue
                    val files = scanDir.listFiles() ?: continue
                    for (file in files) {
                        if (!file.isFile ||
                            !file.name.endsWith(".json", ignoreCase = true) ||
                            file.name.startsWith(".") ||
                            NotebookRepository.isCombinedShieldBackupFileName(file.name) ||
                            file.name.equals(NotebookRepository.HISTORY_FILE_NAME, ignoreCase = true) ||
                            file.name.equals(NotebookRepository.SETTINGS_FILE_NAME, ignoreCase = true)
                        ) continue
                        val fileId = runCatching {
                            NotebookRepository.extractSingleLiveNotebookId(file.readText(Charsets.UTF_8))
                        }.getOrDefault("")
                        if (fileId.isNotBlank() && fileId == notebookId) {
                            if (!file.delete() || file.exists()) {
                                return DeleteNotebookResult.Failure("Notizbuchdatei ${file.name} konnte nicht gelöscht werden")
                            }
                            prefs.edit().remove(pendingKey(primary, file.name)).commit()
                        }
                    }
                }
                DeleteNotebookResult.Success
            } else {
                val docDir = DocumentFile.fromTreeUri(context, primary.uri)
                    ?: return DeleteNotebookResult.PermissionRequired(permState.copy(isGranted = false))
                if (!docDir.exists() || !docDir.isDirectory || !docDir.canWrite()) {
                    return DeleteNotebookResult.PermissionRequired(permState.copy(isGranted = false))
                }
                val nbSub = docDir.findFile(ExportSharingManager.SUBFOLDER_NOTEBOOKS)
                for (scanDoc in listOfNotNull(nbSub, docDir)) {
                    val docs = try { scanDoc.listFiles() } catch (_: Exception) { emptyArray() }
                    for (doc in docs) {
                        val name = doc.name ?: continue
                        if (!doc.isFile ||
                            !name.endsWith(".json", ignoreCase = true) ||
                            name.startsWith(".") ||
                            NotebookRepository.isCombinedShieldBackupFileName(name) ||
                            name.equals(NotebookRepository.HISTORY_FILE_NAME, ignoreCase = true) ||
                            name.equals(NotebookRepository.SETTINGS_FILE_NAME, ignoreCase = true)
                        ) continue
                        val fileId = runCatching {
                            val txt = context.contentResolver.openInputStream(doc.uri)
                                ?.bufferedReader(Charsets.UTF_8)
                                ?.use { it.readText() }
                                .orEmpty()
                            NotebookRepository.extractSingleLiveNotebookId(txt)
                        }.getOrDefault("")
                        if (fileId.isNotBlank() && fileId == notebookId) {
                            if (!doc.delete() || doc.exists()) {
                                return DeleteNotebookResult.Failure("Notizbuchdatei $name konnte nicht gelöscht werden")
                            }
                            prefs.edit().remove(pendingKey(primary, name)).commit()
                        }
                    }
                }
                DeleteNotebookResult.Success
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting notebook $notebookId from external primary folder", e)
            DeleteNotebookResult.Failure(e.localizedMessage ?: "Löschfehler im Primärordner")
        }
    }

    fun deletePrimaryNotebookInExternalFolder(notebookId: String, notebookName: String): Boolean {
        return deletePrimaryNotebookInExternalFolderWithStatus(notebookId) is DeleteNotebookResult.Success
    }

    /**
     * Schedules a debounced backup for a specific notebook.
     * Called whenever a notebook is modified (word added/deleted/edited, settings changed, etc.).
     */
    fun scheduleBackup(notebookId: String) {
        if (_backupFolders.value.isEmpty()) return
        notebookDebounceJobs[notebookId]?.cancel()
        notebookDebounceJobs[notebookId] = scope.launch {
            delay(400) // Debounce rapid keystrokes/imports
            backupSingleNotebookInternal(notebookId)
        }
    }

    /**
     * Immediately writes/merges a single notebook to all registered Primary and Backup folders
     * without waiting for the 400ms debounce delay.
     */
    fun backupSingleNotebookNow(notebookId: String) {
        if (_backupFolders.value.isEmpty()) return
        notebookDebounceJobs[notebookId]?.cancel()
        try {
            backupSingleNotebookInternal(notebookId)
        } catch (e: Exception) {
            Log.w(TAG, "Error in immediate single-notebook backup for $notebookId: ${e.message}")
        }
    }

    /**
     * Schedules a debounced backup for all notebooks.
     */
    fun scheduleAllBackup() {
        if (_backupFolders.value.isEmpty()) return
        allBackupDebounceJob?.cancel()
        allBackupDebounceJob = scope.launch {
            delay(500)
            backupAllNotebooksInternal()
        }
    }

    private fun parseWordsFromNotebookOrHistoryJsonSafe(rawText: String): List<WordHistoryEntity>? {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("[")) {
            return runCatching { notebookRepository.parseJsonHistory(trimmed) }.getOrNull()
        }
        val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
        val historyArray = root.optJSONArray("words") ?: root.optJSONArray("history") ?: return emptyList()
        return runCatching { notebookRepository.parseJsonHistory(historyArray.toString()) }.getOrNull()
    }

    private fun patchSingleFolderNotebookMetadataJson(
        rawText: String,
        notebookId: String,
        cleanTargetName: String
    ): Pair<String, List<WordHistoryEntity>>? {
        val trimmed = rawText.trim()
        if (!trimmed.startsWith("{")) return null
        if (NotebookRepository.isCombinedShieldBackupJson(trimmed)) return null
        if (NotebookRepository.extractSingleLiveNotebookId(trimmed) != notebookId) return null
        val words = parseWordsFromNotebookOrHistoryJsonSafe(trimmed) ?: return null
        val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
        root.put("notebook_id", notebookId)
        root.put("notebook_name", cleanTargetName)
        root.put("notebookName", cleanTargetName)
        val settingsObj = root.optJSONObject("settings")
        if (settingsObj != null) {
            settingsObj.put("notebookId", notebookId)
            settingsObj.put("notebookName", cleanTargetName)
        }
        return root.toString(2) to words
    }

    private fun readTextFromDocumentFile(doc: DocumentFile): String? = runCatching {
        context.contentResolver.openInputStream(doc.uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
    }.getOrNull()

    private fun writeTextVerifiedToLocalFile(
        targetFile: java.io.File,
        content: String,
        notebookId: String,
        expectedWords: List<WordHistoryEntity>
    ): Boolean {
        val wrote = runCatching {
            val atomic = android.util.AtomicFile(targetFile)
            val stream = atomic.startWrite()
            try {
                stream.write(content.toByteArray(Charsets.UTF_8))
                atomic.finishWrite(stream)
                true
            } catch (e: Exception) {
                atomic.failWrite(stream)
                false
            }
        }.getOrDefault(false)
        if (!wrote) return false
        val readBack = runCatching { targetFile.readText(Charsets.UTF_8) }.getOrNull() ?: return false
        if (NotebookRepository.extractSingleLiveNotebookId(readBack) != notebookId) return false
        val readBackWords = parseWordsFromNotebookOrHistoryJsonSafe(readBack) ?: return false
        return notebookRepository.areHistoriesIdentical(expectedWords, readBackWords)
    }

    private fun writeTextVerifiedToDocumentFile(
        doc: DocumentFile,
        content: String,
        notebookId: String,
        expectedWords: List<WordHistoryEntity>
    ): Boolean {
        val wrote = runCatching {
            context.contentResolver.openOutputStream(doc.uri, "wt")?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
                true
            } ?: false
        }.getOrDefault(false)
        if (!wrote) return false
        val readBack = readTextFromDocumentFile(doc) ?: return false
        if (NotebookRepository.extractSingleLiveNotebookId(readBack) != notebookId) return false
        val readBackWords = parseWordsFromNotebookOrHistoryJsonSafe(readBack) ?: return false
        return notebookRepository.areHistoriesIdentical(expectedWords, readBackWords)
    }

    /**
     * Reconciles any file(s) inside [folder] matching immutable [notebookId] to [targetDisplayName]
     * strictly using that file's own existing `words`/`history` (ZERO cross-tier merge, ZERO
     * creation of missing backup files). Never deletes or overwrites based on filename or display name
     * alone: old copies are deleted ONLY when both `notebook_id == notebookId` AND read-back
     * replacement history verification proves identical contents; otherwise both copies stay untouched.
     */
    fun reconcileNotebookRenameInFolder(
        folder: BackupFolder,
        notebookId: String,
        targetDisplayName: String
    ): Boolean {
        val cleanTargetName = ExportSharingManager.stripNotebookPrefix(targetDisplayName).trim()
        if (cleanTargetName.isBlank() || NotebookRepository.isReservedPlaceholderName(cleanTargetName)) {
            return true
        }
        if (!isFolderReachable(folder)) {
            if (folder.isReachable) {
                updateFolderStatusesByUri(
                    mapOf(folder.uriString to { existing ->
                        existing.copy(isReachable = false, lastErrorMessage = "Ordner nicht erreichbar")
                    })
                )
            }
            return false
        }

        val targetFileName = ExportSharingManager.buildNotebookFileName(cleanTargetName, defaultName = "Notizbuch")
        var allSucceeded = true
        var anyChanged = false

        try {
            if (folder.uri.scheme == "file") {
                val root = java.io.File(folder.uri.path ?: return false)
                if (!root.exists() || !root.isDirectory || !root.canWrite()) return false
                val nbSub = java.io.File(root, ExportSharingManager.SUBFOLDER_NOTEBOOKS)
                val dirs = listOfNotNull(nbSub.takeIf { it.exists() && it.isDirectory }, root)
                    .distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }

                for (dir in dirs) {
                    val files = dir.listFiles { f ->
                        f.isFile &&
                            f.name.endsWith(".json", ignoreCase = true) &&
                            !f.name.startsWith(".") &&
                            !NotebookRepository.isCombinedShieldBackupFileName(f.name) &&
                            !f.name.equals(NotebookRepository.HISTORY_FILE_NAME, ignoreCase = true) &&
                            !f.name.equals(NotebookRepository.SETTINGS_FILE_NAME, ignoreCase = true)
                    } ?: continue

                    for (file in files) {
                        val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: continue
                        val (patchedJson, sourceWords) = patchSingleFolderNotebookMetadataJson(raw, notebookId, cleanTargetName)
                            ?: continue

                        val targetFile = java.io.File(dir, targetFileName)
                        val fileCanon = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                        val targetCanon = runCatching { targetFile.canonicalPath }.getOrDefault(targetFile.absolutePath)

                        if (fileCanon == targetCanon) {
                            val rootObj = runCatching { JSONObject(raw) }.getOrNull()
                            val alreadyUpdated = rootObj != null &&
                                file.name == targetFileName &&
                                rootObj.optString("notebook_name") == cleanTargetName &&
                                rootObj.optString("notebookName") == cleanTargetName &&
                                (rootObj.optJSONObject("settings")?.optString("notebookName") ?: cleanTargetName) == cleanTargetName
                            if (alreadyUpdated) continue
                            val ok = writeTextVerifiedToLocalFile(file, patchedJson, notebookId, sourceWords)
                            if (ok) {
                                anyChanged = true
                            } else {
                                runCatching { writeTextVerifiedToLocalFile(file, raw, notebookId, sourceWords) }
                                allSucceeded = false
                            }
                        } else {
                            if (targetFile.exists()) {
                                val destRaw = runCatching { targetFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
                                val destId = NotebookRepository.extractSingleLiveNotebookId(destRaw)
                                val destWords = parseWordsFromNotebookOrHistoryJsonSafe(destRaw)
                                // Leave BOTH untouched unless verified identical ID and identical history
                                if (destId != notebookId || destWords == null || !notebookRepository.areHistoriesIdentical(sourceWords, destWords)) {
                                    allSucceeded = false
                                    continue
                                }
                            }
                            val ok = writeTextVerifiedToLocalFile(targetFile, patchedJson, notebookId, sourceWords)
                            if (ok) {
                                // Delete old file strictly AFTER verified read-back with identical ID & identical words
                                if (file.delete() || !file.exists()) {
                                    migratePendingKeyIfNeeded(folder, file.name, targetFileName)
                                }
                                anyChanged = true
                            } else {
                                allSucceeded = false
                            }
                        }
                    }
                }
            } else {
                val docDir = getDocumentDirReadOnly(context, folder.uri) ?: return false
                if (!docDir.exists() || !docDir.canWrite()) return false
                val nbSub = docDir.findFile(ExportSharingManager.SUBFOLDER_NOTEBOOKS)
                val dirs = listOfNotNull(nbSub, docDir).distinctBy { it.uri }

                for (dirDoc in dirs) {
                    val docs = runCatching { dirDoc.listFiles() }.getOrDefault(emptyArray())
                    for (doc in docs) {
                        val oldFileName = doc.name ?: continue
                        if (!doc.isFile ||
                            !oldFileName.endsWith(".json", ignoreCase = true) ||
                            oldFileName.startsWith(".") ||
                            NotebookRepository.isCombinedShieldBackupFileName(oldFileName) ||
                            oldFileName.equals(NotebookRepository.HISTORY_FILE_NAME, ignoreCase = true) ||
                            oldFileName.equals(NotebookRepository.SETTINGS_FILE_NAME, ignoreCase = true)
                        ) continue

                        val raw = readTextFromDocumentFile(doc) ?: continue
                        val (patchedJson, sourceWords) = patchSingleFolderNotebookMetadataJson(raw, notebookId, cleanTargetName)
                            ?: continue

                        if (oldFileName == targetFileName) {
                            val rootObj = runCatching { JSONObject(raw) }.getOrNull()
                            val alreadyUpdated = rootObj != null &&
                                rootObj.optString("notebook_name") == cleanTargetName &&
                                rootObj.optString("notebookName") == cleanTargetName &&
                                (rootObj.optJSONObject("settings")?.optString("notebookName") ?: cleanTargetName) == cleanTargetName
                            if (alreadyUpdated) continue
                            val ok = writeTextVerifiedToDocumentFile(doc, patchedJson, notebookId, sourceWords)
                            if (ok) {
                                anyChanged = true
                            } else {
                                runCatching { writeTextVerifiedToDocumentFile(doc, raw, notebookId, sourceWords) }
                                allSucceeded = false
                            }
                        } else {
                            val existingDest = dirDoc.findFile(targetFileName)
                            if (existingDest != null && existingDest.exists()) {
                                val destRaw = readTextFromDocumentFile(existingDest).orEmpty()
                                val destId = NotebookRepository.extractSingleLiveNotebookId(destRaw)
                                val destWords = parseWordsFromNotebookOrHistoryJsonSafe(destRaw)
                                if (destId != notebookId || destWords == null || !notebookRepository.areHistoriesIdentical(sourceWords, destWords)) {
                                    // Instruction #4: leave BOTH untouched when ID cannot be verified or histories differ
                                    allSucceeded = false
                                    continue
                                }
                                val ok = writeTextVerifiedToDocumentFile(existingDest, patchedJson, notebookId, sourceWords)
                                if (ok) {
                                    if (doc.delete() || !doc.exists()) {
                                        migratePendingKeyIfNeeded(folder, oldFileName, targetFileName)
                                    }
                                    anyChanged = true
                                } else {
                                    allSucceeded = false
                                }
                            } else {
                                val newDoc = dirDoc.createFile("application/json", targetFileName)
                                val ok = newDoc != null && writeTextVerifiedToDocumentFile(newDoc, patchedJson, notebookId, sourceWords)
                                if (ok) {
                                    if (doc.delete() || !doc.exists()) {
                                        migratePendingKeyIfNeeded(folder, oldFileName, targetFileName)
                                    }
                                    anyChanged = true
                                } else {
                                    runCatching { newDoc?.delete() }
                                    allSucceeded = false
                                }
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error reconciling rename for $notebookId in ${folder.displayName}: ${e.message}")
            allSucceeded = false
        }

        if (anyChanged) {
            clearParsedCacheForFolder(folder.uriString)
            val reconciledKey = "folder::${folder.uriString}::$targetFileName"
            if (!folder.isPrimary) {
                acknowledgeDiscoveryKeys(listOf(reconciledKey))
            }
            synchronized(cacheEpochLock) {
                deletedExternalKeysInSession.remove(reconciledKey)
                backupMutationVersion.incrementAndGet()
            }
        }
        return allSucceeded
    }

    private fun migratePendingKeyIfNeeded(folder: BackupFolder, oldFileName: String, newFileName: String) {
        val oldKey = pendingKey(folder, oldFileName)
        val newKey = pendingKey(folder, newFileName)
        if (oldKey == newKey) return
        val existingOld = prefs.getString(oldKey, null) ?: return
        val editor = prefs.edit()
        if (prefs.getString(newKey, null) == null) {
            editor.putString(newKey, existingOld)
        }
        editor.remove(oldKey).commit()
    }

    /**
     * Checks all reachable registered folders for files matching [targetNamesById] whose
     * filename or embedded metadata drifted after an interrupted rename, repairing them strictly
     * without merging words or writing missing backup copies.
     * Returns `true` if any drift was detected and repaired.
     */
    fun reconcileAllNotebookDriftsInReachableFolders(targetNamesById: Map<String, String>): Boolean {
        if (targetNamesById.isEmpty()) return false
        var anyReconciled = false
        val folders = readFoldersSnapshot()
        for (folder in folders) {
            if (!isFolderReachable(folder)) continue
            val driftedIds = linkedSetOf<String>()
            try {
                if (folder.uri.scheme == "file") {
                    val root = java.io.File(folder.uri.path ?: continue)
                    val nbSub = java.io.File(root, ExportSharingManager.SUBFOLDER_NOTEBOOKS)
                    val dirsWithTags = listOfNotNull(
                        nbSub.takeIf { it.exists() && it.isDirectory }?.let { "sub" to it },
                        root.takeIf { it.exists() && it.isDirectory }?.let { "root" to it }
                    ).distinctBy { runCatching { it.second.canonicalPath }.getOrDefault(it.second.absolutePath) }
                    for ((dirTag, dir) in dirsWithTags) {
                        val files = dir.listFiles { f ->
                            f.isFile &&
                                f.name.endsWith(".json", ignoreCase = true) &&
                                !f.name.startsWith(".") &&
                                !NotebookRepository.isCombinedShieldBackupFileName(f.name) &&
                                !f.name.equals(NotebookRepository.HISTORY_FILE_NAME, ignoreCase = true) &&
                                !f.name.equals(NotebookRepository.SETTINGS_FILE_NAME, ignoreCase = true)
                        } ?: continue
                        for (f in files) {
                            val stampModified = f.lastModified()
                            val stampSize = f.length()
                            val cacheKey = "${folder.uriString}::$dirTag::${f.name}"
                            val cached = if (stampModified > 0L && stampSize > 0L) parsedExternalFileCache[cacheKey] else null
                            val cachedEntry = cached?.takeIf {
                                it.lastModified == stampModified && it.fileSize == stampSize
                            }?.entry
                            if (cachedEntry != null) {
                                val fid = cachedEntry.notebookId
                                val targetName = targetNamesById[fid]?.trim()?.takeIf { it.isNotBlank() } ?: continue
                                val expectedFileName = ExportSharingManager.buildNotebookFileName(targetName, defaultName = "Notizbuch")
                                if (f.name != expectedFileName || cached.embeddedDisplayName != targetName) {
                                    driftedIds.add(fid)
                                }
                                continue
                            }

                            val raw = runCatching { f.readText(Charsets.UTF_8) }.getOrNull() ?: continue
                            val fid = NotebookRepository.extractSingleLiveNotebookId(raw)
                            val targetName = targetNamesById[fid]?.trim()?.takeIf { it.isNotBlank() } ?: continue
                            val expectedFileName = ExportSharingManager.buildNotebookFileName(targetName, defaultName = "Notizbuch")
                            val embeddedName = runCatching {
                                val obj = JSONObject(raw)
                                ExportSharingManager.stripNotebookPrefix(
                                    obj.optString("notebook_name", obj.optString("notebookName", "")).trim()
                                ).trim()
                            }.getOrDefault("")
                            if (f.name != expectedFileName || embeddedName != targetName) {
                                driftedIds.add(fid)
                            }
                        }
                    }
                } else {
                    val docDir = getDocumentDirReadOnly(context, folder.uri) ?: continue
                    val rootChildren = listSafChildrenMeta(folder.uri, docDir)
                    val subMeta = rootChildren.firstOrNull {
                        it.isDirectory && it.name == ExportSharingManager.SUBFOLDER_NOTEBOOKS
                    }
                    val subChildren = if (subMeta != null) {
                        listSafChildrenMeta(folder.uri, subMeta.uri, subMeta.documentId) {
                            docDir.findFile(ExportSharingManager.SUBFOLDER_NOTEBOOKS)
                        }
                    } else emptyList()
                    val dirsWithChildren = listOfNotNull(
                        if (subMeta != null) "sub" to subChildren else null,
                        "root" to rootChildren
                    )
                    for ((dirTag, children) in dirsWithChildren) {
                        for (child in children) {
                            val name = child.name
                            if (child.isDirectory ||
                                !name.endsWith(".json", ignoreCase = true) ||
                                name.startsWith(".") ||
                                NotebookRepository.isCombinedShieldBackupFileName(name) ||
                                name.equals(NotebookRepository.HISTORY_FILE_NAME, ignoreCase = true) ||
                                name.equals(NotebookRepository.SETTINGS_FILE_NAME, ignoreCase = true)
                            ) continue

                            val stampModified = child.lastModified
                            val stampSize = child.fileSize
                            val cacheKey = "${folder.uriString}::$dirTag::$name"
                            val cached = if (stampModified > 0L && stampSize > 0L) parsedExternalFileCache[cacheKey] else null
                            val cachedEntry = cached?.takeIf {
                                it.lastModified == stampModified && it.fileSize == stampSize
                            }?.entry
                            if (cachedEntry != null) {
                                val fid = cachedEntry.notebookId
                                val targetName = targetNamesById[fid]?.trim()?.takeIf { it.isNotBlank() } ?: continue
                                val expectedFileName = ExportSharingManager.buildNotebookFileName(targetName, defaultName = "Notizbuch")
                                if (name != expectedFileName || cached.embeddedDisplayName != targetName) {
                                    driftedIds.add(fid)
                                }
                                continue
                            }

                            val raw = runCatching {
                                context.contentResolver.openInputStream(child.uri)
                                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            }.getOrNull() ?: continue
                            val fid = NotebookRepository.extractSingleLiveNotebookId(raw)
                            val targetName = targetNamesById[fid]?.trim()?.takeIf { it.isNotBlank() } ?: continue
                            val expectedFileName = ExportSharingManager.buildNotebookFileName(targetName, defaultName = "Notizbuch")
                            val embeddedName = runCatching {
                                val obj = JSONObject(raw)
                                ExportSharingManager.stripNotebookPrefix(
                                    obj.optString("notebook_name", obj.optString("notebookName", "")).trim()
                                ).trim()
                            }.getOrDefault("")
                            if (name != expectedFileName || embeddedName != targetName) {
                                driftedIds.add(fid)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error scanning ID drifts in ${folder.displayName}: ${e.message}")
            }

            for (fid in driftedIds) {
                val targetName = targetNamesById[fid] ?: continue
                if (reconcileNotebookRenameInFolder(folder, fid, targetName)) {
                    anyReconciled = true
                }
            }
        }
        return anyReconciled
    }

    /**
     * Handles notebook renaming asynchronously without merging words across tiers or blocking callers.
     */
    fun onNotebookRenamed(oldName: String, notebookId: String, newName: String = "") {
        scope.launch {
            notebookRepository.resumePendingNotebookRenames(
                backupManager = this@NotebookBackupManager,
                includeFullStatelessDriftScan = false
            )
        }
    }

    /**
     * Handles primary notebook deletion: cancels pending debounced writes only.
     * Strictly NEVER deletes files in external BACKUP folders or Reserve Shield storage.
     */
    fun onNotebookDeleted(notebookId: String, deletedNotebookName: String) {
        notebookDebounceJobs.remove(notebookId)?.cancel()
    }

    fun onNotebookDeleted(deletedNotebookName: String) {
        // Backups are strictly preserved when deleting primary notebooks.
    }

    /**
     * Manually triggers an immediate backup to all registered folders ("Jetzt sichern").
     */
    suspend fun backupAllNotebooks(): BackupResult = withContext(Dispatchers.IO) {
        _isBackingUp.value = true
        try {
            backupAllNotebooksInternal(replay = true)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e(TAG, "Could not synchronize notebooks", e)
            BackupResult(-1, 0, _backupFolders.value.size)
        } finally {
            _isBackingUp.value = false
        }
    }

    internal fun listSafChildrenMeta(
        treeUri: Uri,
        parentDoc: DocumentFile
    ): List<SafChildMeta> {
        val docId = runCatching { DocumentsContract.getDocumentId(parentDoc.uri) }
            .getOrElse { runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull().orEmpty() }
        return listSafChildrenMeta(treeUri, parentDoc.uri, docId) { parentDoc }
    }

    internal fun listSafChildrenMeta(
        treeUri: Uri,
        parentUri: Uri,
        parentDocId: String,
        fallbackDocProvider: (() -> DocumentFile?)? = null
    ): List<SafChildMeta> {
        if (treeUri.scheme != "file" && parentUri.scheme != "file" && parentDocId.isNotBlank()) {
            val queried = runCatching {
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                    DocumentsContract.Document.COLUMN_SIZE
                )
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val list = ArrayList<SafChildMeta>(cursor.count.coerceAtLeast(0))
                    while (cursor.moveToNext()) {
                        val cid = if (idIdx >= 0 && !cursor.isNull(idIdx)) cursor.getString(idIdx) else null
                        val cname = if (nameIdx >= 0 && !cursor.isNull(nameIdx)) cursor.getString(nameIdx) else null
                        if (cid.isNullOrBlank() || cname.isNullOrBlank()) continue
                        val mime = if (mimeIdx >= 0 && !cursor.isNull(mimeIdx)) cursor.getString(mimeIdx).orEmpty() else ""
                        val lastMod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                        val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                        val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, cid)
                        list.add(
                            SafChildMeta(
                                documentId = cid,
                                uri = childUri,
                                name = cname,
                                isDirectory = mime == DocumentsContract.Document.MIME_TYPE_DIR,
                                lastModified = lastMod,
                                fileSize = size
                            )
                        )
                    }
                    list
                }
            }.getOrNull()
            if (queried != null) return queried
        }
        val fallbackDoc = fallbackDocProvider?.invoke() ?: return emptyList()
        val docs = runCatching { fallbackDoc.listFiles() }.getOrDefault(emptyArray())
        return docs.mapNotNull { d ->
            val n = d.name ?: return@mapNotNull null
            val cid = runCatching { DocumentsContract.getDocumentId(d.uri) }.getOrDefault("")
            SafChildMeta(
                documentId = cid,
                uri = d.uri,
                name = n,
                isDirectory = d.isDirectory,
                lastModified = d.lastModified(),
                fileSize = d.length()
            )
        }
    }

    /**
     * Resolves a DocumentFile without creating any directories on disk.
     */
    fun getDocumentDirReadOnly(context: Context, uri: Uri): DocumentFile? {
        return try {
            if (uri.scheme == "file") {
                val path = uri.path ?: return null
                val file = java.io.File(path)
                if (file.exists() && file.isDirectory) DocumentFile.fromFile(file) else null
            } else {
                DocumentFile.fromTreeUri(context, uri)
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Resolves a DocumentFile from a tree URI or a file URI (for write paths).
     */
    fun getDocumentDir(context: Context, uri: Uri): DocumentFile? {
        return try {
            if (uri.scheme == "file") {
                val path = uri.path ?: return null
                val file = java.io.File(path)
                if (!file.exists()) file.mkdirs()
                DocumentFile.fromFile(file)
            } else {
                DocumentFile.fromTreeUri(context, uri)
            }
        } catch (e: Exception) {
            null
        }
    }

    fun isFolderReachableReadOnly(folder: BackupFolder, requireWrite: Boolean = false): Boolean {
        return try {
            if (folder.uri.scheme == "file") {
                val path = folder.uri.path ?: return false
                val file = java.io.File(path)
                file.exists() && file.isDirectory && file.canRead() && (!requireWrite || file.canWrite())
            } else {
                val hasPerm = context.contentResolver.persistedUriPermissions.any {
                    it.uri == folder.uri && it.isReadPermission && (!requireWrite || it.isWritePermission)
                }
                if (!hasPerm) return false
                val docDir = DocumentFile.fromTreeUri(context, folder.uri)
                docDir != null && docDir.exists() && docDir.canRead() && (!requireWrite || docDir.canWrite())
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Checks if a registered folder is currently accessible and writable.
     */
    fun isFolderReachable(folder: BackupFolder): Boolean {
        return try {
            if (folder.uri.scheme == "file") {
                val path = folder.uri.path ?: return false
                val file = java.io.File(path)
                file.exists() && file.canWrite()
            } else {
                val docDir = DocumentFile.fromTreeUri(context, folder.uri)
                docDir != null && docDir.exists() && docDir.canWrite()
            }
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Parses words from either a unified notebook JSON object or a raw JSON array.
     */
    private fun parseWordsFromNotebookOrHistoryJson(text: String): List<WordHistoryEntity> {
        val trimmed = text.trim()
        require(trimmed.isNotEmpty()) { "Empty notebook file" }
        if (trimmed.startsWith("[")) {
            return notebookRepository.parseJsonHistory(trimmed)
        }
        val root = JSONObject(trimmed)
        val historyArray = root.optJSONArray("words") ?: root.optJSONArray("history")
        return notebookRepository.parseJsonHistory(requireNotNull(historyArray).toString())
    }

    /**
     * Reads existing words for a notebook from a registered backup folder.
     * Seamlessly supports both the new `Notebooks/Notebook_<Name>.json` layout and legacy `<Name>.json` files.
     */
    private fun notebookDocument(folder: BackupFolder, fileName: String, create: Boolean): DocumentFile? {
        if (NotebookRepository.isCombinedShieldBackupFileName(fileName)) return null
        val root = getDocumentDir(context, folder.uri)
            ?: throw java.io.IOException("Cannot open ${folder.displayName}")
        check(root.exists() && root.canRead()) { "Cannot read ${folder.displayName}" }
        val clean = ExportSharingManager.stripNotebookPrefix(fileName)
        val name = ExportSharingManager.buildNotebookFileName(clean, defaultName = "Notizbuch")
        val legacy = ExportSharingManager.sanitizeFileName(clean, defaultName = "Notizbuch") + ".json"
        val sub = if (root.name.equals(ExportSharingManager.SUBFOLDER_NOTEBOOKS, true)) root
            else root.findFile(ExportSharingManager.SUBFOLDER_NOTEBOOKS)
        for (directory in listOfNotNull(sub, root).distinctBy { it.uri }) {
            for (candidate in listOf(name, legacy).distinct()) {
                directory.findFile(candidate)?.let { return it }
            }
        }
        if (!create) return null
        val directory = sub ?: root.createDirectory(ExportSharingManager.SUBFOLDER_NOTEBOOKS)
        if (directory?.uri?.scheme == "file") {
            val file = java.io.File(requireNotNull(directory.uri.path), name)
            return DocumentFile.fromFile(file)
        }
        return directory?.createFile("application/json", name)
    }

    private fun pendingKey(folder: BackupFolder, fileName: String) =
        "pending:${folder.uriString}:${ExportSharingManager.buildNotebookFileName(fileName)}"

    fun clearPendingDeletion(notebookId: String, key: String) {
        clearPendingDeletions(notebookId, listOf(key))
    }

    fun clearPendingDeletions(notebookId: String, keys: Collection<String>) {
        if (keys.isEmpty()) return
        val folders = _backupFolders.value
        if (folders.isEmpty()) return
        val nb = notebookRepository.listAllNotebooks().find { it.id == notebookId }
        val fileName = ExportSharingManager.buildNotebookFileName(nb?.name ?: notebookId, defaultName = "Notizbuch")
        for (folder in folders) {
            val prefKey = pendingKey(folder, fileName)
            val raw = prefs.getString(prefKey, null) ?: continue
            try {
                val action = JSONObject(raw)
                var changed = false
                val removedAt = action.optJSONObject("removedAt")
                if (removedAt != null) {
                    for (k in keys) {
                        if (removedAt.has(k)) {
                            removedAt.remove(k)
                            changed = true
                        }
                    }
                    action.put("removedAt", removedAt)
                }
                val removedArr = action.optJSONArray("removed")
                if (removedArr != null && removedArr.length() > 0) {
                    val keySet = keys.toSet()
                    val filteredArr = JSONArray()
                    for (i in 0 until removedArr.length()) {
                        val existing = removedArr.optString(i)
                        if (existing !in keySet) {
                            filteredArr.put(existing)
                        } else {
                            changed = true
                        }
                    }
                    action.put("removed", filteredArr)
                }
                if (changed) {
                    prefs.edit().putString(prefKey, action.toString()).commit()
                }
            } catch (_: Exception) {}
        }
    }

    private fun applyPendingBackup(folder: BackupFolder, fileName: String) {
        val key = pendingKey(folder, fileName)
        val action = prefs.getString(key, null)?.let(::JSONObject) ?: return
        val baseline = action.optString("baseline")
        val doc = notebookDocument(folder, fileName, false)
        val original = if (baseline.isNotEmpty()) baseline else doc?.let {
            context.contentResolver.openInputStream(it.uri)?.bufferedReader()?.use { reader -> reader.readText() }
                ?: throw java.io.IOException("Cannot read ${it.name}")
        }
        if (original != null) {
            val removedAtObj = action.optJSONObject("removedAt")
            val deletedAtByKey = LinkedHashMap<String, Long>()
            if (removedAtObj != null) {
                val mapKeys = removedAtObj.keys()
                while (mapKeys.hasNext()) {
                    val k = mapKeys.next()
                    val ts = removedAtObj.optLong(k, 0L)
                    if (k.isNotBlank() && ts > 0L) {
                        deletedAtByKey[k] = ts
                    }
                }
            }
            val legacyRemoved = action.optJSONArray("removed")
            for (i in 0 until (legacyRemoved?.length() ?: 0)) {
                val k = legacyRemoved?.optString(i).orEmpty()
                if (k.isNotBlank() && k !in deletedAtByKey) {
                    deletedAtByKey[k] = Long.MAX_VALUE
                }
            }

            val words = parseWordsFromNotebookOrHistoryJson(original).filterNot {
                val normKey = notebookRepository.normalizeHistoryKey(it.word, it.type)
                val deletedAt = deletedAtByKey[normKey]
                deletedAt != null && it.timestamp <= deletedAt
            }
            val json = if (original.trimStart().startsWith("{")) JSONObject(original) else JSONObject()
            val entries = notebookRepository.serializeHistoryToJson(words)
            json.put("words", entries).put("history", entries)
            check(writeNotebookJsonToFolder(folder, fileName, json.toString(2)))
        }
        check(prefs.edit().remove(key).commit())
    }

    fun readNotebookWordsFromFolder(folder: BackupFolder, fileName: String): List<WordHistoryEntity>? {
        applyPendingBackup(folder, fileName)
        val doc = notebookDocument(folder, fileName, false) ?: return null
        val text = context.contentResolver.openInputStream(doc.uri)?.bufferedReader()?.use { it.readText() }
            ?: throw java.io.IOException("Cannot read ${doc.name}")
        return parseWordsFromNotebookOrHistoryJson(text)
    }

    fun writeNotebookJsonToFolder(folder: BackupFolder, fileName: String, jsonString: String): Boolean {
        return try {
            val doc = notebookDocument(folder, fileName, true) ?: return false
            val wroteOk = if (doc.uri.scheme == "file") {
                val atomic = android.util.AtomicFile(java.io.File(requireNotNull(doc.uri.path)))
                val output = atomic.startWrite()
                try {
                    output.write(jsonString.toByteArray(Charsets.UTF_8))
                    atomic.finishWrite(output)
                    true
                } catch (failure: Exception) {
                    atomic.failWrite(output)
                    throw failure
                }
            } else {
                val output = context.contentResolver.openOutputStream(doc.uri, "wt") ?: return false
                output.use { it.write(jsonString.toByteArray(Charsets.UTF_8)) }
                true
            }
            if (wroteOk) {
                clearParsedCacheForFolder(folder.uriString)
                val actualName = doc.name ?: ExportSharingManager.buildNotebookFileName(fileName, defaultName = "Notizbuch")
                val writtenKey = "folder::${folder.uriString}::$actualName"
                if (!folder.isPrimary) {
                    acknowledgeDiscoveryKeys(listOf(writtenKey))
                }
                synchronized(cacheEpochLock) {
                    deletedExternalKeysInSession.remove(writtenKey)
                    deletedExternalKeysInSession.remove("folder::${folder.uriString}::$fileName")
                    backupMutationVersion.incrementAndGet()
                }
            }
            wroteOk
        } catch (failure: Exception) {
            Log.e(TAG, "Could not write ${folder.displayName}/$fileName", failure)
            false
        }
    }

    /**
     * Commits Primary items to the designated external Primary folder (if configured).
     * Never crashes local searches if the external folder is temporarily unplugged; instead
     * marks reachability accurately so the user is notified during manual sync.
     */
    fun commitPrimary(notebookId: String, items: List<WordHistoryEntity>): Boolean {
        val primary = readFoldersSnapshot().find { it.isPrimary } ?: return true
        if (!isFolderReachable(primary)) {
            if (primary.isReachable) {
                updateFolderStatusesByUri(
                    mapOf(primary.uriString to { existing ->
                        existing.copy(isReachable = false, lastErrorMessage = "Ordner nicht erreichbar")
                    })
                )
            }
            return false
        }
        val json = notebookRepository.buildNotebookJsonString(notebookId, items)
        val rawName = JSONObject(json).optString("notebook_name", "").trim()
        if (rawName.isBlank()) return false
        val fileName = ExportSharingManager.buildNotebookFileName(rawName)
        val success = writeNotebookJsonToFolder(primary, fileName, json)
        val ts = System.currentTimeMillis()
        updateFolderStatusesByUri(
            mapOf(primary.uriString to { existing ->
                if (success) {
                    existing.copy(
                        isReachable = true,
                        lastBackupTimestamp = maxOf(existing.lastBackupTimestamp, ts),
                        lastErrorMessage = null
                    )
                } else {
                    existing.copy(isReachable = false, lastErrorMessage = "Schreibfehler")
                }
            })
        )
        return success
    }

    fun loadHistoryFromPrimaryStrict(
        notebookId: String,
        knownNotebook: Notebook? = null
    ): ExternalPrimaryReadResult {
        val primaryFolder = readFoldersSnapshot().find { it.isPrimary } ?: return ExternalPrimaryReadResult.NotConfigured
        if (!isFolderReachable(primaryFolder)) {
            if (primaryFolder.isReachable) {
                updateFolderStatusesByUri(
                    mapOf(primaryFolder.uriString to { existing ->
                        existing.copy(isReachable = false, lastErrorMessage = "Ordner nicht erreichbar")
                    })
                )
            }
            return ExternalPrimaryReadResult.Unreachable("Ordner nicht erreichbar")
        }

        val nb = knownNotebook?.takeIf { it.id == notebookId }
            ?: notebookRepository.listAllNotebooks().find { it.id == notebookId }
            ?: return ExternalPrimaryReadResult.ReachedNotFound
        val fileName = ExportSharingManager.buildNotebookFileName(nb.name, defaultName = "Notizbuch")
        return try {
            val words = readNotebookWordsFromFolder(primaryFolder, fileName)
                ?: findNotebookWordsByIdInFolder(primaryFolder, notebookId)
            if (words != null) {
                updateFolderStatusesByUri(
                    mapOf(primaryFolder.uriString to { existing ->
                        if (existing.isReachable && existing.lastErrorMessage == null) existing
                        else existing.copy(isReachable = true, lastErrorMessage = null)
                    })
                )
                ExternalPrimaryReadResult.Reached(words)
            } else {
                ExternalPrimaryReadResult.ReachedNotFound
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed reading external primary ${primaryFolder.displayName}: ${e.message}")
            val errMsg = e.localizedMessage ?: "Lesefehler"
            updateFolderStatusesByUri(
                mapOf(primaryFolder.uriString to { existing ->
                    existing.copy(isReachable = false, lastErrorMessage = errMsg)
                })
            )
            ExternalPrimaryReadResult.Unreachable(errMsg)
        }
    }

    fun loadHistoryFromPrimaryIfReachable(
        notebookId: String,
        knownNotebook: Notebook? = null
    ): List<WordHistoryEntity>? {
        return when (val result = loadHistoryFromPrimaryStrict(notebookId, knownNotebook)) {
            is ExternalPrimaryReadResult.Reached -> result.items
            else -> null
        }
    }

    private fun findNotebookWordsByIdInFolder(folder: BackupFolder, notebookId: String): List<WordHistoryEntity>? {
        if (notebookId.isBlank()) return null
        if (folder.uri.scheme == "file") {
            val root = java.io.File(folder.uri.path ?: return null)
            val nbSub = java.io.File(root, ExportSharingManager.SUBFOLDER_NOTEBOOKS)
            for (dir in listOf(nbSub, root)) {
                if (!dir.exists() || !dir.isDirectory) continue
                val files = dir.listFiles { f ->
                    f.isFile &&
                        f.name.endsWith(".json", ignoreCase = true) &&
                        !f.name.startsWith(".") &&
                        !NotebookRepository.isCombinedShieldBackupFileName(f.name) &&
                        !f.name.equals(NotebookRepository.HISTORY_FILE_NAME, ignoreCase = true) &&
                        !f.name.equals(NotebookRepository.SETTINGS_FILE_NAME, ignoreCase = true)
                } ?: continue
                for (f in files) {
                    val raw = runCatching { f.readText(Charsets.UTF_8) }.getOrNull() ?: continue
                    if (NotebookRepository.extractSingleLiveNotebookId(raw) == notebookId) {
                        return parseWordsFromNotebookOrHistoryJsonSafe(raw)
                    }
                }
            }
        } else {
            val docDir = getDocumentDirReadOnly(context, folder.uri) ?: return null
            val rootChildren = listSafChildrenMeta(folder.uri, docDir)
            val subMeta = rootChildren.firstOrNull {
                it.isDirectory && it.name == ExportSharingManager.SUBFOLDER_NOTEBOOKS
            }
            val subChildren = if (subMeta != null) {
                listSafChildrenMeta(folder.uri, subMeta.uri, subMeta.documentId) {
                    docDir.findFile(ExportSharingManager.SUBFOLDER_NOTEBOOKS)
                }
            } else emptyList()
            for (children in listOf(subChildren, rootChildren)) {
                for (child in children) {
                    val name = child.name
                    if (child.isDirectory ||
                        !name.endsWith(".json", ignoreCase = true) ||
                        name.startsWith(".") ||
                        NotebookRepository.isCombinedShieldBackupFileName(name) ||
                        name.equals(NotebookRepository.HISTORY_FILE_NAME, ignoreCase = true) ||
                        name.equals(NotebookRepository.SETTINGS_FILE_NAME, ignoreCase = true)
                    ) continue
                    val raw = runCatching {
                        context.contentResolver.openInputStream(child.uri)
                            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull() ?: continue
                    if (NotebookRepository.extractSingleLiveNotebookId(raw) == notebookId) {
                        return parseWordsFromNotebookOrHistoryJsonSafe(raw)
                    }
                }
            }
        }
        return null
    }

    fun loadHistoryFromPrimary(notebookId: String, knownNotebook: Notebook? = null): List<WordHistoryEntity>? =
        loadHistoryFromPrimaryIfReachable(notebookId, knownNotebook)

    /**
     * Adds a new entry (or updates manual translation in-place):
     * - Primary storage receives the updated active list (preserving existing positions/timestamps).
     * - Backup storages cumulatively merge without overwriting older preserved entries and without duplicating.
     * - If a backup location is unreachable, it is skipped and marked as unreachable.
     */
    fun syncEntryAddedAsync(
        notebookId: String,
        item: WordHistoryEntity,
        fullUpdatedItems: List<WordHistoryEntity>? = null,
        editedTranslationKey: String? = null,
        includeShieldBackup: Boolean = true
    ) {
        scope.launch {
            if (includeShieldBackup) {
                try {
                    notebookRepository.writeCombinedShieldToConfiguredPrimaryOnly()
                } catch (e: Exception) {
                    Log.e(TAG, "Error syncing shield backup asynchronously", e)
                }
            }
            try {
                writeAddedEntry(notebookId, item, fullUpdatedItems, editedTranslationKey)
            } catch (e: Exception) {
                Log.e(TAG, "Error syncing added entry asynchronously", e)
            }
        }
    }

    fun syncEntryAdded(
        notebookId: String,
        item: WordHistoryEntity,
        fullUpdatedItems: List<WordHistoryEntity>? = null,
        editedTranslationKey: String? = null
    ) {
        writeAddedEntry(notebookId, item, fullUpdatedItems, editedTranslationKey)
    }

    private fun writeAddedEntry(
        notebookId: String,
        item: WordHistoryEntity,
        fullUpdatedItems: List<WordHistoryEntity>?,
        editedTranslationKey: String?
    ) = synchronized(backupIoLock) {
        val folders = readFoldersSnapshot()
        if (folders.isEmpty()) return

        val (nb, tombstones) = synchronized(notebookRepository) {
            val n = notebookRepository.listAllNotebooks().find { it.id == notebookId }
            val t = if (n != null) notebookRepository.loadDeletionTombstones(notebookId) else emptyMap()
            n to t
        }
        if (nb == null) return
        val fileName = ExportSharingManager.buildNotebookFileName(nb.name, defaultName = "Notizbuch")
        val statusUpdates = LinkedHashMap<String, (BackupFolder) -> BackupFolder>()

        for (folder in folders) {
            if (folder.isPrimary) continue
            if (!isFolderReachable(folder)) {
                if (folder.isReachable) {
                    statusUpdates[folder.uriString] = { existing ->
                        existing.copy(isReachable = false, lastErrorMessage = "Ordner nicht erreichbar")
                    }
                }
                continue
            }

            try {
                val existingBackupWords = notebookRepository.filterByTombstones(
                    readNotebookWordsFromFolder(folder, fileName).orEmpty(),
                    tombstones
                )
                val itemsToMerge = notebookRepository.filterByTombstones(
                    fullUpdatedItems ?: listOf(item),
                    tombstones
                )
                val mergedBackupWords = notebookRepository.filterByTombstones(
                    notebookRepository.mergeItemsCumulatively(
                        existingItems = existingBackupWords,
                        incomingItems = itemsToMerge,
                        editedTranslationKey = editedTranslationKey,
                        preferIncomingOnEqualTimestamp = true
                    ),
                    tombstones
                )
                val jsonToWrite = notebookRepository.buildNotebookJsonString(notebookId, mergedBackupWords)

                val success = writeNotebookJsonToFolder(folder, fileName, jsonToWrite)
                if (success) {
                    val ts = System.currentTimeMillis()
                    statusUpdates[folder.uriString] = { existing ->
                        existing.copy(
                            isReachable = true,
                            lastBackupTimestamp = maxOf(existing.lastBackupTimestamp, ts),
                            lastErrorMessage = null
                        )
                    }
                } else {
                    statusUpdates[folder.uriString] = { existing ->
                        existing.copy(isReachable = false, lastErrorMessage = "Schreibfehler")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error syncing added entry in ${folder.displayName}", e)
                val msg = e.localizedMessage
                statusUpdates[folder.uriString] = { existing ->
                    existing.copy(isReachable = false, lastErrorMessage = msg)
                }
            }
        }

        updateFolderStatusesByUri(statusUpdates)
    }

    /**
     * Deletes a single entry: removed from Primary storage AND from all Backups,
     * recording timestamped pending tombstones for any currently offline folders.
     */
    fun recordPendingEntryDeleted(
        notebookId: String,
        word: String?,
        type: String?,
        deletedAt: Long
    ): Pair<String, String?>? {
        val folders = readFoldersSnapshot()
        if (folders.isEmpty()) return null
        val nb = synchronized(notebookRepository) {
            notebookRepository.listAllNotebooks().find { it.id == notebookId }
        } ?: return null
        val fileName = ExportSharingManager.buildNotebookFileName(nb.name, defaultName = "Notizbuch")
        val normKey = if (word != null && type != null) notebookRepository.normalizeHistoryKey(word, type) else null
        if (normKey != null) {
            for (folder in folders) {
                if (folder.isPrimary) continue
                val key = pendingKey(folder, fileName)
                val action = prefs.getString(key, null)?.let(::JSONObject) ?: JSONObject()
                val removedAt = action.optJSONObject("removedAt") ?: JSONObject()
                val prev = removedAt.optLong(normKey, 0L)
                if (deletedAt > prev) {
                    removedAt.put(normKey, deletedAt)
                    action.put("removedAt", removedAt)
                    check(prefs.edit().putString(key, action.toString()).commit())
                }
            }
        }
        return fileName to normKey
    }

    fun syncEntryDeletedAsync(
        notebookId: String,
        itemId: Long,
        word: String? = null,
        type: String? = null,
        deletedAt: Long = System.currentTimeMillis(),
        fullUpdatedItems: List<WordHistoryEntity>? = null,
        preRecorded: Pair<String, String?>? = null
    ) {
        scope.launch {
            try {
                syncEntryDeleted(
                    notebookId = notebookId,
                    itemId = itemId,
                    word = word,
                    type = type,
                    deletedAt = deletedAt,
                    fullUpdatedItems = fullUpdatedItems,
                    skipPendingRecord = preRecorded != null
                )
            } catch (e: Exception) {
                Log.e(TAG, "Error syncing deleted entry asynchronously", e)
            }
        }
    }

    fun syncEntryDeleted(
        notebookId: String,
        itemId: Long,
        word: String? = null,
        type: String? = null,
        deletedAt: Long = System.currentTimeMillis(),
        fullUpdatedItems: List<WordHistoryEntity>? = null,
        skipPendingRecord: Boolean = false
    ) = synchronized(backupIoLock) {
        val folders = readFoldersSnapshot()
        if (folders.isEmpty()) return

        val nb = synchronized(notebookRepository) {
            notebookRepository.listAllNotebooks().find { it.id == notebookId }
        } ?: return
        val fileName = ExportSharingManager.buildNotebookFileName(nb.name, defaultName = "Notizbuch")
        val statusUpdates = LinkedHashMap<String, (BackupFolder) -> BackupFolder>()
        val normKey = if (word != null && type != null) notebookRepository.normalizeHistoryKey(word, type) else null

        for (folder in folders) {
            if (folder.isPrimary) continue
            if (!skipPendingRecord && normKey != null) {
                val key = pendingKey(folder, fileName)
                val action = prefs.getString(key, null)?.let(::JSONObject) ?: JSONObject()
                val removedAt = action.optJSONObject("removedAt") ?: JSONObject()
                val prev = removedAt.optLong(normKey, 0L)
                if (deletedAt > prev) {
                    removedAt.put(normKey, deletedAt)
                    action.put("removedAt", removedAt)
                    check(prefs.edit().putString(key, action.toString()).commit())
                }
            }
            if (!isFolderReachable(folder)) {
                if (folder.isReachable) {
                    statusUpdates[folder.uriString] = { existing ->
                        existing.copy(isReachable = false, lastErrorMessage = "Ordner nicht erreichbar")
                    }
                }
                continue
            }

            try {
                val existingWords = readNotebookWordsFromFolder(folder, fileName)?.toMutableList()
                val jsonToWrite = if (existingWords != null) {
                    existingWords.removeAll {
                        ((word == null || type == null) && it.id == itemId) || (word != null && type != null &&
                            it.word.trim().equals(word.trim(), ignoreCase = true) &&
                            it.type.trim().equals(type.trim(), ignoreCase = true) &&
                            it.timestamp <= deletedAt)
                    }
                    synchronized(notebookRepository) {
                        notebookRepository.buildNotebookJsonString(notebookId, existingWords)
                    }
                } else {
                    null
                }

                if (jsonToWrite != null) {
                    val success = writeNotebookJsonToFolder(folder, fileName, jsonToWrite)
                    if (success) {
                        if (normKey != null) {
                            val key = pendingKey(folder, fileName)
                            val rawPending = prefs.getString(key, null)
                            if (rawPending != null) {
                                runCatching {
                                    val action = JSONObject(rawPending)
                                    val removedAt = action.optJSONObject("removedAt")
                                    if (removedAt != null && removedAt.has(normKey)) {
                                        removedAt.remove(normKey)
                                        if (removedAt.length() == 0) action.remove("removedAt")
                                        val editor = prefs.edit()
                                        if (action.length() == 0) editor.remove(key) else editor.putString(key, action.toString())
                                        editor.commit()
                                    }
                                }
                            }
                        }
                        val ts = System.currentTimeMillis()
                        statusUpdates[folder.uriString] = { existing ->
                            existing.copy(
                                isReachable = true,
                                lastBackupTimestamp = maxOf(existing.lastBackupTimestamp, ts),
                                lastErrorMessage = null
                            )
                        }
                    } else {
                        statusUpdates[folder.uriString] = { existing ->
                            existing.copy(isReachable = false, lastErrorMessage = "Schreibfehler")
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error syncing deleted entry in ${folder.displayName}", e)
                val msg = e.localizedMessage
                statusUpdates[folder.uriString] = { existing ->
                    existing.copy(isReachable = false, lastErrorMessage = msg)
                }
            }
        }

        updateFolderStatusesByUri(statusUpdates)
    }

    /**
     * Updates ONLY the designated Primary folder (e.g. during partial type-clear or primary-only clear),
     * leaving all non-primary Backup folders completely untouched.
     */
    fun syncPrimaryOnly(notebookId: String, primaryItems: List<WordHistoryEntity>) {
        val primaryFolder = readFoldersSnapshot().find { it.isPrimary } ?: return

        if (!isFolderReachable(primaryFolder)) {
            updateFolderStatusesByUri(
                mapOf(primaryFolder.uriString to { existing ->
                    existing.copy(isReachable = false, lastErrorMessage = "Ordner nicht erreichbar")
                })
            )
            return
        }

        val nb = notebookRepository.listAllNotebooks().find { it.id == notebookId } ?: return
        val fileName = ExportSharingManager.buildNotebookFileName(nb.name, defaultName = "Notizbuch")

        try {
            val jsonToWrite = notebookRepository.buildNotebookJsonString(notebookId, primaryItems)
            val success = writeNotebookJsonToFolder(primaryFolder, fileName, jsonToWrite)
            val ts = System.currentTimeMillis()
            updateFolderStatusesByUri(
                mapOf(primaryFolder.uriString to { existing ->
                    if (success) {
                        existing.copy(
                            isReachable = true,
                            lastBackupTimestamp = maxOf(existing.lastBackupTimestamp, ts),
                            lastErrorMessage = null
                        )
                    } else {
                        existing.copy(isReachable = false, lastErrorMessage = "Schreibfehler")
                    }
                })
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error updating primary storage in ${primaryFolder.displayName}", e)
            val msg = e.localizedMessage
            updateFolderStatusesByUri(
                mapOf(primaryFolder.uriString to { existing ->
                    existing.copy(isReachable = false, lastErrorMessage = msg)
                })
            )
        }
    }

    /**
     * Syncs a promoted baseline to the Primary folder and cumulatively merges it into all Backup folders.
     */
    fun syncPromotedBaselineToAllFolders(notebookId: String, baselineItems: List<WordHistoryEntity>) {
        val folders = readFoldersSnapshot()
        if (folders.isEmpty()) return

        val nb = notebookRepository.listAllNotebooks().find { it.id == notebookId } ?: return
        val fileName = ExportSharingManager.buildNotebookFileName(nb.name, defaultName = "Notizbuch")
        val statusUpdates = LinkedHashMap<String, (BackupFolder) -> BackupFolder>()

        for (folder in folders) {
            val json = notebookRepository.buildNotebookJsonString(notebookId, baselineItems)
            val key = pendingKey(folder, fileName)
            check(prefs.edit().putString(key, JSONObject().put("baseline", json).toString()).commit())
            if (!isFolderReachable(folder)) continue
            try {
                if (writeNotebookJsonToFolder(folder, fileName, json)) {
                    check(prefs.edit().remove(key).commit())
                    val ts = System.currentTimeMillis()
                    statusUpdates[folder.uriString] = { existing ->
                        existing.copy(
                            isReachable = true,
                            lastBackupTimestamp = maxOf(existing.lastBackupTimestamp, ts),
                            lastErrorMessage = null
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error syncing promoted baseline to ${folder.displayName}: ${e.message}")
            }
        }

        updateFolderStatusesByUri(statusUpdates)
    }

    /**
     * Clears the entire log (Clear All):
     * ONLY the Primary storage is completely emptied.
     * Backups remain UNTOUCHED - they are not deleted, not emptied, not overwritten.
     */
    fun syncClearAllPrimary(notebookId: String) {
        syncPrimaryOnly(notebookId, emptyList())
        // NOTE: ALL BACKUP FOLDERS (isPrimary == false) REMAIN COMPLETELY UNTOUCHED!
    }

    private fun backupSingleNotebookInternal(notebookId: String) = synchronized(backupIoLock) {
        val folders = readFoldersSnapshot()
        if (folders.isEmpty()) return

        val snapshot = synchronized(notebookRepository) {
            val foundNb = notebookRepository.listAllNotebooks().find { it.id == notebookId } ?: return
            val words = try {
                notebookRepository.loadNotebookHistory(notebookId)
            } catch (e: Exception) {
                Log.e(TAG, "Error loading notebook $notebookId for backup", e)
                null
            } ?: return
            val tombs = notebookRepository.loadDeletionTombstones(notebookId)
            Triple(foundNb, words, tombs)
        }
        val (nb, primaryWords, tombstones) = snapshot

        val fileName = ExportSharingManager.buildNotebookFileName(nb.name, defaultName = "Notizbuch")
        val statusUpdates = LinkedHashMap<String, (BackupFolder) -> BackupFolder>()

        for (folder in folders) {
            if (folder.isPrimary) continue
            try {
                val docDir = getDocumentDir(context, folder.uri)
                if (docDir == null || !docDir.exists() || !docDir.canWrite()) {
                    if (folder.isReachable) {
                        statusUpdates[folder.uriString] = { existing ->
                            existing.copy(isReachable = false, lastErrorMessage = "Ordner nicht erreichbar")
                        }
                    }
                    continue
                }

                val existingBackupWords = notebookRepository.filterByTombstones(
                    readNotebookWordsFromFolder(folder, fileName).orEmpty(),
                    tombstones
                )
                val wordsForFolder = notebookRepository.filterByTombstones(
                    notebookRepository.mergeItemsCumulatively(
                        existingItems = existingBackupWords,
                        incomingItems = primaryWords,
                        preferIncomingOnEqualTimestamp = true
                    ),
                    tombstones
                )
                val jsonString = synchronized(notebookRepository) {
                    notebookRepository.buildNotebookJsonString(notebookId, wordsForFolder)
                }

                val success = writeNotebookJsonToFolder(folder, fileName, jsonString)
                if (success) {
                    val ts = System.currentTimeMillis()
                    statusUpdates[folder.uriString] = { existing ->
                        existing.copy(
                            isReachable = true,
                            lastBackupTimestamp = maxOf(existing.lastBackupTimestamp, ts),
                            lastErrorMessage = null
                        )
                    }
                } else {
                    statusUpdates[folder.uriString] = { existing ->
                        existing.copy(isReachable = false, lastErrorMessage = "Datei konnte nicht erstellt werden")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error writing to backup folder ${folder.displayName}", e)
                val msg = e.localizedMessage
                statusUpdates[folder.uriString] = { existing ->
                    existing.copy(isReachable = false, lastErrorMessage = msg)
                }
            }
        }

        updateFolderStatusesByUri(statusUpdates)
    }

    private fun backupFolderInternal(folder: BackupFolder) = synchronized(backupIoLock) {
        val currentTarget = readFoldersSnapshot().find { it.uriString == folder.uriString } ?: return
        val allNotebooks = synchronized(notebookRepository) { notebookRepository.listAllNotebooks() }

        try {
            val docDir = getDocumentDir(context, currentTarget.uri)
            if (docDir == null || !docDir.exists() || !docDir.canWrite()) {
                updateFolderStatusesByUri(
                    mapOf(currentTarget.uriString to { existing ->
                        existing.copy(isReachable = false, lastErrorMessage = "Ordner nicht erreichbar")
                    })
                )
                return
            }

            var writtenCount = 0
            for (nb in allNotebooks) {
                val tombstones = synchronized(notebookRepository) {
                    notebookRepository.loadDeletionTombstones(nb.id)
                }
                val fileName = ExportSharingManager.buildNotebookFileName(nb.name, defaultName = "Notizbuch")
                val existingInFolder = readNotebookWordsFromFolder(currentTarget, fileName)
                    ?.let { notebookRepository.filterByTombstones(it, tombstones) }
                val (mergedWords, jsonString) = synchronized(notebookRepository) {
                    val localPrimaryWords = notebookRepository.filterByTombstones(
                        notebookRepository.loadNotebookHistoryLocalOnly(nb.id),
                        tombstones
                    )
                    val merged = if (currentTarget.isPrimary) {
                        val resolved = existingInFolder ?: localPrimaryWords
                        if (resolved != localPrimaryWords) {
                            notebookRepository.saveNotebookHistoryLocalOnly(nb.id, resolved)
                        }
                        notebookRepository.syncInternalBackupCumulatively(nb.id, resolved, preferIncomingOnEqualTimestamp = true)
                        resolved
                    } else {
                        val currentPrimaryWords = notebookRepository.loadNotebookHistory(nb.id)
                        notebookRepository.filterByTombstones(
                            notebookRepository.mergeItemsCumulatively(
                                existingItems = existingInFolder.orEmpty(),
                                incomingItems = currentPrimaryWords,
                                preferIncomingOnEqualTimestamp = true
                            ),
                            tombstones
                        )
                    }
                    merged to notebookRepository.buildNotebookJsonString(nb.id, merged)
                }

                val success = writeNotebookJsonToFolder(currentTarget, fileName, jsonString)
                if (success) writtenCount++
            }

            val complete = writtenCount == allNotebooks.size
            val ts = System.currentTimeMillis()
            updateFolderStatusesByUri(
                mapOf(currentTarget.uriString to { existing ->
                    existing.copy(
                        isReachable = complete,
                        lastBackupTimestamp = if (complete) maxOf(existing.lastBackupTimestamp, ts) else existing.lastBackupTimestamp,
                        lastErrorMessage = if (complete) null else "Schreibfehler"
                    )
                })
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error writing initial backup to ${currentTarget.displayName}", e)
            val msg = e.localizedMessage
            updateFolderStatusesByUri(
                mapOf(currentTarget.uriString to { existing ->
                    existing.copy(isReachable = false, lastErrorMessage = msg)
                })
            )
        }
    }

    private fun hasBackupFileInFolder(folder: BackupFolder, notebookId: String, fileName: String): Boolean {
        val clean = ExportSharingManager.stripNotebookPrefix(fileName)
        val prefixed = ExportSharingManager.buildNotebookFileName(clean, defaultName = "Notizbuch")
        val legacy = ExportSharingManager.sanitizeFileName(clean, defaultName = "Notizbuch") + ".json"

        return try {
            if (folder.uri.scheme == "file") {
                val root = java.io.File(folder.uri.path ?: return false)
                val sub = java.io.File(root, ExportSharingManager.SUBFOLDER_NOTEBOOKS)
                for (dir in listOf(sub, root)) {
                    if (!dir.exists() || !dir.isDirectory) continue
                    for (candidate in listOf(prefixed, legacy).distinct()) {
                        if (NotebookRepository.isCombinedShieldBackupFileName(candidate)) continue
                        val f = java.io.File(dir, candidate)
                        if (f.exists() && f.isFile && f.length() > 0L) return true
                    }
                    dir.listFiles { f ->
                        f.isFile &&
                            f.name.endsWith(".json", ignoreCase = true) &&
                            !f.name.startsWith(".") &&
                            !NotebookRepository.isCombinedShieldBackupFileName(f.name)
                    }?.forEach { f ->
                        val fid = runCatching {
                            NotebookRepository.extractSingleLiveNotebookId(f.readText(Charsets.UTF_8))
                        }.getOrDefault("")
                        if (fid.isNotBlank() && fid == notebookId) return true
                    }
                }
                false
            } else {
                val root = getDocumentDirReadOnly(context, folder.uri) ?: return false
                val sub = if (root.name.equals(ExportSharingManager.SUBFOLDER_NOTEBOOKS, true)) root
                    else root.findFile(ExportSharingManager.SUBFOLDER_NOTEBOOKS)
                for (dir in listOfNotNull(sub, root).distinctBy { it.uri }) {
                    for (candidate in listOf(prefixed, legacy).distinct()) {
                        if (NotebookRepository.isCombinedShieldBackupFileName(candidate)) continue
                        val doc = dir.findFile(candidate)
                        if (doc != null && doc.exists() && doc.isFile) return true
                    }
                }
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun writeCombinedShieldJsonSafelyToDocumentFile(
        existingTarget: DocumentFile?,
        parentDir: DocumentFile,
        jsonContent: String
    ): Boolean {
        if (!NotebookRepository.isCombinedShieldBackupJson(jsonContent)) return false
        return try {
            val tempName = ".deklo_shield_tmp_${System.currentTimeMillis()}.json"
            val tempDoc = parentDir.createFile("application/json", tempName) ?: return false
            val bytes = jsonContent.toByteArray(Charsets.UTF_8)
            val tempWrote = runCatching {
                context.contentResolver.openOutputStream(tempDoc.uri, "wt")?.use { out ->
                    out.write(bytes)
                    out.flush()
                    true
                } ?: false
            }.getOrDefault(false)
            val tempVerified = tempWrote && runCatching {
                val readBack = context.contentResolver.openInputStream(tempDoc.uri)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                NotebookRepository.isCombinedShieldBackupJson(readBack)
            }.getOrDefault(false)

            if (!tempVerified) {
                runCatching { tempDoc.delete() }
                return false
            }

            if (existingTarget == null) {
                if (runCatching { tempDoc.renameTo(NotebookRepository.COMBINED_SHIELD_FILE_NAME) }.getOrDefault(false)) {
                    val finalDoc = parentDir.findFile(NotebookRepository.COMBINED_SHIELD_FILE_NAME) ?: tempDoc
                    val finalOk = runCatching {
                        val checkText = context.contentResolver.openInputStream(finalDoc.uri)
                            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                        NotebookRepository.isCombinedShieldBackupJson(checkText)
                    }.getOrDefault(false)
                    if (finalOk) return true
                }
                val createdTarget = parentDir.createFile("application/json", NotebookRepository.COMBINED_SHIELD_FILE_NAME)
                val fallbackOk = if (createdTarget != null) {
                    val w = runCatching {
                        context.contentResolver.openOutputStream(createdTarget.uri, "wt")?.use { out ->
                            out.write(bytes)
                            out.flush()
                            true
                        } ?: false
                    }.getOrDefault(false)
                    w && runCatching {
                        val checkText = context.contentResolver.openInputStream(createdTarget.uri)
                            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                        NotebookRepository.isCombinedShieldBackupJson(checkText)
                    }.getOrDefault(false)
                } else false
                runCatching { tempDoc.delete() }
                return fallbackOk
            }

            val previousValidText = runCatching {
                context.contentResolver.openInputStream(existingTarget.uri)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()?.takeIf { NotebookRepository.isCombinedShieldBackupJson(it) }

            val overwroteOk = runCatching {
                context.contentResolver.openOutputStream(existingTarget.uri, "wt")?.use { out ->
                    out.write(bytes)
                    out.flush()
                    true
                } ?: false
            }.getOrDefault(false)
            val targetVerified = overwroteOk && runCatching {
                val checkText = context.contentResolver.openInputStream(existingTarget.uri)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                NotebookRepository.isCombinedShieldBackupJson(checkText)
            }.getOrDefault(false)

            if (!targetVerified && previousValidText != null) {
                runCatching {
                    context.contentResolver.openOutputStream(existingTarget.uri, "wt")?.use { out ->
                        out.write(previousValidText.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }
            }
            runCatching { tempDoc.delete() }
            targetVerified
        } catch (e: Exception) {
            Log.w(TAG, "Combined Shield safe SAF write failed: ${e.message}")
            false
        }
    }

    /**
     * Safely writes ONE combined Shield backup (`Deklo_Shield_Backup.json`) at the root of [folder].
     * Uses staged write + JSON validation so failures never destroy an existing valid backup.
     */
    fun writeCombinedShieldJsonSafelyToFolder(folder: BackupFolder, jsonContent: String): Boolean {
        if (!NotebookRepository.isCombinedShieldBackupJson(jsonContent)) return false
        return try {
            if (folder.uri.scheme == "file") {
                val dirPath = folder.uri.path ?: return false
                val dir = java.io.File(dirPath)
                if (!dir.exists() || !dir.isDirectory || !dir.canWrite()) return false
                val targetFile = java.io.File(dir, NotebookRepository.COMBINED_SHIELD_FILE_NAME)
                notebookRepository.writeCombinedShieldJsonSafelyToLocalFile(targetFile, jsonContent)
            } else {
                val hasPerm = context.contentResolver.persistedUriPermissions.any {
                    it.uri == folder.uri && it.isReadPermission && it.isWritePermission
                }
                if (!hasPerm) return false
                val docDir = DocumentFile.fromTreeUri(context, folder.uri) ?: return false
                if (!docDir.exists() || !docDir.isDirectory || !docDir.canWrite()) return false
                val existingTarget = docDir.findFile(NotebookRepository.COMBINED_SHIELD_FILE_NAME)
                writeCombinedShieldJsonSafelyToDocumentFile(existingTarget, docDir, jsonContent)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Combined Shield safe SAF write failed in ${folder.displayName}: ${e.message}")
            false
        }
    }

    fun writeCombinedShieldToExternalPrimaryOnly(jsonContent: String): Boolean {
        val primaryFolder = readFoldersSnapshot().find { it.isPrimary } ?: return false
        val ok = writeCombinedShieldJsonSafelyToFolder(primaryFolder, jsonContent)
        val ts = System.currentTimeMillis()
        val reachableAfter = if (ok) true else isFolderReachableReadOnly(primaryFolder, requireWrite = true)
        updateFolderStatusesByUri(
            mapOf(primaryFolder.uriString to { existing ->
                if (ok) {
                    existing.copy(
                        isReachable = true,
                        lastBackupTimestamp = maxOf(existing.lastBackupTimestamp, ts),
                        lastErrorMessage = null
                    )
                } else {
                    existing.copy(
                        isReachable = reachableAfter,
                        lastErrorMessage = "Shield-Backup fehlgeschlagen"
                    )
                }
            })
        )
        return ok
    }

    /**
     * Lists lazy descriptors for `Deklo_Shield_Backup.json` across registered Primary and Backup folders
     * without reading full contents until cache validation requests it.
     */
    fun listCombinedShieldDescriptorsFromRegisteredFolders(): List<ExternalCombinedShieldDescriptor> {
        val folders = readFoldersSnapshot()
        if (folders.isEmpty()) return emptyList()
        val out = mutableListOf<ExternalCombinedShieldDescriptor>()
        for (folder in folders) {
            if (!isFolderReachableReadOnly(folder, requireWrite = false)) continue
            try {
                if (folder.uri.scheme == "file") {
                    val root = java.io.File(folder.uri.path ?: continue)
                    val sub = java.io.File(root, ExportSharingManager.SUBFOLDER_NOTEBOOKS)
                    val candidates = listOf(
                        java.io.File(root, NotebookRepository.COMBINED_SHIELD_FILE_NAME),
                        java.io.File(sub, NotebookRepository.COMBINED_SHIELD_FILE_NAME)
                    )
                    val target = candidates.firstOrNull { it.exists() && it.isFile && it.length() > 0L } ?: continue
                    out.add(
                        ExternalCombinedShieldDescriptor(
                            fileName = target.name,
                            lastModified = target.lastModified(),
                            fileSize = target.length(),
                            sourceLabel = shortenPathMiddle(folder.displayName, 24),
                            sourceFolderUri = folder.uriString,
                            readTextLazy = {
                                val raw = runCatching { target.readText(Charsets.UTF_8).trim() }.getOrNull().orEmpty()
                                if (NotebookRepository.isCombinedShieldBackupJson(raw)) raw else null
                            }
                        )
                    )
                } else {
                    val docDir = getDocumentDirReadOnly(context, folder.uri) ?: continue
                    val rootChildren = listSafChildrenMeta(folder.uri, docDir)
                    var targetMeta = rootChildren.firstOrNull {
                        !it.isDirectory && it.name == NotebookRepository.COMBINED_SHIELD_FILE_NAME && it.fileSize > 0L
                    }
                    if (targetMeta == null) {
                        val subMeta = rootChildren.firstOrNull {
                            it.isDirectory && it.name == ExportSharingManager.SUBFOLDER_NOTEBOOKS
                        }
                        if (subMeta != null) {
                            targetMeta = listSafChildrenMeta(folder.uri, subMeta.uri, subMeta.documentId) {
                                docDir.findFile(ExportSharingManager.SUBFOLDER_NOTEBOOKS)
                            }.firstOrNull {
                                !it.isDirectory && it.name == NotebookRepository.COMBINED_SHIELD_FILE_NAME && it.fileSize > 0L
                            }
                        }
                    }
                    if (targetMeta == null) continue
                    val targetUri = targetMeta.uri
                    out.add(
                        ExternalCombinedShieldDescriptor(
                            fileName = targetMeta.name,
                            lastModified = targetMeta.lastModified,
                            fileSize = targetMeta.fileSize,
                            sourceLabel = shortenPathMiddle(folder.displayName, 24),
                            sourceFolderUri = folder.uriString,
                            readTextLazy = {
                                val raw = runCatching {
                                    context.contentResolver.openInputStream(targetUri)
                                        ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }?.trim().orEmpty()
                                }.getOrNull().orEmpty()
                                if (NotebookRepository.isCombinedShieldBackupJson(raw)) raw else null
                            }
                        )
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Read-only combined Shield scan note for ${folder.displayName}: ${e.message}")
            }
        }
        return out
    }

    /**
     * Strictly read-only scan of `Deklo_Shield_Backup.json` across all registered Primary and Backup folders.
     */
    fun readCombinedShieldRecordsFromRegisteredFolders(): List<ExternalCombinedShieldRecord> {
        return listCombinedShieldDescriptorsFromRegisteredFolders().mapNotNull { desc ->
            val raw = desc.readTextLazy() ?: return@mapNotNull null
            ExternalCombinedShieldRecord(
                fileName = desc.fileName,
                lastModified = desc.lastModified,
                rawText = raw,
                sourceLabel = desc.sourceLabel,
                sourceFolderUri = desc.sourceFolderUri
            )
        }
    }

    /**
     * Manual "Jetzt sichern" (Backup Now):
     * - Builds ONE combined Shield JSON (`Deklo_Shield_Backup.json`) containing every saved Primary notebook
     *   (active, inactive, and saved 0-word notebooks; excluding Deklo placeholder and backup-only notebooks).
     * - Writes ONE copy in the configured Primary folder and ONE copy in each added external Backup folder.
     * - Never creates per-notebook JSON files, never creates a separate Shield directory, and never deletes existing backups.
     */
    private fun backupAllNotebooksInternal(replay: Boolean = false): BackupResult = synchronized(backupIoLock) {
        val combinedJson = synchronized(notebookRepository) {
            notebookRepository.buildCombinedShieldBackupJsonString()
        } ?: return BackupResult(
            totalWritten = 0,
            successfulFolders = 0,
            totalFolders = 0,
            primarySucceeded = false,
            hasSavedNotebooks = false,
            failedDestinationLabels = emptyList()
        )

        val folders = readFoldersSnapshot()
        val nonPrimaryFolders = folders.filter { !it.isPrimary }
        val statusUpdates = LinkedHashMap<String, (BackupFolder) -> BackupFolder>()
        val failedDestinations = mutableListOf<String>()
        var totalWritten = 0

        // 1. Write ONE copy into configured Primary folder (external Primary if set, else default Primary)
        val externalPrimary = folders.find { it.isPrimary }
        val primarySucceeded = if (externalPrimary != null) {
            val ok = writeCombinedShieldJsonSafelyToFolder(externalPrimary, combinedJson)
            if (ok) {
                totalWritten++
                val ts = System.currentTimeMillis()
                statusUpdates[externalPrimary.uriString] = { existing ->
                    existing.copy(
                        isReachable = true,
                        lastBackupTimestamp = maxOf(existing.lastBackupTimestamp, ts),
                        lastErrorMessage = null
                    )
                }
            } else {
                failedDestinations.add(externalPrimary.displayName)
                val reachableAfter = isFolderReachableReadOnly(externalPrimary, requireWrite = true)
                statusUpdates[externalPrimary.uriString] = { existing ->
                    existing.copy(
                        isReachable = reachableAfter,
                        lastErrorMessage = "Shield-Backup fehlgeschlagen"
                    )
                }
            }
            ok
        } else {
            val localPrimaryFile = java.io.File(
                notebookRepository.getNotebooksDirectory(),
                NotebookRepository.COMBINED_SHIELD_FILE_NAME
            )
            val ok = notebookRepository.writeCombinedShieldJsonSafelyToLocalFile(localPrimaryFile, combinedJson)
            if (ok) {
                totalWritten++
            } else {
                failedDestinations.add("Primary")
            }
            ok
        }

        // 2. Write ONE copy into each added external Backup folder (!isPrimary)
        var successfulExternalFolders = 0
        for (folder in nonPrimaryFolders) {
            val ok = writeCombinedShieldJsonSafelyToFolder(folder, combinedJson)
            if (ok) {
                successfulExternalFolders++
                totalWritten++
                val ts = System.currentTimeMillis()
                statusUpdates[folder.uriString] = { existing ->
                    existing.copy(
                        isReachable = true,
                        lastBackupTimestamp = maxOf(existing.lastBackupTimestamp, ts),
                        lastErrorMessage = null
                    )
                }
            } else {
                failedDestinations.add(folder.displayName)
                val reachableAfter = isFolderReachableReadOnly(folder, requireWrite = true)
                statusUpdates[folder.uriString] = { existing ->
                    existing.copy(
                        isReachable = reachableAfter,
                        lastErrorMessage = "Shield-Backup fehlgeschlagen"
                    )
                }
            }
        }

        updateFolderStatusesByUri(statusUpdates)

        return BackupResult(
            totalWritten = totalWritten,
            successfulFolders = successfulExternalFolders,
            totalFolders = nonPrimaryFolders.size,
            primarySucceeded = primarySucceeded,
            hasSavedNotebooks = true,
            failedDestinationLabels = failedDestinations
        )
    }

    /**
     * Executes a full, strictly verified manual synchronization across:
     * 1. Main History (Room database <-> Active Notebook)
     * 2. All Internal Notebooks (`System_Backups/Notizbücher/` + `Notebooks/`)
     * 3. Internal System Backups (`System_Backups/`)
     * 4. External History Storage (`System_Backups/history.json` + configured SAF folder)
     * 5. All Configured External Primary and Backup Folders
     *
     * Never masks unreachable/unwritable storage failures or reports false success.
     */
    suspend fun runFullSynchronization(
        liveRoomHistoryProvider: (suspend () -> List<WordHistoryEntity>)? = null,
        onRoomHistoryReconciled: (suspend (List<WordHistoryEntity>) -> Unit)? = null,
        externalHistoryStorage: ExternalHistoryStorage? = null
    ): FullSyncReport = fullSyncMutex.withLock {
        withContext(Dispatchers.IO) {
            _isBackingUp.value = true
            try {
                val roomItems = runCatching { liveRoomHistoryProvider?.invoke() }.getOrNull().orEmpty()
                val targetResults = mutableListOf<SyncTargetResult>()

                data class NotebookSyncState(
                    val notebook: Notebook,
                    val primaryItems: List<WordHistoryEntity>,
                    val backupItems: List<WordHistoryEntity>,
                    val localSavedOk: Boolean,
                    val systemBackupOk: Boolean
                )

                val allNotebooks = notebookRepository.listAllNotebooks()
                val activeId = notebookRepository.getActiveNotebookId()
                val notebookStates = mutableListOf<NotebookSyncState>()

                // Step 1 & 2: Reconcile Primary state per notebook and verify Internal Notebooks + System_Backups
                synchronized(notebookRepository) {
                    for (nb in allNotebooks) {
                        val tombstones = notebookRepository.loadDeletionTombstones(nb.id)
                        val primaryReconciled = notebookRepository.reconcileNotebookPrimaryHistory(
                            notebookId = nb.id,
                            liveRoomItems = if (nb.id == activeId) roomItems else null
                        )
                        val localSavedOk = notebookRepository.saveNotebookHistoryLocalOnly(nb.id, primaryReconciled)

                        val existingSys = notebookRepository.filterByTombstones(
                            notebookRepository.loadSystemBackupHistory(nb.id),
                            tombstones
                        )
                        val mergedBackup = if (primaryReconciled.isNotEmpty()) {
                            notebookRepository.filterByTombstones(
                                notebookRepository.mergeItemsCumulatively(
                                    existingItems = existingSys,
                                    incomingItems = primaryReconciled,
                                    preferIncomingOnEqualTimestamp = true
                                ),
                                tombstones
                            )
                        } else {
                            existingSys
                        }
                        val sysSavedOk = notebookRepository.saveSystemBackupHistory(nb.id, mergedBackup) &&
                            notebookRepository.loadSystemBackupHistory(nb.id).size == mergedBackup.size

                        notebookStates.add(
                            NotebookSyncState(
                                notebook = nb,
                                primaryItems = primaryReconciled,
                                backupItems = mergedBackup,
                                localSavedOk = localSavedOk,
                                systemBackupOk = sysSavedOk
                            )
                        )
                    }
                }

                // Update Room DB for Main History to match the reconciled active notebook (or empty if no saved notebooks exist)
                val activeState = notebookStates.find { it.notebook.id == activeId } ?: notebookStates.firstOrNull()
                val mainHistoryItems = activeState?.primaryItems.orEmpty()
                val roomSyncError = try {
                    onRoomHistoryReconciled?.invoke(mainHistoryItems)
                    null
                } catch (e: Exception) {
                    e.localizedMessage ?: "Room sync failed"
                }
                targetResults.add(
                    SyncTargetResult(
                        targetType = SyncTargetType.MAIN_DATABASE,
                        displayName = activeState?.notebook?.name ?: NotebookRepository.PLACEHOLDER_NOTEBOOK_NAME,
                        syncedItemCount = mainHistoryItems.size,
                        notebookCount = if (notebookStates.isEmpty()) 0 else 1,
                        succeeded = roomSyncError == null,
                        errorMessage = roomSyncError
                    )
                )

                val allInternalOk = notebookStates.all { it.localSavedOk }
                targetResults.add(
                    SyncTargetResult(
                        targetType = SyncTargetType.INTERNAL_NOTEBOOKS,
                        displayName = NotebookRepository.NOTEBOOKS_SUBFOLDER,
                        syncedItemCount = notebookStates.sumOf { it.primaryItems.size },
                        notebookCount = notebookStates.size,
                        succeeded = allInternalOk,
                        errorMessage = if (allInternalOk) null else "Local storage write verification failed"
                    )
                )

                val allSystemBackupsOk = if (notebookStates.isEmpty()) {
                    true
                } else {
                    notebookRepository.writeCombinedShieldToConfiguredPrimaryOnly(roomItems)
                }
                targetResults.add(
                    SyncTargetResult(
                        targetType = SyncTargetType.SYSTEM_BACKUPS,
                        displayName = NotebookRepository.COMBINED_SHIELD_FILE_NAME,
                        syncedItemCount = notebookStates.sumOf { it.backupItems.size },
                        notebookCount = notebookStates.size,
                        succeeded = allSystemBackupsOk,
                        errorMessage = if (allSystemBackupsOk) null else "System backup write verification failed"
                    )
                )

                // Step 4: Verify ExternalHistoryStorage (`history.json` + optional configured SAF folder)
                if (externalHistoryStorage != null) {
                    val activeTombstones = if (activeId.isNotBlank()) {
                        notebookRepository.loadDeletionTombstones(activeId)
                    } else emptyMap()
                    val existingExternalHistory = notebookRepository.filterByTombstones(
                        externalHistoryStorage.loadHistory(),
                        activeTombstones
                    )
                    val activeBackupOrPrimary = activeState?.backupItems?.ifEmpty { activeState.primaryItems }.orEmpty()
                    val mergedExternalHistory = if (activeBackupOrPrimary.isNotEmpty()) {
                        notebookRepository.filterByTombstones(
                            notebookRepository.mergeItemsCumulatively(
                                existingItems = existingExternalHistory,
                                incomingItems = activeBackupOrPrimary,
                                preferIncomingOnEqualTimestamp = true
                            ),
                            activeTombstones
                        )
                    } else {
                        existingExternalHistory
                    }
                    val (extOk, extErr) = externalHistoryStorage.saveHistoryWithVerification(mergedExternalHistory)
                    targetResults.add(
                        SyncTargetResult(
                            targetType = SyncTargetType.EXTERNAL_HISTORY,
                            displayName = externalHistoryStorage.getFolderName()
                                .takeIf { externalHistoryStorage.hasFolderUri() && it.isNotBlank() }
                                ?: ExternalHistoryStorage.FILE_NAME,
                            syncedItemCount = if (extOk) mergedExternalHistory.size else 0,
                            notebookCount = 1,
                            succeeded = extOk,
                            errorMessage = extErr
                        )
                    )
                }

                // Step 5: Sync and verify every configured external Primary & Backup folder
                val folders = readFoldersSnapshot()
                val statusUpdates = LinkedHashMap<String, (BackupFolder) -> BackupFolder>()
                for (folder in folders) {
                    val roleType = if (folder.isPrimary) {
                        SyncTargetType.EXTERNAL_PRIMARY_FOLDER
                    } else {
                        SyncTargetType.EXTERNAL_BACKUP_FOLDER
                    }

                    if (!isFolderReachable(folder)) {
                        statusUpdates[folder.uriString] = { existing ->
                            existing.copy(isReachable = false, lastErrorMessage = "Ordner nicht erreichbar")
                        }
                        targetResults.add(
                            SyncTargetResult(
                                targetType = roleType,
                                displayName = folder.displayName,
                                syncedItemCount = 0,
                                notebookCount = 0,
                                succeeded = false,
                                errorMessage = "Ordner nicht erreichbar"
                            )
                        )
                        continue
                    }

                    try {
                        var folderWrittenNotebooks = 0
                        var folderSyncedItems = 0
                        var folderError: String? = null

                        synchronized(backupIoLock) {
                            for (state in notebookStates) {
                                val nb = state.notebook
                                val tombstones = synchronized(notebookRepository) {
                                    notebookRepository.loadDeletionTombstones(nb.id)
                                }
                                val fileName = ExportSharingManager.buildNotebookFileName(nb.name, defaultName = "Notizbuch")
                                val wordsForFolder = if (folder.isPrimary) {
                                    applyPendingBackup(folder, fileName)
                                    state.primaryItems
                                } else {
                                    val existingInFolder = notebookRepository.filterByTombstones(
                                        readNotebookWordsFromFolder(folder, fileName).orEmpty(),
                                        tombstones
                                    )
                                    val sourceBackup = state.backupItems.ifEmpty { state.primaryItems }
                                    notebookRepository.filterByTombstones(
                                        notebookRepository.mergeItemsCumulatively(
                                            existingItems = existingInFolder,
                                            incomingItems = sourceBackup,
                                            preferIncomingOnEqualTimestamp = true
                                        ),
                                        tombstones
                                    )
                                }

                                val jsonString = synchronized(notebookRepository) {
                                    notebookRepository.buildNotebookJsonString(nb.id, wordsForFolder)
                                }
                                val wrote = writeNotebookJsonToFolder(folder, fileName, jsonString)
                                val verified = if (wrote) {
                                    runCatching {
                                        val readBack = readNotebookWordsFromFolder(folder, fileName)
                                        readBack != null && readBack.size == wordsForFolder.size
                                    }.getOrDefault(false)
                                } else false

                                if (wrote && verified) {
                                    prefs.edit().remove(pendingKey(folder, fileName)).commit()
                                    folderWrittenNotebooks++
                                    folderSyncedItems += wordsForFolder.size
                                } else {
                                    folderError = "Schreib- oder Verifizierungsfehler: ${nb.name}"
                                }
                            }
                        }

                        val complete = folderWrittenNotebooks == notebookStates.size && folderError == null
                        val ts = System.currentTimeMillis()
                        statusUpdates[folder.uriString] = { existing ->
                            existing.copy(
                                isReachable = complete,
                                lastBackupTimestamp = if (complete) maxOf(existing.lastBackupTimestamp, ts) else existing.lastBackupTimestamp,
                                lastErrorMessage = if (complete) null else (folderError ?: "Schreibfehler")
                            )
                        }
                        targetResults.add(
                            SyncTargetResult(
                                targetType = roleType,
                                displayName = folder.displayName,
                                syncedItemCount = if (complete) folderSyncedItems else 0,
                                notebookCount = folderWrittenNotebooks,
                                succeeded = complete,
                                errorMessage = folderError
                            )
                        )
                    } catch (e: Exception) {
                        val msg = e.localizedMessage ?: "Synchronisierungsfehler"
                        statusUpdates[folder.uriString] = { existing ->
                            existing.copy(isReachable = false, lastErrorMessage = msg)
                        }
                        targetResults.add(
                            SyncTargetResult(
                                targetType = roleType,
                                displayName = folder.displayName,
                                syncedItemCount = 0,
                                notebookCount = 0,
                                succeeded = false,
                                errorMessage = msg
                            )
                        )
                    }
                }

                updateFolderStatusesByUri(statusUpdates)

                val isOverallSuccess = targetResults.all { it.succeeded }
                val totalSynchronizedItems = maxOf(
                    mainHistoryItems.size,
                    targetResults.filter { it.succeeded }.maxOfOrNull { it.syncedItemCount } ?: 0
                )

                FullSyncReport(
                    isOverallSuccess = isOverallSuccess,
                    targets = targetResults,
                    totalSynchronizedItems = totalSynchronizedItems,
                    completedAt = System.currentTimeMillis()
                )
            } finally {
                _isBackingUp.value = false
            }
        }
    }

    /**
     * Checks reachability of any explicitly configured external Primary folder (`isPrimary == true`)
     * without scanning, discovering, or auto-registering files from it at startup.
     */
    fun checkExternalPrimaryReachability(): Pair<Boolean, String?> {
        val externalPrimary = readFoldersSnapshot().find { it.isPrimary } ?: return true to null
        val reachable = isFolderReachableReadOnly(externalPrimary, requireWrite = false)
        if (!reachable) {
            updateFolderStatusesByUri(
                mapOf(externalPrimary.uriString to { existing ->
                    existing.copy(isReachable = false, lastErrorMessage = "Ordner nicht erreichbar")
                })
            )
            return false to externalPrimary.displayName
        }
        return true to externalPrimary.displayName
    }

    // =========================================================================
    // Discovery Acknowledgements & Unreachable Folder Cache
    // =========================================================================

    fun acknowledgeShieldFile(fileName: String) {
        if (fileName.isBlank()) return
        acknowledgeDiscoveryKeys(listOf("shield::$fileName"))
    }

    fun acknowledgeDiscoveryKeys(keys: Collection<String>) {
        if (keys.isEmpty()) return
        synchronized(ackLock) {
            val current = loadAcknowledgedKeys().toMutableSet()
            var changed = false
            for (k in keys) {
                if (k.isNotBlank() && current.add(k)) changed = true
            }
            if (changed) saveAcknowledgedKeys(current)
        }
    }

    private fun removeAcknowledgedKeys(keys: Collection<String>) {
        if (keys.isEmpty()) return
        synchronized(ackLock) {
            val current = loadAcknowledgedKeys().toMutableSet()
            if (current.removeAll(keys.toSet())) {
                saveAcknowledgedKeys(current)
            }
        }
    }

    private fun loadAcknowledgedKeys(): Set<String> {
        return prefs.getStringSet(KEY_ACKNOWLEDGED_DISCOVERY_KEYS, emptySet())?.toSet() ?: emptySet()
    }

    private fun saveAcknowledgedKeys(keys: Set<String>) {
        prefs.edit().putStringSet(KEY_ACKNOWLEDGED_DISCOVERY_KEYS, keys.toSet()).commit()
    }

    private fun ensureDiscoverySeededIfNeeded(
        rawShieldEntries: List<BackupNotebookEntry>,
        reachableExternalEntries: List<BackupNotebookEntry>
    ) {
        if (prefs.getBoolean(KEY_ACKNOWLEDGED_SEEDED, false)) return
        synchronized(ackLock) {
            if (prefs.getBoolean(KEY_ACKNOWLEDGED_SEEDED, false)) return
            val initial = (rawShieldEntries + reachableExternalEntries).map { it.uniqueKey }.toSet()
            if (initial.isNotEmpty()) {
                val merged = loadAcknowledgedKeys().toMutableSet().apply { addAll(initial) }
                saveAcknowledgedKeys(merged)
            }
            prefs.edit().putBoolean(KEY_ACKNOWLEDGED_SEEDED, true).commit()
        }
    }

    private fun loadCachedFolderEntriesMap(): MutableMap<String, List<BackupNotebookEntry>> {
        val raw = prefs.getString(KEY_CACHED_FOLDER_ENTRIES_JSON, null) ?: return LinkedHashMap()
        return try {
            val root = JSONObject(raw)
            val map = LinkedHashMap<String, List<BackupNotebookEntry>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val folderUri = keys.next()
                val arr = root.optJSONArray(folderUri) ?: continue
                val list = mutableListOf<BackupNotebookEntry>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val fileName = o.optString("fileName")
                    val uniqueKey = o.optString("uniqueKey")
                    val displayName = o.optString("displayName").trim()
                    val wordCount = o.optInt("wordCount", 0)
                    if (NotebookRepository.isCombinedShieldBackupFileName(fileName) ||
                        uniqueKey.startsWith("shield::", ignoreCase = true) ||
                        displayName.isBlank() ||
                        NotebookRepository.isInternalUuidNotebookId(displayName) ||
                        (wordCount == 0 && NotebookRepository.isAppDefaultPlaceholderName(displayName))
                    ) continue
                    list.add(
                        BackupNotebookEntry(
                            uniqueKey = uniqueKey,
                            notebookId = o.optString("notebookId"),
                            displayName = displayName,
                            wordCount = wordCount,
                            lastModified = o.optLong("lastModified", 0L),
                            themeColorId = o.optString("themeColorId", "")
                                .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                                ?: "nat_fern",
                            sourceType = BackupNotebookSourceType.EXTERNAL_FOLDER,
                            sourceLabel = o.optString("sourceLabel"),
                            sourceFolderUri = o.optString("sourceFolderUri").ifBlank { folderUri },
                            fileName = fileName
                        )
                    )
                }
                map[folderUri] = list
            }
            map
        } catch (_: Throwable) {
            LinkedHashMap()
        }
    }

    private fun removeCachedEntriesForFolder(folderUri: String) {
        synchronized(cacheEpochLock) {
            val map = loadCachedFolderEntriesMap()
            if (map.remove(folderUri) != null) {
                saveCachedFolderEntriesMap(map, commitSync = true)
            }
            clearParsedCacheForFolder(folderUri)
            backupMutationVersion.incrementAndGet()
        }
    }

    private fun serializeCachedFolderEntriesMap(map: Map<String, List<BackupNotebookEntry>>): String {
        val root = JSONObject()
        for ((folderUri, list) in map) {
            val arr = JSONArray()
            for (e in list) {
                arr.put(
                    JSONObject().apply {
                        put("uniqueKey", e.uniqueKey)
                        put("notebookId", e.notebookId)
                        put("displayName", e.displayName)
                        put("wordCount", e.wordCount)
                        put("lastModified", e.lastModified)
                        put("themeColorId", e.themeColorId)
                        put("sourceLabel", e.sourceLabel)
                        put("sourceFolderUri", e.sourceFolderUri ?: folderUri)
                        put("fileName", e.fileName)
                    }
                )
            }
            root.put(folderUri, arr)
        }
        return root.toString()
    }

    private fun saveCachedFolderEntriesMap(map: Map<String, List<BackupNotebookEntry>>, commitSync: Boolean = false) {
        val encoded = serializeCachedFolderEntriesMap(map)
        val existing = prefs.getString(KEY_CACHED_FOLDER_ENTRIES_JSON, null)
        if (existing == encoded) return
        val editor = prefs.edit().putString(KEY_CACHED_FOLDER_ENTRIES_JSON, encoded)
        if (commitSync) {
            editor.commit()
        } else {
            editor.apply()
        }
    }

    /**
     * Atomically versioned strictly read-only scan across Shield and external Backup folders.
     * Ensures stale/in-flight scans cannot overwrite `KEY_CACHED_FOLDER_ENTRIES_JSON` or revive
     * deleted backup entries / removed folders, and batches cache persistence into a single write.
     */
    suspend fun scanBackupSnapshotVersioned(
        knownPrimaryNotebooks: List<Notebook>? = null
    ): VersionedBackupScan = withContext(Dispatchers.IO) {
        val startVersion = backupMutationVersion.get()
        val rawShieldEntries = try {
            notebookRepository.listSystemBackupNotebooks(knownPrimaryNotebooks)
        } catch (e: Exception) {
            Log.w(TAG, "Error listing shield backup notebooks: ${e.message}")
            emptyList()
        }

        val currentFolders = readFoldersSnapshot()
        val statusUpdates = LinkedHashMap<String, (BackupFolder) -> BackupFolder>()
        val reachableEntriesByFolder = LinkedHashMap<String, List<BackupNotebookEntry>>()
        var anyRegisteredFolderReadable = false

        for (folder in currentFolders) {
            if (folder.isPrimary) {
                val primaryReachable = isFolderReachableReadOnly(folder, requireWrite = true)
                if (primaryReachable) anyRegisteredFolderReadable = true
                statusUpdates[folder.uriString] = { existing ->
                    existing.copy(
                        isReachable = primaryReachable,
                        lastErrorMessage = if (primaryReachable) null else "Ordner nicht erreichbar"
                    )
                }
                continue
            }
            if (isFolderReachableReadOnly(folder, requireWrite = false)) {
                anyRegisteredFolderReadable = true
                runCatching { scanExternalBackupFolder(folder) }
                    .onSuccess { reachableEntriesByFolder[folder.uriString] = it }
            }
        }

        ensureDiscoverySeededIfNeeded(
            rawShieldEntries = rawShieldEntries,
            reachableExternalEntries = reachableEntriesByFolder.values.flatten()
        )

        val hasLocalPrimaryDir = runCatching {
            val base = notebookRepository.getRootDirectoryReadOnly().parentFile?.parentFile
            base != null && java.io.File(base, NotebookRepository.NOTEBOOKS_SUBFOLDER).let {
                it.exists() && it.isDirectory && it.canRead()
            }
        }.getOrDefault(false)
        val shieldDir = notebookRepository.getAppShieldBackupsDirectoryReadOnly()
        val shieldReadable = hasLocalPrimaryDir ||
            anyRegisteredFolderReadable ||
            notebookRepository.getShieldTreeUri() != null ||
            (shieldDir.exists() && shieldDir.isDirectory && shieldDir.canRead()) ||
            rawShieldEntries.isNotEmpty()

        synchronized(ackLock) {
            val currentAcknowledged = loadAcknowledgedKeys().toMutableSet()
            var ackChanged = false
            if (shieldReadable) {
                val presentShieldKeys = rawShieldEntries.map { it.uniqueKey }.toSet()
                val staleShieldKeys = currentAcknowledged.filter {
                    it.startsWith("shield::") && it !in presentShieldKeys
                }
                if (staleShieldKeys.isNotEmpty()) {
                    currentAcknowledged.removeAll(staleShieldKeys.toSet())
                    ackChanged = true
                }
                if (currentAcknowledged.addAll(presentShieldKeys)) {
                    ackChanged = true
                }
            }
            for (folder in currentFolders) {
                if (folder.isPrimary) continue
                val scannedEntries = reachableEntriesByFolder[folder.uriString] ?: continue
                val presentKeys = scannedEntries.map { it.uniqueKey }.toSet()
                val folderPrefix = "folder::${folder.uriString}::"
                val staleFolderKeys = currentAcknowledged.filter {
                    it.startsWith(folderPrefix) && it !in presentKeys
                }
                if (staleFolderKeys.isNotEmpty()) {
                    currentAcknowledged.removeAll(staleFolderKeys.toSet())
                    ackChanged = true
                }
                if (currentAcknowledged.addAll(presentKeys)) {
                    ackChanged = true
                }
            }
            if (ackChanged) {
                saveAcknowledgedKeys(currentAcknowledged)
            }
        }

        val liveFoldersAfterScan = readFoldersSnapshot()
        val liveExternalFolderUris = liveFoldersAfterScan.filter { !it.isPrimary }.map { it.uriString }.toSet()
        val folderScans = mutableListOf<ExternalBackupFolderScan>()
        var isStaleAfterScan = false

        synchronized(cacheEpochLock) {
            isStaleAfterScan = backupMutationVersion.get() != startVersion
            val cacheMap = loadCachedFolderEntriesMap()

            for (folder in currentFolders) {
                if (folder.isPrimary) continue
                if (folder.uriString in removedFolderUrisInSession || folder.uriString !in liveExternalFolderUris) {
                    statusUpdates.remove(folder.uriString)
                    cacheMap.remove(folder.uriString)
                    continue
                }

                val scannedEntries = reachableEntriesByFolder[folder.uriString]
                if (scannedEntries == null) {
                    val errMsg = "Ordner nicht erreichbar"
                    val marked = folder.copy(isReachable = false, lastErrorMessage = errMsg)
                    statusUpdates[folder.uriString] = { existing ->
                        existing.copy(isReachable = false, lastErrorMessage = errMsg)
                    }
                    val preservedCached = cacheMap[folder.uriString].orEmpty()
                        .filterNot { it.uniqueKey in deletedExternalKeysInSession }
                    folderScans.add(
                        ExternalBackupFolderScan(
                            folder = marked,
                            entries = preservedCached,
                            isReachable = false,
                            errorMessage = errMsg
                        )
                    )
                } else {
                    val filteredEntries = scannedEntries.filterNot { it.uniqueKey in deletedExternalKeysInSession }
                    if (!isStaleAfterScan) {
                        cacheMap[folder.uriString] = filteredEntries
                    }
                    val marked = folder.copy(isReachable = true, lastErrorMessage = null)
                    statusUpdates[folder.uriString] = { existing ->
                        existing.copy(isReachable = true, lastErrorMessage = null)
                    }
                    folderScans.add(
                        ExternalBackupFolderScan(
                            folder = marked,
                            entries = filteredEntries,
                            isReachable = true,
                            errorMessage = null
                        )
                    )
                }
            }

            if (!isStaleAfterScan) {
                saveCachedFolderEntriesMap(cacheMap, commitSync = false)
            }
        }

        updateFolderStatusesByUri(statusUpdates)

        VersionedBackupScan(
            snapshot = BackupScanSnapshot(
                shieldEntries = rawShieldEntries,
                externalFolderScans = folderScans
            ),
            startVersion = startVersion,
            isStaleAfterScan = isStaleAfterScan
        )
    }

    suspend fun scanBackupSnapshot(): BackupScanSnapshot =
        scanBackupSnapshotVersioned(null).snapshot

    /**
     * Strictly read-only discovery scan across configured backup tiers only:
     * 1. External Backup folders (`!isPrimary`) explicitly configured by the user
     * 2. System-Backup / Shield folder (`Documents/Deklo_Shield_Backups/`)
     *
     * Never scans other locations, never auto-discovers files into Primary, and never writes or deletes files.
     */
    suspend fun scanSyncDiscoveryCandidates(): SyncDiscoveryResult = withContext(Dispatchers.IO) {
        val unavailable = mutableListOf<String>()
        val groups = mutableListOf<SyncDiscoveryGroup>()
        val acknowledged = loadAcknowledgedKeys()

        // 1. External Backup folders explicitly configured by the user (non-primary)
        val externalBackupFolders = _backupFolders.value.filter { !it.isPrimary }
        for (folder in externalBackupFolders) {
            if (!isFolderReachableReadOnly(folder, requireWrite = false)) {
                unavailable.add(folder.displayName)
                continue
            }
            val rawEntries = runCatching { scanExternalBackupFolder(folder) }.getOrDefault(emptyList())
            val newForFolder = rawEntries
                .filter { it.uniqueKey !in acknowledged }
                .map { entry ->
                    SyncDiscoveryCandidate(
                        uniqueKey = entry.uniqueKey,
                        source = SyncDiscoverySource.EXTERNAL_BACKUP_FOLDER,
                        notebookId = entry.notebookId,
                        displayName = entry.displayName,
                        wordCount = entry.wordCount,
                        lastModified = entry.lastModified,
                        themeColorId = entry.themeColorId,
                        sourceLabel = folder.displayName,
                        sourceFolderUri = folder.uriString,
                        fileName = entry.fileName
                    )
                }
            if (newForFolder.isNotEmpty()) {
                groups.add(
                    SyncDiscoveryGroup(
                        source = SyncDiscoverySource.EXTERNAL_BACKUP_FOLDER,
                        sourceLabel = folder.displayName,
                        folderUri = folder.uriString,
                        candidates = newForFolder.sortedBy { it.displayName.lowercase(Locale.ROOT) }
                    )
                )
            }
        }

        // 2. System-Backup / Shield (`Documents/Deklo_Shield_Backups/`)
        val rawShield = runCatching { notebookRepository.listSystemBackupNotebooks() }.getOrDefault(emptyList())
        val newShield = rawShield
            .filter { it.uniqueKey !in acknowledged }
            .map { entry ->
                SyncDiscoveryCandidate(
                    uniqueKey = entry.uniqueKey,
                    source = SyncDiscoverySource.SYSTEM_BACKUP,
                    notebookId = entry.notebookId,
                    displayName = entry.displayName,
                    wordCount = entry.wordCount,
                    lastModified = entry.lastModified,
                    themeColorId = entry.themeColorId,
                    sourceLabel = entry.sourceLabel,
                    sourceFolderUri = entry.sourceFolderUri,
                    fileName = entry.fileName
                )
            }
        if (newShield.isNotEmpty()) {
            groups.add(
                SyncDiscoveryGroup(
                    source = SyncDiscoverySource.SYSTEM_BACKUP,
                    sourceLabel = "Documents/${NotebookRepository.SHIELD_BACKUPS_DIR_NAME}",
                    folderUri = null,
                    candidates = newShield.sortedBy { it.displayName.lowercase(Locale.ROOT) }
                )
            )
        }

        SyncDiscoveryResult(
            groups = groups,
            inaccessibleFolderLabels = unavailable.distinct()
        )
    }

    /**
     * Confirms user-selected newly discovered backup entries inside their matching backup tab ONLY
     * (never moving or importing backup files into Primary notebooks automatically).
     */
    suspend fun confirmSyncDiscoverySelection(selected: List<SyncDiscoveryCandidate>): Int = withContext(Dispatchers.IO) {
        if (selected.isEmpty()) return@withContext 0
        var confirmed = 0
        val keysToAck = mutableListOf<String>()

        for (candidate in selected) {
            when (candidate.source) {
                SyncDiscoverySource.PRIMARY_NOTEBOOKS -> Unit
                SyncDiscoverySource.EXTERNAL_BACKUP_FOLDER,
                SyncDiscoverySource.SYSTEM_BACKUP -> {
                    keysToAck.add(candidate.uniqueKey)
                    confirmed++
                }
            }
        }

        if (keysToAck.isNotEmpty()) {
            acknowledgeDiscoveryKeys(keysToAck)
        }
        confirmed
    }

    /**
     * Discovers confirmed notebook snapshots stored across BOTH Reserve Shield (`Documents/Deklo_Shield_Backups/`)
     * and reachable registered external Backup folders.
     */
    suspend fun listAllBackupNotebooks(): List<BackupNotebookEntry> = withContext(Dispatchers.IO) {
        val snapshot = scanBackupSnapshot()
        (snapshot.shieldEntries + snapshot.externalFolderScans.flatMap { it.entries })
            .sortedWith(String.CASE_INSENSITIVE_ORDER.let { cmp ->
                Comparator { a, b -> cmp.compare(a.displayName.trim(), b.displayName.trim()) }
            })
    }

    private fun scanExternalBackupFolder(folder: BackupFolder): List<BackupNotebookEntry> {
        val shortFolderLabel = shortenPathMiddle(folder.displayName, 22)
        val rawEntries = mutableListOf<BackupNotebookEntry>()

        if (folder.uri.scheme == "file") {
            val dir = java.io.File(folder.uri.path ?: return emptyList())
            val nbSub = java.io.File(dir, ExportSharingManager.SUBFOLDER_NOTEBOOKS)
            val dirsWithTags = listOfNotNull(
                nbSub.takeIf { it.exists() && it.isDirectory }?.let { "sub" to it },
                dir.takeIf { it.exists() && it.isDirectory }?.let { "root" to it }
            )
            for ((dirTag, scanDir) in dirsWithTags) {
                val files = scanDir.listFiles { f ->
                    f.isFile &&
                        f.name.endsWith(".json", ignoreCase = true) &&
                        !f.name.startsWith(".") &&
                        !NotebookRepository.isCombinedShieldBackupFileName(f.name) &&
                        !f.name.equals(NotebookRepository.HISTORY_FILE_NAME, ignoreCase = true) &&
                        !f.name.equals(NotebookRepository.SETTINGS_FILE_NAME, ignoreCase = true)
                } ?: continue
                for (f in files) {
                    try {
                        val stampModified = f.lastModified()
                        val stampSize = f.length()
                        val cacheKey = "${folder.uriString}::$dirTag::${f.name}"
                        val canCache = stampModified > 0L && stampSize > 0L
                        val cached = if (canCache) parsedExternalFileCache[cacheKey] else null
                        if (cached != null &&
                            cached.lastModified == stampModified &&
                            cached.fileSize == stampSize &&
                            cached.folderLabel == shortFolderLabel
                        ) {
                            cached.entry?.let { rawEntries.add(it) }
                            continue
                        }

                        val text = f.readText(Charsets.UTF_8).trim()
                        val parsed = parseBackupEntryMetadataWithEmbedded(
                            text = text,
                            fileName = f.name,
                            lastModified = stampModified,
                            folder = folder,
                            folderLabel = shortFolderLabel
                        )
                        if (canCache) {
                            parsedExternalFileCache[cacheKey] = CachedParsedExternalFile(
                                lastModified = stampModified,
                                fileSize = stampSize,
                                folderLabel = shortFolderLabel,
                                entry = parsed.entry,
                                embeddedDisplayName = parsed.embeddedDisplayName
                            )
                        }
                        parsed.entry?.let { rawEntries.add(it) }
                    } catch (_: Exception) {}
                }
            }
        } else {
            val docDir = getDocumentDirReadOnly(context, folder.uri) ?: return emptyList()
            val rootChildren = listSafChildrenMeta(folder.uri, docDir)
            val subMeta = rootChildren.firstOrNull {
                it.isDirectory && it.name == ExportSharingManager.SUBFOLDER_NOTEBOOKS
            }
            val subChildren = if (subMeta != null) {
                listSafChildrenMeta(folder.uri, subMeta.uri, subMeta.documentId) {
                    docDir.findFile(ExportSharingManager.SUBFOLDER_NOTEBOOKS)
                }
            } else emptyList()
            val dirsWithTags = listOfNotNull(
                if (subMeta != null) "sub" to subChildren else null,
                "root" to rootChildren
            )
            for ((dirTag, children) in dirsWithTags) {
                for (child in children) {
                    val name = child.name
                    if (child.isDirectory ||
                        !name.endsWith(".json", ignoreCase = true) ||
                        name.startsWith(".") ||
                        NotebookRepository.isCombinedShieldBackupFileName(name) ||
                        name.equals(NotebookRepository.HISTORY_FILE_NAME, ignoreCase = true) ||
                        name.equals(NotebookRepository.SETTINGS_FILE_NAME, ignoreCase = true)
                    ) continue
                    try {
                        val stampModified = child.lastModified
                        val stampSize = child.fileSize
                        val cacheKey = "${folder.uriString}::$dirTag::$name"
                        val canCache = stampModified > 0L && stampSize > 0L
                        val cached = if (canCache) parsedExternalFileCache[cacheKey] else null
                        if (cached != null &&
                            cached.lastModified == stampModified &&
                            cached.fileSize == stampSize &&
                            cached.folderLabel == shortFolderLabel
                        ) {
                            cached.entry?.let { rawEntries.add(it) }
                            continue
                        }

                        val text = context.contentResolver.openInputStream(child.uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }?.trim()
                            ?: continue
                        val parsed = parseBackupEntryMetadataWithEmbedded(
                            text = text,
                            fileName = name,
                            lastModified = stampModified,
                            folder = folder,
                            folderLabel = shortFolderLabel
                        )
                        if (canCache) {
                            parsedExternalFileCache[cacheKey] = CachedParsedExternalFile(
                                lastModified = stampModified,
                                fileSize = stampSize,
                                folderLabel = shortFolderLabel,
                                entry = parsed.entry,
                                embeddedDisplayName = parsed.embeddedDisplayName
                            )
                        }
                        parsed.entry?.let { rawEntries.add(it) }
                    } catch (_: Exception) {}
                }
            }
        }

        // Deduplicate within a single external folder (by immutable notebookId if present, else normalized displayName)
        return rawEntries
            .groupBy { entry ->
                if (entry.notebookId.startsWith("nb_")) entry.notebookId
                else entry.displayName.trim().lowercase(Locale.ROOT)
            }
            .values
            .mapNotNull { group ->
                group.maxByOrNull { entry ->
                    val prefixScore = if (entry.fileName.startsWith(ExportSharingManager.NOTEBOOK_FILE_PREFIX, ignoreCase = true)) 1_000_000_000L else 0L
                    val wordScore = entry.wordCount.toLong() * 1000L
                    prefixScore + wordScore + (entry.lastModified / 1000L)
                }
            }
    }

    private fun parseBackupEntryMetadataWithEmbedded(
        text: String,
        fileName: String,
        lastModified: Long,
        folder: BackupFolder,
        folderLabel: String
    ): ParsedExternalMetaResult {
        if (text.isEmpty()) return ParsedExternalMetaResult(null, "")
        if (NotebookRepository.isCombinedShieldBackupFileName(fileName) ||
            NotebookRepository.isCombinedShieldBackupJson(text)
        ) {
            return ParsedExternalMetaResult(null, "")
        }
        val strippedFileStem = ExportSharingManager.stripNotebookPrefix(
            fileName.removeSuffix(".json").removeSuffix(".JSON")
        ).substringBefore("__").trim()
        val fallbackName = strippedFileStem

        var displayName = fallbackName
        var embeddedDisplayName = ""
        var resolvedNotebookId = ""
        var wordCount = 0
        var themeColorId = "nat_fern"

        if (text.startsWith("[")) {
            val parsedItems = notebookRepository.parseJsonHistory(text)
            if (parsedItems.isEmpty() || displayName.isBlank() || NotebookRepository.isInternalUuidNotebookId(displayName)) {
                return ParsedExternalMetaResult(null, "")
            }
            wordCount = parsedItems.size
        } else if (text.startsWith("{")) {
            val root = JSONObject(text)
            val arr = root.optJSONArray("words") ?: root.optJSONArray("history") ?: return ParsedExternalMetaResult(null, "")
            val parsedItems = if (arr.length() > 0) notebookRepository.parseJsonHistory(arr.toString()) else emptyList()
            if (arr.length() > 0 && parsedItems.isEmpty()) return ParsedExternalMetaResult(null, "")
            wordCount = parsedItems.size
            resolvedNotebookId = root.optString("notebook_id", root.optString("notebookId", "")).trim()
            val rawName = root.optString("notebook_name").ifBlank { root.optString("notebookName") }.trim()
            embeddedDisplayName = ExportSharingManager.stripNotebookPrefix(rawName).trim()
            val settingsObj = root.optJSONObject("settings")
            var parsedSettings: NotebookSettings? = null
            if (settingsObj != null) {
                val parsed = NotebookSettings.parseFromExportSettingsJson(settingsObj, "")
                parsedSettings = parsed
                themeColorId = parsed.themeColorId
                if (resolvedNotebookId.isBlank()) {
                    resolvedNotebookId = parsed.notebookId
                }
            }
            val effectiveRawName = rawName.ifBlank { parsedSettings?.notebookName.orEmpty() }.trim()
            if (effectiveRawName.isNotBlank()) {
                displayName = ExportSharingManager.stripNotebookPrefix(effectiveRawName).trim()
                    .ifBlank { fallbackName }
            }
            val hasCustom = parsedSettings != null && NotebookRepository.hasCustomNotebookSettingsPublic(parsedSettings)
            val hasExplicitIdentity = resolvedNotebookId.isNotBlank() || effectiveRawName.isNotBlank()
            if (wordCount == 0 && !hasExplicitIdentity && !hasCustom) return ParsedExternalMetaResult(null, embeddedDisplayName)

            val isUuidStub = NotebookRepository.isInternalUuidNotebookId(resolvedNotebookId) &&
                (effectiveRawName.isBlank() || effectiveRawName.equals(resolvedNotebookId, ignoreCase = true))
            val isUuidDisplayName = NotebookRepository.isInternalUuidNotebookId(displayName)
            if (displayName.isBlank() || isUuidStub || isUuidDisplayName) {
                return ParsedExternalMetaResult(null, embeddedDisplayName)
            }
            if (wordCount == 0 && !hasCustom && NotebookRepository.isAppDefaultPlaceholderName(displayName)) {
                return ParsedExternalMetaResult(null, embeddedDisplayName)
            }
        } else {
            return ParsedExternalMetaResult(null, "")
        }

        val entry = BackupNotebookEntry(
            uniqueKey = "folder::${folder.uriString}::$fileName",
            notebookId = resolvedNotebookId.ifBlank {
                ExportSharingManager.sanitizeFileName(displayName, defaultName = displayName)
            },
            displayName = displayName,
            wordCount = wordCount,
            lastModified = lastModified,
            themeColorId = themeColorId,
            sourceType = BackupNotebookSourceType.EXTERNAL_FOLDER,
            sourceLabel = folderLabel,
            sourceFolderUri = folder.uriString,
            fileName = fileName
        )
        return ParsedExternalMetaResult(entry, embeddedDisplayName)
    }

    /**
     * Reads full words and optional settings for a selected [BackupNotebookEntry].
     */
    suspend fun readBackupNotebookSnapshot(entry: BackupNotebookEntry): Pair<List<WordHistoryEntity>, NotebookSettings?> =
        withContext(Dispatchers.IO) {
            val raw = requireNotNull(readBackupNotebookRawJson(entry)) { "Cannot read ${entry.fileName}" }
            notebookRepository.extractSingleNotebookSnapshotFromRaw(
                rawText = raw,
                fallbackFileName = entry.fileName,
                notebookId = entry.notebookId,
                displayName = entry.displayName
            ) ?: (emptyList<WordHistoryEntity>() to null)
        }

    /**
     * Reads raw JSON text for a selected [BackupNotebookEntry] for export/promotion.
     */
    suspend fun exportLatestBackupNotebook(
        entry: BackupNotebookEntry,
        liveRoomItems: List<WordHistoryEntity>? = null
    ): String? {
        val archivedJson = readBackupNotebookRawJson(entry)
        return synchronized(notebookRepository) {
            val notebook = notebookRepository.listAllNotebooks().firstOrNull {
                (entry.notebookId.isNotBlank() && it.id == entry.notebookId) ||
                    it.name.equals(entry.displayName, ignoreCase = true)
            } ?: return@synchronized archivedJson?.let {
                notebookRepository.extractSingleNotebookJsonStringFromRaw(
                    rawText = it,
                    notebookId = entry.notebookId,
                    displayName = entry.displayName
                ) ?: it
            }
            val tombstones = notebookRepository.loadDeletionTombstones(notebook.id)
            val archiveWords = archivedJson?.let {
                notebookRepository.extractSingleNotebookSnapshotFromRaw(
                    rawText = it,
                    fallbackFileName = entry.fileName,
                    notebookId = notebook.id,
                    displayName = entry.displayName
                )?.first
            }.orEmpty()
            val archive = notebookRepository.filterByTombstones(archiveWords, tombstones)
            val latest = notebookRepository.reconcileNotebookPrimaryHistory(notebook.id, liveRoomItems)
            val entries = notebookRepository.filterByTombstones(
                notebookRepository.mergeItemsCumulatively(
                    existingItems = archive,
                    incomingItems = latest,
                    preferIncomingOnEqualTimestamp = true
                ),
                tombstones
            )
            notebookRepository.buildNotebookJsonString(notebook.id, entries)
        }
    }

    suspend fun readBackupNotebookRawJson(entry: BackupNotebookEntry): String? =
        withContext(Dispatchers.IO) {
            if (entry.sourceType == BackupNotebookSourceType.SYSTEM_BACKUP) {
                return@withContext notebookRepository.readSystemBackupRawJson(
                    fileName = entry.fileName,
                    sourceFolderUri = entry.sourceFolderUri,
                    notebookId = entry.notebookId
                )
            }
            val folderUri = entry.sourceFolderUri ?: return@withContext null
            val folder = _backupFolders.value.find { it.uriString == folderUri }
                ?: BackupFolder(uriString = folderUri, displayName = entry.sourceLabel)
            try {
                synchronized(backupIoLock) {
                    applyPendingBackup(folder, entry.fileName)
                    val doc = notebookDocument(folder, entry.fileName, false) ?: return@synchronized null
                    context.contentResolver.openInputStream(doc.uri)?.bufferedReader()?.use { it.readText() }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed reading backup notebook raw JSON for ${entry.displayName}: ${e.message}")
                null
            }
        }

    /**
     * Deletes strictly the targeted external backup file (`entry.fileName`) from its registered external Backup folder.
     * In-app deletion of Shield (`SYSTEM_BACKUP`) entries is strictly prohibited and always returns `false`.
     */
    suspend fun deleteBackupNotebookEntry(entry: BackupNotebookEntry): Boolean =
        withContext(Dispatchers.IO) {
            if (entry.sourceType == BackupNotebookSourceType.SYSTEM_BACKUP) {
                Log.i(TAG, "In-app deletion blocked for System-Backup (Shield): ${entry.fileName}")
                return@withContext false
            }

            val folderUri = entry.sourceFolderUri ?: return@withContext false
            val folder = _backupFolders.value.find { it.uriString == folderUri }
                ?: BackupFolder(uriString = folderUri, displayName = entry.sourceLabel)
            if (entry.fileName.isBlank()) return@withContext false

            try {
                val deletedOk = if (folder.uri.scheme == "file") {
                    val dir = java.io.File(folder.uri.path ?: return@withContext false)
                    val nbSub = java.io.File(dir, ExportSharingManager.SUBFOLDER_NOTEBOOKS)
                    val candidates = listOf(
                        java.io.File(nbSub, entry.fileName),
                        java.io.File(dir, entry.fileName)
                    ).filter { it.exists() && it.isFile }
                    if (candidates.isEmpty()) {
                        false
                    } else {
                        candidates.all { target -> target.delete() && !target.exists() }
                    }
                } else {
                    val docDir = getDocumentDir(context, folder.uri) ?: return@withContext false
                    val nbSub = docDir.findFile(ExportSharingManager.SUBFOLDER_NOTEBOOKS)
                    val exactSubDoc = nbSub?.findFile(entry.fileName)
                    val exactRootDoc = docDir.findFile(entry.fileName)
                    val candidates = listOfNotNull(exactSubDoc, exactRootDoc).filter { it.exists() }
                    if (candidates.isEmpty()) {
                        false
                    } else {
                        candidates.all { doc -> doc.delete() && !doc.exists() }
                    }
                }
                if (deletedOk) {
                    removeAcknowledgedKeys(listOf(entry.uniqueKey))
                    clearParsedCacheForFolder(folderUri)
                    synchronized(cacheEpochLock) {
                        deletedExternalKeysInSession.add(entry.uniqueKey)
                        val map = loadCachedFolderEntriesMap()
                        val currentList = map[folderUri]
                        if (currentList != null) {
                            map[folderUri] = currentList.filterNot { it.uniqueKey == entry.uniqueKey }
                            saveCachedFolderEntriesMap(map, commitSync = true)
                        }
                        backupMutationVersion.incrementAndGet()
                    }
                }
                deletedOk
            } catch (e: Exception) {
                Log.w(TAG, "Failed deleting external backup notebook entry ${entry.displayName}: ${e.message}")
                false
            }
        }

    suspend fun deleteExternalBackupEntries(entries: List<BackupNotebookEntry>): BulkDeleteResult =
        withContext(Dispatchers.IO) {
            val externalOnly = entries.filter { it.sourceType == BackupNotebookSourceType.EXTERNAL_FOLDER }
            var deletedCount = 0
            val failedNames = mutableListOf<String>()
            for (entry in externalOnly) {
                if (deleteBackupNotebookEntry(entry)) {
                    deletedCount++
                } else {
                    failedNames.add(entry.displayName)
                }
            }
            BulkDeleteResult(
                requestedCount = externalOnly.size,
                deletedCount = deletedCount,
                failedNames = failedNames
            )
        }
}

