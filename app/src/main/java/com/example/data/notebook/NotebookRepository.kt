package com.example.data.notebook

import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.WordHistoryEntity
import com.example.data.model.extractNounQuickDetails
import com.example.data.model.extractVerbQuickDetails
import com.example.data.model.optSafeString
import com.example.data.model.sanitizeHistoryWord
import com.example.util.ExportSharingManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Repository managing the "Notizbücher" (Autonomous Learning Workbooks) hierarchy.
 * Organized cleanly on disk under `Documents/Deklination/`:
 *   - `Notebooks/`: Active notebook files named `Notebook_<Name>.json`
 *   - `Exports/`: User PDF & Excel exports (`PDF_<Name>_YYYY-MM-DD.pdf`, `Excel_<Name>_YYYY-MM-DD.xlsx`)
 *   - `System_Backups/`: Internal state (`history.json`, `settings.json`, per-notebook state, and migrated root backups)
 */
class NotebookRepository(private val context: Context) {

    companion object {
        private const val TAG = "NotebookRepository"
        const val BASE_DEKLINATION_FOLDER = "Deklination"
        const val NOTEBOOKS_SUBFOLDER = "Notebooks"
        const val EXPORTS_SUBFOLDER = "Exports"
        const val SYSTEM_BACKUPS_SUBFOLDER = "System_Backups"
        const val INTERNAL_NOTEBOOKS_DIR = "Notizbücher"
        const val SHIELD_BACKUPS_DIR_NAME = "Deklo_Shield_Backups"
        const val COMBINED_SHIELD_FILE_NAME = "Deklo_Shield_Backup.json"
        const val COMBINED_SHIELD_BACKUP_TYPE = "deklo_shield_combined_backup"
        const val LEGACY_PRIVATE_SHIELD_DIR_NAME = "shield_backups"
        const val ROOT_FOLDER_NAME = "Deklination/System_Backups/Notizbücher"
        const val LEGACY_ROOT_FOLDER_NAME = "Deklination/Notizbücher"
        const val PLACEHOLDER_NOTEBOOK_NAME = "Deklo"
        const val SETTINGS_FILE_NAME = "settings.json"
        const val HISTORY_FILE_NAME = "history.json"
        private const val PREFS_NAME = "notebook_system_prefs"
        private const val PREF_ACTIVE_NOTEBOOK = "active_notebook_id"
        private const val PREF_ACTIVE_NOTEBOOK_NAME = "active_notebook_display_name"
        private const val PREF_TOMBSTONES_PREFIX = "deleted_tombstones_"
        private const val PREF_DELETED_PRIMARY_IDS = "deleted_primary_notebook_ids"
        private const val PREF_SHIELD_TREE_URI = "shield_public_tree_uri"
        private const val PREF_LEGACY_MIGRATED_V1 = "legacy_storage_migrated_v1"
        private const val PREF_UPGRADE_CLEANUP_PHANTOMS_V3 = "upgrade_cleanup_phantoms_v3"
        private const val PREF_UPGRADE_CLEANUP_PHANTOMS_V4 = "upgrade_cleanup_phantoms_v4"
        private const val PREF_UPGRADE_CLEANUP_PHANTOMS_V5 = "upgrade_cleanup_phantoms_v5"
        private const val PREF_UPGRADE_CLEANUP_PHANTOMS_V6 = "upgrade_cleanup_phantoms_v6"
        private const val PREF_SHIELD_PUBLIC_MIGRATED_V3 = "shield_public_migrated_v3"
        private const val PREF_VERIFIED_PRIMARY_SNAPSHOT_JSON = "verified_primary_snapshot_v1"
        private const val PREF_PENDING_NOTEBOOK_RENAMES_V1 = "pending_notebook_renames_v1"
        private const val PREF_LOCAL_MIRROR_ROOT_KEY_PREFIX = "local_mirror_primary_root_"

        private val INTERNAL_UUID_ID_REGEX = Regex("""^nb_[0-9a-f]{8,}$""", RegexOption.IGNORE_CASE)

        fun isInternalUuidNotebookId(value: String): Boolean =
            INTERNAL_UUID_ID_REGEX.matches(value.trim())

        fun isReservedPlaceholderName(name: String?): Boolean {
            val clean = ExportSharingManager.stripNotebookPrefix(name?.trim().orEmpty()).trim()
            return clean.equals(PLACEHOLDER_NOTEBOOK_NAME, ignoreCase = true)
        }

        fun isAppDefaultPlaceholderName(name: String?): Boolean {
            val clean = name?.trim() ?: return false
            if (clean.isBlank()) return true
            return clean.equals(PLACEHOLDER_NOTEBOOK_NAME, ignoreCase = true) || // Deklo
                isGenericAppFallbackName(clean)
        }

        fun isGenericAppFallbackName(name: String?): Boolean {
            val clean = name?.trim() ?: return false
            if (clean.isBlank()) return true
            return clean.equals("Allgemein", ignoreCase = true) ||
                clean.equals("Allgemeine", ignoreCase = true) ||
                clean.equals("Notizbuch", ignoreCase = true) ||
                clean.equals("Notebook", ignoreCase = true) ||
                clean.equals("Importiertes Notizbuch", ignoreCase = true) ||
                clean.equals("Importiertes_Notizbuch", ignoreCase = true) ||
                clean.matches(Regex("""^Notizbuch\s*\d+$""", RegexOption.IGNORE_CASE)) ||
                clean.matches(Regex("""^Notebook\s*\d+$""", RegexOption.IGNORE_CASE))
        }

        /**
         * Checks ONLY notebook-specific visual/export overrides.
         * Global/shared app settings (Dark Mode themeMode, API keys, speech speed, languages,
         * provider/model, quotas, storageFolderUri) are strictly excluded from deciding whether
         * a directory represents a real user-created notebook.
         */
        fun hasCustomNotebookSettingsPublic(settings: NotebookSettings): Boolean {
            return (settings.themeColorId.isNotBlank() &&
                    settings.themeColorId != "nat_fern" &&
                    settings.themeColorId != "Dunkelblau" &&
                    settings.themeColorId != "Schiefer") ||
                settings.bodyFontSize != 9.0f ||
                settings.headerFontSize != 10.5f ||
                settings.bodyColorHex != "#1F2937" ||
                settings.headerColorHex != "#1E3A8A" ||
                settings.fontFamilyName != "Roboto"
        }

        fun isCombinedShieldBackupFileName(fileName: String?): Boolean {
            val name = fileName?.trim() ?: return false
            if (name.equals(COMBINED_SHIELD_FILE_NAME, ignoreCase = true)) return true
            val stem = name.removeSuffix(".json").removeSuffix(".JSON").trim()
            return stem.equals("Deklo_Shield_Backup", ignoreCase = true) ||
                stem.startsWith("Deklo_Shield_Backup", ignoreCase = true)
        }

        fun isCombinedShieldBackupJson(rawText: String): Boolean {
            val trimmed = rawText.trim()
            if (!trimmed.startsWith("{")) return false
            return runCatching {
                val root = JSONObject(trimmed)
                root.optString("type").equals(COMBINED_SHIELD_BACKUP_TYPE, ignoreCase = true) ||
                    root.optBoolean("is_shield_combined_backup", false) ||
                    root.optJSONArray("notebooks") != null
            }.getOrDefault(false)
        }

        fun extractSingleLiveNotebookId(rawText: String): String {
            val trimmed = rawText.trim()
            if (!trimmed.startsWith("{")) return ""
            return runCatching {
                val root = JSONObject(trimmed)
                val isCombined = root.optString("type").equals(COMBINED_SHIELD_BACKUP_TYPE, ignoreCase = true) ||
                    root.optBoolean("is_shield_combined_backup", false) ||
                    root.optJSONArray("notebooks") != null
                if (isCombined) return@runCatching ""
                root.optString("notebook_id", root.optString("notebookId", "")).ifBlank {
                    root.optJSONObject("settings")?.optString("notebookId", "").orEmpty()
                }.trim()
            }.getOrDefault("")
        }
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val activeIdChanges by lazy {
        kotlinx.coroutines.flow.MutableStateFlow(prefs.getString(PREF_ACTIVE_NOTEBOOK, "") ?: "")
    }

    var backupManager: NotebookBackupManager? = null

    @Volatile
    private var cachedBaseDir: File? = null

    @Volatile
    private var cachedRootDir: File? = null

    @Volatile
    private var isInitialized: Boolean = false

    private val primaryMutationVersion = AtomicLong(0L)
    private val shieldLock = Any()
    private val wordCountCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, Int>>()
    private val fileNameSanitizeRegex = Regex("[\\\\/:*?\"<>|]")

    private data class CachedPrimaryDirMeta(
        val settingsStamp: Long,
        val historyStamp: Long,
        val dirModified: Long,
        val isInvalidOrPhantom: Boolean,
        val notebook: Notebook?
    )

    private val primaryDirMetaCache = HashMap<String, CachedPrimaryDirMeta>()
    private var verifiedPrimaryCache: List<Notebook>? = null
    private var verifiedPrimaryCacheVersion: Long = -1L

    private data class CachedShieldEntryMeta(
        val effectiveId: String,
        val rawName: String,
        val displayName: String,
        val wordCount: Int,
        val themeColorId: String,
        val lastModified: Long,
        val hasCustomSettings: Boolean,
        val isUuidStub: Boolean,
        val isCombinedItem: Boolean,
        val sortIndex: Int,
        val allNamesAligned: Boolean = false
    )

    private data class CachedShieldFileSummary(
        val lastModified: Long,
        val fileSize: Long,
        val isCombined: Boolean,
        val entries: List<CachedShieldEntryMeta>
    )

    private val shieldParsedCache = java.util.concurrent.ConcurrentHashMap<String, CachedShieldFileSummary>()

    private data class PendingNotebookRenameIntent(
        val notebookId: String,
        val oldDisplayName: String,
        val newDisplayName: String,
        val pendingLocalNotebooks: Boolean,
        val pendingShield: Boolean,
        val pendingExternalFolderUris: List<String>,
        val createdAt: Long
    )

    private data class CanonicalWordRecord(
        val word: String,
        val type: String,
        val timestamp: Long,
        val manualTranslation: String,
        val meaningEnglish: String,
        val gender: String,
        val genderArticle: String,
        val translationLanguage: String,
        val data: String,
        val rawJsonResult: String
    ) : Comparable<CanonicalWordRecord> {
        override fun compareTo(other: CanonicalWordRecord): Int {
            return compareValuesBy(
                this,
                other,
                { it.word },
                { it.type },
                { it.timestamp },
                { it.manualTranslation },
                { it.meaningEnglish },
                { it.gender },
                { it.genderArticle },
                { it.translationLanguage },
                { it.data },
                { it.rawJsonResult }
            )
        }
    }

    fun getPrimaryMutationVersion(): Long = primaryMutationVersion.get()

    fun areHistoriesIdentical(
        first: List<WordHistoryEntity>,
        second: List<WordHistoryEntity>
    ): Boolean {
        if (first.size != second.size) return false
        if (first.isEmpty()) return true
        val c1 = first.map {
            CanonicalWordRecord(
                word = it.word.trim().lowercase(Locale.ROOT),
                type = it.type.trim().lowercase(Locale.ROOT),
                timestamp = it.timestamp,
                manualTranslation = it.manualTranslation.trim(),
                meaningEnglish = it.meaningEnglish.trim(),
                gender = it.gender.trim(),
                genderArticle = it.genderArticle.trim(),
                translationLanguage = it.translationLanguage.trim(),
                data = it.data.trim(),
                rawJsonResult = it.rawJsonResult.trim()
            )
        }.sorted()
        val c2 = second.map {
            CanonicalWordRecord(
                word = it.word.trim().lowercase(Locale.ROOT),
                type = it.type.trim().lowercase(Locale.ROOT),
                timestamp = it.timestamp,
                manualTranslation = it.manualTranslation.trim(),
                meaningEnglish = it.meaningEnglish.trim(),
                gender = it.gender.trim(),
                genderArticle = it.genderArticle.trim(),
                translationLanguage = it.translationLanguage.trim(),
                data = it.data.trim(),
                rawJsonResult = it.rawJsonResult.trim()
            )
        }.sorted()
        return c1 == c2
    }

    fun getCurrentPrimaryRootKey(): String {
        val bm = backupManager
        val externalUri = if (bm != null) {
            bm.readFoldersSnapshotPublic().find { it.isPrimary }?.uriString
        } else {
            runCatching {
                val backupPrefs = context.getSharedPreferences("notebook_backup_folders_prefs", Context.MODE_PRIVATE)
                val raw = backupPrefs.getString("registered_backup_folders_json", null)
                if (raw.isNullOrBlank()) null
                else {
                    val arr = JSONArray(raw)
                    var found: String? = null
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        if (o.optBoolean("isPrimary", false)) {
                            found = o.optString("uriString", "").trim().takeIf { it.isNotBlank() }
                            if (found != null) break
                        }
                    }
                    found
                }
            }.getOrNull()
        }
        return if (!externalUri.isNullOrBlank()) {
            "external:$externalUri"
        } else {
            val base = cachedBaseDir?.absolutePath
                ?: prefs.getString("notebook_base_directory", null).orEmpty()
            "internal:$base"
        }
    }

    private fun tagLocalMirrorForPrimaryRoot(notebookId: String, primaryRootKey: String) {
        if (notebookId.isBlank() || primaryRootKey.isBlank()) return
        val key = "$PREF_LOCAL_MIRROR_ROOT_KEY_PREFIX$notebookId"
        if (prefs.getString(key, null) != primaryRootKey) {
            prefs.edit().putString(key, primaryRootKey).commit()
        }
    }

    private fun clearAllLocalMirrorRootTags() {
        val editor = prefs.edit()
        var any = false
        for (k in prefs.all.keys) {
            if (k.startsWith(PREF_LOCAL_MIRROR_ROOT_KEY_PREFIX)) {
                editor.remove(k)
                any = true
            }
        }
        if (any) editor.commit()
    }

    fun invalidatePrimaryCachesForFolderChange() {
        clearAllLocalMirrorRootTags()
        prefs.edit().remove(PREF_VERIFIED_PRIMARY_SNAPSHOT_JSON).commit()
        synchronized(this) {
            primaryDirMetaCache.clear()
            verifiedPrimaryCache = null
            verifiedPrimaryCacheVersion = -1L
            primaryMutationVersion.incrementAndGet()
        }
    }

    private fun invalidatePrimaryCaches(notebookId: String? = null, clearShield: Boolean = false) {
        if (notebookId.isNullOrBlank()) {
            primaryDirMetaCache.clear()
        } else {
            primaryDirMetaCache.remove(notebookId)
        }
        verifiedPrimaryCache = null
        verifiedPrimaryCacheVersion = -1L
        primaryMutationVersion.incrementAndGet()
        if (clearShield) {
            shieldParsedCache.clear()
        }
    }

    private fun saveVerifiedPrimarySnapshotJson(notebooks: List<Notebook>, commitSync: Boolean = false) {
        try {
            val rootKey = getCurrentPrimaryRootKey()
            val arr = JSONArray()
            for (nb in notebooks) {
                val safeSettingsJson = runCatching {
                    JSONObject(
                        nb.settings.copy(
                            notebookId = nb.id,
                            notebookName = nb.name,
                            customApiKey = "",
                            openRouterApiKey = ""
                        ).toJson()
                    )
                }.getOrNull()
                arr.put(
                    JSONObject().apply {
                        put("id", nb.id)
                        put("name", nb.name)
                        put("lastModified", nb.lastModified)
                        put("wordCount", nb.wordCount)
                        if (safeSettingsJson != null) {
                            put("settings", safeSettingsJson)
                        }
                    }
                )
            }
            val root = JSONObject().apply {
                put("version", 2)
                put("primaryRootKey", rootKey)
                put("notebooks", arr)
            }
            val encoded = root.toString()
            if (prefs.getString(PREF_VERIFIED_PRIMARY_SNAPSHOT_JSON, null) == encoded) {
                return
            }
            val editor = prefs.edit().putString(PREF_VERIFIED_PRIMARY_SNAPSHOT_JSON, encoded)
            if (commitSync) {
                editor.commit()
            } else {
                editor.apply()
            }
        } catch (_: Throwable) {}
    }

    private fun loadPendingRenameIntents(): MutableMap<String, PendingNotebookRenameIntent> {
        val raw = prefs.getString(PREF_PENDING_NOTEBOOK_RENAMES_V1, null) ?: return LinkedHashMap()
        return try {
            val root = JSONObject(raw)
            val map = LinkedHashMap<String, PendingNotebookRenameIntent>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val o = root.optJSONObject(k) ?: continue
                val nbId = o.optString("notebookId", k).trim()
                val newName = o.optString("newDisplayName", "").trim()
                if (nbId.isBlank() || newName.isBlank()) continue
                val urisArr = o.optJSONArray("pendingExternalFolderUris")
                val uris = buildList {
                    if (urisArr != null) {
                        for (i in 0 until urisArr.length()) {
                            val u = urisArr.optString(i).trim()
                            if (u.isNotBlank()) add(u)
                        }
                    }
                }
                map[nbId] = PendingNotebookRenameIntent(
                    notebookId = nbId,
                    oldDisplayName = o.optString("oldDisplayName", "").trim(),
                    newDisplayName = newName,
                    pendingLocalNotebooks = o.optBoolean("pendingLocalNotebooks", false),
                    pendingShield = o.optBoolean("pendingShield", false),
                    pendingExternalFolderUris = uris,
                    createdAt = o.optLong("createdAt", 0L)
                )
            }
            map
        } catch (_: Throwable) {
            LinkedHashMap()
        }
    }

    private fun savePendingRenameIntentsCommit(map: Map<String, PendingNotebookRenameIntent>): Boolean {
        return try {
            if (map.isEmpty()) {
                return prefs.edit().remove(PREF_PENDING_NOTEBOOK_RENAMES_V1).commit()
            }
            val root = JSONObject()
            for ((nbId, intent) in map) {
                val urisArr = JSONArray()
                intent.pendingExternalFolderUris.distinct().forEach { urisArr.put(it) }
                root.put(
                    nbId,
                    JSONObject().apply {
                        put("notebookId", intent.notebookId)
                        put("oldDisplayName", intent.oldDisplayName)
                        put("newDisplayName", intent.newDisplayName)
                        put("pendingLocalNotebooks", intent.pendingLocalNotebooks)
                        put("pendingShield", intent.pendingShield)
                        put("pendingExternalFolderUris", urisArr)
                        put("createdAt", intent.createdAt)
                    }
                )
            }
            prefs.edit().putString(PREF_PENDING_NOTEBOOK_RENAMES_V1, root.toString()).commit()
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Reads at most 128 bytes of [historyFile] to check emptiness cleanly without loading huge files.
     * Returns `true` if missing or empty (`""` / `"[]"`), `false` if confirmed non-empty,
     * or `null` if unreadable / uncertain (must be preserved).
     */
    private fun isHistoryFileEmptyBounded(historyFile: File): Boolean? {
        if (!historyFile.exists() || !historyFile.isFile) return true
        val len = try { historyFile.length() } catch (_: Throwable) { return null }
        if (len == 0L) return true
        if (len > 128L) return false
        return try {
            val buf = CharArray(128)
            val count = historyFile.bufferedReader(Charsets.UTF_8).use { it.read(buf) }
            if (count <= 0) return true
            val trimmed = String(buf, 0, count).trim()
            trimmed.isEmpty() || trimmed == "[]"
        } catch (_: Throwable) {
            null
        }
    }

    private fun isFileCombinedShieldBackupBounded(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() <= 0L) return false
        return runCatching {
            val buf = CharArray(64)
            val count = file.bufferedReader(Charsets.UTF_8).use { it.read(buf) }
            if (count <= 0) return@runCatching false
            val prefix = String(buf, 0, count).trimStart()
            if (!prefix.startsWith("{")) return@runCatching false
            isCombinedShieldBackupJson(file.readText(Charsets.UTF_8))
        }.getOrDefault(false)
    }

    /**
     * Checks if a directory exists or can be created, and is writable and readable.
     */
    private fun isDirWritableAndReadable(dir: File): Boolean {
        return try {
            if (!dir.exists()) {
                if (!dir.mkdirs()) return false
            }
            if (dir.isDirectory && dir.canRead() && dir.canWrite()) {
                val testProbe = File(dir, ".probe_${System.nanoTime()}")
                testProbe.writeText("ok")
                val readOk = testProbe.readText() == "ok"
                testProbe.delete()
                readOk
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Resolves the base `Deklination` directory (`Documents/Deklination/`), falling back to
     * app-specific external or internal storage if public Documents is restricted.
     */
    fun getBaseDeklinationDirectory(): File {
        cachedBaseDir?.let { return it }
        prefs.getString("notebook_base_directory", null)?.let { persisted ->
            return File(persisted).also { cachedBaseDir = it }
        }
        try {
            val publicDocs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            val primaryBase = File(publicDocs, BASE_DEKLINATION_FOLDER)
            if (isDirWritableAndReadable(primaryBase)) {
                prefs.edit().putString("notebook_base_directory", primaryBase.absolutePath).apply()
                cachedBaseDir = primaryBase
                return primaryBase
            }
        } catch (_: Throwable) {}

        try {
            val appExtDocs = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            if (appExtDocs != null) {
                val fallbackBase = File(appExtDocs, BASE_DEKLINATION_FOLDER)
                if (isDirWritableAndReadable(fallbackBase)) {
                    prefs.edit().putString("notebook_base_directory", fallbackBase.absolutePath).apply()
                    cachedBaseDir = fallbackBase
                    return fallbackBase
                }
            }
        } catch (_: Throwable) {}

        val internalBase = File(context.filesDir, BASE_DEKLINATION_FOLDER)
        try { internalBase.mkdirs() } catch (_: Throwable) {}
        prefs.edit().putString("notebook_base_directory", internalBase.absolutePath).apply()
        cachedBaseDir = internalBase
        return internalBase
    }

    /**
     * Active notebooks subfolder: `Documents/Deklination/Notebooks/`
     */
    fun getNotebooksDirectory(): File {
        val dir = File(getBaseDeklinationDirectory(), NOTEBOOKS_SUBFOLDER)
        if (!dir.exists()) {
            try { dir.mkdirs() } catch (_: Throwable) {}
        }
        return dir
    }

    /**
     * User exports subfolder: `Documents/Deklination/Exports/`
     */
    fun getExportsDirectory(): File {
        val dir = File(getBaseDeklinationDirectory(), EXPORTS_SUBFOLDER)
        if (!dir.exists()) {
            try { dir.mkdirs() } catch (_: Throwable) {}
        }
        return dir
    }

    /**
     * Internal state and backups subfolder: `Documents/Deklination/System_Backups/`
     */
    fun getSystemBackupsDirectory(): File {
        val dir = File(getBaseDeklinationDirectory(), SYSTEM_BACKUPS_SUBFOLDER)
        if (!dir.exists()) {
            try { dir.mkdirs() } catch (_: Throwable) {}
        }
        return dir
    }

    /**
     * User-accessible dedicated System-Backup (Shield) folder under public `Documents/Deklo_Shield_Backups/`,
     * intentionally separated from `Documents/Deklination/` (live notebooks & registry) and not inside
     * app-private `Android/data/` storage so users can browse it in Android's file manager.
     */
    fun getPublicShieldDirectoryFile(): File {
        val publicDocs = try {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        } catch (_: Throwable) {
            null
        }
        return if (publicDocs != null) {
            File(publicDocs, SHIELD_BACKUPS_DIR_NAME)
        } else {
            File(getBaseDeklinationDirectory().parentFile ?: context.filesDir, SHIELD_BACKUPS_DIR_NAME)
        }
    }

    fun getShieldTreeUri(): Uri? {
        val raw = prefs.getString(PREF_SHIELD_TREE_URI, null)?.trim().orEmpty()
        if (raw.isBlank()) return null
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        val hasPerm = runCatching {
            context.contentResolver.persistedUriPermissions.any {
                it.uri == uri && it.isReadPermission && it.isWritePermission
            }
        }.getOrDefault(false)
        if (!hasPerm) return null
        val doc = runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull()
        return if (doc != null && doc.exists() && doc.isDirectory && doc.canRead()) uri else null
    }

    fun setShieldTreeUri(uri: Uri?) {
        if (uri == null) {
            prefs.edit().remove(PREF_SHIELD_TREE_URI).apply()
        } else {
            prefs.edit().putString(PREF_SHIELD_TREE_URI, uri.toString()).apply()
        }
    }

    fun isDefaultPrimaryInSharedStorage(): Boolean {
        val basePath = getBaseDeklinationDirectory().absolutePath
        val filesPath = context.filesDir.absolutePath
        val extPath = runCatching { context.getExternalFilesDir(null)?.absolutePath }.getOrNull()
        val pkgDataSegment = "/Android/data/${context.packageName}"
        if (basePath.startsWith(filesPath)) return false
        if (extPath != null && basePath.startsWith(extPath)) return false
        if (basePath.contains(pkgDataSegment, ignoreCase = true)) return false
        return true
    }

    fun getAppShieldBackupsDirectory(): File {
        val dir = getPublicShieldDirectoryFile()
        if (!dir.exists()) {
            try { dir.mkdirs() } catch (_: Throwable) {}
        }
        return dir
    }

    fun getAppShieldBackupsDirectoryReadOnly(): File = getPublicShieldDirectoryFile()

    /**
     * Resolves the internal notebook state root directory: `Documents/Deklination/System_Backups/Notizbücher/`
     */
    fun getRootDirectory(): File {
        cachedRootDir?.let { cached ->
            if (cached.exists() && cached.isDirectory) {
                return cached
            }
        }

        val dir = File(getSystemBackupsDirectory(), INTERNAL_NOTEBOOKS_DIR)
        try { dir.mkdirs() } catch (_: Throwable) {}
        cachedRootDir = dir
        return dir
    }

    fun getRootDirectoryReadOnly(): File {
        cachedRootDir?.let { return it }
        return File(File(getBaseDeklinationDirectory(), SYSTEM_BACKUPS_SUBFOLDER), INTERNAL_NOTEBOOKS_DIR)
    }

    /**
     * Synchronizes a single notebook's unified JSON (`Notebook_<Name>.json`) into `Notebooks/`.
     */
    @Synchronized
    fun syncNotebookFileToNotebooksSubfolder(notebookId: String) {
        try {
            if (notebookId.isBlank()) return
            val root = getRootDirectory()
            val folder = File(root, notebookId)
            if (!folder.exists() || !folder.isDirectory) return
            if (isShieldContainerDir(folder) ||
                isConfirmedPrimaryPhantomDir(folder) ||
                isConfirmedPrimaryEmptyOrBrokenFolder(folder)
            ) return

            val settingsFile = File(folder, SETTINGS_FILE_NAME)
            val rawSettings = if (settingsFile.exists()) {
                NotebookSettings.fromJson(settingsFile.readText(), fallbackName = "")
            } else {
                NotebookSettings(
                    notebookId = notebookId,
                    notebookName = if (isInternalUuidNotebookId(notebookId)) "" else notebookId
                )
            }
            val resolvedRawName = rawSettings.notebookName.trim().let { raw ->
                if (raw.isNotBlank() && !(isInternalUuidNotebookId(notebookId) && raw.equals(notebookId, ignoreCase = true))) {
                    raw
                } else if (!isInternalUuidNotebookId(notebookId)) {
                    notebookId
                } else {
                    ""
                }
            }
            val cleanName = ExportSharingManager.stripNotebookPrefix(resolvedRawName).trim()
            if (cleanName.isBlank() || isInternalUuidNotebookId(cleanName)) return
            val settings = rawSettings.copy(notebookId = notebookId, notebookName = cleanName)

            val historyFile = File(folder, HISTORY_FILE_NAME)
            val items = if (historyFile.exists()) {
                parseJsonHistory(historyFile.readText())
            } else {
                emptyList()
            }

            val jsonObj = JSONObject().apply {
                put("version", 2)
                put("notebook_id", notebookId)
                put("notebook_name", cleanName)
                put("notebookName", cleanName)
                put("exported_at", System.currentTimeMillis())
                put("settings", settings.toExportSettingsJson())
                val serializedWords = serializeHistoryToJson(items)
                put("words", serializedWords)
                put("history", serializedWords)
            }

            val notebooksDir = getNotebooksDirectory()
            val targetFileName = ExportSharingManager.buildNotebookFileName(cleanName, defaultName = "Notebook")
            val targetFile = File(notebooksDir, targetFileName)
            writeAtomic(targetFile, jsonObj.toString(2))
        } catch (e: Exception) {
            Log.w(TAG, "Failed syncing notebook $notebookId to Notebooks/ subfolder: ${e.message}")
        }
    }

    /**
     * Initializes the base folder hierarchy once without automatically scanning, importing,
     * or registering leftover folders, root JSON files, exports, or backups as Primary notebooks.
     */
    @Synchronized
    fun migrateLegacyStorageIfNeeded() {
        if (prefs.getBoolean(PREF_LEGACY_MIGRATED_V1, false)) return
        try {
            val notebooksDir = getNotebooksDirectory()
            val exportsDir = getExportsDirectory()
            val systemBackupsDir = getSystemBackupsDirectory()
            val internalRoot = getRootDirectory()

            notebooksDir.mkdirs()
            exportsDir.mkdirs()
            systemBackupsDir.mkdirs()
            internalRoot.mkdirs()

            // Consolidate only confirmed phantom duplicate folders (e.g. `Notebook_A1.1` alongside `A1.1`)
            consolidateDuplicateNotebookDirectories(internalRoot, systemBackupsDir)
        } catch (e: Exception) {
            Log.w(TAG, "Storage migration note: ${e.message}")
        } finally {
            prefs.edit().putBoolean(PREF_LEGACY_MIGRATED_V1, true).apply()
        }
    }

    private val duplicateSuffixRegex = Regex("""^(.+?)(?:_\d+|\s*\(\d+\))+$""")

    // Preserves literal numeric prefixes (such as "2 · Name") and only strips internal "Notebook_" prefix.
    fun stripDuplicateNotebookSuffix(rawName: String): String =
        ExportSharingManager.stripNotebookPrefix(rawName).trim()

    /**
     * Consolidates only confirmed app-created phantom duplicate directories (such as `Notebook_<Name>` alongside `<Name>`),
     * never merging distinct user/imported notebooks or stripping `"2 · "` prefixes.
     */
    private fun consolidateDuplicateNotebookDirectories(internalRoot: File, systemBackupsDir: File) {
        val dirs = internalRoot.listFiles { f -> f.isDirectory } ?: return
        if (dirs.size <= 1) return

        val savedActiveId = prefs.getString(PREF_ACTIVE_NOTEBOOK, null)
        val grouped = dirs.groupBy { dir ->
            val rawSettings = try {
                val sf = File(dir, SETTINGS_FILE_NAME)
                if (sf.exists()) NotebookSettings.fromJson(sf.readText(), fallbackName = "")
                else null
            } catch (_: Throwable) {
                null
            }
            val explicitId = rawSettings?.notebookId?.trim().orEmpty()
            val isPrefixedPhantom = dir.name.startsWith(ExportSharingManager.NOTEBOOK_FILE_PREFIX, ignoreCase = true)
            if (isPrefixedPhantom) {
                ExportSharingManager.stripNotebookPrefix(dir.name).trim().lowercase(Locale.ROOT)
            } else if (explicitId.isNotBlank()) {
                "id::$explicitId"
            } else {
                "dir::${dir.name.trim().lowercase(Locale.ROOT)}"
            }
        }

        for ((key, group) in grouped) {
            if (group.size <= 1) continue
            // Only consolidate if at least one directory is a confirmed prefixed phantom (`Notebook_<X>`) or shares identical notebookId
            if (!key.startsWith("id::") && group.none { it.name.startsWith(ExportSharingManager.NOTEBOOK_FILE_PREFIX, true) }) {
                continue
            }
            val canonicalDir = group.maxByOrNull { dir ->
                val isActiveBonus = if (dir.name == savedActiveId) 1_000_000_000L else 0L
                val isUnprefixedBonus = if (!dir.name.startsWith(ExportSharingManager.NOTEBOOK_FILE_PREFIX, ignoreCase = true)) 10_000_000L else 0L
                val hf = File(dir, HISTORY_FILE_NAME)
                val sizeBonus = if (hf.exists()) hf.length().coerceAtMost(1_000_000L) else 0L
                isActiveBonus + isUnprefixedBonus + sizeBonus + (dir.lastModified() / 1000L)
            } ?: continue

            val canonicalWords = loadNotebookHistoryLocalOnly(canonicalDir.name).toMutableList()
            var mergedWords = canonicalWords.toList()
            for (dupDir in group) {
                if (dupDir.absolutePath == canonicalDir.absolutePath) continue
                try {
                    val dupWords = loadNotebookHistoryLocalOnly(dupDir.name)
                    if (dupWords.isNotEmpty()) {
                        mergedWords = mergeItemsCumulatively(mergedWords, dupWords)
                        val archiveFile = File(systemBackupsDir, "archived_${dupDir.name}_$HISTORY_FILE_NAME")
                        File(dupDir, HISTORY_FILE_NAME).takeIf { it.exists() && it.length() > 0L }?.copyTo(archiveFile, overwrite = true)
                    }
                    if (savedActiveId == dupDir.name) {
                        prefs.edit().putString(PREF_ACTIVE_NOTEBOOK, canonicalDir.name).apply()
                    }
                    dupDir.deleteRecursively()
                } catch (e: Exception) {
                    Log.w(TAG, "Failed consolidating duplicate dir ${dupDir.name}: ${e.message}")
                }
            }

            try {
                val sf = File(canonicalDir, SETTINGS_FILE_NAME)
                if (sf.exists()) {
                    val currentSettings = NotebookSettings.fromJson(sf.readText(), fallbackName = "")
                    val cleanCanonicalName = ExportSharingManager.stripNotebookPrefix(
                        currentSettings.notebookName
                    ).trim().takeUnless {
                        it.isBlank() || (isInternalUuidNotebookId(canonicalDir.name) && it.equals(canonicalDir.name, ignoreCase = true))
                    } ?: if (isInternalUuidNotebookId(canonicalDir.name)) "" else ExportSharingManager.stripNotebookPrefix(canonicalDir.name).trim()
                    if (cleanCanonicalName.isNotBlank()) {
                        val updated = currentSettings.copy(
                            notebookId = currentSettings.notebookId.ifBlank { canonicalDir.name },
                            notebookName = cleanCanonicalName
                        )
                        sf.writeText(updated.toJson(), Charsets.UTF_8)
                    }
                }
            } catch (_: Throwable) {}

            if (mergedWords.size > canonicalWords.size) {
                saveNotebookHistoryLocalOnly(canonicalDir.name, mergedWords)
            } else {
                syncNotebookFileToNotebooksSubfolder(canonicalDir.name)
            }
        }
    }

    private fun hasCustomNotebookSettings(settings: NotebookSettings): Boolean =
        hasCustomNotebookSettingsPublic(settings)

    private fun isShieldContainerDir(dir: File): Boolean {
        if (isCombinedShieldBackupFileName(dir.name)) return true
        val filesToCheck = listOf(File(dir, SETTINGS_FILE_NAME), File(dir, HISTORY_FILE_NAME))
        return filesToCheck.any { f -> isFileCombinedShieldBackupBounded(f) }
    }

    /**
     * Returns true ONLY if [dir] is confirmed to be an empty/broken folder or Shield container
     * with no valid notebook identity and no valid saved entries.
     */
    private fun isConfirmedPrimaryEmptyOrBrokenFolder(dir: File): Boolean {
        if (!dir.exists() || !dir.isDirectory) return true
        if (isShieldContainerDir(dir)) return true
        val settingsFile = File(dir, SETTINGS_FILE_NAME)
        val historyFile = File(dir, HISTORY_FILE_NAME)
        val historyEmpty = isHistoryFileEmptyBounded(historyFile)
        val hasValidNonEmptyHistory = when (historyEmpty) {
            null -> true // Preserve unreadable/uncertain history
            false -> true // Non-empty history -> preserve
            true -> false
        }
        if (hasValidNonEmptyHistory) return false

        if (!settingsFile.exists()) {
            // Directory has neither settings.json nor non-empty history.json -> empty folder
            return true
        }
        val rawSettingsText = runCatching { settingsFile.readText(Charsets.UTF_8).trim() }.getOrNull()
            ?: return false // Uncertain unreadable file -> preserve
        val rootObj = runCatching { JSONObject(rawSettingsText) }.getOrNull()
            ?: return true // Corrupt non-JSON settings + 0 history -> not a valid notebook
        val parsed = NotebookSettings.fromJson(rawSettingsText, fallbackName = "")
        if (hasCustomNotebookSettings(parsed)) return false
        val storedName = ExportSharingManager.stripNotebookPrefix(
            rootObj.optString("notebookName", rootObj.optString("notebook_name", "")).trim()
        ).trim()
        if (storedName.isBlank() || isAppDefaultPlaceholderName(storedName)) {
            return true
        }
        if (isInternalUuidNotebookId(dir.name) && storedName.equals(dir.name, ignoreCase = true)) {
            return true
        }
        if (!isInternalUuidNotebookId(dir.name) && isAppDefaultPlaceholderName(dir.name) && storedName.equals(dir.name, ignoreCase = true)) {
            return true
        }
        return false
    }

    /**
     * Returns true ONLY when [dir] is 100% confirmed to be an app-generated phantom
     * (never deletes genuine user-created notebooks regardless of name, UUID-backed
     * notebooks with user-given names, notebooks with any words/custom settings, or uncertain files).
     */
    private fun isConfirmedPrimaryPhantomDir(dir: File): Boolean {
        if (!dir.exists() || !dir.isDirectory) return false
        val historyFile = File(dir, HISTORY_FILE_NAME)
        val historyEmpty = isHistoryFileEmptyBounded(historyFile)
        if (historyEmpty == null || historyEmpty == false) {
            return false // Unreadable or non-empty -> preserve
        }

        val settingsFile = File(dir, SETTINGS_FILE_NAME)
        val settingsObj: JSONObject?
        val parsedSettings: NotebookSettings?
        if (settingsFile.exists()) {
            val rawSettings = runCatching { settingsFile.readText(Charsets.UTF_8).trim() }.getOrNull()
                ?: return false // Unreadable -> preserve
            settingsObj = runCatching { JSONObject(rawSettings) }.getOrNull()
                ?: return false // Malformed/uncertain -> preserve
            if (isCombinedShieldBackupJson(rawSettings)) return false
            parsedSettings = NotebookSettings.fromJson(rawSettings, fallbackName = "")
            if (hasCustomNotebookSettings(parsedSettings)) return false
        } else {
            settingsObj = null
            parsedSettings = null
        }

        val storedName = ExportSharingManager.stripNotebookPrefix(
            settingsObj?.optString("notebookName", settingsObj.optString("notebook_name", "")).orEmpty().trim()
        ).trim()
        val explicitId = parsedSettings?.notebookId?.trim().orEmpty()

        // 1. Empty directory whose stored name itself is blank, generic fallback, or duplicate "Deklo" placeholder
        if (settingsObj != null && (storedName.isBlank() || isAppDefaultPlaceholderName(storedName))) {
            return true
        }

        // 2. Legacy auto-created empty "Deklo" / "Allgemein" / "Allgemeine" / "Notizbuch" directory
        if (!isInternalUuidNotebookId(dir.name) && isAppDefaultPlaceholderName(dir.name)) {
            if (storedName.isNotBlank() && !isAppDefaultPlaceholderName(storedName) && !storedName.equals(dir.name, ignoreCase = true)) {
                return false
            }
            return true
        }

        // 3. App-generated UUID directory whose settings are missing OR whose stored name is blank / raw UUID / generic / placeholder
        if (isInternalUuidNotebookId(dir.name)) {
            if (settingsObj == null) return true
            if (storedName.isBlank() ||
                storedName.equals(dir.name, ignoreCase = true) ||
                storedName.equals(explicitId, ignoreCase = true) ||
                isAppDefaultPlaceholderName(storedName)
            ) {
                return true
            }
        }

        return false
    }

    /**
     * Returns true ONLY when a Shield JSON file is confirmed to have been generated by app fallback/seeding
     * (never deletes genuine backups with words, custom settings, non-phantom user names, or uncertain files).
     */
    private fun isConfirmedShieldPhantomJson(
        rawText: String,
        fileName: String,
        validPrimaryById: Map<String, Notebook>
    ): Boolean {
        val trimmed = rawText.trim()
        if (!trimmed.startsWith("{")) return false
        val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return false
        val wordsArr = root.optJSONArray("words")
        val historyArr = root.optJSONArray("history")
        if (wordsArr == null && historyArr == null) return false
        if ((wordsArr?.length() ?: 0) > 0 || (historyArr?.length() ?: 0) > 0) return false

        val settingsObj = root.optJSONObject("settings")
        if (settingsObj != null) {
            val parsedSettings = NotebookSettings.parseFromExportSettingsJson(settingsObj, fallbackName = "")
            if (hasCustomNotebookSettings(parsedSettings)) return false
        }

        val nbId = root.optString("notebook_id", root.optString("notebookId", "")).ifBlank {
            settingsObj?.optString("notebookId", "").orEmpty()
        }.trim()
        val rawName = ExportSharingManager.stripNotebookPrefix(
            root.optString("notebook_name", root.optString("notebookName", "")).trim()
        ).trim()
        val stemId = fileName.removeSuffix(".json").removeSuffix(".JSON").substringAfter("__", "").trim()
        val effectiveUuid = nbId.takeIf { isInternalUuidNotebookId(it) }
            ?: stemId.takeIf { isInternalUuidNotebookId(it) }
            ?: ""

        // A. App-generated UUID Shield entry with missing/generic/placeholder/UUID-leaked display name
        if (effectiveUuid.isNotEmpty()) {
            val primaryMatch = validPrimaryById[effectiveUuid]
            val nameMissingOrFallback = rawName.isBlank() ||
                rawName.equals(effectiveUuid, ignoreCase = true) ||
                isAppDefaultPlaceholderName(rawName)
            if (nameMissingOrFallback &&
                (primaryMatch == null || primaryMatch.name.equals(effectiveUuid, ignoreCase = true) || isAppDefaultPlaceholderName(primaryMatch.name))
            ) {
                return true
            }
            return false
        }

        // B. Legacy un-IDed "Deklo" / "Allgemein" / "Notizbuch" Shield entry seeded from old auto-placeholder
        val isAppV2Schema = root.optInt("version", 0) == 2 && wordsArr != null && historyArr != null
        val isUnIdedLegacyId = nbId.isBlank() || isAppDefaultPlaceholderName(nbId)
        val isLegacyPlaceholderName = rawName.isBlank() || isAppDefaultPlaceholderName(rawName)
        if (isAppV2Schema && isUnIdedLegacyId && isLegacyPlaceholderName) {
            val hasPrimaryMatch = validPrimaryById.values.any {
                it.name.equals(rawName, ignoreCase = true) && isInternalUuidNotebookId(it.id)
            }
            if (!hasPrimaryMatch) {
                return true
            }
        }
        return false
    }

    private fun deleteConfirmedPhantomShieldFile(fileName: String) {
        if (fileName.isBlank()) return
        try {
            val treeUri = getShieldTreeUri()
            if (treeUri != null) {
                val docDir = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
                if (docDir != null && docDir.exists() && docDir.canWrite()) {
                    docDir.findFile(fileName)?.delete()
                }
            }
        } catch (_: Throwable) {}
        try {
            val direct = File(getPublicShieldDirectoryFile(), fileName)
            if (direct.exists() && direct.isFile) {
                direct.delete()
            }
        } catch (_: Throwable) {}
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val collection = MediaStore.Files.getContentUri("external")
                val existingUri = findMediaStoreUri(collection, fileName)
                if (existingUri != null) {
                    context.contentResolver.delete(existingUri, null, null)
                }
            } catch (_: Throwable) {}
        }
    }

    private fun findMediaStoreUri(collection: Uri, fileName: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf(fileName, "Documents/$SHIELD_BACKUPS_DIR_NAME%")
        return runCatching {
            context.contentResolver.query(collection, projection, selection, selectionArgs, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
                    Uri.withAppendedPath(collection, id.toString())
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun ensureNotebookIdsPopulated(root: File) {
        val dirs = try { root.listFiles { f -> f.isDirectory } ?: emptyArray() } catch (_: Throwable) { emptyArray() }
        for (dir in dirs) {
            try {
                if (isShieldContainerDir(dir) || isConfirmedPrimaryPhantomDir(dir) || isConfirmedPrimaryEmptyOrBrokenFolder(dir)) continue
                val settingsFile = File(dir, SETTINGS_FILE_NAME)
                if (settingsFile.exists()) {
                    val current = NotebookSettings.fromJson(settingsFile.readText(), fallbackName = "")
                    if (current.notebookId.isBlank()) {
                        writeAtomic(settingsFile, current.copy(notebookId = dir.name).toJson())
                    }
                }
            } catch (_: Throwable) {}
        }
    }

    /**
     * One-time conservative cleanup of confirmed app-generated phantom notebooks in Primary and legacy Shield
     * (legacy un-IDed "Deklo" / "Allgemein" / "Notizbuch" stubs, unnamed/raw-UUID orphan stubs like "nb_0153d3...",
     * `Notebook_<X>` prefixed duplicates, and redundant `_N` / `(N)` duplicates owned by a valid base notebook).
     * Never deletes or hides legitimate notebooks or backups based on name, nb_ prefix, or zero word count.
     */
    private fun upgradeCleanupConfirmedPhantomsIfNeeded(root: File, systemBackupsDir: File) {
        if (prefs.getBoolean(PREF_UPGRADE_CLEANUP_PHANTOMS_V6, false)) return
        try {
            consolidateDuplicateNotebookDirectories(root, systemBackupsDir)

            val dirs = try { root.listFiles { f -> f.isDirectory } ?: emptyArray() } catch (_: Throwable) { emptyArray() }
            val notebooksDir = getNotebooksDirectory()

            // 1. Remove confirmed Primary app-generated phantoms and any matching empty Notebooks/*.json stub
            for (dir in dirs) {
                if (!dir.exists() || isShieldContainerDir(dir) || !isConfirmedPrimaryPhantomDir(dir)) continue
                val storedStubName = File(dir, SETTINGS_FILE_NAME).takeIf { it.exists() }?.let { sf ->
                    runCatching {
                        ExportSharingManager.stripNotebookPrefix(
                            NotebookSettings.fromJson(sf.readText(), fallbackName = "").notebookName
                        ).trim()
                    }.getOrDefault("")
                }.orEmpty()
                val wasActive = prefs.getString(PREF_ACTIVE_NOTEBOOK, null)?.equals(dir.name, ignoreCase = true) == true
                if (dir.deleteRecursively()) {
                    val candidateStubFiles = buildList {
                        add(File(notebooksDir, ExportSharingManager.buildNotebookFileName(dir.name, defaultName = dir.name)))
                        add(File(notebooksDir, "${dir.name}.json"))
                        if (storedStubName.isNotBlank() && isAppDefaultPlaceholderName(storedStubName)) {
                            add(File(notebooksDir, ExportSharingManager.buildNotebookFileName(storedStubName, defaultName = storedStubName)))
                            add(File(notebooksDir, "$storedStubName.json"))
                        }
                        if (isInternalUuidNotebookId(dir.name)) {
                            add(File(notebooksDir, ExportSharingManager.buildNotebookFileName("Notizbuch", defaultName = "Notizbuch")))
                            add(File(notebooksDir, ExportSharingManager.buildNotebookFileName("Allgemein", defaultName = "Allgemein")))
                            add(File(notebooksDir, ExportSharingManager.buildNotebookFileName("Allgemeine", defaultName = "Allgemeine")))
                            add(File(notebooksDir, ExportSharingManager.buildNotebookFileName(PLACEHOLDER_NOTEBOOK_NAME, defaultName = PLACEHOLDER_NOTEBOOK_NAME)))
                        }
                    }.distinctBy { it.absolutePath }

                    candidateStubFiles.forEach { nbFile ->
                        if (nbFile.exists() && nbFile.isFile && !isCombinedShieldBackupFileName(nbFile.name)) {
                            val canDelete = runCatching {
                                val rawText = nbFile.readText(Charsets.UTF_8)
                                if (isCombinedShieldBackupJson(rawText)) return@runCatching false
                                val rootObj = JSONObject(rawText)
                                val fid = rootObj.optString("notebook_id", rootObj.optJSONObject("settings")?.optString("notebookId", "").orEmpty()).trim()
                                val fname = ExportSharingManager.stripNotebookPrefix(
                                    rootObj.optString("notebook_name", rootObj.optString("notebookName", "")).trim()
                                ).trim()
                                val settingsObj = rootObj.optJSONObject("settings")
                                val parsedSettings = settingsObj?.let { NotebookSettings.parseFromExportSettingsJson(it, fname) }
                                val arr = rootObj.optJSONArray("words") ?: rootObj.optJSONArray("history")
                                val isEmpty = (arr?.length() ?: 0) == 0 && (parsedSettings == null || !hasCustomNotebookSettings(parsedSettings))
                                val idMatches = if (isInternalUuidNotebookId(dir.name)) {
                                    fid.equals(dir.name, ignoreCase = true)
                                } else {
                                    fid.isBlank() || fid.equals(dir.name, ignoreCase = true) || !isInternalUuidNotebookId(fid)
                                }
                                val nameIsStub = fname.isBlank() || fname.equals(dir.name, ignoreCase = true) || isAppDefaultPlaceholderName(fname)
                                isEmpty && idMatches && nameIsStub
                            }.getOrDefault(false)
                            if (canDelete) nbFile.delete()
                        }
                    }

                    if (wasActive) {
                        prefs.edit().remove(PREF_ACTIVE_NOTEBOOK).remove(PREF_ACTIVE_NOTEBOOK_NAME).apply()
                        activeIdChanges.value = ""
                    }
                }
            }

            // 2. Remove confirmed redundant `_N` / `(N)` duplicate phantoms ONLY when an owning base notebook exists and owns all entries
            val remainingDirs = try { root.listFiles { f -> f.isDirectory } ?: emptyArray() } catch (_: Throwable) { emptyArray() }
            for (dupDir in remainingDirs) {
                if (!dupDir.exists() || isShieldContainerDir(dupDir)) continue
                val dupSettingsFile = File(dupDir, SETTINGS_FILE_NAME)
                val dupSettings = if (dupSettingsFile.exists()) {
                    runCatching { NotebookSettings.fromJson(dupSettingsFile.readText(), fallbackName = "") }.getOrNull()
                        ?: continue
                } else null
                if (dupSettings != null && hasCustomNotebookSettings(dupSettings)) continue

                val dupExplicitId = dupSettings?.notebookId?.trim().orEmpty()
                val dupDisplay = ExportSharingManager.stripNotebookPrefix(
                    dupSettings?.notebookName.orEmpty().trim()
                ).trim()
                val candidateSuffixedName = when {
                    dupDisplay.isNotBlank() && !isInternalUuidNotebookId(dupDisplay) -> dupDisplay
                    !isInternalUuidNotebookId(dupDir.name) -> ExportSharingManager.stripNotebookPrefix(dupDir.name).trim()
                    else -> ""
                }
                val suffixMatch = duplicateSuffixRegex.matchEntire(candidateSuffixedName) ?: continue
                val baseName = suffixMatch.groupValues.getOrNull(1)?.trim().orEmpty()
                if (baseName.isBlank()) continue

                val baseDir = remainingDirs.firstOrNull { candidate ->
                    if (!candidate.exists() || candidate.absolutePath == dupDir.absolutePath || isShieldContainerDir(candidate)) {
                        return@firstOrNull false
                    }
                    if (isConfirmedPrimaryPhantomDir(candidate) || isConfirmedPrimaryEmptyOrBrokenFolder(candidate)) {
                        return@firstOrNull false
                    }
                    val candidateSettings = File(candidate, SETTINGS_FILE_NAME).let { sf ->
                        if (sf.exists()) runCatching { NotebookSettings.fromJson(sf.readText(), fallbackName = "") }.getOrNull() else null
                    }
                    val candidateDisplay = ExportSharingManager.stripNotebookPrefix(
                        candidateSettings?.notebookName.orEmpty().ifBlank {
                            if (isInternalUuidNotebookId(candidate.name)) "" else candidate.name
                        }
                    ).trim()
                    candidateDisplay.equals(baseName, ignoreCase = true) ||
                        (!isInternalUuidNotebookId(candidate.name) && candidate.name.equals(baseName, ignoreCase = true))
                } ?: continue

                val baseId = File(baseDir, SETTINGS_FILE_NAME).let { sf ->
                    if (sf.exists()) runCatching { NotebookSettings.fromJson(sf.readText(), fallbackName = "").notebookId.trim() }.getOrDefault("") else ""
                }.ifBlank { baseDir.name }

                // Require either un-IDed legacy duplicate OR identical owning baseId (never delete distinct nb_ user notebooks)
                val isUnIdedDup = !isInternalUuidNotebookId(dupDir.name) && !isInternalUuidNotebookId(dupExplicitId)
                val sharesBaseId = dupExplicitId.isNotBlank() && dupExplicitId.equals(baseId, ignoreCase = true)
                if (!isUnIdedDup && !sharesBaseId) continue

                val dupHistoryFile = File(dupDir, HISTORY_FILE_NAME)
                val rawDupHistory = if (dupHistoryFile.exists()) {
                    runCatching { dupHistoryFile.readText(Charsets.UTF_8).trim() }.getOrNull() ?: continue
                } else ""
                val dupWords = if (rawDupHistory.isEmpty() || rawDupHistory == "[]") emptyList() else parseJsonHistory(rawDupHistory)
                if (rawDupHistory.isNotEmpty() && rawDupHistory != "[]" && dupWords.isEmpty()) continue

                val baseKeys = loadNotebookHistoryLocalOnly(baseDir.name)
                    .map { normalizeHistoryKey(it.word, it.type) }
                    .toSet()
                val allContainedInBase = dupWords.all { normalizeHistoryKey(it.word, it.type) in baseKeys }
                if (!allContainedInBase) continue

                if (dupWords.isNotEmpty() && dupHistoryFile.exists() && dupHistoryFile.length() > 0L) {
                    val archiveFile = File(systemBackupsDir, "archived_${dupDir.name}_$HISTORY_FILE_NAME")
                    runCatching { dupHistoryFile.copyTo(archiveFile, overwrite = true) }
                }
                if (dupDir.deleteRecursively()) {
                    buildList {
                        add(File(notebooksDir, ExportSharingManager.buildNotebookFileName(dupDir.name, defaultName = dupDir.name)))
                        add(File(notebooksDir, "${dupDir.name}.json"))
                        if (candidateSuffixedName.isNotBlank()) {
                            add(File(notebooksDir, ExportSharingManager.buildNotebookFileName(candidateSuffixedName, defaultName = candidateSuffixedName)))
                            add(File(notebooksDir, "$candidateSuffixedName.json"))
                        }
                    }.distinctBy { it.absolutePath }.forEach { nbFile ->
                        if (nbFile.exists() && nbFile.isFile && !isCombinedShieldBackupFileName(nbFile.name)) {
                            val shouldRemove = runCatching {
                                val rawText = nbFile.readText(Charsets.UTF_8)
                                if (isCombinedShieldBackupJson(rawText)) return@runCatching false
                                val parsed = parseImportedJson(rawText, nbFile.name)
                                when (parsed) {
                                    is ImportedJsonResult.SingleNotebook -> {
                                        val fid = parsed.settings?.notebookId?.trim().orEmpty()
                                        val idMatchOrLegacy = (!isInternalUuidNotebookId(fid) && isUnIdedDup) ||
                                            (sharesBaseId && fid.equals(baseId, ignoreCase = true))
                                        idMatchOrLegacy && parsed.words.all { normalizeHistoryKey(it.word, it.type) in baseKeys }
                                    }
                                    else -> false
                                }
                            }.getOrDefault(false)
                            if (shouldRemove) nbFile.delete()
                        }
                    }
                    if (prefs.getString(PREF_ACTIVE_NOTEBOOK, null)?.equals(dupDir.name, ignoreCase = true) == true) {
                        setActiveNotebookId(baseDir.name)
                    }
                }
            }

            // 3. Clear active notebook pointer if it still points to any removed or non-existent folder
            val currentActive = prefs.getString(PREF_ACTIVE_NOTEBOOK, null)?.trim().orEmpty()
            if (currentActive.isNotBlank()) {
                val activeFolder = File(root, currentActive)
                if (!activeFolder.exists() || !activeFolder.isDirectory ||
                    isShieldContainerDir(activeFolder) ||
                    isConfirmedPrimaryPhantomDir(activeFolder) ||
                    isConfirmedPrimaryEmptyOrBrokenFolder(activeFolder)
                ) {
                    prefs.edit().remove(PREF_ACTIVE_NOTEBOOK).remove(PREF_ACTIVE_NOTEBOOK_NAME).apply()
                    activeIdChanges.value = ""
                }
            }

            // 4. Remove confirmed app-generated phantoms in legacy single-file Shield storage only
            //    (strictly leaves combined Shield backup files Deklo_Shield_Backup.json untouched)
            val validPrimaryById = buildMap<String, Notebook> {
                val postDirs = try { root.listFiles { f -> f.isDirectory } ?: emptyArray() } catch (_: Throwable) { emptyArray() }
                for (d in postDirs) {
                    if (isShieldContainerDir(d) || isConfirmedPrimaryEmptyOrBrokenFolder(d) || isConfirmedPrimaryPhantomDir(d)) continue
                    val sf = File(d, SETTINGS_FILE_NAME)
                    val s = if (sf.exists()) runCatching { NotebookSettings.fromJson(sf.readText(), fallbackName = "") }.getOrNull() else null
                    val clean = ExportSharingManager.stripNotebookPrefix(s?.notebookName.orEmpty()).trim().ifBlank {
                        if (isInternalUuidNotebookId(d.name)) "" else ExportSharingManager.stripNotebookPrefix(d.name).trim()
                    }
                    if (clean.isNotBlank()) {
                        put(d.name, Notebook(id = d.name, name = clean, lastModified = d.lastModified(), settings = s ?: NotebookSettings()))
                    }
                }
            }
            val shieldRecords = readShieldRecordsFromDiskReadOnly()
            for (rec in shieldRecords) {
                if (!isCombinedShieldBackupFileName(rec.fileName) &&
                    !isCombinedShieldBackupJson(rec.rawText) &&
                    isConfirmedShieldPhantomJson(rec.rawText, rec.fileName, validPrimaryById)
                ) {
                    deleteConfirmedPhantomShieldFile(rec.fileName)
                }
            }
            val legacyShieldDirs = listOfNotNull(
                runCatching { context.getExternalFilesDir(LEGACY_PRIVATE_SHIELD_DIR_NAME) }.getOrNull(),
                File(context.filesDir, LEGACY_PRIVATE_SHIELD_DIR_NAME)
            )
            for (legacyDir in legacyShieldDirs) {
                if (!legacyDir.exists() || !legacyDir.isDirectory) continue
                val files = legacyDir.listFiles { f ->
                    f.isFile && f.name.endsWith(".json", ignoreCase = true) && !f.name.startsWith(".")
                } ?: continue
                for (legacyFile in files) {
                    val raw = runCatching { legacyFile.readText(Charsets.UTF_8) }.getOrNull() ?: continue
                    if (!isCombinedShieldBackupFileName(legacyFile.name) &&
                        !isCombinedShieldBackupJson(raw) &&
                        isConfirmedShieldPhantomJson(raw, legacyFile.name, validPrimaryById)
                    ) {
                        runCatching { legacyFile.delete() }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Phantom cleanup check note: ${e.message}")
        } finally {
            prefs.edit()
                .putBoolean(PREF_UPGRADE_CLEANUP_PHANTOMS_V3, true)
                .putBoolean(PREF_UPGRADE_CLEANUP_PHANTOMS_V4, true)
                .putBoolean(PREF_UPGRADE_CLEANUP_PHANTOMS_V5, true)
                .putBoolean(PREF_UPGRADE_CLEANUP_PHANTOMS_V6, true)
                .apply()
        }
    }

    /**
     * Marks legacy Shield migration complete without creating per-notebook Shield directories
     * or deleting any pre-existing backups on disk.
     */
    private fun migrateLegacyPrivateShieldBackupsOnce() {
        if (prefs.getBoolean(PREF_SHIELD_PUBLIC_MIGRATED_V3, false)) return
        prefs.edit().putBoolean(PREF_SHIELD_PUBLIC_MIGRATED_V3, true).apply()
    }

    /**
     * Initializes directory structure and runs one-time upgrades without creating
     * a fake saved default notebook or seeding Shield backups when the user has 0 saved notebooks.
     */
    @Synchronized
    fun ensureInitialized() {
        if (isInitialized) return
        val root = getRootDirectory()
        migrateLegacyStorageIfNeeded()
        val wasAlreadyCleaned = prefs.getBoolean(PREF_UPGRADE_CLEANUP_PHANTOMS_V6, false)
        upgradeCleanupConfirmedPhantomsIfNeeded(root, getSystemBackupsDirectory())
        if (!wasAlreadyCleaned) {
            ensureNotebookIdsPopulated(root)
            invalidatePrimaryCaches(clearShield = true)
        }
        migrateLegacyPrivateShieldBackupsOnce()

        val remainingDirs = try {
            (root.listFiles { file -> file.isDirectory } ?: emptyArray())
                .filter { !isShieldContainerDir(it) && !isConfirmedPrimaryPhantomDir(it) && !isConfirmedPrimaryEmptyOrBrokenFolder(it) }
        } catch (_: Exception) {
            emptyList()
        }

        if (remainingDirs.isEmpty()) {
            val hadPref = prefs.contains(PREF_ACTIVE_NOTEBOOK) || prefs.contains(PREF_ACTIVE_NOTEBOOK_NAME)
            if (hadPref) {
                prefs.edit()
                    .remove(PREF_ACTIVE_NOTEBOOK)
                    .remove(PREF_ACTIVE_NOTEBOOK_NAME)
                    .apply()
            }
            if (activeIdChanges.value.isNotEmpty()) {
                activeIdChanges.value = ""
            }
        } else {
            val saved = prefs.getString(PREF_ACTIVE_NOTEBOOK, null)
            if (saved.isNullOrBlank() || remainingDirs.none { it.name == saved || it.name.equals(saved, ignoreCase = true) }) {
                val first = remainingDirs.sortedBy { it.name.lowercase(Locale.ROOT) }.first()
                setActiveNotebookId(first.name)
            }
        }
        isInitialized = true
    }

    fun getActiveNotebookId(): String {
        ensureInitialized()
        val saved = prefs.getString(PREF_ACTIVE_NOTEBOOK, null)?.trim().orEmpty()
        if (saved.isNotBlank()) {
            val folder = File(getRootDirectory(), saved)
            if (folder.exists() && folder.isDirectory &&
                !isShieldContainerDir(folder) &&
                !isConfirmedPrimaryPhantomDir(folder) &&
                !isConfirmedPrimaryEmptyOrBrokenFolder(folder)
            ) {
                return saved
            }
        }
        val firstAvailable = listAllNotebooks().firstOrNull()?.id.orEmpty()
        if (firstAvailable.isNotBlank()) {
            setActiveNotebookId(firstAvailable)
        } else {
            prefs.edit()
                .remove(PREF_ACTIVE_NOTEBOOK)
                .remove(PREF_ACTIVE_NOTEBOOK_NAME)
                .apply()
            activeIdChanges.value = ""
        }
        return firstAvailable
    }

    fun setActiveNotebookId(id: String, verifiedNotebook: Notebook? = null) {
        if (verifiedNotebook != null && verifiedNotebook.id == id) {
            val displayName = verifiedNotebook.name
            val prevId = prefs.getString(PREF_ACTIVE_NOTEBOOK, null)
            val prevName = prefs.getString(PREF_ACTIVE_NOTEBOOK_NAME, null)
            if (prevId != id || prevName != displayName.ifBlank { null }) {
                val editor = prefs.edit().putString(PREF_ACTIVE_NOTEBOOK, id)
                if (displayName.isNotBlank()) {
                    editor.putString(PREF_ACTIVE_NOTEBOOK_NAME, displayName)
                } else {
                    editor.remove(PREF_ACTIVE_NOTEBOOK_NAME)
                }
                editor.apply()
            }
            if (activeIdChanges.value != id) {
                activeIdChanges.value = id
            }
            return
        }
        val folder = File(getRootDirectory(), id)
        if (folder.exists() && folder.isDirectory &&
            !isShieldContainerDir(folder) &&
            !isConfirmedPrimaryPhantomDir(folder) &&
            !isConfirmedPrimaryEmptyOrBrokenFolder(folder)
        ) {
            val displayName = resolveCleanNotebookDisplayName(id)
            val prevId = prefs.getString(PREF_ACTIVE_NOTEBOOK, null)
            val prevName = prefs.getString(PREF_ACTIVE_NOTEBOOK_NAME, null)
            if (prevId != id || prevName != displayName.ifBlank { null }) {
                val editor = prefs.edit().putString(PREF_ACTIVE_NOTEBOOK, id)
                if (displayName.isNotBlank()) {
                    editor.putString(PREF_ACTIVE_NOTEBOOK_NAME, displayName)
                } else {
                    editor.remove(PREF_ACTIVE_NOTEBOOK_NAME)
                }
                editor.apply()
            }
            if (activeIdChanges.value != id) {
                activeIdChanges.value = id
            }
        }
    }

    /**
     * Synchronously reads the persisted verified primary snapshot without touching `history.json`
     * or doing multi-root directory walks on the Main thread. Returns `LOADING` if unverified or
     * empty so `"Deklo"` never flashes before disk verification finishes, and `UNAVAILABLE` if
     * the persisted primary root exists but cannot be read.
     */
    fun getQuickInitialPrimarySnapshot(): PrimaryNotebooksStartupSnapshot {
        val persistedBase = prefs.getString("notebook_base_directory", null)
        val checkRoot = cachedRootDir ?: persistedBase?.let {
            File(it, "$SYSTEM_BACKUPS_SUBFOLDER/$INTERNAL_NOTEBOOKS_DIR")
        }
        if (checkRoot != null && checkRoot.exists() && checkRoot.isDirectory && !checkRoot.canRead()) {
            return PrimaryNotebooksStartupSnapshot(
                loadState = PrimaryNotebooksLoadState.UNAVAILABLE,
                notebooks = emptyList(),
                activeNotebook = null,
                unavailableReason = checkRoot.absolutePath
            )
        }

        val rawSnapshot = prefs.getString(PREF_VERIFIED_PRIMARY_SNAPSHOT_JSON, null)
        if (rawSnapshot.isNullOrBlank()) {
            return PrimaryNotebooksStartupSnapshot(
                loadState = PrimaryNotebooksLoadState.LOADING,
                notebooks = emptyList(),
                activeNotebook = null
            )
        }

        val expectedRootKey = getCurrentPrimaryRootKey()
        val rootReadable = checkRoot != null && checkRoot.exists() && checkRoot.isDirectory && checkRoot.canRead()
        val deletedIds = loadDeletedPrimaryIds()
        val parsedList = runCatching {
            val rootObj = JSONObject(rawSnapshot)
            val snapshotRootKey = rootObj.optString("primaryRootKey", "")
            if (snapshotRootKey != expectedRootKey) {
                return@runCatching emptyList<Notebook>()
            }
            val arr = rootObj.optJSONArray("notebooks") ?: return@runCatching emptyList<Notebook>()
            val out = mutableListOf<Notebook>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val id = item.optString("id", "").trim()
                if (id.isBlank() || id in deletedIds) continue
                if (rootReadable) {
                    val dir = File(checkRoot, id)
                    if (!dir.exists() || !dir.isDirectory) continue
                }
                val cleanDisplayName = ExportSharingManager.stripNotebookPrefix(item.optString("name", "")).trim()
                if (cleanDisplayName.isBlank() ||
                    isInternalUuidNotebookId(cleanDisplayName) ||
                    isReservedPlaceholderName(cleanDisplayName)
                ) {
                    continue
                }
                val wordCount = item.optInt("wordCount", 0)
                val settingsObj = item.optJSONObject("settings")
                val parsedSettings = if (settingsObj != null) {
                    NotebookSettings.fromJson(settingsObj.toString(), fallbackName = cleanDisplayName)
                } else {
                    NotebookSettings(notebookId = id, notebookName = cleanDisplayName)
                }
                if (wordCount == 0 && !hasCustomNotebookSettings(parsedSettings) && isAppDefaultPlaceholderName(cleanDisplayName)) {
                    continue
                }
                out.add(
                    Notebook(
                        id = id,
                        name = cleanDisplayName,
                        lastModified = item.optLong("lastModified", 0L),
                        wordCount = wordCount,
                        settings = parsedSettings.copy(
                            notebookId = parsedSettings.notebookId.ifBlank { id },
                            notebookName = cleanDisplayName
                        )
                    )
                )
            }
            out
        }.getOrDefault(emptyList())

        if (parsedList.isEmpty()) {
            return PrimaryNotebooksStartupSnapshot(
                loadState = PrimaryNotebooksLoadState.LOADING,
                notebooks = emptyList(),
                activeNotebook = null
            )
        }

        val savedId = prefs.getString(PREF_ACTIVE_NOTEBOOK, null)?.trim()
        val savedName = prefs.getString(PREF_ACTIVE_NOTEBOOK_NAME, null)?.trim()
            ?.takeUnless { isAppDefaultPlaceholderName(it) || isInternalUuidNotebookId(it) }
        val sorted = parsedList.sortedWith(
            compareByDescending<Notebook> { !savedId.isNullOrBlank() && (it.id == savedId || it.id.equals(savedId, ignoreCase = true)) }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name.trim() }
        )
        val resolvedActive = sorted.firstOrNull { !savedId.isNullOrBlank() && it.id == savedId }
            ?: sorted.firstOrNull { !savedId.isNullOrBlank() && it.id.equals(savedId, ignoreCase = true) }
            ?: sorted.firstOrNull { !savedName.isNullOrBlank() && it.name.trim().equals(savedName, ignoreCase = true) }
            ?: sorted.first()

        return PrimaryNotebooksStartupSnapshot(
            loadState = PrimaryNotebooksLoadState.LOADED,
            notebooks = sorted,
            activeNotebook = resolvedActive
        )
    }

    fun getQuickInitialActiveNotebookOrNull(): Notebook? = getQuickInitialPrimarySnapshot().activeNotebook

    fun getQuickInitialActiveNotebook(): Notebook? = getQuickInitialActiveNotebookOrNull()

    fun generateNotebookId(): String {
        val root = getRootDirectory()
        while (true) {
            val candidate = "nb_${java.util.UUID.randomUUID().toString().replace("-", "").take(10)}"
            if (!File(root, candidate).exists()) return candidate
        }
    }

    /**
     * Trims surrounding whitespace and resolves a unique notebook name using case-insensitive matching.
     * Existing saved notebooks remain untouched; duplicates get the next available `"2 · Name"` prefix.
     */
    fun buildNumericDuplicateName(rawName: String, existingNamesLower: Set<String>): String {
        val cleanBase = ExportSharingManager.stripNotebookPrefix(rawName).trim().ifBlank { "Notizbuch" }
        if (!existingNamesLower.contains(cleanBase.lowercase(Locale.ROOT))) {
            return cleanBase
        }
        var counter = 2
        while (true) {
            val candidate = "$counter · $cleanBase"
            if (!existingNamesLower.contains(candidate.lowercase(Locale.ROOT))) {
                return candidate
            }
            counter++
        }
    }

    /**
     * Reads all Primary notebooks from the authoritative registry, returning `null` if the
     * primary registry directory exists but cannot be read (distinct from a confirmed empty list).
     */
    @Synchronized
    fun readAllPrimaryNotebooksOrNull(): List<Notebook>? {
        ensureInitialized()
        val root = getRootDirectory()
        if (!root.exists() || !root.isDirectory || !root.canRead()) {
            return null
        }
        val dirs = try {
            root.listFiles { file -> file.isDirectory }
        } catch (_: Throwable) {
            null
        } ?: return null

        val presentDirNames = dirs.mapTo(HashSet(dirs.size)) { it.name }
        primaryDirMetaCache.keys.retainAll(presentDirNames)

        if (dirs.isEmpty()) {
            val currentVersion = primaryMutationVersion.get()
            if (verifiedPrimaryCacheVersion != currentVersion ||
                verifiedPrimaryCache?.isEmpty() != true ||
                !prefs.contains(PREF_VERIFIED_PRIMARY_SNAPSHOT_JSON)
            ) {
                verifiedPrimaryCache = emptyList()
                verifiedPrimaryCacheVersion = currentVersion
                saveVerifiedPrimarySnapshotJson(emptyList())
            }
            return emptyList()
        }

        val activePrefId = prefs.getString(PREF_ACTIVE_NOTEBOOK, null)
        val deletedIds = loadDeletedPrimaryIds()
        val unsorted = dirs.mapNotNull { dir ->
            try {
                if (dir.name in deletedIds) {
                    return@mapNotNull null
                }
                val historyFile = File(dir, HISTORY_FILE_NAME)
                val settingsFile = File(dir, SETTINGS_FILE_NAME)
                val dirModified = dir.lastModified()
                val settingsStamp = if (settingsFile.exists()) {
                    (settingsFile.lastModified() xor (settingsFile.length() shl 16) xor 1L)
                } else -1L
                val historyStamp = if (historyFile.exists()) {
                    (historyFile.lastModified() xor (historyFile.length() shl 16) xor 1L)
                } else -1L

                val cachedMeta = primaryDirMetaCache[dir.name]
                if (cachedMeta != null &&
                    cachedMeta.settingsStamp == settingsStamp &&
                    cachedMeta.historyStamp == historyStamp &&
                    cachedMeta.dirModified == dirModified
                ) {
                    return@mapNotNull if (cachedMeta.isInvalidOrPhantom) null else cachedMeta.notebook
                }

                if (isShieldContainerDir(dir) ||
                    isConfirmedPrimaryPhantomDir(dir) ||
                    isConfirmedPrimaryEmptyOrBrokenFolder(dir)
                ) {
                    primaryDirMetaCache[dir.name] = CachedPrimaryDirMeta(
                        settingsStamp = settingsStamp,
                        historyStamp = historyStamp,
                        dirModified = dirModified,
                        isInvalidOrPhantom = true,
                        notebook = null
                    )
                    return@mapNotNull null
                }

                val wordCount = if (historyFile.exists()) {
                    val stamp = historyFile.lastModified() xor (historyFile.length() shl 16)
                    val cacheKey = historyFile.absolutePath
                    val cachedEntry = wordCountCache[cacheKey]
                    if (cachedEntry != null && cachedEntry.first == stamp) {
                        cachedEntry.second
                    } else {
                        val count = if (isHistoryFileEmptyBounded(historyFile) == true) {
                            0
                        } else {
                            val content = historyFile.readText().trim()
                            if (content.isNotEmpty() && content != "[]") {
                                try {
                                    JSONArray(content).length()
                                } catch (_: Exception) {
                                    0
                                }
                            } else 0
                        }
                        wordCountCache[cacheKey] = stamp to count
                        count
                    }
                } else 0

                val rawSettings = if (settingsFile.exists()) {
                    var parsed = NotebookSettings.fromJson(settingsFile.readText(), fallbackName = "")
                    if (parsed.notebookId.isBlank()) {
                        parsed = parsed.copy(notebookId = dir.name)
                        runCatching { writeAtomic(settingsFile, parsed.toJson()) }
                    }
                    parsed
                } else {
                    if (wordCount == 0) {
                        primaryDirMetaCache[dir.name] = CachedPrimaryDirMeta(
                            settingsStamp = settingsStamp,
                            historyStamp = historyStamp,
                            dirModified = dirModified,
                            isInvalidOrPhantom = true,
                            notebook = null
                        )
                        return@mapNotNull null
                    }
                    NotebookSettings(notebookId = dir.name, notebookName = if (isInternalUuidNotebookId(dir.name)) "" else dir.name)
                }
                val resolvedRawName = rawSettings.notebookName
                    .takeUnless { it.isBlank() || (isInternalUuidNotebookId(dir.name) && it.equals(dir.name, ignoreCase = true)) }
                    ?: if (isInternalUuidNotebookId(dir.name)) "" else dir.name
                val cleanDisplayName = ExportSharingManager.stripNotebookPrefix(resolvedRawName).trim()
                if (cleanDisplayName.isBlank() || isInternalUuidNotebookId(cleanDisplayName) || isReservedPlaceholderName(cleanDisplayName)) {
                    primaryDirMetaCache[dir.name] = CachedPrimaryDirMeta(
                        settingsStamp = settingsStamp,
                        historyStamp = historyStamp,
                        dirModified = dirModified,
                        isInvalidOrPhantom = true,
                        notebook = null
                    )
                    return@mapNotNull null
                }
                if (wordCount == 0 && !hasCustomNotebookSettings(rawSettings) && isAppDefaultPlaceholderName(cleanDisplayName)) {
                    primaryDirMetaCache[dir.name] = CachedPrimaryDirMeta(
                        settingsStamp = settingsStamp,
                        historyStamp = historyStamp,
                        dirModified = dirModified,
                        isInvalidOrPhantom = true,
                        notebook = null
                    )
                    return@mapNotNull null
                }
                val settings = rawSettings.copy(
                    notebookId = rawSettings.notebookId.ifBlank { dir.name },
                    notebookName = cleanDisplayName
                )
                val finalSettingsStamp = if (settingsFile.exists()) {
                    (settingsFile.lastModified() xor (settingsFile.length() shl 16) xor 1L)
                } else -1L

                val nb = Notebook(
                    id = dir.name,
                    name = cleanDisplayName,
                    lastModified = maxOf(dirModified, settingsFile.lastModified(), historyFile.lastModified()),
                    wordCount = wordCount,
                    settings = settings
                )
                primaryDirMetaCache[dir.name] = CachedPrimaryDirMeta(
                    settingsStamp = finalSettingsStamp,
                    historyStamp = historyStamp,
                    dirModified = dir.lastModified(),
                    isInvalidOrPhantom = false,
                    notebook = nb
                )
                nb
            } catch (e: Exception) {
                Log.e(TAG, "Error reading notebook directory: ${dir.name}", e)
                null
            }
        }

        val sorted = unsorted.sortedWith(
            compareByDescending<Notebook> { it.id == activePrefId }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name.trim() }
        )
        val currentVersion = primaryMutationVersion.get()
        if (verifiedPrimaryCacheVersion != currentVersion ||
            verifiedPrimaryCache != sorted ||
            !prefs.contains(PREF_VERIFIED_PRIMARY_SNAPSHOT_JSON)
        ) {
            verifiedPrimaryCache = sorted
            verifiedPrimaryCacheVersion = currentVersion
            saveVerifiedPrimarySnapshotJson(sorted)
        }
        return sorted
    }

    @Synchronized
    fun resolveActiveNotebookFrom(all: List<Notebook>, updatePrefs: Boolean = true): Notebook? {
        if (all.isEmpty()) {
            if (updatePrefs) {
                val hadPref = prefs.contains(PREF_ACTIVE_NOTEBOOK) || prefs.contains(PREF_ACTIVE_NOTEBOOK_NAME)
                if (hadPref) {
                    prefs.edit()
                        .remove(PREF_ACTIVE_NOTEBOOK)
                        .remove(PREF_ACTIVE_NOTEBOOK_NAME)
                        .apply()
                }
                if (activeIdChanges.value.isNotEmpty()) {
                    activeIdChanges.value = ""
                }
            }
            return null
        }
        val savedActiveId = prefs.getString(PREF_ACTIVE_NOTEBOOK, null)?.trim().orEmpty()
        val savedActiveName = prefs.getString(PREF_ACTIVE_NOTEBOOK_NAME, null)?.trim()
            ?.takeUnless { isAppDefaultPlaceholderName(it) || isInternalUuidNotebookId(it) }
            .orEmpty()
        val resolved = all.find { it.id == savedActiveId }
            ?: all.find { it.id.equals(savedActiveId, ignoreCase = true) }
            ?: all.find { savedActiveName.isNotBlank() && it.name.trim().equals(savedActiveName, ignoreCase = true) }
            ?: all.first()
        if (updatePrefs) {
            if (savedActiveId != resolved.id || savedActiveName != resolved.name) {
                prefs.edit()
                    .putString(PREF_ACTIVE_NOTEBOOK, resolved.id)
                    .putString(PREF_ACTIVE_NOTEBOOK_NAME, resolved.name)
                    .apply()
            }
            if (activeIdChanges.value != resolved.id) {
                activeIdChanges.value = resolved.id
            }
        }
        return resolved
    }

    /**
     * Startup loader that reconciles the authoritative primary registry (`System_Backups/Notizbücher/`)
     * and configured primary storage (`Documents/Deklination/Notebooks/` + any external folder marked Primary)
     * in a single registry scan and returns the captured [primaryMutationVersion].
     * Never reads External Backup folders (`!isPrimary`) or Shield backups into the primary list.
     */
    @Synchronized
    fun loadPrimaryNotebooksStartupSnapshotWithVersion(
        backupManager: NotebookBackupManager? = this.backupManager
    ): Pair<Long, PrimaryNotebooksStartupSnapshot> {
        ensureInitialized()
        val version = primaryMutationVersion.get()
        val finalRegistry = readAllPrimaryNotebooksOrNull()
            ?: return version to PrimaryNotebooksStartupSnapshot(
                loadState = PrimaryNotebooksLoadState.UNAVAILABLE,
                notebooks = emptyList(),
                activeNotebook = null,
                unavailableReason = getRootDirectoryReadOnly().absolutePath
            )

        if (finalRegistry.isEmpty()) {
            val baseDir = getBaseDeklinationDirectory()
            val notebooksDir = File(baseDir, NOTEBOOKS_SUBFOLDER)
            val localBaseUnreadable = !baseDir.exists() || !baseDir.isDirectory || !baseDir.canRead()
            val localPrimaryUnreadable = localBaseUnreadable || (
                notebooksDir.exists() && (
                    !notebooksDir.isDirectory ||
                        !notebooksDir.canRead() ||
                        runCatching { notebooksDir.listFiles() }.getOrNull() == null
                    )
                )

            var externalPrimaryUnreachable = false
            var externalPrimaryLabel: String? = null
            if (backupManager != null) {
                val (extReachable, extLabel) = backupManager.checkExternalPrimaryReachability()
                externalPrimaryLabel = extLabel
                if (!extReachable) {
                    externalPrimaryUnreachable = true
                }
            }

            if (localPrimaryUnreadable || externalPrimaryUnreachable) {
                return version to PrimaryNotebooksStartupSnapshot(
                    loadState = PrimaryNotebooksLoadState.UNAVAILABLE,
                    notebooks = emptyList(),
                    activeNotebook = null,
                    unavailableReason = externalPrimaryLabel ?: notebooksDir.absolutePath
                )
            }

            resolveActiveNotebookFrom(emptyList(), updatePrefs = true)
            return version to PrimaryNotebooksStartupSnapshot(
                loadState = PrimaryNotebooksLoadState.LOADED,
                notebooks = emptyList(),
                activeNotebook = null
            )
        }

        val resolvedActive = resolveActiveNotebookFrom(finalRegistry, updatePrefs = true)
        return version to PrimaryNotebooksStartupSnapshot(
            loadState = PrimaryNotebooksLoadState.LOADED,
            notebooks = finalRegistry,
            activeNotebook = resolvedActive
        )
    }

    @Synchronized
    fun loadPrimaryNotebooksStartupSnapshot(
        backupManager: NotebookBackupManager? = this.backupManager
    ): PrimaryNotebooksStartupSnapshot =
        loadPrimaryNotebooksStartupSnapshotWithVersion(backupManager).second

    /**
     * Lists all Primary notebooks found in the root directory.
     * Never auto-creates a saved notebook when empty (only the UI-only Deklo placeholder is shown).
     * Preserves distinct notebooks and `"2 · Name"` prefixes intact.
     */
    @Synchronized
    fun listAllNotebooks(): List<Notebook> = readAllPrimaryNotebooksOrNull() ?: emptyList()

    @Synchronized
    fun getActiveNotebook(): Notebook? = resolveActiveNotebookFrom(listAllNotebooks(), updatePrefs = true)

    /**
     * Creates a new notebook with an immutable internal ID and atomic files,
     * applying `"2 · Name"` numbering on duplicate display names.
     * Rolls back cleanly if initial writes fail.
     */
    @Synchronized
    fun createNotebook(
        name: String,
        initialThemeColorId: String = "nat_fern",
        themeMode: String = "auto",
        baseSettings: NotebookSettings? = null,
        writeInitialBackup: Boolean = true
    ): Notebook {
        ensureInitialized()
        val root = getRootDirectory()
        val inheritedSettings = baseSettings ?: runCatching {
            val currentActiveId = prefs.getString(PREF_ACTIVE_NOTEBOOK, null)
            if (!currentActiveId.isNullOrBlank()) loadNotebookSettings(currentActiveId) else null
        }.getOrNull()

        val rawDisplay = ExportSharingManager.stripNotebookPrefix(name.trim()).trim()
        require(rawDisplay.isNotBlank()) { "Notebook name must not be blank" }
        require(!isReservedPlaceholderName(rawDisplay)) { "Deklo is reserved for the placeholder" }
        val existingDisplayNames = listAllNotebooks().map { it.name.trim().lowercase(Locale.ROOT) }.toSet()
        val finalDisplay = buildNumericDuplicateName(rawDisplay, existingDisplayNames)

        val notebookId = generateNotebookId()
        val folder = File(root, notebookId)
        try {
            if (!folder.mkdirs() && !folder.isDirectory) {
                throw java.io.IOException("Failed creating directory $notebookId")
            }

            val settings = (inheritedSettings ?: NotebookSettings()).copy(
                notebookId = notebookId,
                notebookName = finalDisplay,
                themeColorId = initialThemeColorId,
                themeMode = themeMode
            )

            writeAtomic(File(folder, SETTINGS_FILE_NAME), settings.toJson())
            writeAtomic(File(folder, HISTORY_FILE_NAME), "[]")
            val bm = backupManager
            if (bm != null && bm.hasExternalPrimaryFolder()) {
                val committedExt = bm.commitPrimary(notebookId, emptyList())
                if (!committedExt) {
                    throw java.io.IOException("Primärordner ist nicht erreichbar")
                }
            }
            tagLocalMirrorForPrimaryRoot(notebookId, getCurrentPrimaryRootKey())
            clearDeletedPrimaryTombstone(notebookId)
            setActiveNotebookId(notebookId)
            syncNotebookFileToNotebooksSubfolder(notebookId)

            val notebook = Notebook(
                id = notebookId,
                name = settings.notebookName,
                lastModified = System.currentTimeMillis(),
                wordCount = 0,
                settings = settings
            )

            invalidatePrimaryCaches(notebookId)
            val refreshedAll = readAllPrimaryNotebooksOrNull() ?: listOf(notebook)
            saveVerifiedPrimarySnapshotJson(refreshedAll, commitSync = true)

            if (writeInitialBackup) {
                if (bm != null) {
                    bm.syncEntryAddedAsync(
                        notebookId = notebookId,
                        item = WordHistoryEntity(word = "", type = "", data = "", timestamp = 0L),
                        fullUpdatedItems = emptyList(),
                        includeShieldBackup = true
                    )
                } else {
                    saveSystemBackupHistory(notebookId, emptyList())
                }
            }
            return refreshedAll.find { it.id == notebookId } ?: notebook
        } catch (e: Exception) {
            runCatching { folder.deleteRecursively() }
            invalidatePrimaryCaches(notebookId)
            throw e
        }
    }

    /**
     * Cleans up an aborted in-flight first-notebook creation before it was committed to the user.
     */
    @Synchronized
    fun rollbackAbortedCreatedNotebook(notebookId: String) {
        if (notebookId.isBlank()) return
        runCatching { backupManager?.deletePrimaryNotebookInExternalFolder(notebookId, "") }
        runCatching { File(getRootDirectory(), notebookId).deleteRecursively() }
        runCatching {
            val notebooksDir = getNotebooksDirectory()
            val files = notebooksDir.listFiles { f ->
                f.isFile &&
                    f.name.endsWith(".json", ignoreCase = true) &&
                    !f.name.startsWith(".") &&
                    !isCombinedShieldBackupFileName(f.name)
            } ?: emptyArray()
            for (f in files) {
                val id = runCatching {
                    extractSingleLiveNotebookId(f.readText(Charsets.UTF_8))
                }.getOrDefault("")
                if (id == notebookId) {
                    f.delete()
                }
            }
        }
        invalidatePrimaryCaches(notebookId)
        val remaining = listAllNotebooks()
        if (remaining.isEmpty()) {
            prefs.edit()
                .remove(PREF_ACTIVE_NOTEBOOK)
                .remove(PREF_ACTIVE_NOTEBOOK_NAME)
                .apply()
            activeIdChanges.value = ""
        } else if (prefs.getString(PREF_ACTIVE_NOTEBOOK, null) == notebookId) {
            setActiveNotebookId(remaining.first().id)
        }
    }

    private fun parseJsonHistoryFromNotebookRaw(rawText: String): List<WordHistoryEntity>? {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("[")) return parseJsonHistory(trimmed)
        val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
        val arr = root.optJSONArray("words") ?: root.optJSONArray("history") ?: return emptyList()
        return parseJsonHistory(arr.toString())
    }

    /**
     * Updates `Documents/Deklination/Notebooks/Notebook_<new>.json` cleanly for [notebookId],
     * verifying destination ownership + read-back history equivalence before deleting any prior
     * file belonging to the exact same [notebookId]. Never deletes or overwrites based on name alone.
     */
    private fun syncNotebooksSubfolderOnRenameStrict(
        notebookId: String,
        newDisplayName: String,
        settings: NotebookSettings
    ): Boolean {
        return try {
            val notebooksDir = getNotebooksDirectory()
            val newFileName = ExportSharingManager.buildNotebookFileName(newDisplayName, defaultName = "Notizbuch")
            val targetFile = File(notebooksDir, newFileName)

            val primaryWords = loadNotebookHistoryLocalOnly(notebookId)
            val serializedWords = serializeHistoryToJson(primaryWords)
            val jsonObj = JSONObject().apply {
                put("version", 2)
                put("notebook_id", notebookId)
                put("notebook_name", newDisplayName)
                put("notebookName", newDisplayName)
                put("exported_at", System.currentTimeMillis())
                put("settings", settings.toExportSettingsJson())
                put("words", serializedWords)
                put("history", serializedWords)
            }

            if (targetFile.exists()) {
                val destRaw = runCatching { targetFile.readText(Charsets.UTF_8) }.getOrNull() ?: return false
                if (isCombinedShieldBackupFileName(targetFile.name) || isCombinedShieldBackupJson(destRaw)) {
                    return false
                }
                val destId = extractSingleLiveNotebookId(destRaw)
                if (destId.isBlank() || destId != notebookId) {
                    // Destination file belongs to a different or unverified notebook: leave both untouched.
                    return false
                }
            }

            val targetCanonical = runCatching { targetFile.canonicalPath }.getOrDefault(targetFile.absolutePath)
            val candidateFiles = notebooksDir.listFiles { f ->
                f.isFile &&
                    f.name.endsWith(".json", ignoreCase = true) &&
                    !f.name.startsWith(".") &&
                    !isCombinedShieldBackupFileName(f.name) &&
                    !f.name.equals(HISTORY_FILE_NAME, ignoreCase = true) &&
                    !f.name.equals(SETTINGS_FILE_NAME, ignoreCase = true)
            } ?: emptyArray()

            val verifiedOldCopies = mutableListOf<Pair<File, List<WordHistoryEntity>>>()
            for (f in candidateFiles) {
                val fCanon = runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
                if (fCanon == targetCanonical) continue
                val oldRaw = runCatching { f.readText(Charsets.UTF_8) }.getOrNull() ?: continue
                if (isCombinedShieldBackupJson(oldRaw)) continue
                val oldId = extractSingleLiveNotebookId(oldRaw)
                if (oldId.isBlank() || oldId != notebookId) continue
                val oldWords = parseJsonHistoryFromNotebookRaw(oldRaw) ?: continue
                verifiedOldCopies.add(f to oldWords)
            }

            writeAtomic(targetFile, jsonObj.toString(2))
            val readBackRaw = runCatching { targetFile.readText(Charsets.UTF_8) }.getOrNull() ?: return false
            if (extractSingleLiveNotebookId(readBackRaw) != notebookId) return false
            val readBackWords = parseJsonHistoryFromNotebookRaw(readBackRaw) ?: return false
            if (!areHistoriesIdentical(primaryWords, readBackWords)) return false

            // Delete old copies ONLY if replacement belongs to the same notebookId AND has identical history
            for ((oldFile, oldWords) in verifiedOldCopies) {
                if (areHistoriesIdentical(oldWords, readBackWords)) {
                    runCatching { oldFile.delete() }
                }
            }
            true
        } catch (e: Throwable) {
            Log.w(TAG, "Strict Notebooks/ rename failed for $notebookId: ${e.message}")
            false
        }
    }

    /**
     * Renames ONLY the selected notebook's display name by its immutable [notebookId].
     * Persists a crash-safe recovery intent BEFORE committing `settings.json` (aborting if the
     * intent cannot be committed), updates local Primary files immediately, and defers slower
     * Shield and external backup updates to asynchronous/resume execution without altering histories.
     */
    @Synchronized
    fun renameNotebookWithResult(notebookId: String, newName: String): RenameNotebookResult {
        ensureInitialized()
        val trimmedNew = ExportSharingManager.stripNotebookPrefix(newName.trim()).trim()
        if (trimmedNew.isBlank()) {
            return RenameNotebookResult.InvalidName
        }
        if (isReservedPlaceholderName(trimmedNew)) {
            return RenameNotebookResult.ReservedPlaceholderName
        }

        val all = readAllPrimaryNotebooksOrNull()
            ?: return RenameNotebookResult.Failure("Primärordner ist nicht lesbar")
        val target = all.find { it.id == notebookId }
            ?: all.find { it.id.equals(notebookId, ignoreCase = true) }
            ?: return RenameNotebookResult.Failure("Notizbuch nicht gefunden")

        val hasConflict = all.any {
            it.id != target.id && it.name.trim().equals(trimmedNew, ignoreCase = true)
        }
        if (hasConflict) {
            return RenameNotebookResult.DuplicateNameConflict(trimmedNew)
        }

        val effectiveId = target.id
        val oldDisplayName = target.name
        val root = getRootDirectory()
        val targetFolder = File(root, effectiveId)
        if (!targetFolder.exists() || !targetFolder.isDirectory) {
            return RenameNotebookResult.Failure("Notizbuchordner existiert nicht")
        }

        val settingsFile = File(targetFolder, SETTINGS_FILE_NAME)
        val currentSettings = if (settingsFile.exists()) {
            runCatching {
                NotebookSettings.fromJson(settingsFile.readText(), fallbackName = oldDisplayName)
            }.getOrDefault(target.settings)
        } else {
            target.settings
        }

        val updatedSettings = currentSettings.copy(
            notebookId = effectiveId,
            notebookName = trimmedNew
        )

        // 1. Persist recovery intent BEFORE committing settings.json; abort if commit fails.
        val previousIntents = loadPendingRenameIntents()
        val priorForId = previousIntents[effectiveId]
        val registeredUris = backupManager?.getRegisteredFolderUris().orEmpty()
        val mergedPendingUris = ((priorForId?.pendingExternalFolderUris.orEmpty()) + registeredUris).distinct()
        val updatedIntents = previousIntents.toMutableMap()
        updatedIntents[effectiveId] = PendingNotebookRenameIntent(
            notebookId = effectiveId,
            oldDisplayName = priorForId?.oldDisplayName?.ifBlank { oldDisplayName } ?: oldDisplayName,
            newDisplayName = trimmedNew,
            pendingLocalNotebooks = true,
            pendingShield = true,
            pendingExternalFolderUris = mergedPendingUris,
            createdAt = System.currentTimeMillis()
        )
        if (!savePendingRenameIntentsCommit(updatedIntents)) {
            return RenameNotebookResult.Failure("Wiederherstellungsstatus konnte nicht gespeichert werden")
        }

        // 2. Commit authoritative Primary settings.json
        try {
            writeAtomic(settingsFile, updatedSettings.toJson())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to write updated settings.json on rename", e)
            savePendingRenameIntentsCommit(previousIntents)
            return RenameNotebookResult.Failure(e.localizedMessage ?: "Umbenennen fehlgeschlagen")
        }

        if (prefs.getString(PREF_ACTIVE_NOTEBOOK, null)?.trim() == effectiveId) {
            prefs.edit().putString(PREF_ACTIVE_NOTEBOOK_NAME, trimmedNew).commit()
        }

        // 3. Synchronously update local Notebooks/Notebook_<Name>.json with strict ID + history verification
        val localNotebooksSynced = syncNotebooksSubfolderOnRenameStrict(effectiveId, trimmedNew, updatedSettings)
        if (localNotebooksSynced) {
            val latestIntents = loadPendingRenameIntents()
            val curIntent = latestIntents[effectiveId]
            if (curIntent != null && curIntent.newDisplayName == trimmedNew) {
                val next = latestIntents.toMutableMap()
                if (!curIntent.pendingShield && curIntent.pendingExternalFolderUris.isEmpty()) {
                    next.remove(effectiveId)
                } else {
                    next[effectiveId] = curIntent.copy(pendingLocalNotebooks = false)
                }
                savePendingRenameIntentsCommit(next)
            }
        }

        // 4. Bump mutation epoch and update verified snapshot atomically
        invalidatePrimaryCaches(effectiveId)
        val refreshedAll = readAllPrimaryNotebooksOrNull()
        val refreshed = refreshedAll?.find { it.id == effectiveId }
            ?: target.copy(
                name = trimmedNew,
                lastModified = maxOf(target.lastModified, settingsFile.lastModified()),
                settings = updatedSettings
            )
        if (refreshedAll != null) {
            saveVerifiedPrimarySnapshotJson(refreshedAll, commitSync = true)
        }
        return RenameNotebookResult.Success(refreshed)
    }

    @Synchronized
    fun renameNotebook(notebookId: String, newName: String): Notebook? {
        return when (val result = renameNotebookWithResult(notebookId, newName)) {
            is RenameNotebookResult.Success -> result.notebook
            else -> getActiveNotebook()
        }
    }

    private fun loadDeletedPrimaryIds(): MutableSet<String> {
        val raw = prefs.getString(PREF_DELETED_PRIMARY_IDS, null) ?: return linkedSetOf()
        return try {
            val arr = JSONArray(raw)
            val out = linkedSetOf<String>()
            for (i in 0 until arr.length()) {
                val id = arr.optString(i).trim()
                if (id.isNotBlank()) out.add(id)
            }
            out
        } catch (_: Throwable) {
            linkedSetOf()
        }
    }

    private fun saveDeletedPrimaryIds(ids: Set<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        prefs.edit().putString(PREF_DELETED_PRIMARY_IDS, arr.toString()).commit()
    }

    @Synchronized
    fun markPrimaryNotebookDeleted(notebookId: String) {
        if (notebookId.isBlank()) return
        val ids = loadDeletedPrimaryIds()
        if (ids.add(notebookId)) {
            saveDeletedPrimaryIds(ids)
            invalidatePrimaryCaches(notebookId)
        }
    }

    @Synchronized
    fun clearDeletedPrimaryTombstone(notebookId: String) {
        if (notebookId.isBlank()) return
        val ids = loadDeletedPrimaryIds()
        if (ids.remove(notebookId)) {
            saveDeletedPrimaryIds(ids)
            invalidatePrimaryCaches(notebookId)
        }
    }

    fun isPrimaryNotebookTombstoned(notebookId: String): Boolean {
        if (notebookId.isBlank()) return false
        return notebookId in loadDeletedPrimaryIds()
    }

    fun isDefaultPrimaryStorageWritable(): Boolean {
        val notebooksDir = getNotebooksDirectory()
        if (notebooksDir.exists() && notebooksDir.isDirectory && notebooksDir.canWrite()) {
            return true
        }
        val rootDir = getRootDirectory()
        return rootDir.exists() && rootDir.isDirectory && rootDir.canWrite()
    }

    private fun notebooksFileMatchesNotebookId(
        file: File,
        notebookId: String
    ): Boolean {
        if (!file.exists() || !file.isFile) return false
        if (isCombinedShieldBackupFileName(file.name)) return false
        return try {
            val text = file.readText(Charsets.UTF_8).trim()
            val fileNbId = extractSingleLiveNotebookId(text)
            fileNbId.isNotBlank() && fileNbId == notebookId
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Deletes ONLY the target saved notebook's live files from the configured Primary folder
     * identified strictly by immutable [notebookId] (never display name).
     * Never deletes the Primary folder itself, the combined Shield backup, external backup copies,
     * or any other notebook. Keeps the notebook listed if access is missing or deletion fails.
     */
    @Synchronized
    fun deleteNotebookWithVerification(notebookId: String): DeleteNotebookResult {
        ensureInitialized()
        val bm = backupManager
        if (bm != null) {
            val permState = bm.getDeletionPermissionState()
            if (!permState.isGranted) {
                return DeleteNotebookResult.PermissionRequired(permState)
            }
        } else if (!isDefaultPrimaryStorageWritable()) {
            return DeleteNotebookResult.Failure("Primärspeicher ist nicht beschreibbar")
        }

        val root = getRootDirectory()
        val all = listAllNotebooks()
        val targetNb = all.find { it.id == notebookId }
            ?: all.find { it.id.equals(notebookId, ignoreCase = true) }
            ?: return DeleteNotebookResult.Failure("Notizbuch nicht gefunden")
        val effectiveId = targetNb.id
        val nbName = targetNb.name

        // 1. Delete matching live file(s) by immutable ID from any configured external Primary folder first
        if (bm != null) {
            when (val extResult = bm.deletePrimaryNotebookInExternalFolderWithStatus(effectiveId)) {
                is DeleteNotebookResult.Success -> Unit
                is DeleteNotebookResult.PermissionRequired -> return extResult
                is DeleteNotebookResult.Failure -> return extResult
            }
        }

        // 2. Delete matching live file(s) by immutable ID in default Primary Notebooks/ subfolder
        //    (strictly skipping Deklo_Shield_Backup.json and any multi-notebook files)
        try {
            val notebooksDir = getNotebooksDirectory()
            val nbFiles = notebooksDir.listFiles { f ->
                f.isFile &&
                    f.name.endsWith(".json", ignoreCase = true) &&
                    !f.name.startsWith(".") &&
                    !isCombinedShieldBackupFileName(f.name)
            } ?: emptyArray()
            val matchingFiles = nbFiles.filter { notebooksFileMatchesNotebookId(it, effectiveId) }
            if (matchingFiles.isNotEmpty() && !notebooksDir.canWrite()) {
                return DeleteNotebookResult.Failure("Primärordner ist nicht beschreibbar")
            }
            for (f in matchingFiles) {
                if (!f.delete() || f.exists()) {
                    return DeleteNotebookResult.Failure("Notizbuchdatei ${f.name} konnte nicht gelöscht werden")
                }
            }
        } catch (e: Throwable) {
            return DeleteNotebookResult.Failure(e.localizedMessage ?: "Löschfehler")
        }

        // 3. Delete the target notebook's internal state directory & verify physical removal
        val folder = File(root, effectiveId)
        if (folder.exists()) {
            val deletedDir = folder.deleteRecursively()
            if (!deletedDir || folder.exists()) {
                return DeleteNotebookResult.Failure("Primärordner konnte nicht gelöscht werden")
            }
        }

        // Record primary deletion tombstone so read-only Sync does not silently revive it
        markPrimaryNotebookDeleted(effectiveId)

        // Clear deletion tombstones, local mirror tag & any pending rename intent for this deleted notebook ID
        prefs.edit()
            .remove("$PREF_TOMBSTONES_PREFIX$effectiveId")
            .remove("$PREF_LOCAL_MIRROR_ROOT_KEY_PREFIX$effectiveId")
            .apply()
        val intents = loadPendingRenameIntents()
        if (intents.remove(effectiveId) != null) {
            savePendingRenameIntentsCommit(intents)
        }

        // Cancel pending backup debounce jobs ONLY — NEVER delete or rewrite Shield or external backups!
        bm?.onNotebookDeleted(effectiveId, nbName)

        // Select remaining saved notebook, or leave active selection empty (Deklo UI placeholder)
        invalidatePrimaryCaches(effectiveId)
        val remaining = listAllNotebooks()
        val currentActive = prefs.getString(PREF_ACTIVE_NOTEBOOK, null)
        if (remaining.isEmpty()) {
            prefs.edit()
                .remove(PREF_ACTIVE_NOTEBOOK)
                .remove(PREF_ACTIVE_NOTEBOOK_NAME)
                .commit()
            activeIdChanges.value = ""
        } else if (currentActive == null || currentActive.equals(effectiveId, ignoreCase = true) || !File(root, currentActive).exists()) {
            setActiveNotebookId(remaining.first().id)
        }
        saveVerifiedPrimarySnapshotJson(remaining, commitSync = true)

        return DeleteNotebookResult.Success
    }

    @Synchronized
    fun deleteNotebook(notebookId: String): Boolean {
        return deleteNotebookWithVerification(notebookId) is DeleteNotebookResult.Success
    }

    /**
     * Saves settings for the currently active notebook.
     */
    @Synchronized
    fun saveActiveSettings(settings: NotebookSettings): Boolean {
        return saveNotebookSettings(getActiveNotebookId(), settings)
    }

    @Synchronized
    fun loadNotebookSettings(notebookId: String): NotebookSettings {
        val cleanFallback = if (isInternalUuidNotebookId(notebookId)) {
            ""
        } else {
            ExportSharingManager.stripNotebookPrefix(notebookId).trim()
        }
        val folder = File(getRootDirectory(), notebookId)
        val file = File(folder, SETTINGS_FILE_NAME)
        if (!file.exists()) return NotebookSettings(notebookId = notebookId, notebookName = cleanFallback)
        return try {
            val parsed = NotebookSettings.fromJson(file.readText(), fallbackName = cleanFallback)
            val resolvedName = ExportSharingManager.stripNotebookPrefix(parsed.notebookName).trim()
                .takeUnless { it.isBlank() || (isInternalUuidNotebookId(notebookId) && it.equals(notebookId, ignoreCase = true)) }
                ?: cleanFallback
            parsed.copy(
                notebookId = parsed.notebookId.ifBlank { notebookId },
                notebookName = resolvedName
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error loading notebook settings for $notebookId", e)
            NotebookSettings(notebookId = notebookId, notebookName = cleanFallback)
        }
    }

    @Synchronized
    fun saveNotebookSettings(notebookId: String, settings: NotebookSettings): Boolean {
        if (notebookId.isBlank()) return false
        return try {
            val folder = File(getRootDirectory(), notebookId)
            if (!folder.exists() || !folder.isDirectory) return false
            val file = File(folder, SETTINGS_FILE_NAME)
            val existingStoredName = if (file.exists()) {
                runCatching {
                    ExportSharingManager.stripNotebookPrefix(
                        NotebookSettings.fromJson(file.readText(), fallbackName = "").notebookName
                    ).trim()
                }.getOrDefault("")
            } else ""
            val cleanName = ExportSharingManager.stripNotebookPrefix(settings.notebookName).trim()
                .takeUnless { it.isBlank() || isReservedPlaceholderName(it) || (isInternalUuidNotebookId(notebookId) && it.equals(notebookId, ignoreCase = true)) }
                ?: existingStoredName.takeUnless { it.isBlank() || isReservedPlaceholderName(it) || (isInternalUuidNotebookId(notebookId) && it.equals(notebookId, ignoreCase = true)) }
                ?: if (isInternalUuidNotebookId(notebookId)) "" else ExportSharingManager.stripNotebookPrefix(notebookId).trim()
            if (cleanName.isBlank() || isReservedPlaceholderName(cleanName)) return false
            val cleanSettings = settings.copy(notebookId = notebookId, notebookName = cleanName)
            writeAtomic(file, cleanSettings.toJson())
            syncNotebookFileToNotebooksSubfolder(notebookId)
            invalidatePrimaryCaches(notebookId)
            readAllPrimaryNotebooksOrNull()?.let { saveVerifiedPrimarySnapshotJson(it, commitSync = true) }
            backupManager?.scheduleBackup(notebookId)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error saving notebook settings", e)
            false
        }
    }

    /**
     * Normalized deduplication key for comparing history entries by word/sentence and grammatical type.
     */
    fun normalizeHistoryKey(word: String, type: String): String {
        return "${word.trim().lowercase()}_${type.trim().lowercase()}"
    }

    /**
     * Loads the per-notebook timestamped single-item deletion tombstones (`normalizedKey -> deletedAtMillis`).
     */
    @Synchronized
    fun loadDeletionTombstones(notebookId: String): Map<String, Long> {
        val raw = prefs.getString("$PREF_TOMBSTONES_PREFIX$notebookId", null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = LinkedHashMap<String, Long>(obj.length())
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val ts = obj.optLong(k, 0L)
                if (k.isNotBlank() && ts > 0L) {
                    map[k] = ts
                }
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    @Synchronized
    private fun saveDeletionTombstones(notebookId: String, map: Map<String, Long>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString("$PREF_TOMBSTONES_PREFIX$notebookId", obj.toString()).commit()
    }

    @Synchronized
    fun recordDeletionTombstone(notebookId: String, key: String, deletedAt: Long) {
        if (key.isBlank() || deletedAt <= 0L) return
        val current = loadDeletionTombstones(notebookId).toMutableMap()
        val existing = current[key] ?: 0L
        if (deletedAt > existing) {
            current[key] = deletedAt
            saveDeletionTombstones(notebookId, current)
        }
    }

    @Synchronized
    fun clearDeletionTombstone(notebookId: String, key: String) {
        if (key.isBlank()) return
        val current = loadDeletionTombstones(notebookId)
        if (key !in current) return
        val updated = current.toMutableMap()
        updated.remove(key)
        saveDeletionTombstones(notebookId, updated)
    }

    @Synchronized
    fun clearDeletionTombstones(notebookId: String, keys: Collection<String>) {
        if (keys.isEmpty()) return
        val current = loadDeletionTombstones(notebookId)
        if (current.isEmpty()) return
        val updated = current.toMutableMap()
        var changed = false
        for (k in keys) {
            if (updated.remove(k) != null) changed = true
        }
        if (changed) {
            saveDeletionTombstones(notebookId, updated)
        }
    }

    fun filterByTombstones(
        items: List<WordHistoryEntity>,
        tombstones: Map<String, Long>
    ): List<WordHistoryEntity> {
        if (tombstones.isEmpty() || items.isEmpty()) return items
        return items.filterNot { item ->
            val key = normalizeHistoryKey(item.word, item.type)
            val deletedAt = tombstones[key] ?: return@filterNot false
            item.timestamp <= deletedAt
        }
    }

    /**
     * Cumulatively merges `incomingItems` into `existingItems` without losing existing entries
     * and without creating duplicates. When matching keys exist, strictly newer timestamps win
     * so stale records never overwrite newer ones (unless [preferIncomingOnEqualTimestamp] is true
     * or the manual translation of [editedTranslationKey] was explicitly edited).
     */
    fun mergeItemsCumulatively(
        existingItems: List<WordHistoryEntity>,
        incomingItems: List<WordHistoryEntity>,
        editedTranslationKey: String? = null,
        preferIncomingOnEqualTimestamp: Boolean = false
    ): List<WordHistoryEntity> {
        val retained = existingItems.associateByTo(LinkedHashMap()) { normalizeHistoryKey(it.word, it.type) }
        val added = LinkedHashMap<String, WordHistoryEntity>()
        val usedIds = retained.values.mapTo(HashSet()) { it.id }
        var nextId = usedIds.maxOrNull() ?: 0L
        for (item in incomingItems) {
            if (item.word.isBlank() || item.word.trim().equals("null", ignoreCase = true)) continue
            val key = normalizeHistoryKey(item.word, item.type)
            val previous = retained[key] ?: added[key]
            if (previous == null) {
                val id = if (item.id > 0 && usedIds.add(item.id)) item.id else {
                    do { nextId++ } while (!usedIds.add(nextId))
                    nextId
                }
                added[key] = item.copy(id = id)
            } else {
                val incomingWins = if (preferIncomingOnEqualTimestamp) {
                    item.timestamp >= previous.timestamp
                } else {
                    item.timestamp > previous.timestamp
                }
                val base = if (incomingWins) item else previous
                val other = if (incomingWins) previous else item
                val resolvedManual = when {
                    key == editedTranslationKey -> item.manualTranslation
                    incomingWins -> item.manualTranslation.ifBlank { previous.manualTranslation }
                    else -> previous.manualTranslation.ifBlank { item.manualTranslation }
                }
                val updated = base.copy(
                    id = previous.id,
                    timestamp = base.timestamp,
                    data = base.data.ifBlank { other.data },
                    rawJsonResult = base.rawJsonResult.ifBlank { other.rawJsonResult },
                    meaningEnglish = base.meaningEnglish.ifBlank { other.meaningEnglish },
                    translationLanguage = base.translationLanguage.ifBlank { other.translationLanguage },
                    manualTranslation = resolvedManual,
                    gender = base.gender.ifBlank { other.gender },
                    genderArticle = base.genderArticle.ifBlank { other.genderArticle }
                )
                if (key in retained) retained[key] = updated else added[key] = updated
            }
        }
        return added.values + retained.values
    }

    @Synchronized
    internal fun currentNotebookHistory(id: String): List<WordHistoryEntity> = loadNotebookHistory(id)

    /**
     * Reconciles a notebook's live history across local storage, designated external primary storage,
     * and optional live in-memory/Room items for the active notebook using newest-wins resolution
     * minus active single-item deletion tombstones. Preserves intentional Clear All empty state.
     */
    @Synchronized
    fun reconcileNotebookPrimaryHistory(
        notebookId: String,
        liveRoomItems: List<WordHistoryEntity>? = null
    ): List<WordHistoryEntity> {
        val tombstones = loadDeletionTombstones(notebookId)
        val localItems = filterByTombstones(loadNotebookHistoryLocalOnly(notebookId), tombstones)
        val externalPrimary = backupManager?.loadHistoryFromPrimaryIfReachable(notebookId)
            ?.let { filterByTombstones(it, tombstones) }
        val roomFiltered = if (notebookId == getActiveNotebookId() && liveRoomItems != null) {
            filterByTombstones(liveRoomItems, tombstones)
        } else {
            null
        }

        // Preserve intentional Clear All state when local & external primary are both empty and Room has nothing newer.
        if (localItems.isEmpty() && (externalPrimary == null || externalPrimary.isEmpty()) &&
            (roomFiltered == null || roomFiltered.isEmpty())
        ) {
            return emptyList()
        }

        var reconciled = localItems
        if (!externalPrimary.isNullOrEmpty()) {
            reconciled = mergeItemsCumulatively(reconciled, externalPrimary)
        }
        if (!roomFiltered.isNullOrEmpty()) {
            reconciled = mergeItemsCumulatively(reconciled, roomFiltered)
        }
        return reconciled
    }

    internal fun mergeImportedHistory(entries: List<WordHistoryEntity>): List<WordHistoryEntity> =
        mergeItemsCumulatively(emptyList(), entries.sortedBy { it.timestamp })
            .sortedByDescending { it.timestamp }

    private fun writeAtomic(file: File, content: String) {
        val atomicFile = android.util.AtomicFile(file)
        val stream = atomicFile.startWrite()
        try {
            stream.write(content.toByteArray(Charsets.UTF_8))
            atomicFile.finishWrite(stream)
        } catch (e: Exception) {
            atomicFile.failWrite(stream)
            throw e
        }
    }

    /**
     * Resolves the display name of a notebook by ID without triggering full recursive initialization.
     */
    private fun resolveCleanNotebookDisplayName(notebookId: String): String {
        val folder = File(getRootDirectory(), notebookId)
        val settingsFile = File(folder, SETTINGS_FILE_NAME)
        val rawName = if (settingsFile.exists()) {
            try {
                NotebookSettings.fromJson(settingsFile.readText(), fallbackName = "").notebookName
            } catch (_: Throwable) {
                ""
            }
        } else {
            ""
        }
        val clean = ExportSharingManager.stripNotebookPrefix(rawName).trim()
        if (clean.isNotBlank() && !(isInternalUuidNotebookId(notebookId) && clean.equals(notebookId, ignoreCase = true))) {
            return clean
        }
        return if (isInternalUuidNotebookId(notebookId)) ""
        else ExportSharingManager.stripNotebookPrefix(notebookId).trim()
    }

    private data class ShieldDiskDescriptor(
        val dedupKey: String,
        val fileName: String,
        val lastModified: Long,
        val fileSize: Long,
        val sourceLabel: String = "Primary",
        val sourceFolderUri: String? = null,
        val readTextLazy: () -> String?
    )

    private data class ShieldDiskRecord(
        val fileName: String,
        val lastModified: Long,
        val rawText: String,
        val sourceLabel: String = "Primary",
        val sourceFolderUri: String? = null,
        val fileSize: Long = 0L
    )

    private fun collectShieldFileDescriptorsReadOnly(): List<ShieldDiskDescriptor> {
        val descriptors = mutableListOf<ShieldDiskDescriptor>()
        val seenKeys = HashSet<String>()

        fun addDescriptor(
            fileName: String,
            lastModified: Long,
            fileSize: Long,
            sourceLabel: String,
            sourceFolderUri: String?,
            readTextLazy: () -> String?
        ) {
            val dedupKey = "${sourceFolderUri ?: "local"}::${fileName.lowercase(Locale.ROOT)}"
            if (seenKeys.add(dedupKey)) {
                descriptors.add(
                    ShieldDiskDescriptor(
                        dedupKey = dedupKey,
                        fileName = fileName,
                        lastModified = lastModified,
                        fileSize = fileSize,
                        sourceLabel = sourceLabel,
                        sourceFolderUri = sourceFolderUri,
                        readTextLazy = readTextLazy
                    )
                )
            }
        }

        // 1. Combined Shield backup file(s) from configured external folders (Primary & Backup)
        backupManager?.listCombinedShieldDescriptorsFromRegisteredFolders()?.forEach { rec ->
            addDescriptor(
                fileName = rec.fileName,
                lastModified = rec.lastModified,
                fileSize = rec.fileSize,
                sourceLabel = rec.sourceLabel,
                sourceFolderUri = rec.sourceFolderUri,
                readTextLazy = rec.readTextLazy
            )
        }

        // 2. Combined Shield backup file inside default Primary directory (Notebooks/ or Deklination/)
        val defaultPrimaryDirs = listOfNotNull(
            runCatching { File(getBaseDeklinationDirectory(), NOTEBOOKS_SUBFOLDER) }.getOrNull(),
            runCatching { getBaseDeklinationDirectory() }.getOrNull()
        ).distinctBy { it.absolutePath }
        for (dir in defaultPrimaryDirs) {
            if (!dir.exists() || !dir.isDirectory || !dir.canRead()) continue
            val combinedFile = File(dir, COMBINED_SHIELD_FILE_NAME)
            if (combinedFile.exists() && combinedFile.isFile) {
                addDescriptor(
                    fileName = combinedFile.name,
                    lastModified = combinedFile.lastModified(),
                    fileSize = combinedFile.length(),
                    sourceLabel = "Primary/${dir.name}",
                    sourceFolderUri = null,
                    readTextLazy = { runCatching { combinedFile.readText(Charsets.UTF_8) }.getOrNull() }
                )
            }
        }

        // 3. Read-only compatibility scan of any pre-existing legacy Deklo_Shield_Backups/ (NEVER calls mkdirs)
        val treeUri = getShieldTreeUri()
        if (treeUri != null) {
            val docDir = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
            if (docDir != null && docDir.exists() && docDir.isDirectory && docDir.canRead()) {
                val childrenMeta = backupManager?.listSafChildrenMeta(treeUri, docDir)
                    ?: runCatching { docDir.listFiles() }.getOrDefault(emptyArray()).mapNotNull { doc ->
                        val n = doc.name ?: return@mapNotNull null
                        NotebookBackupManager.SafChildMeta(
                            documentId = "",
                            uri = doc.uri,
                            name = n,
                            isDirectory = doc.isDirectory,
                            lastModified = doc.lastModified(),
                            fileSize = doc.length()
                        )
                    }
                for (child in childrenMeta) {
                    val name = child.name
                    if (child.isDirectory || !name.endsWith(".json", ignoreCase = true) || name.startsWith(".")) continue
                    val docUri = child.uri
                    addDescriptor(
                        fileName = name,
                        lastModified = child.lastModified,
                        fileSize = child.fileSize,
                        sourceLabel = "Documents/$SHIELD_BACKUPS_DIR_NAME",
                        sourceFolderUri = treeUri.toString(),
                        readTextLazy = {
                            runCatching {
                                context.contentResolver.openInputStream(docUri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            }.getOrNull()
                        }
                    )
                }
            }
        }

        val shieldDir = getPublicShieldDirectoryFile()
        if (shieldDir.exists() && shieldDir.isDirectory && shieldDir.canRead()) {
            val files = runCatching {
                shieldDir.listFiles { f ->
                    f.isFile && f.name.endsWith(".json", ignoreCase = true) && !f.name.startsWith(".")
                } ?: emptyArray()
            }.getOrDefault(emptyArray())
            for (file in files) {
                addDescriptor(
                    fileName = file.name,
                    lastModified = file.lastModified(),
                    fileSize = file.length(),
                    sourceLabel = "Documents/$SHIELD_BACKUPS_DIR_NAME",
                    sourceFolderUri = null,
                    readTextLazy = { runCatching { file.readText(Charsets.UTF_8) }.getOrNull() }
                )
            }
        }

        return descriptors
    }

    private fun readShieldRecordsFromDiskReadOnly(): List<ShieldDiskRecord> {
        val records = mutableListOf<ShieldDiskRecord>()
        for (desc in collectShieldFileDescriptorsReadOnly()) {
            val raw = desc.readTextLazy()?.trim().orEmpty()
            if (raw.isEmpty()) continue
            records.add(
                ShieldDiskRecord(
                    fileName = desc.fileName,
                    lastModified = desc.lastModified,
                    rawText = raw,
                    sourceLabel = desc.sourceLabel,
                    sourceFolderUri = desc.sourceFolderUri,
                    fileSize = desc.fileSize
                )
            )
        }
        return records
    }

    private fun extractNotebookIdFromRawJson(text: String): String = extractSingleLiveNotebookId(text)

    private fun findShieldWordsForNotebook(notebookId: String): List<WordHistoryEntity>? {
        if (notebookId.isBlank()) return null
        val records = readShieldRecordsFromDiskReadOnly()
        // Prefer combined Shield backup records first, then legacy per-notebook Shield records
        for (rec in records) {
            if (isCombinedShieldBackupJson(rec.rawText)) {
                val match = extractSingleNotebookSnapshotFromRaw(
                    rawText = rec.rawText,
                    fallbackFileName = rec.fileName,
                    notebookId = notebookId,
                    displayName = ""
                )
                if (match != null) return match.first
            }
        }
        for (rec in records) {
            if (!isCombinedShieldBackupJson(rec.rawText) && extractSingleLiveNotebookId(rec.rawText) == notebookId) {
                return parseBackupSnapshotContent(rec.rawText, rec.fileName).first
            }
        }
        val suffixMatch = "__${ExportSharingManager.sanitizeFileName(notebookId, defaultName = "id")}.json"
        val legacy = records.firstOrNull { !isCombinedShieldBackupJson(it.rawText) && it.fileName.endsWith(suffixMatch, ignoreCase = true) }
        return legacy?.let { parseBackupSnapshotContent(it.rawText, it.fileName).first }
    }

    fun hasSystemBackupForNotebook(notebookId: String): Boolean {
        if (notebookId.isBlank()) return false
        return findShieldWordsForNotebook(notebookId) != null
    }

    /**
     * Builds ONE combined Shield JSON string containing every saved notebook in Primary Notebooks
     * (active, inactive, and real 0-word notebooks), preserving each notebook as an independent
     * record with its stable ID, display name, settings, and entries. Never includes the unsaved
     * Deklo placeholder or backup-only notebooks. Returns null when zero saved notebooks exist.
     */
    @Synchronized
    fun buildCombinedShieldBackupJsonString(
        activeLiveRoomItems: List<WordHistoryEntity>? = null
    ): String? {
        val all = listAllNotebooks()
        if (all.isEmpty()) return null

        val notebooksArray = JSONArray()
        for (nb in all) {
            val cleanName = ExportSharingManager.stripNotebookPrefix(nb.name).ifBlank { nb.name }
            val items = reconcileNotebookPrimaryHistory(nb.id, activeLiveRoomItems)
            val settings = loadNotebookSettings(nb.id).copy(notebookId = nb.id, notebookName = cleanName)
            val serializedWords = serializeHistoryToJson(items)
            val entryObj = JSONObject().apply {
                put("notebook_id", nb.id)
                put("notebook_name", cleanName)
                put("notebookName", cleanName)
                put("last_modified", nb.lastModified)
                put("settings", settings.toExportSettingsJson())
                put("words", serializedWords)
                put("history", serializedWords)
            }
            notebooksArray.put(entryObj)
        }

        val rootObj = JSONObject().apply {
            put("version", 2)
            put("type", COMBINED_SHIELD_BACKUP_TYPE)
            put("is_shield_combined_backup", true)
            put("exported_at", System.currentTimeMillis())
            put("notebooks", notebooksArray)
        }
        return rootObj.toString(2)
    }

    fun writeCombinedShieldJsonSafelyToLocalFile(targetFile: File, jsonContent: String): Boolean {
        if (!isCombinedShieldBackupJson(jsonContent)) return false
        val parent = targetFile.parentFile ?: return false
        if (!isDirWritableAndReadable(parent)) return false
        return try {
            writeAtomic(targetFile, jsonContent)
            if (!targetFile.exists() || targetFile.length() <= 0L) return false
            val readBack = targetFile.readText(Charsets.UTF_8)
            val ok = isCombinedShieldBackupJson(readBack)
            if (ok) {
                shieldParsedCache.clear()
            }
            ok
        } catch (e: Throwable) {
            Log.w(TAG, "Combined Shield safe write failed at ${targetFile.absolutePath}: ${e.message}")
            false
        }
    }

    fun writeCombinedShieldToConfiguredPrimaryOnly(
        activeLiveRoomItems: List<WordHistoryEntity>? = null
    ): Boolean {
        val jsonContent = buildCombinedShieldBackupJsonString(activeLiveRoomItems) ?: return false
        val bm = backupManager
        val ok = synchronized(shieldLock) {
            if (bm != null && bm.hasExternalPrimaryFolder()) {
                bm.writeCombinedShieldToExternalPrimaryOnly(jsonContent)
            } else {
                val targetFile = File(getNotebooksDirectory(), COMBINED_SHIELD_FILE_NAME)
                writeCombinedShieldJsonSafelyToLocalFile(targetFile, jsonContent)
            }
        }
        if (ok) {
            shieldParsedCache.clear()
        }
        return ok
    }

    /**
     * Patches display-name metadata (`notebook_name`, `notebookName`, `settings.notebookName`)
     * inside an existing combined Shield JSON strictly by immutable `notebook_id`, leaving every
     * record's existing `words` and `history` arrays completely untouched. Returns `null` when
     * no matching item requires any metadata update.
     */
    private fun patchCombinedShieldJsonMetadata(
        rawText: String,
        targetNamesById: Map<String, String>
    ): String? {
        if (targetNamesById.isEmpty() || !isCombinedShieldBackupJson(rawText)) return null
        val root = runCatching { JSONObject(rawText) }.getOrNull() ?: return null
        val notebooksArr = root.optJSONArray("notebooks") ?: return null
        var anyModified = false

        for (i in 0 until notebooksArr.length()) {
            val itemObj = notebooksArr.optJSONObject(i) ?: continue
            val settingsObj = itemObj.optJSONObject("settings")
            val itemId = itemObj.optString("notebook_id", itemObj.optString("notebookId", "")).ifBlank {
                settingsObj?.optString("notebookId", "").orEmpty()
            }.trim()
            if (itemId.isBlank()) continue
            val desiredName = targetNamesById[itemId]?.let {
                ExportSharingManager.stripNotebookPrefix(it).trim()
            }?.takeIf { it.isNotBlank() } ?: continue

            val cur1 = itemObj.optString("notebook_name", "").trim()
            val cur2 = itemObj.optString("notebookName", "").trim()
            val curSettingsName = settingsObj?.optString("notebookName", "")?.trim().orEmpty()
            val curSettingsId = settingsObj?.optString("notebookId", "")?.trim().orEmpty()
            val topId = itemObj.optString("notebook_id", "").trim()

            val needsUpdate = cur1 != desiredName ||
                cur2 != desiredName ||
                topId != itemId ||
                (settingsObj != null && (curSettingsName != desiredName || curSettingsId != itemId))

            if (needsUpdate) {
                itemObj.put("notebook_id", itemId)
                itemObj.put("notebook_name", desiredName)
                itemObj.put("notebookName", desiredName)
                if (settingsObj != null) {
                    settingsObj.put("notebookId", itemId)
                    settingsObj.put("notebookName", desiredName)
                }
                anyModified = true
            }
        }
        if (!anyModified) return null
        root.put("exported_at", System.currentTimeMillis())
        return root.toString(2)
    }

    /**
     * Builds an updated copy of a single-notebook Shield JSON updating ONLY display-name metadata,
     * leaving `words` and `history` arrays completely verbatim.
     */
    private fun patchSingleShieldJsonMetadata(
        rawText: String,
        notebookId: String,
        desiredName: String
    ): Pair<String, List<WordHistoryEntity>>? {
        val root = runCatching { JSONObject(rawText) }.getOrNull() ?: return null
        if (extractSingleLiveNotebookId(rawText) != notebookId) return null
        val words = parseJsonHistoryFromNotebookRaw(rawText) ?: return null
        root.put("notebook_id", notebookId)
        root.put("notebook_name", desiredName)
        root.put("notebookName", desiredName)
        val settingsObj = root.optJSONObject("settings")
        if (settingsObj != null) {
            settingsObj.put("notebookId", notebookId)
            settingsObj.put("notebookName", desiredName)
        }
        return root.toString(2) to words
    }

    private fun buildSingleLegacyShieldTargetFileName(oldFileName: String, notebookId: String, desiredName: String): String {
        val baseStem = ExportSharingManager.buildNotebookFileName(desiredName, defaultName = "Notizbuch")
            .removeSuffix(".json")
            .removeSuffix(".JSON")
        return if (oldFileName.contains("__")) {
            "${baseStem}__${sanitizeFileName(notebookId)}.json"
        } else {
            "$baseStem.json"
        }
    }

    private fun isCachedShieldUpToDate(
        dedupKey: String,
        fileName: String,
        lastModified: Long,
        fileSize: Long,
        targetNamesById: Map<String, String>
    ): Boolean {
        if (lastModified <= 0L || fileSize <= 0L) return false
        val cached = shieldParsedCache[dedupKey] ?: return false
        if (cached.lastModified != lastModified || cached.fileSize != fileSize) return false
        for (entry in cached.entries) {
            val desired = targetNamesById[entry.effectiveId]?.let {
                ExportSharingManager.stripNotebookPrefix(it).trim()
            }?.takeIf { it.isNotBlank() } ?: continue
            if (!entry.allNamesAligned || entry.displayName != desired) return false
            if (!entry.isCombinedItem) {
                val targetName = buildSingleLegacyShieldTargetFileName(fileName, entry.effectiveId, desired)
                if (!targetName.equals(fileName, ignoreCase = true)) return false
            }
        }
        return true
    }

    /**
     * Updates Shield backup metadata in-place across all reachable Shield locations strictly by
     * immutable `notebook_id` without fabricating new backups or touching/merging Shield words.
     * Enforces strict ID + read-back identical history verification before removing any old file.
     * Returns `true` only if all reachable/configured Shield targets succeeded cleanly.
     */
    fun renameNotebookMetadataInShieldMapInPlace(targetNamesById: Map<String, String>): Boolean =
        renameNotebookMetadataInShieldMapInPlaceInternal(targetNamesById).first

    private fun renameNotebookMetadataInShieldMapInPlaceInternal(
        targetNamesById: Map<String, String>
    ): Pair<Boolean, Boolean> = synchronized(shieldLock) {
        if (targetNamesById.isEmpty()) return true to false
        var allSucceeded = true
        var anyModified = false

        // 1. Local Primary combined Shield file(s) if already present on disk
        val localPrimaryDirs = listOfNotNull(
            runCatching { File(getBaseDeklinationDirectory(), NOTEBOOKS_SUBFOLDER) }.getOrNull(),
            runCatching { getBaseDeklinationDirectory() }.getOrNull()
        ).distinctBy { it.absolutePath }
        for (dir in localPrimaryDirs) {
            val combinedFile = File(dir, COMBINED_SHIELD_FILE_NAME)
            if (!combinedFile.exists() || !combinedFile.isFile) continue
            val raw = runCatching { combinedFile.readText(Charsets.UTF_8) }.getOrNull()
            if (raw.isNullOrBlank()) continue
            val patched = patchCombinedShieldJsonMetadata(raw, targetNamesById) ?: continue
            if (writeCombinedShieldJsonSafelyToLocalFile(combinedFile, patched)) {
                anyModified = true
            } else {
                allSucceeded = false
            }
        }

        // 2. Registered external Primary/Backup folders containing Deklo_Shield_Backup.json
        val bm = backupManager
        if (bm != null) {
            val folders = bm.readFoldersSnapshotPublic()
            for (folder in folders) {
                if (!bm.isFolderReachableReadOnly(folder, requireWrite = true)) {
                    allSucceeded = false
                    continue
                }
                if (folder.uri.scheme == "file") {
                    val root = runCatching { File(folder.uri.path ?: "") }.getOrNull()
                    if (root == null || !root.exists()) continue
                    val sub = File(root, NOTEBOOKS_SUBFOLDER)
                    for (candidate in listOf(File(root, COMBINED_SHIELD_FILE_NAME), File(sub, COMBINED_SHIELD_FILE_NAME))) {
                        if (!candidate.exists() || !candidate.isFile) continue
                        val raw = runCatching { candidate.readText(Charsets.UTF_8) }.getOrNull() ?: continue
                        val patched = patchCombinedShieldJsonMetadata(raw, targetNamesById) ?: continue
                        if (writeCombinedShieldJsonSafelyToLocalFile(candidate, patched)) {
                            anyModified = true
                        } else {
                            allSucceeded = false
                        }
                    }
                } else {
                    val docDir = bm.getDocumentDirReadOnly(context, folder.uri)
                    if (docDir == null || !docDir.exists() || !docDir.canWrite()) {
                        allSucceeded = false
                        continue
                    }
                    val rootChildren = bm.listSafChildrenMeta(folder.uri, docDir)
                    val rootTarget = rootChildren.firstOrNull {
                        !it.isDirectory && it.name == COMBINED_SHIELD_FILE_NAME
                    }
                    val subMeta = rootChildren.firstOrNull {
                        it.isDirectory && it.name == NOTEBOOKS_SUBFOLDER
                    }
                    val subTarget = if (subMeta != null) {
                        bm.listSafChildrenMeta(folder.uri, subMeta.uri, subMeta.documentId) {
                            docDir.findFile(NOTEBOOKS_SUBFOLDER)
                        }.firstOrNull { !it.isDirectory && it.name == COMBINED_SHIELD_FILE_NAME }
                    } else null

                    val dedupKey = "${folder.uriString}::${COMBINED_SHIELD_FILE_NAME.lowercase(Locale.ROOT)}"
                    val candidates = buildList {
                        if (rootTarget != null) add(false to rootTarget)
                        if (subTarget != null) add(true to subTarget)
                    }
                    for ((inSub, targetMeta) in candidates) {
                        if (!inSub && isCachedShieldUpToDate(dedupKey, targetMeta.name, targetMeta.lastModified, targetMeta.fileSize, targetNamesById)) {
                            continue
                        }
                        if (inSub && rootTarget == null && isCachedShieldUpToDate(dedupKey, targetMeta.name, targetMeta.lastModified, targetMeta.fileSize, targetNamesById)) {
                            continue
                        }
                        val raw = runCatching {
                            context.contentResolver.openInputStream(targetMeta.uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        }.getOrNull() ?: continue
                        val patched = patchCombinedShieldJsonMetadata(raw, targetNamesById) ?: continue
                        val container = if (inSub) docDir.findFile(NOTEBOOKS_SUBFOLDER) else docDir
                        val targetDoc = container?.findFile(COMBINED_SHIELD_FILE_NAME)
                        if (container == null || targetDoc == null || !targetDoc.isFile) {
                            allSucceeded = false
                            continue
                        }
                        val ok = bm.writeCombinedShieldJsonSafelyToDocumentFile(targetDoc, container, patched)
                        if (ok) {
                            anyModified = true
                        } else {
                            allSucceeded = false
                        }
                    }
                }
            }
        }

        // 3. Pre-existing legacy Shield directory (Documents/Deklo_Shield_Backups/) - never calls mkdirs
        val treeUri = getShieldTreeUri()
        if (treeUri != null) {
            val docDir = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
            if (docDir != null && docDir.exists() && docDir.isDirectory) {
                val childrenMeta = bm?.listSafChildrenMeta(treeUri, docDir)
                    ?: runCatching { docDir.listFiles() }.getOrDefault(emptyArray()).mapNotNull { doc ->
                        val n = doc.name ?: return@mapNotNull null
                        NotebookBackupManager.SafChildMeta(
                            documentId = "",
                            uri = doc.uri,
                            name = n,
                            isDirectory = doc.isDirectory,
                            lastModified = doc.lastModified(),
                            fileSize = doc.length()
                        )
                    }
                for (child in childrenMeta) {
                    val oldName = child.name
                    if (child.isDirectory || !oldName.endsWith(".json", ignoreCase = true) || oldName.startsWith(".")) continue
                    val dedupKey = "${treeUri}::${oldName.lowercase(Locale.ROOT)}"
                    if (isCachedShieldUpToDate(dedupKey, oldName, child.lastModified, child.fileSize, targetNamesById)) {
                        continue
                    }
                    val raw = runCatching {
                        context.contentResolver.openInputStream(child.uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull().orEmpty().trim()
                    if (raw.isEmpty()) continue
                    if (isCombinedShieldBackupJson(raw)) {
                        val patched = patchCombinedShieldJsonMetadata(raw, targetNamesById) ?: continue
                        val doc = docDir.findFile(oldName)
                        if (doc != null && bm?.writeCombinedShieldJsonSafelyToDocumentFile(doc, docDir, patched) == true) {
                            anyModified = true
                        } else {
                            allSucceeded = false
                        }
                    } else {
                        val nbId = extractSingleLiveNotebookId(raw)
                        val desiredName = targetNamesById[nbId]?.trim()?.takeIf { it.isNotBlank() } ?: continue
                        val (patchedJson, sourceWords) = patchSingleShieldJsonMetadata(raw, nbId, desiredName) ?: continue
                        val targetName = buildSingleLegacyShieldTargetFileName(oldName, nbId, desiredName)
                        val oldParsedWords = parseJsonHistoryFromNotebookRaw(raw) ?: continue
                        val sameFile = targetName.equals(oldName, ignoreCase = true)
                        if (sameFile) {
                            val needsNamePatch = JSONObject(raw).let { r ->
                                r.optString("notebook_name") != desiredName ||
                                    r.optString("notebookName") != desiredName ||
                                    (r.optJSONObject("settings")?.optString("notebookName") ?: desiredName) != desiredName
                            }
                            if (!needsNamePatch) continue
                            val wrote = runCatching {
                                context.contentResolver.openOutputStream(child.uri, "wt")?.use { out ->
                                    out.write(patchedJson.toByteArray(Charsets.UTF_8))
                                    out.flush()
                                    true
                                } ?: false
                            }.getOrDefault(false)
                            val verified = wrote && runCatching {
                                val rb = context.contentResolver.openInputStream(child.uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                                val rbWords = parseJsonHistoryFromNotebookRaw(rb)
                                extractSingleLiveNotebookId(rb) == nbId && rbWords != null && areHistoriesIdentical(sourceWords, rbWords)
                            }.getOrDefault(false)
                            if (!verified) {
                                // Restore original text cleanly if verification failed
                                runCatching {
                                    context.contentResolver.openOutputStream(child.uri, "wt")?.use { it.write(raw.toByteArray(Charsets.UTF_8)) }
                                }
                                allSucceeded = false
                            } else {
                                anyModified = true
                            }
                        } else {
                            val existingDest = docDir.findFile(targetName)
                            if (existingDest != null && existingDest.exists()) {
                                val destRaw = runCatching {
                                    context.contentResolver.openInputStream(existingDest.uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                                }.getOrNull().orEmpty()
                                val destId = extractSingleLiveNotebookId(destRaw)
                                val destWords = parseJsonHistoryFromNotebookRaw(destRaw)
                                // Leave BOTH untouched unless verified identical ID and identical history
                                if (destId != nbId || destWords == null || !areHistoriesIdentical(sourceWords, destWords)) {
                                    allSucceeded = false
                                    continue
                                }
                                // Identical ID + identical history already verified at destination; verify name update
                                val wrote = runCatching {
                                    context.contentResolver.openOutputStream(existingDest.uri, "wt")?.use { out ->
                                        out.write(patchedJson.toByteArray(Charsets.UTF_8))
                                        out.flush()
                                        true
                                    } ?: false
                                }.getOrDefault(false)
                                val rbOk = wrote && runCatching {
                                    val rb = context.contentResolver.openInputStream(existingDest.uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                                    val rbWords = parseJsonHistoryFromNotebookRaw(rb)
                                    extractSingleLiveNotebookId(rb) == nbId && rbWords != null && areHistoriesIdentical(oldParsedWords, rbWords)
                                }.getOrDefault(false)
                                if (rbOk) {
                                    runCatching { DocumentFile.fromSingleUri(context, child.uri)?.delete() }
                                    anyModified = true
                                } else {
                                    allSucceeded = false
                                }
                            } else {
                                val newDoc = docDir.createFile("application/json", targetName)
                                val wrote = newDoc != null && runCatching {
                                    context.contentResolver.openOutputStream(newDoc.uri, "wt")?.use { out ->
                                        out.write(patchedJson.toByteArray(Charsets.UTF_8))
                                        out.flush()
                                        true
                                    } ?: false
                                }.getOrDefault(false)
                                val rbOk = wrote && runCatching {
                                    val rb = context.contentResolver.openInputStream(newDoc!!.uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                                    val rbWords = parseJsonHistoryFromNotebookRaw(rb)
                                    extractSingleLiveNotebookId(rb) == nbId && rbWords != null && areHistoriesIdentical(oldParsedWords, rbWords)
                                }.getOrDefault(false)
                                if (rbOk) {
                                    runCatching { DocumentFile.fromSingleUri(context, child.uri)?.delete() }
                                    anyModified = true
                                } else {
                                    runCatching { newDoc?.delete() }
                                    allSucceeded = false
                                }
                            }
                        }
                    }
                }
            }
        }

        val shieldDir = getPublicShieldDirectoryFile()
        if (shieldDir.exists() && shieldDir.isDirectory && shieldDir.canRead()) {
            val files = runCatching {
                shieldDir.listFiles { f -> f.isFile && f.name.endsWith(".json", ignoreCase = true) && !f.name.startsWith(".") } ?: emptyArray()
            }.getOrDefault(emptyArray())
            for (file in files) {
                val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull().orEmpty().trim()
                if (raw.isEmpty()) continue
                if (isCombinedShieldBackupJson(raw)) {
                    val patched = patchCombinedShieldJsonMetadata(raw, targetNamesById) ?: continue
                    if (writeCombinedShieldJsonSafelyToLocalFile(file, patched)) {
                        anyModified = true
                    } else {
                        allSucceeded = false
                    }
                } else {
                    val nbId = extractSingleLiveNotebookId(raw)
                    val desiredName = targetNamesById[nbId]?.trim()?.takeIf { it.isNotBlank() } ?: continue
                    val (patchedJson, sourceWords) = patchSingleShieldJsonMetadata(raw, nbId, desiredName) ?: continue
                    val targetName = buildSingleLegacyShieldTargetFileName(file.name, nbId, desiredName)
                    val targetFile = File(shieldDir, targetName)
                    val sameFile = targetFile.name.equals(file.name, ignoreCase = true)
                    if (sameFile) {
                        val needsNamePatch = JSONObject(raw).let { r ->
                            r.optString("notebook_name") != desiredName ||
                                r.optString("notebookName") != desiredName ||
                                (r.optJSONObject("settings")?.optString("notebookName") ?: desiredName) != desiredName
                        }
                        if (!needsNamePatch) continue
                        runCatching { writeAtomic(file, patchedJson) }
                        val rb = runCatching { file.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
                        val rbWords = parseJsonHistoryFromNotebookRaw(rb)
                        if (extractSingleLiveNotebookId(rb) == nbId && rbWords != null && areHistoriesIdentical(sourceWords, rbWords)) {
                            anyModified = true
                        } else {
                            runCatching { writeAtomic(file, raw) }
                            allSucceeded = false
                        }
                    } else {
                        if (targetFile.exists()) {
                            val destRaw = runCatching { targetFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
                            val destId = extractSingleLiveNotebookId(destRaw)
                            val destWords = parseJsonHistoryFromNotebookRaw(destRaw)
                            if (destId != nbId || destWords == null || !areHistoriesIdentical(sourceWords, destWords)) {
                                // Instruction #4: leave BOTH untouched when ID missing/different or histories differ
                                allSucceeded = false
                                continue
                            }
                        }
                        runCatching { writeAtomic(targetFile, patchedJson) }
                        val rb = runCatching { targetFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
                        val rbWords = parseJsonHistoryFromNotebookRaw(rb)
                        if (extractSingleLiveNotebookId(rb) == nbId && rbWords != null && areHistoriesIdentical(sourceWords, rbWords)) {
                            runCatching { file.delete() }
                            anyModified = true
                        } else {
                            allSucceeded = false
                        }
                    }
                }
            }
        }

        if (anyModified) {
            shieldParsedCache.clear()
        }
        allSucceeded to anyModified
    }

    fun renameNotebookMetadataInShieldInPlace(notebookId: String, newName: String): Boolean {
        if (notebookId.isBlank() || newName.isBlank()) return true
        return renameNotebookMetadataInShieldMapInPlace(mapOf(notebookId to newName))
    }

    /**
     * Resumes any crash-interrupted notebook renames (and optionally repairs stateless `notebook_id` metadata
     * drifts in `Notebooks/`, Shield, and reachable registered folders) strictly off the UI thread.
     * Never merges or alters words, and never reverts Primary's committed `settings.json`.
     * Returns `true` if any file or backup metadata was modified.
     */
    fun resumePendingNotebookRenames(
        backupManager: NotebookBackupManager? = this.backupManager,
        includeFullStatelessDriftScan: Boolean = true
    ): Boolean {
        val (primaryNotebooks, initialIntents) = synchronized(this) {
            val primary = readAllPrimaryNotebooksOrNull()
            primary to loadPendingRenameIntents()
        }
        if (primaryNotebooks == null) return false
        val primaryById = primaryNotebooks.associateBy { it.id }
        var anyModified = false

        // 1. Complete explicit pending-rename journal records first
        for ((nbId, intent) in initialIntents) {
            val primaryNb = primaryById[nbId]
            val shouldDrop = primaryNb == null ||
                isPrimaryNotebookTombstoned(nbId) ||
                primaryNb.name != intent.newDisplayName

            if (shouldDrop) {
                synchronized(this) {
                    val latest = loadPendingRenameIntents()
                    if (latest[nbId]?.createdAt == intent.createdAt) {
                        val copy = latest.toMutableMap().apply { remove(nbId) }
                        savePendingRenameIntentsCommit(copy)
                    }
                }
                continue
            }

            var remainingLocal = intent.pendingLocalNotebooks
            if (remainingLocal) {
                val okLocal = synchronized(this) {
                    val curSettings = loadNotebookSettings(nbId).copy(
                        notebookId = nbId,
                        notebookName = primaryNb.name
                    )
                    syncNotebooksSubfolderOnRenameStrict(nbId, primaryNb.name, curSettings)
                }
                if (okLocal) {
                    remainingLocal = false
                    anyModified = true
                }
            }

            var remainingShield = intent.pendingShield
            if (remainingShield) {
                val (okShield, shieldChanged) = renameNotebookMetadataInShieldMapInPlaceInternal(mapOf(nbId to primaryNb.name))
                if (shieldChanged) anyModified = true
                if (okShield) remainingShield = false
            }

            val remainingUris = mutableListOf<String>()
            for (uriStr in intent.pendingExternalFolderUris) {
                val folder = backupManager?.findFolderByUri(uriStr)
                if (folder == null) {
                    // Folder was removed by user: drop URI cleanly
                    continue
                }
                val okExt = backupManager.reconcileNotebookRenameInFolder(folder, nbId, primaryNb.name)
                if (okExt) {
                    anyModified = true
                } else {
                    remainingUris.add(uriStr)
                }
            }

            synchronized(this) {
                val latest = loadPendingRenameIntents()
                val currentForId = latest[nbId]
                if (currentForId != null && currentForId.createdAt == intent.createdAt) {
                    val nextMap = latest.toMutableMap()
                    if (!remainingLocal && !remainingShield && remainingUris.isEmpty()) {
                        nextMap.remove(nbId)
                    } else {
                        nextMap[nbId] = currentForId.copy(
                            pendingLocalNotebooks = remainingLocal,
                            pendingShield = remainingShield,
                            pendingExternalFolderUris = remainingUris.distinct()
                        )
                    }
                    savePendingRenameIntentsCommit(nextMap)
                }
            }
        }

        if (!includeFullStatelessDriftScan) return anyModified

        // 2. Stateless notebookId drift repair (catches crashes right after settings.json commit
        //    or offline folders whose rename wasn't tracked yet, with zero history merge).
        if (primaryById.isEmpty()) return anyModified
        val targetNamesById = primaryById.mapValues { it.value.name }

        // Check Notebooks/ local subfolder for any filename or embedded display-name drift
        runCatching {
            val notebooksDir = getNotebooksDirectory()
            val expectedLower = primaryById.values.map {
                ExportSharingManager.buildNotebookFileName(it.name, defaultName = "Notizbuch").lowercase(Locale.ROOT)
            }.toSet()
            val localFiles = notebooksDir.listFiles { f ->
                f.isFile &&
                    f.name.endsWith(".json", ignoreCase = true) &&
                    !f.name.startsWith(".") &&
                    !isCombinedShieldBackupFileName(f.name) &&
                    !f.name.equals(HISTORY_FILE_NAME, ignoreCase = true) &&
                    !f.name.equals(SETTINGS_FILE_NAME, ignoreCase = true)
            } ?: emptyArray()
            val driftedIds = linkedSetOf<String>()
            for (f in localFiles) {
                val nameNotExpected = f.name.lowercase(Locale.ROOT) !in expectedLower
                if (nameNotExpected || localFiles.size <= 30) {
                    val raw = runCatching { f.readText(Charsets.UTF_8) }.getOrNull() ?: continue
                    val fid = extractSingleLiveNotebookId(raw)
                    val primaryNb = primaryById[fid] ?: continue
                    val expectedFileName = ExportSharingManager.buildNotebookFileName(primaryNb.name, defaultName = "Notizbuch")
                    val embeddedName = runCatching {
                        val obj = JSONObject(raw)
                        ExportSharingManager.stripNotebookPrefix(
                            obj.optString("notebook_name", obj.optString("notebookName", "")).trim()
                        ).trim()
                    }.getOrDefault("")
                    if (!f.name.equals(expectedFileName, ignoreCase = false) || embeddedName != primaryNb.name) {
                        driftedIds.add(fid)
                    }
                }
            }
            if (driftedIds.isNotEmpty()) {
                anyModified = true
                synchronized(this) {
                    val freshById = (readAllPrimaryNotebooksOrNull() ?: emptyList()).associateBy { it.id }
                    for (fid in driftedIds) {
                        val freshNb = freshById[fid] ?: continue
                        val curSettings = loadNotebookSettings(fid).copy(notebookId = fid, notebookName = freshNb.name)
                        syncNotebooksSubfolderOnRenameStrict(fid, freshNb.name, curSettings)
                    }
                }
            }
        }

        // Check Shield metadata drift (metadata-only; zero fabrication or word changes)
        val (_, shieldModified) = renameNotebookMetadataInShieldMapInPlaceInternal(targetNamesById)
        if (shieldModified) anyModified = true

        // Check reachable registered folders for ID drift
        if (backupManager != null) {
            if (backupManager.reconcileAllNotebookDriftsInReachableFolders(targetNamesById)) {
                anyModified = true
            }
        }
        return anyModified
    }

    /**
     * Loads the Shield backup history for a specific [notebookId] (read-only).
     */
    @Synchronized
    fun loadSystemBackupHistory(notebookId: String = getActiveNotebookId()): List<WordHistoryEntity> {
        if (notebookId.isBlank()) return emptyList()
        return findShieldWordsForNotebook(notebookId) ?: emptyList()
    }

    /**
     * Updates the combined Shield backup in the configured Primary folder without creating
     * per-notebook Shield JSON files or the legacy Shield directory.
     */
    @Synchronized
    fun saveSystemBackupHistory(notebookId: String, items: List<WordHistoryEntity>): Boolean {
        if (notebookId.isBlank()) return false
        val rootDir = getRootDirectoryReadOnly()
        if (!File(rootDir, notebookId).exists()) return false
        return writeCombinedShieldToConfiguredPrimaryOnly()
    }

    @Synchronized
    fun syncInternalBackupCumulatively(
        notebookId: String,
        incomingItems: List<WordHistoryEntity>,
        editedTranslationKey: String? = null,
        preferIncomingOnEqualTimestamp: Boolean = false
    ) {
        if (notebookId.isBlank()) return
        writeCombinedShieldToConfiguredPrimaryOnly()
    }

    @Synchronized
    private fun deleteFromInternalSystemBackup(
        notebookId: String,
        id: Long,
        word: String? = null,
        type: String? = null
    ) {
        // Shield combined backup snapshots are managed via combined Shield backup writes,
        // never rewritten per individual notebook file or deleted in-app.
    }

    /**
     * Loads the search history items for the active notebook (empty list when no saved notebooks exist).
     */
    @Synchronized
    fun loadActiveHistory(): List<WordHistoryEntity> {
        val activeId = getActiveNotebookId()
        if (activeId.isBlank()) return emptyList()
        return loadNotebookHistory(activeId)
    }

    /**
     * Loads the local Primary storage history for a notebook without querying external SAF folders.
     */
    @Synchronized
    fun loadNotebookHistoryLocalOnly(notebookId: String): List<WordHistoryEntity> {
        if (notebookId.isBlank()) return emptyList()
        val folder = File(getRootDirectory(), notebookId)
        val file = File(folder, HISTORY_FILE_NAME)
        if (file.exists() || File(file.path + ".bak").exists()) {
            return try {
                val content = android.util.AtomicFile(file).readFully().toString(Charsets.UTF_8).trim()
                parseJsonHistory(content)
            } catch (e: Exception) {
                Log.e(TAG, "Error loading notebook history for $notebookId", e)
                emptyList()
            }
        }

        return emptyList()
    }

    /**
     * Saves history items directly to local Primary storage (`System_Backups/Notizbücher/<id>/history.json`
     * and `Notebooks/Notebook_<Name>.json`) without triggering external backup jobs.
     */
    @Synchronized
    fun saveNotebookHistoryLocalOnly(notebookId: String, items: List<WordHistoryEntity>): Boolean {
        if (notebookId.isBlank()) return false
        val folder = File(getRootDirectory(), notebookId)
        folder.mkdirs()
        val file = File(folder, HISTORY_FILE_NAME)
        return try {
            val jsonArray = serializeHistoryToJson(items)
            writeAtomic(file, jsonArray.toString(2))
            val stamp = file.lastModified() xor (file.length() shl 16)
            wordCountCache[file.absolutePath] = stamp to items.size
            syncNotebookFileToNotebooksSubfolder(notebookId)
            invalidatePrimaryCaches(notebookId)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error saving local notebook history for $notebookId", e)
            false
        }
    }

    private fun commitHistory(notebookId: String, items: List<WordHistoryEntity>): Boolean {
        if (notebookId.isBlank()) return false
        val bm = backupManager
        val currentRootKey = getCurrentPrimaryRootKey()
        if (bm != null && bm.hasExternalPrimaryFolder()) {
            if (!bm.commitPrimary(notebookId, items)) {
                return false
            }
            val savedLocal = saveNotebookHistoryLocalOnly(notebookId, items)
            if (savedLocal) {
                tagLocalMirrorForPrimaryRoot(notebookId, currentRootKey)
            }
            return savedLocal
        }
        val savedLocal = saveNotebookHistoryLocalOnly(notebookId, items)
        if (savedLocal) {
            tagLocalMirrorForPrimaryRoot(notebookId, currentRootKey)
        }
        return savedLocal
    }

    @Synchronized
    fun loadNotebookHistory(notebookId: String, knownNotebook: Notebook? = null): List<WordHistoryEntity> {
        if (notebookId.isBlank()) return emptyList()
        val tombstones = loadDeletionTombstones(notebookId)
        val bm = backupManager
        if (bm == null || !bm.hasExternalPrimaryFolder()) {
            return filterByTombstones(loadNotebookHistoryLocalOnly(notebookId), tombstones)
        }
        return when (val extResult = bm.loadHistoryFromPrimaryStrict(notebookId, knownNotebook)) {
            is NotebookBackupManager.ExternalPrimaryReadResult.Reached -> {
                val filteredExternal = filterByTombstones(extResult.items, tombstones)
                val localItems = loadNotebookHistoryLocalOnly(notebookId)
                if (!areHistoriesIdentical(localItems, filteredExternal)) {
                    saveNotebookHistoryLocalOnly(notebookId, filteredExternal)
                }
                tagLocalMirrorForPrimaryRoot(notebookId, getCurrentPrimaryRootKey())
                filteredExternal
            }
            is NotebookBackupManager.ExternalPrimaryReadResult.ReachedNotFound -> emptyList()
            is NotebookBackupManager.ExternalPrimaryReadResult.Unreachable -> emptyList()
            is NotebookBackupManager.ExternalPrimaryReadResult.NotConfigured ->
                filterByTombstones(loadNotebookHistoryLocalOnly(notebookId), tombstones)
        }
    }

    /**
     * Loads a notebook's history promptly for display:
     * - For internal Primary storage, reads local Primary storage without scanning backups or Shield.
     * - For an external Primary folder, immediately serves the local display cache ONLY if it is
     *   verified for the exact configured Primary folder (`PREF_LOCAL_MIRROR_ROOT_KEY_PREFIX`),
     *   flagging [PrimaryHistoryDisplayResult.usedDisplayCache] so a background reconcile verifies it.
     *   Otherwise reads the configured external Primary folder directly without falling back to Shield/Backups.
     */
    @Synchronized
    fun loadNotebookHistoryFastForDisplay(
        notebookId: String,
        knownNotebook: Notebook? = null
    ): PrimaryHistoryDisplayResult {
        if (notebookId.isBlank()) return PrimaryHistoryDisplayResult(emptyList())
        val tombstones = loadDeletionTombstones(notebookId)
        val bm = backupManager
        if (bm == null || !bm.hasExternalPrimaryFolder()) {
            return PrimaryHistoryDisplayResult(
                items = filterByTombstones(loadNotebookHistoryLocalOnly(notebookId), tombstones),
                usedDisplayCache = false,
                externalPrimaryUnreachable = false
            )
        }

        val expectedKey = getCurrentPrimaryRootKey()
        val taggedKey = prefs.getString("$PREF_LOCAL_MIRROR_ROOT_KEY_PREFIX$notebookId", null)
        val localFile = File(getRootDirectory(), "$notebookId/$HISTORY_FILE_NAME")
        if (taggedKey == expectedKey && (localFile.exists() || File(localFile.path + ".bak").exists())) {
            val cachedItems = filterByTombstones(loadNotebookHistoryLocalOnly(notebookId), tombstones)
            return PrimaryHistoryDisplayResult(
                items = cachedItems,
                usedDisplayCache = true,
                externalPrimaryUnreachable = false
            )
        }

        return when (val extResult = bm.loadHistoryFromPrimaryStrict(notebookId, knownNotebook)) {
            is NotebookBackupManager.ExternalPrimaryReadResult.Reached -> {
                val filteredExternal = filterByTombstones(extResult.items, tombstones)
                val localItems = loadNotebookHistoryLocalOnly(notebookId)
                if (!areHistoriesIdentical(localItems, filteredExternal)) {
                    saveNotebookHistoryLocalOnly(notebookId, filteredExternal)
                }
                tagLocalMirrorForPrimaryRoot(notebookId, expectedKey)
                PrimaryHistoryDisplayResult(
                    items = filteredExternal,
                    usedDisplayCache = false,
                    externalPrimaryUnreachable = false
                )
            }
            is NotebookBackupManager.ExternalPrimaryReadResult.ReachedNotFound ->
                PrimaryHistoryDisplayResult(
                    items = emptyList(),
                    usedDisplayCache = false,
                    externalPrimaryUnreachable = false
                )
            is NotebookBackupManager.ExternalPrimaryReadResult.Unreachable ->
                PrimaryHistoryDisplayResult(
                    items = emptyList(),
                    usedDisplayCache = false,
                    externalPrimaryUnreachable = true
                )
            is NotebookBackupManager.ExternalPrimaryReadResult.NotConfigured ->
                PrimaryHistoryDisplayResult(
                    items = filterByTombstones(loadNotebookHistoryLocalOnly(notebookId), tombstones),
                    usedDisplayCache = false,
                    externalPrimaryUnreachable = false
                )
        }
    }

    /**
     * Refreshes an already-cached notebook from its exact configured external Primary folder in the background.
     * Returns `null` if the configured folder changed or no update applies.
     */
    @Synchronized
    fun reconcileExternalPrimaryHistory(
        notebookId: String,
        expectedPrimaryRootKey: String,
        knownNotebook: Notebook? = null
    ): PrimaryHistoryDisplayResult? {
        if (notebookId.isBlank()) return null
        if (getCurrentPrimaryRootKey() != expectedPrimaryRootKey) return null
        val bm = backupManager ?: return null
        if (!bm.hasExternalPrimaryFolder()) return null
        val tombstones = loadDeletionTombstones(notebookId)
        return when (val extResult = bm.loadHistoryFromPrimaryStrict(notebookId, knownNotebook)) {
            is NotebookBackupManager.ExternalPrimaryReadResult.Reached -> {
                if (getCurrentPrimaryRootKey() != expectedPrimaryRootKey) return null
                val filteredExternal = filterByTombstones(extResult.items, tombstones)
                val localItems = loadNotebookHistoryLocalOnly(notebookId)
                if (!areHistoriesIdentical(localItems, filteredExternal)) {
                    saveNotebookHistoryLocalOnly(notebookId, filteredExternal)
                }
                tagLocalMirrorForPrimaryRoot(notebookId, expectedPrimaryRootKey)
                PrimaryHistoryDisplayResult(
                    items = filteredExternal,
                    usedDisplayCache = false,
                    externalPrimaryUnreachable = false
                )
            }
            is NotebookBackupManager.ExternalPrimaryReadResult.Unreachable ->
                PrimaryHistoryDisplayResult(
                    items = emptyList(),
                    usedDisplayCache = false,
                    externalPrimaryUnreachable = true
                )
            else -> null
        }
    }

    /**
     * Saves the search history items to the active notebook.
     */
    @Synchronized
    fun saveActiveHistory(items: List<WordHistoryEntity>, triggerBackup: Boolean = true): Boolean {
        val activeId = getActiveNotebookId()
        if (activeId.isBlank()) return false
        val savedLocal = commitHistory(activeId, items)
        if (!savedLocal) return false
        if (triggerBackup && items.isNotEmpty()) {
            syncInternalBackupCumulatively(activeId, items, preferIncomingOnEqualTimestamp = true)
            backupManager?.scheduleBackup(activeId)
        }
        return savedLocal
    }

    @Synchronized
    fun saveActiveHistoryPrimaryOnly(items: List<WordHistoryEntity>): Boolean {
        val activeId = getActiveNotebookId()
        if (activeId.isBlank()) return false
        return commitHistory(activeId, items)
    }

    @Synchronized
    fun appendOrUpdateItemInActiveHistory(item: WordHistoryEntity, translationEdited: Boolean = false): Boolean {
        val activeId = getActiveNotebookId()
        if (activeId.isBlank()) return false
        return appendOrUpdateItemInNotebook(activeId, item, translationEdited)
    }

    fun appendOrUpdateItemInNotebookStrict(
        notebookId: String,
        item: WordHistoryEntity,
        translationEdited: Boolean = false,
        requireActiveNotebookMatch: Boolean = false,
        isCommitStillValid: () -> Boolean = { true }
    ): Pair<Boolean, List<WordHistoryEntity>?> {
        val targetKey = normalizeHistoryKey(item.word, item.type)
        var committedItem: WordHistoryEntity? = null
        var committedItems: List<WordHistoryEntity>? = null

        val savedOk = synchronized(this) {
            if (!isCommitStillValid()) return@synchronized false
            if (notebookId.isBlank() || isPrimaryNotebookTombstoned(notebookId)) return@synchronized false
            if (requireActiveNotebookMatch && getActiveNotebookId() != notebookId) return@synchronized false
            if (listAllNotebooks().none { it.id == notebookId }) return@synchronized false

            val bm = backupManager
            val existingItems: List<WordHistoryEntity> = if (bm != null && bm.hasExternalPrimaryFolder()) {
                when (val ext = bm.loadHistoryFromPrimaryStrict(notebookId)) {
                    is NotebookBackupManager.ExternalPrimaryReadResult.Reached -> {
                        filterByTombstones(ext.items, loadDeletionTombstones(notebookId))
                    }
                    is NotebookBackupManager.ExternalPrimaryReadResult.ReachedNotFound -> {
                        val expectedKey = getCurrentPrimaryRootKey()
                        if (prefs.getString("$PREF_LOCAL_MIRROR_ROOT_KEY_PREFIX$notebookId", null) == expectedKey) {
                            filterByTombstones(loadNotebookHistoryLocalOnly(notebookId), loadDeletionTombstones(notebookId))
                        } else {
                            emptyList()
                        }
                    }
                    is NotebookBackupManager.ExternalPrimaryReadResult.Unreachable -> return@synchronized false
                    is NotebookBackupManager.ExternalPrimaryReadResult.NotConfigured ->
                        filterByTombstones(loadNotebookHistoryLocalOnly(notebookId), loadDeletionTombstones(notebookId))
                }
            } else {
                filterByTombstones(loadNotebookHistoryLocalOnly(notebookId), loadDeletionTombstones(notebookId))
            }

            if (!isCommitStillValid()) return@synchronized false
            if (requireActiveNotebookMatch && getActiveNotebookId() != notebookId) return@synchronized false

            val existingTombstoneAt = loadDeletionTombstones(notebookId)[targetKey]
            val effectiveIncomingItem = if (existingTombstoneAt != null && item.timestamp <= existingTombstoneAt) {
                item.copy(timestamp = existingTombstoneAt + 1L)
            } else {
                item
            }

            val items = existingItems.toMutableList()
            val existingIndex = items.indexOfFirst {
                normalizeHistoryKey(it.word, it.type) == targetKey
            }

            val effectiveItem: WordHistoryEntity
            val saved: Boolean
            if (existingIndex >= 0) {
                val existing = items[existingIndex]
                val effectiveManual = if (translationEdited || effectiveIncomingItem.manualTranslation.isNotBlank()) {
                    effectiveIncomingItem.manualTranslation
                } else {
                    existing.manualTranslation
                }
                effectiveItem = existing.copy(
                    meaningEnglish = effectiveIncomingItem.meaningEnglish.ifBlank { existing.meaningEnglish },
                    data = effectiveIncomingItem.data.ifBlank { existing.data },
                    rawJsonResult = effectiveIncomingItem.rawJsonResult.ifBlank { existing.rawJsonResult },
                    translationLanguage = effectiveIncomingItem.translationLanguage.ifBlank { existing.translationLanguage },
                    gender = effectiveIncomingItem.gender.ifBlank { existing.gender },
                    genderArticle = effectiveIncomingItem.genderArticle.ifBlank { existing.genderArticle },
                    manualTranslation = effectiveManual
                )
                if (effectiveItem != existing) {
                    items[existingIndex] = effectiveItem
                    if (!isCommitStillValid()) return@synchronized false
                    if (requireActiveNotebookMatch && getActiveNotebookId() != notebookId) return@synchronized false
                    saved = commitHistory(notebookId, items)
                } else {
                    saved = true
                }
            } else {
                val updated = mergeItemsCumulatively(items, listOf(effectiveIncomingItem))
                effectiveItem = updated.first()
                items.clear()
                items.addAll(updated)
                if (!isCommitStillValid()) return@synchronized false
                if (requireActiveNotebookMatch && getActiveNotebookId() != notebookId) return@synchronized false
                saved = commitHistory(notebookId, items)
            }

            if (!saved) return@synchronized false

            if (existingTombstoneAt != null) {
                clearDeletionTombstone(notebookId, targetKey)
                backupManager?.clearPendingDeletion(notebookId, targetKey)
            }
            committedItem = effectiveItem
            committedItems = items.toList()
            true
        }

        if (!savedOk) return false to null

        val finalItem = committedItem ?: return true to committedItems
        val finalItems = committedItems ?: return true to null
        val bm = backupManager
        if (bm != null) {
            bm.syncEntryAddedAsync(
                notebookId = notebookId,
                item = finalItem,
                fullUpdatedItems = finalItems,
                editedTranslationKey = targetKey.takeIf { translationEdited },
                includeShieldBackup = true
            )
        } else {
            try {
                syncInternalBackupCumulatively(
                    notebookId = notebookId,
                    incomingItems = finalItems,
                    editedTranslationKey = targetKey.takeIf { translationEdited },
                    preferIncomingOnEqualTimestamp = true
                )
            } catch (e: Exception) {
                Log.e(TAG, "Error syncing shield backup", e)
            }
        }
        return true to finalItems
    }

    fun appendOrUpdateItemInNotebook(notebookId: String, item: WordHistoryEntity, translationEdited: Boolean = false): Boolean {
        return appendOrUpdateItemInNotebookStrict(
            notebookId = notebookId,
            item = item,
            translationEdited = translationEdited,
            requireActiveNotebookMatch = false
        ).first
    }

    fun deleteItemInActiveHistory(
        id: Long,
        word: String? = null,
        type: String? = null,
        expectedNotebookId: String? = null,
        isCommitStillValid: () -> Boolean = { true }
    ): Boolean {
        var committedNotebookId: String? = null
        var committedDeletedAt = 0L
        var committedWord: String? = word
        var committedType: String? = type
        var committedItems: List<WordHistoryEntity>? = null

        val committed = synchronized(this) {
            if (!isCommitStillValid()) return@synchronized false
            val activeId = getActiveNotebookId()
            if (activeId.isBlank()) return@synchronized false
            if (!expectedNotebookId.isNullOrBlank() && activeId != expectedNotebookId) return@synchronized false

            val items = loadActiveHistory().toMutableList()
            val matchedPrimary = items.filter {
                ((word == null || type == null) && it.id == id) || (word != null && type != null &&
                    it.word.trim().equals(word.trim(), ignoreCase = true) &&
                    it.type.trim().equals(type.trim(), ignoreCase = true))
            }
            val maxTs = matchedPrimary.maxOfOrNull { it.timestamp } ?: 0L
            val deletedAt = maxOf(System.currentTimeMillis(), maxTs)

            val keysToTombstone = buildSet {
                if (word != null && type != null) add(normalizeHistoryKey(word, type))
                matchedPrimary.forEach { add(normalizeHistoryKey(it.word, it.type)) }
            }
            val removed = items.removeAll {
                ((word == null || type == null) && it.id == id) || (word != null && type != null &&
                    it.word.trim().equals(word.trim(), ignoreCase = true) &&
                    it.type.trim().equals(type.trim(), ignoreCase = true))
            }
            if (!isCommitStillValid()) return@synchronized false
            if (removed && !commitHistory(activeId, items)) {
                return@synchronized false
            }

            keysToTombstone.forEach { recordDeletionTombstone(activeId, it, deletedAt) }
            committedNotebookId = activeId
            committedDeletedAt = deletedAt
            committedWord = word ?: matchedPrimary.firstOrNull()?.word
            committedType = type ?: matchedPrimary.firstOrNull()?.type
            committedItems = items.toList()
            true
        }

        if (!committed) return false
        val targetNbId = committedNotebookId ?: return false
        deleteFromInternalSystemBackup(targetNbId, id, committedWord, committedType)
        val bm = backupManager
        if (bm != null) {
            val preRecorded = try {
                bm.recordPendingEntryDeleted(targetNbId, committedWord, committedType, committedDeletedAt)
            } catch (_: Exception) {
                null
            }
            bm.syncEntryDeletedAsync(
                notebookId = targetNbId,
                itemId = id,
                word = committedWord,
                type = committedType,
                deletedAt = committedDeletedAt,
                fullUpdatedItems = committedItems,
                preRecorded = preRecorded
            )
        }
        return true
    }

    @Synchronized
    fun clearActiveHistory(): Boolean {
        val activeId = getActiveNotebookId()
        if (activeId.isBlank()) return false
        return commitHistory(activeId, emptyList())
    }

    @Synchronized
    fun promoteSystemBackupToPrimary(notebookId: String = getActiveNotebookId()): List<WordHistoryEntity> {
        if (notebookId.isBlank()) return emptyList()
        val backupBaseline = loadSystemBackupHistory(notebookId)
        val keys = backupBaseline.map { normalizeHistoryKey(it.word, it.type) }
        clearDeletionTombstones(notebookId, keys)
        backupManager?.clearPendingDeletions(notebookId, keys)
        commitHistory(notebookId, backupBaseline)
        saveSystemBackupHistory(notebookId, backupBaseline)
        try {
            backupManager?.syncPromotedBaselineToAllFolders(notebookId, backupBaseline)
        } catch (e: Exception) {
            Log.w(TAG, "Error syncing promoted system backup baseline to folders: ${e.message}")
        }
        return backupBaseline
    }

    /**
     * Strictly read-only scan of combined Shield backup files (in Primary and Backup folders)
     * plus any pre-existing legacy Shield backup files on disk.
     * Reuses parsed metadata when `(lastModified, fileSize)` are unchanged to avoid re-streaming JSON.
     * Never creates files, folders, or placeholder entries.
     */
    fun listSystemBackupNotebooks(
        knownPrimaryNotebooks: List<Notebook>? = null
    ): List<BackupNotebookEntry> {
        val validPrimaryList = knownPrimaryNotebooks ?: synchronized(this) { listAllNotebooks() }
        val validPrimaryById = validPrimaryList.associateBy { it.id }
        return synchronized(shieldLock) {
            val descriptors = collectShieldFileDescriptorsReadOnly()
            if (descriptors.isEmpty()) return@synchronized emptyList()

            val entries = mutableListOf<BackupNotebookEntry>()

        fun emitEntryFromSummary(
            meta: CachedShieldEntryMeta,
            desc: ShieldDiskDescriptor
        ) {
            var resolvedDisplayName = meta.displayName
            var stillUuidStub = meta.isUuidStub
            if (resolvedDisplayName.isBlank() || isInternalUuidNotebookId(resolvedDisplayName)) {
                val primaryName = validPrimaryById[meta.effectiveId]?.name.orEmpty().trim()
                if (primaryName.isNotBlank() && !isInternalUuidNotebookId(primaryName)) {
                    resolvedDisplayName = primaryName
                    stillUuidStub = false
                }
            }
            if (resolvedDisplayName.isBlank() || stillUuidStub) return
            if (meta.wordCount == 0 && !meta.hasCustomSettings && isAppDefaultPlaceholderName(resolvedDisplayName)) return

            if (meta.isCombinedItem) {
                val stableId = meta.effectiveId.ifBlank { sanitizeFileName(resolvedDisplayName).ifBlank { "nb_${meta.sortIndex}" } }
                entries.add(
                    BackupNotebookEntry(
                        uniqueKey = "shield::$stableId::${desc.sourceFolderUri ?: "local"}::${desc.fileName}",
                        notebookId = stableId,
                        displayName = resolvedDisplayName,
                        wordCount = meta.wordCount,
                        lastModified = meta.lastModified,
                        themeColorId = meta.themeColorId,
                        sourceType = BackupNotebookSourceType.SYSTEM_BACKUP,
                        sourceLabel = desc.sourceLabel,
                        sourceFolderUri = desc.sourceFolderUri,
                        fileName = desc.fileName
                    )
                )
            } else {
                entries.add(
                    BackupNotebookEntry(
                        uniqueKey = "shield::${desc.fileName}",
                        notebookId = meta.effectiveId.ifBlank { sanitizeFileName(resolvedDisplayName).ifBlank { desc.fileName } },
                        displayName = resolvedDisplayName,
                        wordCount = meta.wordCount,
                        lastModified = meta.lastModified,
                        themeColorId = meta.themeColorId,
                        sourceType = BackupNotebookSourceType.SYSTEM_BACKUP,
                        sourceLabel = desc.sourceLabel,
                        sourceFolderUri = desc.sourceFolderUri,
                        fileName = desc.fileName
                    )
                )
            }
        }

        for (desc in descriptors) {
            try {
                val canCache = desc.lastModified > 0L && desc.fileSize > 0L
                val cached = if (canCache) shieldParsedCache[desc.dedupKey] else null
                if (cached != null && cached.lastModified == desc.lastModified && cached.fileSize == desc.fileSize) {
                    cached.entries.forEach { emitEntryFromSummary(it, desc) }
                    continue
                }

                val text = desc.readTextLazy()?.trim().orEmpty()
                if (text.isEmpty()) continue

                val parsedMetas = mutableListOf<CachedShieldEntryMeta>()
                val combined = isCombinedShieldBackupJson(text)

                if (combined) {
                    val root = JSONObject(text)
                    val notebooksArr = root.optJSONArray("notebooks")
                    if (notebooksArr != null) {
                        val rootExportedAt = root.optLong("exported_at", desc.lastModified)
                        for (i in 0 until notebooksArr.length()) {
                            val itemObj = notebooksArr.optJSONObject(i) ?: continue
                            val nbId = itemObj.optString("notebook_id", itemObj.optString("notebookId", "")).trim()
                            val rawName = itemObj.optString("notebook_name", itemObj.optString("notebookName", "")).trim()
                            val settingsObj = itemObj.optJSONObject("settings")
                            val parsedSettings = settingsObj?.let {
                                NotebookSettings.parseFromExportSettingsJson(it, "")
                            }
                            val effectiveId = nbId.ifBlank { parsedSettings?.notebookId.orEmpty() }.trim()
                            val displayName = ExportSharingManager.stripNotebookPrefix(
                                rawName.ifBlank { parsedSettings?.notebookName.orEmpty() }
                            ).trim()
                            val wordsArr = itemObj.optJSONArray("words") ?: itemObj.optJSONArray("history")
                            val parsedItems = if (wordsArr != null && wordsArr.length() > 0) {
                                parseJsonHistory(wordsArr.toString())
                            } else emptyList()
                            val wordCount = parsedItems.size
                            val themeColorId = parsedSettings?.themeColorId?.ifBlank { "nat_fern" } ?: "nat_fern"
                            val entryModified = itemObj.optLong("last_modified", rootExportedAt).takeIf { it > 0L } ?: desc.lastModified
                            val isUuidStub = isInternalUuidNotebookId(displayName) &&
                                (rawName.isBlank() || rawName.equals(effectiveId, ignoreCase = true) || rawName.equals(displayName, ignoreCase = true))
                            val hasCustom = parsedSettings != null && hasCustomNotebookSettings(parsedSettings)
                            val topId = itemObj.optString("notebook_id", "").trim()
                            val cur1 = itemObj.optString("notebook_name", "").trim()
                            val cur2 = itemObj.optString("notebookName", "").trim()
                            val curSettingsName = settingsObj?.optString("notebookName", "")?.trim().orEmpty()
                            val curSettingsId = settingsObj?.optString("notebookId", "")?.trim().orEmpty()
                            val aligned = effectiveId.isNotBlank() &&
                                topId == effectiveId &&
                                displayName.isNotBlank() &&
                                cur1 == displayName &&
                                cur2 == displayName &&
                                (settingsObj == null || (curSettingsName == displayName && curSettingsId == effectiveId))
                            parsedMetas.add(
                                CachedShieldEntryMeta(
                                    effectiveId = effectiveId,
                                    rawName = rawName,
                                    displayName = displayName,
                                    wordCount = wordCount,
                                    themeColorId = themeColorId,
                                    lastModified = entryModified,
                                    hasCustomSettings = hasCustom,
                                    isUuidStub = isUuidStub,
                                    isCombinedItem = true,
                                    sortIndex = i,
                                    allNamesAligned = aligned
                                )
                            )
                        }
                    }
                } else {
                    val fallbackName = ExportSharingManager.stripNotebookPrefix(
                        desc.fileName.removeSuffix(".json").removeSuffix(".JSON")
                    ).substringBefore("__").trim()
                    var displayName = fallbackName
                    var resolvedNotebookId = ""
                    var wordCount = 0
                    var themeColorId = "nat_fern"

                    if (text.startsWith("[")) {
                        val parsedItems = parseJsonHistory(text)
                        if (parsedItems.isNotEmpty() && displayName.isNotBlank() && !isInternalUuidNotebookId(displayName)) {
                            wordCount = parsedItems.size
                            parsedMetas.add(
                                CachedShieldEntryMeta(
                                    effectiveId = "",
                                    rawName = fallbackName,
                                    displayName = displayName,
                                    wordCount = wordCount,
                                    themeColorId = themeColorId,
                                    lastModified = desc.lastModified,
                                    hasCustomSettings = false,
                                    isUuidStub = false,
                                    isCombinedItem = false,
                                    sortIndex = 0
                                )
                            )
                        }
                    } else if (text.startsWith("{")) {
                        if (!isConfirmedShieldPhantomJson(text, desc.fileName, validPrimaryById)) {
                            val root = JSONObject(text)
                            val arr = root.optJSONArray("words") ?: root.optJSONArray("history")
                            if (arr != null) {
                                val parsedItems = if (arr.length() > 0) parseJsonHistory(arr.toString()) else emptyList()
                                if (arr.length() == 0 || parsedItems.isNotEmpty()) {
                                    wordCount = parsedItems.size
                                    resolvedNotebookId = root.optString("notebook_id", root.optString("notebookId", "")).trim()
                                    val rawName = root.optString("notebook_name").ifBlank { root.optString("notebookName") }.trim()
                                    val settingsObj = root.optJSONObject("settings")
                                    val hasNotebookMetadata = resolvedNotebookId.isNotBlank() ||
                                        rawName.isNotBlank() ||
                                        settingsObj != null
                                    if (wordCount > 0 || hasNotebookMetadata) {
                                        if (rawName.isNotBlank()) {
                                            displayName = ExportSharingManager.stripNotebookPrefix(rawName).trim().ifBlank { fallbackName }
                                        }
                                        val parsedSettings = settingsObj?.let {
                                            NotebookSettings.parseFromExportSettingsJson(it, "")
                                        }
                                        if (parsedSettings != null) {
                                            themeColorId = parsedSettings.themeColorId
                                            if (resolvedNotebookId.isBlank()) {
                                                resolvedNotebookId = parsedSettings.notebookId
                                            }
                                            if (displayName.isBlank() && parsedSettings.notebookName.isNotBlank()) {
                                                displayName = ExportSharingManager.stripNotebookPrefix(parsedSettings.notebookName).trim()
                                            }
                                        }
                                        val isUuidDisplayStub = isInternalUuidNotebookId(displayName) &&
                                            (rawName.isBlank() || rawName.equals(resolvedNotebookId, ignoreCase = true) || rawName.equals(displayName, ignoreCase = true))
                                        val hasCustom = parsedSettings != null && hasCustomNotebookSettings(parsedSettings)
                                        val cur1 = root.optString("notebook_name", "").trim()
                                        val cur2 = root.optString("notebookName", "").trim()
                                        val curSettingsName = settingsObj?.optString("notebookName", "")?.trim().orEmpty()
                                        val aligned = resolvedNotebookId.isNotBlank() &&
                                            displayName.isNotBlank() &&
                                            cur1 == displayName &&
                                            cur2 == displayName &&
                                            (settingsObj == null || curSettingsName == displayName)
                                        parsedMetas.add(
                                            CachedShieldEntryMeta(
                                                effectiveId = resolvedNotebookId,
                                                rawName = rawName,
                                                displayName = displayName,
                                                wordCount = wordCount,
                                                themeColorId = themeColorId,
                                                lastModified = desc.lastModified,
                                                hasCustomSettings = hasCustom,
                                                isUuidStub = isUuidDisplayStub,
                                                isCombinedItem = false,
                                                sortIndex = 0,
                                                allNamesAligned = aligned
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (canCache) {
                    shieldParsedCache[desc.dedupKey] = CachedShieldFileSummary(
                        lastModified = desc.lastModified,
                        fileSize = desc.fileSize,
                        isCombined = combined,
                        entries = parsedMetas
                    )
                }
                parsedMetas.forEach { emitEntryFromSummary(it, desc) }
            } catch (e: Exception) {
                Log.w(TAG, "Error inspecting shield backup file ${desc.fileName}: ${e.message}")
            }
        }

            return@synchronized entries
                .groupBy { it.notebookId.ifBlank { it.uniqueKey } }
                .values
                .mapNotNull { group ->
                    group.maxByOrNull { entry ->
                        entry.wordCount.toLong() * 1000L + (entry.lastModified / 1000L)
                    }
                }
                .sortedWith(String.CASE_INSENSITIVE_ORDER.let { cmp ->
                    Comparator { a, b -> cmp.compare(a.displayName.trim(), b.displayName.trim()) }
                })
        }
    }

    /**
     * Extracts a single notebook's (words, settings) from a raw JSON snapshot, matching by [notebookId]
     * or [displayName] when the source file is a combined Shield JSON containing multiple notebooks.
     */
    fun extractSingleNotebookSnapshotFromRaw(
        rawText: String,
        fallbackFileName: String,
        notebookId: String = "",
        displayName: String = ""
    ): Pair<List<WordHistoryEntity>, NotebookSettings?>? {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return null
        if (isCombinedShieldBackupJson(trimmed)) {
            val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
            val notebooksArr = root.optJSONArray("notebooks") ?: return null
            var nameFallbackObj: JSONObject? = null
            var exactObj: JSONObject? = null
            for (i in 0 until notebooksArr.length()) {
                val itemObj = notebooksArr.optJSONObject(i) ?: continue
                val settingsObj = itemObj.optJSONObject("settings")
                val itemId = itemObj.optString("notebook_id", itemObj.optString("notebookId", "")).ifBlank {
                    settingsObj?.optString("notebookId", "").orEmpty()
                }.trim()
                val itemName = ExportSharingManager.stripNotebookPrefix(
                    itemObj.optString("notebook_name", itemObj.optString("notebookName", "")).trim()
                )
                if (notebookId.isNotBlank() && itemId == notebookId) {
                    exactObj = itemObj
                    break
                }
                if (nameFallbackObj == null && displayName.isNotBlank() &&
                    itemName.equals(ExportSharingManager.stripNotebookPrefix(displayName).trim(), ignoreCase = true)
                ) {
                    nameFallbackObj = itemObj
                }
            }
            val matched = exactObj ?: nameFallbackObj ?: return null
            val wordsArr = matched.optJSONArray("words") ?: matched.optJSONArray("history")
            val words = if (wordsArr != null) parseJsonHistory(wordsArr.toString()) else emptyList()
            val cleanName = ExportSharingManager.stripNotebookPrefix(
                matched.optString("notebook_name", matched.optString("notebookName", displayName)).trim()
            ).trim()
            val settingsObj = matched.optJSONObject("settings")
            val settings = settingsObj?.let { NotebookSettings.parseFromExportSettingsJson(it, cleanName) }
            return words to settings
        }
        if (notebookId.isNotBlank()) {
            val singleId = extractSingleLiveNotebookId(trimmed)
            if (singleId.isNotBlank() && singleId != notebookId) return null
        }
        return parseBackupSnapshotContent(trimmed, fallbackFileName)
    }

    /**
     * Extracts a clean single-notebook JSON string for export when reading from a combined Shield JSON.
     */
    fun extractSingleNotebookJsonStringFromRaw(
        rawText: String,
        notebookId: String = "",
        displayName: String = ""
    ): String? {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return null
        if (!isCombinedShieldBackupJson(trimmed)) return trimmed
        val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
        val notebooksArr = root.optJSONArray("notebooks") ?: return null
        var nameFallbackObj: JSONObject? = null
        var exactObj: JSONObject? = null
        for (i in 0 until notebooksArr.length()) {
            val itemObj = notebooksArr.optJSONObject(i) ?: continue
            val settingsObj = itemObj.optJSONObject("settings")
            val itemId = itemObj.optString("notebook_id", itemObj.optString("notebookId", "")).ifBlank {
                settingsObj?.optString("notebookId", "").orEmpty()
            }.trim()
            val itemName = ExportSharingManager.stripNotebookPrefix(
                itemObj.optString("notebook_name", itemObj.optString("notebookName", "")).trim()
            )
            if (notebookId.isNotBlank() && itemId == notebookId) {
                exactObj = itemObj
                break
            }
            if (nameFallbackObj == null && displayName.isNotBlank() &&
                itemName.equals(ExportSharingManager.stripNotebookPrefix(displayName).trim(), ignoreCase = true)
            ) {
                nameFallbackObj = itemObj
            }
        }
        val matched = exactObj ?: nameFallbackObj ?: return null
        val singleObj = JSONObject(matched.toString()).apply {
            put("version", 2)
            if (!has("exported_at")) put("exported_at", root.optLong("exported_at", System.currentTimeMillis()))
        }
        return singleObj.toString(2)
    }

    /**
     * Reads full words and optional settings from Shield backup records.
     */
    fun readSystemBackupSnapshot(
        fileName: String,
        notebookId: String = "",
        displayName: String = "",
        sourceFolderUri: String? = null
    ): Pair<List<WordHistoryEntity>, NotebookSettings?> {
        return try {
            val raw = readSystemBackupRawJson(fileName, sourceFolderUri, notebookId)
                ?: return emptyList<WordHistoryEntity>() to null
            extractSingleNotebookSnapshotFromRaw(
                rawText = raw,
                fallbackFileName = fileName,
                notebookId = notebookId,
                displayName = displayName
            ) ?: (emptyList<WordHistoryEntity>() to null)
        } catch (e: Exception) {
            Log.w(TAG, "Failed reading shield backup snapshot $fileName: ${e.message}")
            emptyList<WordHistoryEntity>() to null
        }
    }

    /**
     * Parses a JSON snapshot string into (words, optional settings).
     */
    fun parseBackupSnapshotContent(text: String, fallbackFileName: String): Pair<List<WordHistoryEntity>, NotebookSettings?> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList<WordHistoryEntity>() to null
        return when (val parsed = parseImportedJson(trimmed, fallbackFileName)) {
            is ImportedJsonResult.SingleNotebook -> parsed.words to parsed.settings
            is ImportedJsonResult.MultipleNotebooks -> {
                val first = parsed.packages.firstOrNull()
                if (first != null) first.words to first.settings else emptyList<WordHistoryEntity>() to null
            }
            ImportedJsonResult.EmptyOrInvalid -> emptyList<WordHistoryEntity>() to null
        }
    }

    /**
     * Returns raw JSON text for a shield backup snapshot.
     */
    fun readSystemBackupRawJson(
        fileName: String,
        sourceFolderUri: String? = null,
        notebookId: String = ""
    ): String? {
        return try {
            val records = readShieldRecordsFromDiskReadOnly()
            val exactSource = if (!sourceFolderUri.isNullOrBlank()) {
                records.firstOrNull {
                    it.sourceFolderUri == sourceFolderUri && it.fileName.equals(fileName, ignoreCase = true)
                }
            } else null
            exactSource?.rawText
                ?: records.firstOrNull {
                    it.fileName.equals(fileName, ignoreCase = true) && (
                        notebookId.isBlank() ||
                            isCombinedShieldBackupJson(it.rawText) ||
                            extractSingleLiveNotebookId(it.rawText) == notebookId
                        )
                }?.rawText
                ?: records.firstOrNull { it.fileName.equals(fileName, ignoreCase = true) }?.rawText
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Strictly prohibits in-app deletion of System-Backup (Shield) files.
     */
    fun deleteShieldBackupEntry(fileName: String): Boolean {
        Log.i(TAG, "Blocked in-app deletion for Shield backup: $fileName")
        return false
    }

    fun deleteSystemBackupNotebook(fileName: String, displayName: String = ""): Boolean {
        Log.i(TAG, "Blocked in-app deletion for Shield backup: $fileName")
        return false
    }

    /**
     * Promotes any backup notebook snapshot to become the active Primary notebook:
     * - If a Primary saved notebook matches by immutable [notebookId], updates that notebook cleanly.
     * - Otherwise creates a new isolated saved notebook (applying `"2 · Name"` if needed on name collision).
     */
    @Synchronized
    fun promoteBackupSnapshot(
        displayName: String,
        words: List<WordHistoryEntity>,
        importedSettings: NotebookSettings? = null,
        sourceNotebookId: String = ""
    ): Notebook {
        ensureInitialized()
        val cleanRaw = ExportSharingManager.stripNotebookPrefix(displayName.trim()).trim()
        val cleanDisplay = if (cleanRaw.isBlank() || isReservedPlaceholderName(cleanRaw)) {
            "Importiertes Notizbuch"
        } else {
            cleanRaw
        }
        val all = listAllNotebooks()
        val matchById = if (sourceNotebookId.isNotBlank()) {
            all.find { it.id == sourceNotebookId }
        } else null
        val existingMatch = matchById ?: all.find {
            it.name.trim().equals(cleanDisplay, ignoreCase = true)
        }

        val targetId: String
        val finalDisplayName: String
        val effectiveSettings: NotebookSettings
        if (existingMatch != null) {
            targetId = existingMatch.id
            finalDisplayName = existingMatch.name
            val localSettings = loadNotebookSettings(targetId)
            effectiveSettings = if (importedSettings != null) {
                localSettings.copy(
                    notebookId = targetId,
                    notebookName = finalDisplayName,
                    themeColorId = importedSettings.themeColorId.ifBlank { localSettings.themeColorId },
                    themeMode = importedSettings.themeMode.ifBlank { localSettings.themeMode }
                )
            } else {
                localSettings.copy(notebookId = targetId, notebookName = finalDisplayName)
            }
            val folder = File(getRootDirectory(), targetId).apply { mkdirs() }
            writeAtomic(File(folder, SETTINGS_FILE_NAME), effectiveSettings.toJson())
        } else {
            val existingNamesLower = all.map { it.name.trim().lowercase(Locale.ROOT) }.toSet()
            finalDisplayName = buildNumericDuplicateName(cleanDisplay, existingNamesLower)
            targetId = generateNotebookId()
            val folder = File(getRootDirectory(), targetId).apply { mkdirs() }
            effectiveSettings = (importedSettings ?: NotebookSettings()).copy(
                notebookId = targetId,
                notebookName = finalDisplayName,
                customApiKey = "",
                openRouterApiKey = "",
                storageFolderUri = ""
            )
            writeAtomic(File(folder, SETTINGS_FILE_NAME), effectiveSettings.toJson())
        }

        val promotedKeys = words.map { normalizeHistoryKey(it.word, it.type) }
        clearDeletionTombstones(targetId, promotedKeys)
        backupManager?.clearPendingDeletions(targetId, promotedKeys)

        commitHistory(targetId, words)
        saveSystemBackupHistory(targetId, words)
        setActiveNotebookId(targetId)

        try {
            backupManager?.syncPromotedBaselineToAllFolders(targetId, words)
        } catch (e: Exception) {
            Log.w(TAG, "Error syncing promoted backup snapshot to folders: ${e.message}")
        }

        invalidatePrimaryCaches(targetId)
        val refreshedAll = readAllPrimaryNotebooksOrNull()
        if (refreshedAll != null) {
            saveVerifiedPrimarySnapshotJson(refreshedAll, commitSync = true)
        }
        return refreshedAll?.find { it.id == targetId }
            ?: Notebook(
                id = targetId,
                name = finalDisplayName,
                lastModified = System.currentTimeMillis(),
                wordCount = words.size,
                settings = effectiveSettings
            )
    }

    // =========================================================================
    // Direct JSON Export and Import (Direct JSON, zero ZIP compression)
    // =========================================================================

    fun buildNotebookJsonString(notebookId: String, items: List<WordHistoryEntity>): String {
        val notebook = listAllNotebooks().find { it.id == notebookId }
        val resolvedRaw = notebook?.name ?: resolveCleanNotebookDisplayName(notebookId)
        val name = ExportSharingManager.stripNotebookPrefix(resolvedRaw).trim()
            .takeUnless { it.isBlank() || (isInternalUuidNotebookId(notebookId) && it.equals(notebookId, ignoreCase = true)) }
            ?: ""
        val settings = loadNotebookSettings(notebookId).copy(notebookId = notebookId, notebookName = name)

        val serialized = serializeHistoryToJson(items)
        val obj = JSONObject().apply {
            put("version", 2)
            put("notebook_id", notebookId)
            put("notebook_name", name)
            put("notebookName", name)
            put("exported_at", System.currentTimeMillis())
            put("settings", settings.toExportSettingsJson())
            put("words", serialized)
            put("history", serialized)
        }
        return obj.toString(2)
    }

    /**
     * Exports a single notebook to a formatted JSON string.
     * Always reconciles live Primary state (including live Room items when exporting the active notebook)
     * so exported snapshots are never stale or incomplete.
     */
    @Synchronized
    fun exportNotebookToJsonString(
        notebookId: String,
        liveRoomItems: List<WordHistoryEntity>? = null
    ): String {
        val items = reconcileNotebookPrimaryHistory(notebookId, liveRoomItems)
        return buildNotebookJsonString(notebookId, items)
    }

    /**
     * Exports all saved primary notebooks into a single combined JSON string with a distinct record
     * per notebook (preserving each notebook's name, immutable identity, settings, and isolated entries,
     * including saved notebooks with zero words).
     */
    @Synchronized
    fun exportNotebooksCombinedJsonString(
        notebookIds: List<String> = emptyList(),
        activeLiveRoomItems: List<WordHistoryEntity>? = null
    ): String {
        val all = listAllNotebooks()
        val targets = if (notebookIds.isEmpty()) all else all.filter { it.id in notebookIds }
        val rootObj = JSONObject().apply {
            put("version", 2)
            put("exported_at", System.currentTimeMillis())
        }

        val usedRootKeys = mutableSetOf("version", "exported_at", "type", "description", "notebooks")
        val notebooksArray = JSONArray()
        for (nb in targets) {
            val cleanName = ExportSharingManager.stripNotebookPrefix(nb.name).ifBlank { nb.name }
            val items = reconcileNotebookPrimaryHistory(nb.id, activeLiveRoomItems)
            val settings = loadNotebookSettings(nb.id).copy(notebookId = nb.id, notebookName = cleanName)
            val serialized = serializeHistoryToJson(items)
            val sectionObj = JSONObject().apply {
                put("notebook_id", nb.id)
                put("notebook_name", cleanName)
                put("notebookName", cleanName)
                put("settings", settings.toExportSettingsJson())
                put("words", serialized)
                put("history", serialized)
            }
            notebooksArray.put(sectionObj)
            val mapKey = if (usedRootKeys.add(cleanName)) cleanName else "$cleanName (${nb.id})"
            usedRootKeys.add(mapKey)
            rootObj.put(mapKey, sectionObj)
        }
        rootObj.put("notebooks", notebooksArray)
        return rootObj.toString(2)
    }

    /**
     * Exports all (`notebookIds == null`) or selected (`notebookIds != null`) saved primary notebooks
     * as standalone JSON files into the `Notebooks/` subfolder of a SAF folder (treeUri),
     * ensuring distinct filenames so no exported notebook overwrites another.
     * Returns the count of successfully created JSON files.
     */
    fun exportNotebooksToTreeUri(
        context: Context,
        treeUri: Uri,
        notebookIds: List<String>? = null,
        activeLiveRoomItems: List<WordHistoryEntity>? = null
    ): Int {
        val all = listAllNotebooks()
        val targets = if (notebookIds == null) {
            all
        } else {
            val selectedSet = notebookIds.toSet()
            all.filter { it.id in selectedSet }
        }
        if (targets.isEmpty()) return 0

        val documentDir = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, treeUri) ?: return 0
        if (!documentDir.canWrite()) return 0

        val targetSubDir = if (documentDir.name?.equals(NOTEBOOKS_SUBFOLDER, ignoreCase = true) == true) {
            documentDir
        } else {
            // Also ensure Exports and System_Backups subfolders exist in the selected folder
            try {
                if (documentDir.findFile(EXPORTS_SUBFOLDER) == null) {
                    documentDir.createDirectory(EXPORTS_SUBFOLDER)
                }
                if (documentDir.findFile(SYSTEM_BACKUPS_SUBFOLDER) == null) {
                    documentDir.createDirectory(SYSTEM_BACKUPS_SUBFOLDER)
                }
            } catch (_: Exception) {}
            documentDir.findFile(NOTEBOOKS_SUBFOLDER)
                ?: documentDir.createDirectory(NOTEBOOKS_SUBFOLDER)
                ?: documentDir
        }

        val usedFileNamesLower = runCatching {
            targetSubDir.listFiles().mapNotNull { it.name?.lowercase(Locale.ROOT) }.toMutableSet()
        }.getOrElse { mutableSetOf() }

        var count = 0
        for (nb in targets) {
            try {
                val items = reconcileNotebookPrimaryHistory(nb.id, activeLiveRoomItems)
                val jsonString = buildNotebookJsonString(nb.id, items)

                val cleanName = ExportSharingManager.stripNotebookPrefix(nb.name).ifBlank { "Notizbuch" }
                val baseFileName = ExportSharingManager.buildNotebookFileName(cleanName, defaultName = "Notizbuch")
                val stem = baseFileName.removeSuffix(".json").removeSuffix(".JSON")
                var candidateFileName = baseFileName
                var suffix = 2
                while (!usedFileNamesLower.add(candidateFileName.lowercase(Locale.ROOT))) {
                    candidateFileName = "$stem ($suffix).json"
                    suffix++
                }

                val target = targetSubDir.createFile("application/json", candidateFileName)
                if (target != null && ExportSharingManager.saveJsonToUri(context, target.uri, jsonString)) count++
            } catch (e: Exception) {
                Log.e(TAG, "Error writing notebook ${nb.name} to tree URI", e)
            }
        }
        return count
    }

    /**
     * Resolves a non-conflicting notebook name by appending a suffix like (2), (3) if it already exists.
     */
    fun resolveUniqueNotebookName(baseName: String): String {
        val existingNames = listAllNotebooks().map { it.name.trim().lowercase() }.toSet()
        val cleanBase = ExportSharingManager.stripNotebookPrefix(baseName).trim().ifBlank { "Notizbuch" }
        if (!existingNames.contains(cleanBase.lowercase())) {
            return cleanBase
        }
        var counter = 2
        while (true) {
            val candidate = "$cleanBase ($counter)"
            if (!existingNames.contains(candidate.lowercase())) {
                return candidate
            }
            counter++
        }
    }

    /**
     * Parses an arbitrary JSON string into either a single notebook or multiple notebooks representation.
     * Supports both new formats (`Notebook_<Name>.json` with settings) and legacy formats (`<Name>.json`, `history.json`).
     * Automatically strips any `Notebook_` prefix from detected notebook names.
     */
    fun parseImportedJson(jsonString: String, fallbackFileName: String = "Importiertes_Notizbuch"): ImportedJsonResult {
        val trimmed = jsonString.trim()
        if (trimmed.isEmpty()) return ImportedJsonResult.EmptyOrInvalid

        val cleanFallback = ExportSharingManager.stripNotebookPrefix(
            fallbackFileName.removeSuffix(".json").removeSuffix(".JSON").trim()
        ).ifBlank { "Importiertes_Notizbuch" }

        try {
            // Case 1: Root is a JSON Array of words (legacy format)
            if (trimmed.startsWith("[")) {
                val items = parseJsonHistory(trimmed)
                return if (items.isNotEmpty()) {
                    ImportedJsonResult.SingleNotebook(cleanFallback, items, null)
                } else {
                    ImportedJsonResult.EmptyOrInvalid
                }
            }

            val rootObj = JSONObject(trimmed)

            // Case 2: Root object has "words" or "history" array directly (single notebook)
            if (rootObj.has("words") || rootObj.has("history")) {
                val wordsArray = rootObj.optJSONArray("words") ?: rootObj.optJSONArray("history")
                val rawName = rootObj.optString("notebook_name").ifBlank { rootObj.optString("notebookName") }.trim()
                val name = ExportSharingManager.stripNotebookPrefix(rawName).ifBlank { cleanFallback }
                val items = if (wordsArray != null) parseJsonHistory(wordsArray.toString()) else emptyList()
                val settingsObj = rootObj.optJSONObject("settings")
                val settings = if (settingsObj != null) NotebookSettings.parseFromExportSettingsJson(settingsObj, name) else null
                return if (items.isNotEmpty() || settings != null) {
                    ImportedJsonResult.SingleNotebook(name, items, settings)
                } else {
                    ImportedJsonResult.EmptyOrInvalid
                }
            }

            // Case 3: Root object contains "notebooks" array (combined export or combined Shield backup)
            val notebooksArray = rootObj.optJSONArray("notebooks")
            if (notebooksArray != null && notebooksArray.length() > 0) {
                val isCombinedShield = rootObj.optString("type").equals(COMBINED_SHIELD_BACKUP_TYPE, ignoreCase = true) ||
                    rootObj.optBoolean("is_shield_combined_backup", false)
                val packages = mutableListOf<ImportedNotebookPackage>()
                for (i in 0 until notebooksArray.length()) {
                    val itemObj = notebooksArray.optJSONObject(i) ?: continue
                    val itemNbId = itemObj.optString("notebook_id", itemObj.optString("notebookId", "")).trim()
                    val rawName = itemObj.optString("notebook_name").ifBlank { itemObj.optString("notebookName", "") }.trim()
                    val wordsArray = itemObj.optJSONArray("words") ?: itemObj.optJSONArray("history")
                    val items = if (wordsArray != null) parseJsonHistory(wordsArray.toString()) else emptyList()
                    val settingsObj = itemObj.optJSONObject("settings")
                    val preliminaryName = ExportSharingManager.stripNotebookPrefix(rawName).trim()
                    val parsedSettings = settingsObj?.let {
                        NotebookSettings.parseFromExportSettingsJson(it, preliminaryName)
                    }
                    val hasValidContentOrCustomSettings = items.isNotEmpty() ||
                        (parsedSettings != null && hasCustomNotebookSettings(parsedSettings))
                    val resolvedName = preliminaryName
                        .takeUnless { it.isBlank() || (isInternalUuidNotebookId(itemNbId) && it.equals(itemNbId, ignoreCase = true)) }
                        ?: if (hasValidContentOrCustomSettings) "Importiertes Notizbuch ${i + 1}" else ""
                    if (resolvedName.isBlank() || (!hasValidContentOrCustomSettings && isAppDefaultPlaceholderName(resolvedName))) {
                        continue
                    }
                    val settings = parsedSettings?.copy(notebookName = resolvedName) ?: if (isCombinedShield || itemNbId.isNotBlank() || rawName.isNotBlank()) {
                        NotebookSettings(notebookId = itemNbId, notebookName = resolvedName)
                    } else null
                    packages.add(ImportedNotebookPackage(resolvedName, items, settings))
                }
                return when {
                    packages.isEmpty() -> ImportedJsonResult.EmptyOrInvalid
                    isCombinedShield -> ImportedJsonResult.MultipleNotebooks(packages, isShieldCombinedBackup = true)
                    packages.size == 1 -> ImportedJsonResult.SingleNotebook(packages[0].name, packages[0].words, packages[0].settings)
                    else -> ImportedJsonResult.MultipleNotebooks(packages, isShieldCombinedBackup = false)
                }
            }

            // Case 4: Key-value map: { "Notebook1": { "settings": ..., "words": [...] }, ... }
            val packages = mutableListOf<ImportedNotebookPackage>()
            val keys = rootObj.keys()
            val metadataKeys = setOf("version", "exported_at", "type", "description", "is_shield_combined_backup", "notebooks")

            while (keys.hasNext()) {
                val key = keys.next()
                if (key in metadataKeys) continue
                val cleanKey = ExportSharingManager.stripNotebookPrefix(key).ifBlank { key }

                val value = rootObj.opt(key)
                if (value is JSONObject) {
                    val wordsArray = value.optJSONArray("words") ?: value.optJSONArray("history")
                    val items = if (wordsArray != null) parseJsonHistory(wordsArray.toString()) else emptyList()
                    val settingsObj = value.optJSONObject("settings")
                    val settings = if (settingsObj != null) NotebookSettings.parseFromExportSettingsJson(settingsObj, cleanKey) else null
                    if (items.isNotEmpty() || settings != null) {
                        packages.add(ImportedNotebookPackage(cleanKey, items, settings))
                    }
                } else if (value is JSONArray) {
                    val items = parseJsonHistory(value.toString())
                    if (items.isNotEmpty()) {
                        packages.add(ImportedNotebookPackage(cleanKey, items, null))
                    }
                }
            }

            return when {
                packages.size > 1 -> ImportedJsonResult.MultipleNotebooks(packages)
                packages.size == 1 -> ImportedJsonResult.SingleNotebook(packages[0].name, packages[0].words, packages[0].settings)
                else -> ImportedJsonResult.EmptyOrInvalid
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing imported JSON", e)
        }

        return ImportedJsonResult.EmptyOrInvalid
    }

    /**
     * Creates a new isolated saved notebook from imported content, preserving any existing
     * notebooks untouched and applying `"2 · Name"` numbering on case-insensitive name collision.
     */
    @Synchronized
    fun importSingleNotebookAsNew(
        name: String,
        words: List<WordHistoryEntity>,
        importedSettings: NotebookSettings? = null
    ): Notebook {
        ensureInitialized()
        val root = getRootDirectory()
        val rawImportName = ExportSharingManager.stripNotebookPrefix(name.trim()).trim()
        val cleanBaseName = if (rawImportName.isBlank() || isReservedPlaceholderName(rawImportName)) {
            "Importiertes Notizbuch"
        } else {
            rawImportName
        }
        val normalizedIncoming = words.filter { it.word.isNotBlank() && !it.word.trim().equals("null", ignoreCase = true) }

        val existingNamesLower = listAllNotebooks().map { it.name.trim().lowercase(Locale.ROOT) }.toSet()
        val finalDisplayName = buildNumericDuplicateName(cleanBaseName, existingNamesLower)

        val folderName = generateNotebookId()
        val targetDir = File(root, folderName)
        try {
            if (!targetDir.mkdirs() && !targetDir.isDirectory) {
                throw java.io.IOException("Failed creating directory $folderName")
            }

            val finalSettings = (importedSettings?.copy(
                notebookId = folderName,
                notebookName = finalDisplayName,
                customApiKey = "",
                openRouterApiKey = "",
                storageFolderUri = ""
            ) ?: NotebookSettings(notebookId = folderName, notebookName = finalDisplayName))

            val cleanWords = mergeItemsCumulatively(emptyList(), normalizedIncoming)
            writeAtomic(File(targetDir, SETTINGS_FILE_NAME), finalSettings.toJson())
            check(commitHistory(folderName, cleanWords)) { "Primary notebook write failed" }
            saveSystemBackupHistory(folderName, cleanWords)

            val notebook = Notebook(
                id = folderName,
                name = finalSettings.notebookName,
                lastModified = System.currentTimeMillis(),
                wordCount = cleanWords.size,
                settings = finalSettings
            )
            setActiveNotebookId(folderName)
            backupManager?.backupSingleNotebookNow(folderName)
            invalidatePrimaryCaches(folderName)
            val refreshedAll = readAllPrimaryNotebooksOrNull()
            if (refreshedAll != null) {
                saveVerifiedPrimarySnapshotJson(refreshedAll, commitSync = true)
            }
            return refreshedAll?.find { it.id == folderName } ?: notebook
        } catch (e: Exception) {
            runCatching { targetDir.deleteRecursively() }
            invalidatePrimaryCaches(folderName)
            throw e
        }
    }

    /**
     * Merges imported words into the currently active notebook without losing existing items,
     * resolving conflicts by newest timestamp and preventing duplication.
     */
    @Synchronized
    fun importSingleNotebookMergeActive(newWords: List<WordHistoryEntity>): List<WordHistoryEntity> {
        val activeId = getActiveNotebookId()
        check(activeId.isNotBlank()) { "Kein aktives Notizbuch vorhanden" }
        val importedKeys = newWords.map { normalizeHistoryKey(it.word, it.type) }
        clearDeletionTombstones(activeId, importedKeys)
        backupManager?.clearPendingDeletions(activeId, importedKeys)
        val current = loadActiveHistory()
        val merged = mergeItemsCumulatively(current, newWords.sortedBy { it.timestamp })
        check(saveActiveHistory(merged)) { "Could not save imported history" }
        backupManager?.backupSingleNotebookNow(activeId)
        return merged
    }

    /**
     * Imports multiple notebooks as separate individual notebooks.
     */
    fun importMultipleNotebooksSeparate(packages: List<ImportedNotebookPackage>): List<Notebook> {
        val importedList = mutableListOf<Notebook>()
        for (pkg in packages) {
            val nb = importSingleNotebookAsNew(pkg.name, pkg.words, pkg.settings)
            importedList.add(nb)
        }
        if (importedList.isNotEmpty()) {
            setActiveNotebookId(importedList.first().id)
        }
        return importedList
    }

    /**
     * Imports multiple notebooks combined as a single notebook.
     */
    fun importMultipleNotebooksAsSingle(
        name: String,
        allWords: List<WordHistoryEntity>,
        firstSettings: NotebookSettings? = null
    ): Notebook {
        return importSingleNotebookAsNew(name, mergeImportedHistory(allWords), firstSettings)
    }

    private fun sanitizeFileName(name: String): String {
        return name.replace(fileNameSanitizeRegex, "_").trim()
    }

    fun serializeHistoryToJson(items: List<WordHistoryEntity>): JSONArray {
        val jsonArray = JSONArray()
        for (item in items) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("word", item.word)
                put("type", item.type)
                put("data", item.data)
                put("timestamp", item.timestamp)
                put("gender", item.gender)
                put("genderArticle", item.genderArticle)
                put("meaningEnglish", item.meaningEnglish)
                put("rawJsonResult", item.rawJsonResult)
                put("translationLanguage", item.translationLanguage)
                put("manualTranslation", item.manualTranslation)
                put("manual_translation", item.manualTranslation)
                put("subtitles", item.manualTranslation)
                put("custom_translation", item.manualTranslation)
                if (item.type.equals("Verb", ignoreCase = true)) {
                    val details = extractVerbQuickDetails(item)
                    put("verb", details.verb.ifBlank { item.word })
                    put("auxiliary", details.auxiliary.removeSurrounding("(", ")"))
                    put("praeteritum", details.praeteritum)
                    put("partizip1", details.partizip1)
                    put("partizip2", details.partizip2)
                    put("verb_type", details.verbType)
                    put("separable", details.separable)
                    put("case_object", details.caseObject)
                    put("english", details.englishMeaning)
                } else {
                    val details = extractNounQuickDetails(item)
                    put("singular", details.singular)
                    put("plural", details.plural)
                    put("pluralNoun", details.plural)
                    put("genitive", details.genitiveSingular)
                    put("genitiveSingular", details.genitiveSingular)
                    put("dativePlural", details.dativePlural)
                    put("english", details.englishMeaning)
                }
            }
            jsonArray.put(obj)
        }
        return jsonArray
    }

    fun parseJsonHistory(jsonString: String): List<WordHistoryEntity> {
        val result = mutableListOf<WordHistoryEntity>()
        val trimmed = jsonString.trim()
        if (trimmed.isEmpty() || trimmed == "[]") return result

        try {
            val jsonArray = JSONArray(trimmed)
            val usedIds = HashSet<Long>(jsonArray.length())
            var nextFallbackId = 1L
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.optJSONObject(i) ?: continue
                val rawWord = obj.optSafeString("word").ifBlank {
                    obj.optSafeString("verb").ifBlank {
                        obj.optSafeString("infinitiv")
                    }
                }
                val explicitData = obj.optSafeString("data")
                val explicitRaw = obj.optSafeString("rawJsonResult")
                val baseJson = explicitData.ifBlank { explicitRaw }.ifBlank {
                    val clone = JSONObject(obj.toString())
                    clone.remove("data")
                    clone.remove("rawJsonResult")
                    clone.toString()
                }
                val data = explicitData.ifBlank { baseJson }
                val rawJsonResult = explicitRaw.ifBlank { data }
                val type = obj.optSafeString("type", "Nomen")
                val cleanWord = sanitizeHistoryWord(rawWord, data.ifBlank { rawJsonResult }, type)
                if (cleanWord.isBlank() || cleanWord.equals("null", ignoreCase = true)) {
                    continue // Skip and remove corrupted null records
                }
                val meaningEnglish = obj.optSafeString("meaningEnglish").ifBlank {
                    obj.optSafeString("english")
                }
                val gender = obj.optSafeString("gender").ifBlank {
                    obj.optSafeString("auxiliary")
                }
                val genderArticle = obj.optSafeString("genderArticle").ifBlank {
                    obj.optSafeString("partizip2")
                }
                val translationLanguage = obj.optSafeString("translationLanguage", "en")
                val manualTranslation = obj.optSafeString("manualTranslation")
                    .ifBlank { obj.optSafeString("manual_translation") }
                    .ifBlank { obj.optSafeString("subtitles") }
                    .ifBlank { obj.optSafeString("custom_translation") }

                var parsedId = obj.optLong("id", 0L)
                if (parsedId <= 0L || !usedIds.add(parsedId)) {
                    while (!usedIds.add(nextFallbackId)) {
                        nextFallbackId++
                    }
                    parsedId = nextFallbackId
                }

                result.add(
                    WordHistoryEntity(
                        id = parsedId,
                        word = cleanWord,
                        type = type,
                        data = data,
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                        gender = gender,
                        genderArticle = genderArticle,
                        meaningEnglish = meaningEnglish,
                        rawJsonResult = rawJsonResult,
                        translationLanguage = translationLanguage,
                        manualTranslation = manualTranslation
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing history json", e)
        }
        return result
    }
}

sealed class ImportedJsonResult {
    data class SingleNotebook(
        val detectedName: String,
        val words: List<WordHistoryEntity>,
        val settings: NotebookSettings? = null
    ) : ImportedJsonResult()

    data class MultipleNotebooks(
        val packages: List<ImportedNotebookPackage>,
        val isShieldCombinedBackup: Boolean = false
    ) : ImportedJsonResult() {
        val notebooks: Map<String, List<WordHistoryEntity>>
            get() = packages.associate { it.name to it.words }
    }

    object EmptyOrInvalid : ImportedJsonResult()
}
