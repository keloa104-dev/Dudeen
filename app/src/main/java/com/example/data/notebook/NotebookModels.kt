package com.example.data.notebook

import com.example.data.local.WordHistoryEntity
import org.json.JSONObject

/**
 * Settings specific to an individual learning notebook (Notizbuch).
 * Persisted in Documents/Deklination/Notizbücher/<NotebookFolder>/settings.json
 */
data class NotebookSettings(
    val notebookId: String = "",
    val notebookName: String = "",
    val themeColorId: String = "nat_fern",
    val themeMode: String = "auto", // "auto", "light", "dark"
    val selectedProvider: String = "GEMINI",
    val selectedModel: String = "",
    val customApiKey: String = "",
    val openRouterApiKey: String = "",
    val dailyRequestsRemaining: Int = 20,
    val totalDailyQuota: Int = 20,
    val ttsSpeed: Float = 1.0f,
    val bodyFontSize: Float = 9.0f,
    val headerFontSize: Float = 10.5f,
    val bodyColorHex: String = "#1F2937",
    val headerColorHex: String = "#1E3A8A",
    val fontFamilyName: String = "Roboto",
    val storageFolderUri: String = "",
    val appLanguage: String = "de",
    val translationLanguage: String = "en"
) {
    fun toJson(): String {
        val root = JSONObject()
        if (notebookId.isNotBlank()) {
            root.put("notebookId", notebookId)
        }
        root.put("notebookName", notebookName)
        root.put("appLanguage", appLanguage)
        root.put("translationLanguage", translationLanguage)

        val themeObj = JSONObject()
        themeObj.put("selectedColor", themeColorId)
        themeObj.put("themeMode", themeMode)
        root.put("theme", themeObj)

        val aiObj = JSONObject()
        aiObj.put("provider", selectedProvider)
        aiObj.put("modelId", selectedModel)
        aiObj.put("apiKey", customApiKey)
        aiObj.put("openRouterApiKey", openRouterApiKey)
        aiObj.put("dailyRequestsRemaining", dailyRequestsRemaining)
        aiObj.put("totalDailyQuota", totalDailyQuota)
        root.put("ai", aiObj)

        val ttsObj = JSONObject()
        ttsObj.put("defaultSpeed", ttsSpeed.toDouble())
        root.put("tts", ttsObj)

        val exportObj = JSONObject()
        exportObj.put("bodyFontSize", bodyFontSize.toDouble())
        exportObj.put("headerFontSize", headerFontSize.toDouble())
        exportObj.put("bodyColorHex", bodyColorHex)
        exportObj.put("headerColorHex", headerColorHex)
        exportObj.put("fontFamily", fontFamilyName)
        root.put("export", exportObj)

        val storageObj = JSONObject()
        storageObj.put("folderUri", storageFolderUri)
        root.put("storage", storageObj)

        return root.toString(2)
    }

    /**
     * Serializes notebook settings for export files (Full Backup).
     * Strictly EXCLUDES API keys and storage folder path for security & portability.
     */
    fun toExportSettingsJson(): JSONObject {
        val obj = JSONObject()
        if (notebookId.isNotBlank()) {
            obj.put("notebookId", notebookId)
        }
        obj.put("themeColorId", themeColorId)
        obj.put("themeMode", themeMode)
        obj.put("appLanguage", appLanguage)
        obj.put("translationLanguage", translationLanguage)
        obj.put("selectedProvider", selectedProvider)
        obj.put("selectedModel", selectedModel)
        obj.put("ttsSpeed", ttsSpeed.toDouble())
        obj.put("bodyFontSize", bodyFontSize.toDouble())
        obj.put("headerFontSize", headerFontSize.toDouble())
        obj.put("bodyColorHex", bodyColorHex)
        obj.put("headerColorHex", headerColorHex)
        obj.put("fontFamilyName", fontFamilyName)
        obj.put("dailyRequestsRemaining", dailyRequestsRemaining)
        obj.put("totalDailyQuota", totalDailyQuota)
        // API keys (customApiKey, openRouterApiKey) and storageFolderUri are intentionally excluded
        return obj
    }

    companion object {
        /**
         * Parses settings from an exported settings object.
         * Handles both flat export schema and nested settings.json schema.
         * Guarantees API keys and device storage URIs remain blank.
         */
        fun parseFromExportSettingsJson(obj: JSONObject, fallbackName: String = ""): NotebookSettings {
            return try {
                if (obj.has("theme") || obj.has("ai")) {
                    // Nested format (from raw settings.json)
                    val base = fromJson(obj.toString(), fallbackName)
                    base.copy(
                        customApiKey = "",
                        openRouterApiKey = "",
                        storageFolderUri = ""
                    )
                } else {
                    // Flat export package format
                    NotebookSettings(
                        notebookId = obj.optString("notebookId", obj.optString("notebook_id", "")),
                        notebookName = obj.optString("notebookName", obj.optString("notebook_name", "")).trim().ifBlank { fallbackName },
                        themeColorId = obj.optString("themeColorId", "")
                            .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                            ?: "nat_fern",
                        themeMode = obj.optString("themeMode", "auto"),
                        selectedProvider = obj.optString("selectedProvider", "GEMINI"),
                        selectedModel = obj.optString("selectedModel", ""),
                        customApiKey = "", // Excluded from export
                        openRouterApiKey = "", // Excluded from export
                        storageFolderUri = "", // Excluded from export
                        dailyRequestsRemaining = obj.optInt("dailyRequestsRemaining", 20),
                        totalDailyQuota = obj.optInt("totalDailyQuota", 20),
                        ttsSpeed = obj.optDouble("ttsSpeed", 1.0).toFloat(),
                        bodyFontSize = obj.optDouble("bodyFontSize", 9.0).toFloat(),
                        headerFontSize = obj.optDouble("headerFontSize", 10.5).toFloat(),
                        bodyColorHex = obj.optString("bodyColorHex", "#1F2937"),
                        headerColorHex = obj.optString("headerColorHex", "#1E3A8A"),
                        fontFamilyName = obj.optString("fontFamilyName", "Roboto"),
                        appLanguage = obj.optString("appLanguage", "de"),
                        translationLanguage = obj.optString("translationLanguage", "en")
                    )
                }
            } catch (e: Exception) {
                NotebookSettings(notebookName = fallbackName)
            }
        }

        fun fromJson(jsonString: String, fallbackName: String = ""): NotebookSettings {
            return try {
                val root = JSONObject(jsonString)
                val notebookId = root.optString("notebookId", root.optString("notebook_id", ""))
                val notebookName = root.optString("notebookName", root.optString("notebook_name", "")).trim().ifBlank { fallbackName }

                val themeObj = root.optJSONObject("theme")
                val themeColorId = themeObj?.optString("selectedColor", "")
                    ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                    ?: root.optString("themeColorId", "")
                        .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                    ?: "nat_fern"
                val themeMode = themeObj?.optString("themeMode", "auto")
                    ?: root.optString("themeMode", "auto")

                val aiObj = root.optJSONObject("ai")
                val selectedProvider = aiObj?.optString("provider", "GEMINI")
                    ?: root.optString("selectedProvider", "GEMINI")
                val selectedModel = aiObj?.optString("modelId", "")
                    ?: root.optString("selectedModel", "")
                val customApiKey = aiObj?.optString("apiKey", "")
                    ?: root.optString("customApiKey", "")
                val openRouterApiKey = aiObj?.optString("openRouterApiKey", "")
                    ?: root.optString("openRouterApiKey", "")
                val dailyRequestsRemaining = aiObj?.optInt("dailyRequestsRemaining", 20)
                    ?: root.optInt("dailyRequestsRemaining", 20)
                val totalDailyQuota = aiObj?.optInt("totalDailyQuota", 20)
                    ?: root.optInt("totalDailyQuota", 20)

                val ttsObj = root.optJSONObject("tts")
                val ttsSpeed = ttsObj?.optDouble("defaultSpeed", 1.0)?.toFloat()
                    ?: root.optDouble("ttsSpeed", 1.0).toFloat()

                val exportObj = root.optJSONObject("export")
                val bodyFontSize = exportObj?.optDouble("bodyFontSize", 9.0)?.toFloat() ?: 9.0f
                val headerFontSize = exportObj?.optDouble("headerFontSize", 10.5)?.toFloat() ?: 10.5f
                val bodyColorHex = exportObj?.optString("bodyColorHex", "#1F2937") ?: "#1F2937"
                val headerColorHex = exportObj?.optString("headerColorHex", "#1E3A8A") ?: "#1E3A8A"
                val fontFamilyName = exportObj?.optString("fontFamily", "Roboto") ?: "Roboto"

                val storageObj = root.optJSONObject("storage")
                val storageFolderUri = storageObj?.optString("folderUri", "")
                    ?: root.optString("storageFolderUri", "")

                val appLanguage = root.optString("appLanguage", "de").ifBlank { "de" }
                val translationLanguage = root.optString("translationLanguage", "en").ifBlank { "en" }

                NotebookSettings(
                    notebookId = notebookId,
                    notebookName = notebookName,
                    themeColorId = themeColorId,
                    themeMode = themeMode,
                    selectedProvider = selectedProvider,
                    selectedModel = selectedModel,
                    customApiKey = customApiKey,
                    openRouterApiKey = openRouterApiKey,
                    dailyRequestsRemaining = dailyRequestsRemaining,
                    totalDailyQuota = totalDailyQuota,
                    ttsSpeed = ttsSpeed,
                    bodyFontSize = bodyFontSize,
                    headerFontSize = headerFontSize,
                    bodyColorHex = bodyColorHex,
                    headerColorHex = headerColorHex,
                    fontFamilyName = fontFamilyName,
                    storageFolderUri = storageFolderUri,
                    appLanguage = appLanguage,
                    translationLanguage = translationLanguage
                )
            } catch (e: Exception) {
                NotebookSettings(notebookName = fallbackName)
            }
        }
    }
}

/**
 * Representation of a Notebook (autonomous study workbook).
 */
data class Notebook(
    val id: String, // Stable internal ID (directory name under Notizbücher/)
    val name: String, // Display name
    val lastModified: Long,
    val wordCount: Int = 0,
    val settings: NotebookSettings = NotebookSettings(notebookId = id, notebookName = name)
)

/**
 * Encapsulates a parsed notebook package from an export file.
 */
data class ImportedNotebookPackage(
    val name: String,
    val words: List<com.example.data.local.WordHistoryEntity>,
    val settings: NotebookSettings? = null
)

/**
 * Origin storage type for a discovered backup notebook snapshot.
 */
enum class BackupNotebookSourceType {
    SYSTEM_BACKUP,
    EXTERNAL_FOLDER
}

/**
 * Represents a notebook snapshot discovered inside Deklo's app-specific shield directory
 * or a registered external Backup folder.
 */
data class BackupNotebookEntry(
    val uniqueKey: String,
    val notebookId: String,
    val displayName: String,
    val wordCount: Int,
    val lastModified: Long,
    val themeColorId: String,
    val sourceType: BackupNotebookSourceType,
    val sourceLabel: String,
    val sourceFolderUri: String? = null,
    val fileName: String
)

data class ExternalBackupFolderScan(
    val folder: BackupFolder,
    val entries: List<BackupNotebookEntry>,
    val isReachable: Boolean,
    val errorMessage: String? = null
)

data class BackupScanSnapshot(
    val shieldEntries: List<BackupNotebookEntry> = emptyList(),
    val externalFolderScans: List<ExternalBackupFolderScan> = emptyList()
) {
    val allEntries: List<BackupNotebookEntry>
        get() = shieldEntries + externalFolderScans.flatMap { it.entries }
}

enum class PrimaryStorageType {
    APP_OWNED,
    EXTERNAL_SAF
}

data class DeletionPermissionState(
    val isGranted: Boolean = false,
    val storageType: PrimaryStorageType = PrimaryStorageType.APP_OWNED,
    val primaryDisplayPath: String = "",
    val expectedRootUriString: String? = null
) {
    val primaryLabel: String get() = primaryDisplayPath
    val expectedRootUri: String? get() = expectedRootUriString
}

sealed class RenameNotebookResult {
    data class Success(val notebook: Notebook) : RenameNotebookResult()
    object InvalidName : RenameNotebookResult()
    object ReservedPlaceholderName : RenameNotebookResult()
    data class DuplicateNameConflict(val targetName: String) : RenameNotebookResult() {
        val existingName: String get() = targetName
    }
    data class Failure(val message: String) : RenameNotebookResult() {
        val reason: String get() = message
    }
}

sealed class DeleteNotebookResult {
    object Success : DeleteNotebookResult()
    data class PermissionRequired(val state: DeletionPermissionState) : DeleteNotebookResult()
    data class Failure(val message: String) : DeleteNotebookResult() {
        val reason: String get() = message
    }
}

enum class SyncTargetType {
    MAIN_DATABASE,
    INTERNAL_NOTEBOOKS,
    SYSTEM_BACKUPS,
    EXTERNAL_HISTORY,
    EXTERNAL_PRIMARY_FOLDER,
    EXTERNAL_BACKUP_FOLDER
}

data class SyncTargetResult(
    val targetType: SyncTargetType,
    val displayName: String,
    val syncedItemCount: Int,
    val notebookCount: Int,
    val succeeded: Boolean,
    val errorMessage: String? = null
)

data class FullSyncReport(
    val isOverallSuccess: Boolean,
    val targets: List<SyncTargetResult>,
    val totalSynchronizedItems: Int,
    val completedAt: Long = System.currentTimeMillis()
)

enum class SyncDiscoverySource {
    PRIMARY_NOTEBOOKS,
    EXTERNAL_BACKUP_FOLDER,
    SYSTEM_BACKUP
}

data class SyncDiscoveryCandidate(
    val uniqueKey: String,
    val source: SyncDiscoverySource,
    val notebookId: String,
    val displayName: String,
    val wordCount: Int,
    val lastModified: Long,
    val themeColorId: String,
    val sourceLabel: String,
    val sourceFolderUri: String? = null,
    val fileName: String,
    val absoluteFilePath: String? = null
)

data class SyncDiscoveryGroup(
    val source: SyncDiscoverySource,
    val sourceLabel: String,
    val folderUri: String? = null,
    val candidates: List<SyncDiscoveryCandidate>
)

data class SyncDiscoveryResult(
    val groups: List<SyncDiscoveryGroup> = emptyList(),
    val inaccessibleFolderLabels: List<String> = emptyList()
) {
    val hasNewDiscoveries: Boolean get() = groups.any { it.candidates.isNotEmpty() }
    val totalCandidatesCount: Int get() = groups.sumOf { it.candidates.size }
}

enum class PrimaryNotebooksLoadState {
    LOADING,
    LOADED,
    UNAVAILABLE
}

data class PrimaryNotebooksStartupSnapshot(
    val loadState: PrimaryNotebooksLoadState,
    val notebooks: List<Notebook>,
    val activeNotebook: Notebook?,
    val unavailableReason: String? = null
)

data class PrimaryHistoryDisplayResult(
    val items: List<WordHistoryEntity>,
    val usedDisplayCache: Boolean = false,
    val externalPrimaryUnreachable: Boolean = false
)

data class BulkDeleteResult(
    val requestedCount: Int,
    val deletedCount: Int,
    val failedNames: List<String> = emptyList(),
    val errorMessage: String? = null,
    val permissionRequiredState: DeletionPermissionState? = null
)

