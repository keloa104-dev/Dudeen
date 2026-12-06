package com.example.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.LayoutDirection

/**
 * CompositionLocal providing the active application language code ("de", "en", or "ar")
 * across the entire UI tree. Defaults to "de".
 */
val LocalAppLanguage = staticCompositionLocalOf { "de" }

/**
 * Supported app languages for the application interface, settings, and notebooks management.
 */
enum class AppLanguage(
    val code: String,
    val displayName: String,
    val nativeName: String,
    val isRtl: Boolean
) {
    DE("de", "Deutsch", "Deutsch", false),
    EN("en", "English", "English", false),
    AR("ar", "العربية", "العربية", true);

    val layoutDirection: LayoutDirection
        get() = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    val nativeLabel: String
        get() = nativeName

    companion object {
        fun fromCode(code: String?): AppLanguage = when (code?.lowercase()?.trim()) {
            "en", "english", "engl" -> EN
            "ar", "arabic", "arabisch" -> AR
            else -> DE
        }
    }
}

/**
 * Comprehensive strings dictionary for the entire application interface, settings, and dialogs.
 */
class SettingsStrings(
    val language: AppLanguage,

    // Common actions
    val confirm: String,
    val cancel: String,
    val save: String,
    val delete: String,
    val close: String,
    val back: String,
    val searchPlaceholder: String,
    val all: String,
    val none: String,
    val words: String,
    val share: String,
    val saveToFile: String,
    val freeBadge: String,

    // Language Section in Settings
    val languageSectionTitle: String,
    val languageSectionSubtitle: String,
    val langGermanName: String,
    val langEnglishName: String,
    val langArabicName: String,

    // Translation Language Section
    val translationLanguageSectionTitle: String,
    val translationLanguageEnglish: String,
    val translationLanguageArabic: String,

    // Voice Search Language Section
    val voiceSearchLanguageSectionTitle: String,
    val voiceSearchLanguageGerman: String,
    val voiceSearchLanguageEnglish: String,

    // Application Settings (ApiKeyDialog)
    val settingsTitle: String,
    val aiSettingsSubtitle: String,
    val settingsBackDesc: String,
    val notebookLabelPrefix: String,
    val manageAllNotebooks: String,
    val themeModeTitle: String,
    val themeModeAuto: String,
    val themeModeLight: String,
    val themeModeDark: String,
    val aiProviderTitle: String,
    val geminiKeyLabel: String,
    val openRouterKeyLabel: String,
    val geminiKeyHint: String,
    val openRouterKeyHint: String,
    val apiKeyPlaceholder: String,
    val secureStorageNotice: String,
    val statusConfigured: String,
    val statusNotConfigured: String,
    val pasteKeyButton: String,
    val clearKeyButton: String,
    val showHideKeyDesc: String,
    val activeModelTitle: String,
    val selectModelButton: String,
    val refreshModelsButton: String,
    val loadingModelsStatus: String,
    val filterFreeOnly: String,
    val filterFlashOnly: String,
    val filterAllModels: String,
    val noModelsFound: String,
    val colorSchemeTitle: String,
    val themeMainColors: String,
    val themeBoldColors: String,
    val themeWarmEarth: String,
    val themeSlateSand: String,
    val themeMossSage: String,
    val themeOceanPetrol: String,
    val themePlumLavender: String,
    val historyStorageTitle: String,
    val currentFolderLabel: String,
    val noFolderSelected: String,
    val changeFolderButton: String,
    val defaultStorageNotice: String,
    val exportHistoryButton: String,
    val importHistoryButton: String,
    val replaceHistoryCheckbox: String,
    val clearHistoryButton: String,
    val clearHistoryDialogTitle: String,
    val clearHistoryDialogMessage: (count: Int) -> String,
    val testKeyButton: String,
    val saveAndCloseButton: String,
    val testingKeyStatus: String,
    val testKeySuccess: String,
    val testKeyFailure: String,
    val remainingUsageLabel: String,
    val remainingDailyRequests: (remaining: Int, total: Int) -> String,

    // Notizbücher Settings & Components
    val myNotebooksTitle: String,
    val activeNotebookBadge: String,
    val newNotebookButton: String,
    val newNotebookSubtitle: String,
    val manageNotebooksButton: String,
    val createNotebookTitle: String,
    val createNotebookPrompt: String,
    val notebookNameFieldLabel: String,
    val notebookColorLabel: String,
    val createButton: String,
    val notebookManagerTitle: String,
    val loadFromJsonButton: String,
    val loadFromJsonSubtitle: String,
    val exportOptionsSectionTitle: String,
    val exportSecurityNote: String,
    val exportAllCombinedTitle: String,
    val exportAllCombinedSubtitle: String,
    val exportAllSeparateTitle: String,
    val exportAllSeparateSubtitle: String,
    val exportSelectedTitle: String,
    val exportSelectedSubtitle: String,
    val activateNotebookAction: String,
    val renameNotebookAction: String,
    val exportNotebookJsonAction: String,
    val renameDialogTitle: String,
    val renameDialogFieldLabel: String,
    val deleteNotebookDialogTitle: String,
    val deleteNotebookDialogMessage: (name: String) -> String,
    val jsonExportDialogTitle: String,
    val jsonExportPrompt: String,
    val selectNotebooksDialogTitle: String,
    val selectNotebooksCount: (selected: Int, total: Int) -> String,
    val exportFormatLabel: String,
    val formatCombinedTitle: String,
    val formatCombinedSubtitle: String,
    val formatSeparateTitle: String,
    val formatSeparateSubtitle: String,
    val exportCountButton: (count: Int) -> String,
    val importSingleTitle: String,
    val importSinglePrompt: (words: Int) -> String,
    val importSingleNewNameLabel: String,
    val importSingleCreateNewButton: String,
    val importSingleMergeButton: String,
    val importMultiTitle: String,
    val importMultiPrompt: (notebookCount: Int, wordCount: Int, preview: String) -> String,
    val importMultiCombinedNameLabel: String,
    val importMultiSeparateButton: (count: Int) -> String,
    val importMultiCombinedButton: String,
    val postImportKeyTitle: String,
    val postImportKeyPrompt: (name: String) -> String,
    val postImportKeySkip: String,
    val postImportKeySave: String,
    val postImportKeyOpenSettings: String,
    val postImportSecurityNote: String,

    // Color Picker Dialog Strings
    val colorPickerTitle: String,
    val colorPickerTabPalette: String,
    val colorPickerTabWheel: String,
    val colorPickerStandardColors: String,
    val colorPickerCustomColors: String,
    val colorPickerNoCustomColors: String,
    val colorPickerAddCustomColor: String,
    val colorPickerAddButton: String,
    val colorPickerSaturation: String,
    val colorPickerBrightness: String,
    val colorPickerCancel: String,
    val colorPickerApply: String,
    val colorPickerInvalidHex: String,
    val colorPickerDeleteTitle: String,
    val colorPickerDeleteMessage: String,
    val colorPickerDeleteConfirm: String,

    // Storage Role (Primary vs Backup) & Backup Folders Strings
    val primaryStorageBadge: String,
    val backupStorageBadge: String,
    val setAsPrimaryAction: String,
    val setPrimaryConfirmTitle: String,
    val setPrimaryConfirmMessage: (name: String) -> String,
    val setPrimaryConfirmButton: String,
    val backupFoldersTitle: String,
    val backingUpStatus: String,
    val backupEmptyNotice: String,
    val backupStatusActive: String,
    val backupStatusUnreachable: String,
    val addFolderButton: String,
    val backupNowButton: String,
    val removeFolderDesc: String,
    val collapseDesc: String,
    val expandDesc: String,

    // Color Bottom Sheet (100 Themes)
    val colorSheetTitle: String,
    val colorSheetSubtitle: String,
    val colorModeLabel: String,
    val chooseColorGroupsLabel: String,
    val livePreviewLabel: String,
    val designRecommendationsTitle: String,
    val designRecommendationsBody: String,
    val applyButton: String,
    val confirmApplyButton: String,
    val doneButton: String,
    val defaultResetButton: String,

    // Print & Export Dialog + Font Size Picker + Nature Color Picker
    val exportDialogTitle: String,
    val exportScopeLabel: String,
    val exportFormatSectionLabel: String,
    val paperSizeOrientationLabel: String,
    val portraitOrientation: String,
    val landscapeOrientation: String,
    val typographyBodyTitle: String,
    val typographyHeaderTitle: String,
    val fileNameLabel: String,
    val fontSizeDialogTitle: String,
    val standardSizesLabel: String,
    val customSizeLabel: String,
    val fileSavedToast: String,
    val naturePickerTitle: String,
    val naturePickerSubtitle: String,
    val colorPreviewLabel: String,
    val colorModesLabel: String,
    val harmonySuggestionsTitle: String,
    val savedColorsTitle: String,
    val savedColorsSubtitle: String,
    val noSavedColorsText: String,
    val addNewColorLabel: String,
    val enterHexCodeLabel: String,
    val hexInputHelperText: String,
    val deleteColorPrompt: (hex: String) -> String,

    // History Sort Sheet
    val sortSheetTitle: String,
    val sortDirectionLabel: String,
    val sortCriterionLabel: String,
    val sortDateModeLabel: String,
    val sortDateAutomatic: String,
    val sortDateManual: String,
    val sortGenderSelectionLabel: String,

    // Main Screen, Search, History Section & Overlays
    val tabExpressions: String,
    val tabVerb: String,
    val tabVerbs: String,
    val tabNouns: String,
    val tabSentences: String,
    val tabWords: String,
    val tabAdjectives: String,
    val searchPlaceholderExpressions: String,
    val searchPlaceholderVerbs: String,
    val searchPlaceholderWords: String,
    val searchPlaceholderAdjectives: String,
    val searchButton: String,
    val stopButton: String,
    val speechSpeedTitle: String,
    val searchingWordsStatus: String,
    val searchingAdjectivesStatus: String,
    val searchingSentenceStatus: String,
    val searchingVerbStatus: String,
    val searchingNounStatus: String,
    val historyHeaderTitle: String,
    val historyClearButton: String,
    val historySearchPlaceholder: String,
    val historyEmptyNoMatchesTitle: String,
    val historyEmptyTitle: String,
    val historyEmptyNoMatchesSubtitle: (query: String) -> String,
    val historyEmptySubtitle: String,
    val resetSearchButton: String,
    val clearHistoryConfirmTitle: String,
    val clearHistoryConfirmText: String,
    val deleteHistoryItemConfirmTitle: String,
    val deleteHistoryItemConfirmText: String,
    val apiKeyBannerTitle: String,
    val apiKeyBannerSubtitle: String,
    val apiKeyBannerButton: String,
    val manualTranslationEditPlaceholder: String,
    val manualTranslationNewPlaceholder: String,
    val manualTranslationAddMorePlaceholder: String,
    val voiceSearchDesc: String,
    val voiceSearchPromptGerman: String,
    val voiceSearchPromptEnglish: String,
    val voiceSearchNotAvailable: String
) {
    fun wordsCount(count: Int): String = when (language) {
        AppLanguage.DE -> "$count Wörter"
        AppLanguage.EN -> if (count == 1) "1 word" else "$count words"
        AppLanguage.AR -> when {
            count == 1 -> "كلمة واحدة"
            count == 2 -> "كلمتان"
            count in 3..10 -> "$count كلمات"
            else -> "$count كلمة"
        }
    }

    fun historyCategories(): List<String> = listOf(
        all,
        tabNouns,
        tabVerbs,
        tabSentences,
        tabWords,
        tabAdjectives
    )

    fun colorCategoryName(categoryId: String, defaultName: String): String = when (language) {
        AppLanguage.EN -> when (categoryId) {
            "m3_classic" -> "Classic Themes"
            "bold_expressive" -> "Bold & Expressive Themes"
            "calm_soft" -> "Calm & Soft Colors"
            "warm_cozy" -> "Warm & Cozy Colors"
            "fresh_nature" -> "Fresh & Natural Colors"
            "modern_clean" -> "Modern & Clean Colors"
            "pastel_light" -> "Pastel & Light Colors"
            "deep_elegant" -> "Deep & Elegant Colors"
            "vibrant_energetic" -> "Vibrant & Energetic Colors"
            "minimal_neutral" -> "Minimal & Neutral Colors"
            "night_friendly" -> "Night-Friendly Colors"
            "creative_unique" -> "Creative & Unique Colors"
            else -> defaultName
        }
        AppLanguage.AR -> when (categoryId) {
            "m3_classic" -> "السمات الكلاسيكية"
            "bold_expressive" -> "ألوان قوية ومعبرة"
            "calm_soft" -> "ألوان هادئة وناعمة"
            "warm_cozy" -> "ألوان دافئة ومريحة"
            "fresh_nature" -> "ألوان طبيعية ومنعشة"
            "modern_clean" -> "ألوان عصرية ونظيفة"
            "pastel_light" -> "ألوان باستيل فاتحة"
            "deep_elegant" -> "ألوان عميقة وأنيقة"
            "vibrant_energetic" -> "ألوان حيوية ونشطة"
            "minimal_neutral" -> "ألوان محايدة وبسيطة"
            "night_friendly" -> "ألوان مريحة للعين ليلاً"
            "creative_unique" -> "ألوان إبداعية وفريدة"
            else -> defaultName
        }
        AppLanguage.DE -> defaultName
    }

    val exportActionDialogMessage: String get() = jsonExportPrompt
    val selectedNotebooksDialogTitle: String get() = selectNotebooksDialogTitle
    fun selectedCountOfTotal(selected: Int, total: Int): String = selectNotebooksCount(selected, total)
    val selectAll: String get() = all
    val selectNone: String get() = none
    val exportFormatCombined: String get() = formatCombinedTitle
    val exportFormatCombinedSubtitle: String get() = formatCombinedSubtitle
    val exportFormatSeparate: String get() = formatSeparateTitle
    val exportFormatSeparateSubtitle: String get() = formatSeparateSubtitle
    fun exportCountAction(count: Int): String = exportCountButton(count)
    fun importSingleMessage(words: Int): String = importSinglePrompt(words)
    val nameForNewNotebookLabel: String get() = importSingleNewNameLabel
    val importAsNewNotebookButton: String get() = importSingleCreateNewButton
    val mergeIntoActiveNotebookButton: String get() = importSingleMergeButton
    fun importMultiMessage(notebookCount: Int, wordCount: Int, names: List<String>): String =
        importMultiPrompt(notebookCount, wordCount, names.joinToString("\n• "))
    val nameIfSingleCombinedLabel: String get() = importMultiCombinedNameLabel
    fun importAllSeparateButton(count: Int): String = importMultiSeparateButton(count)
    val importAsOneCombinedButton: String get() = importMultiCombinedButton

    // Aliases for MainScreen, ApiKeyDialog, HistorySection, Overlays, and Controls
    val translationEnglishLabel: String get() = translationLanguageEnglish
    val translationArabicLabel: String get() = translationLanguageArabic
    val colorSchemeButtonDesc: String get() = colorSheetTitle
    val exportButtonDesc: String get() = exportDialogTitle
    fun apiKeyRequiredTitle(provider: com.example.data.ModelProvider): String = apiKeyBannerTitle.replace("%s", provider.displayName)
    val apiKeyRequiredSubtitle: String get() = apiKeyBannerSubtitle
    val settingsButtonLabel: String get() = apiKeyBannerButton
    val clearSearchInputDesc: String get() = clearKeyButton
    val cancelSearchDesc: String get() = stopButton
    val translatingWordsStatus: String get() = searchingWordsStatus
    val analyzingAdjectivesStatus: String get() = searchingAdjectivesStatus
    val translatingSentenceStatus: String get() = searchingSentenceStatus
    val analyzingConjugationStatus: String get() = searchingVerbStatus
    val analyzingDeclensionStatus: String get() = searchingNounStatus
    val historyTitle: String get() = historyHeaderTitle
    val clearHistoryDesc: String get() = clearHistoryButton
    val clearButton: String get() = historyClearButton
    val searchHistoryPlaceholder: String get() = historySearchPlaceholder
    val searchActionDesc: String get() = searchButton
    val sortActionDesc: String get() = sortSheetTitle
    val noMatchesTitle: String get() = historyEmptyNoMatchesTitle
    val noHistoryTitle: String get() = historyEmptyTitle
    fun noMatchesSubtitle(query: String): String = historyEmptyNoMatchesSubtitle(query)
    val noHistorySubtitle: String get() = historyEmptySubtitle
    val deleteEntryDialogTitle: String get() = deleteHistoryItemConfirmTitle
    val deleteEntryDialogMessage: String get() = deleteHistoryItemConfirmText
    val removeTranslationDesc: String get() = delete
    val editTranslationPlaceholder: String get() = manualTranslationEditPlaceholder
    val customTranslationPlaceholder: String get() = manualTranslationNewPlaceholder
    val addMoreTranslationPlaceholder: String get() = manualTranslationAddMorePlaceholder
    val decreaseFontSizeDesc: String get() = when (language) {
        AppLanguage.EN -> "Decrease"
        AppLanguage.AR -> "تصغير"
        AppLanguage.DE -> "Verkleinern"
    }
    val increaseFontSizeDesc: String get() = when (language) {
        AppLanguage.EN -> "Increase"
        AppLanguage.AR -> "تكبير"
        AppLanguage.DE -> "Vergrößern"
    }
    val speechTempoTitle: String get() = speechSpeedTitle
    val slowerDesc: String get() = when (language) {
        AppLanguage.EN -> "Slower"
        AppLanguage.AR -> "أبطأ"
        AppLanguage.DE -> "Langsamer"
    }
    val fasterDesc: String get() = when (language) {
        AppLanguage.EN -> "Faster"
        AppLanguage.AR -> "أسرع"
        AppLanguage.DE -> "Schneller"
    }

    val managerTabNotebooks: String get() = when (language) {
        AppLanguage.EN -> "Notebooks"
        AppLanguage.AR -> "الدفاتر"
        AppLanguage.DE -> "Notizbücher"
    }
    val managerTabBackups: String get() = when (language) {
        AppLanguage.EN -> "Backups"
        AppLanguage.AR -> "النسخ"
        AppLanguage.DE -> "Backups"
    }
    val managerTabExport: String get() = when (language) {
        AppLanguage.EN -> "Export"
        AppLanguage.AR -> "التصدير"
        AppLanguage.DE -> "Export"
    }
    val primaryNotebooksTab: String get() = when (language) {
        AppLanguage.EN -> "Primary"
        AppLanguage.AR -> "الأساسي"
        AppLanguage.DE -> "Primär"
    }
    val reserveNotebooksTab: String get() = when (language) {
        AppLanguage.EN -> "Reserve Storage"
        AppLanguage.AR -> "التخزين الاحتياطي"
        AppLanguage.DE -> "Reserve"
    }
    val backupNotebooksTab: String get() = when (language) {
        AppLanguage.EN -> "Backup"
        AppLanguage.AR -> "الباكاب"
        AppLanguage.DE -> "Backup"
    }
    val reserveNotebooksEmpty: String get() = when (language) {
        AppLanguage.EN -> "No reserve notebooks found in internal System_Backups."
        AppLanguage.AR -> "لا توجد دفاتر في التخزين الاحتياطي الداخلي (System_Backups)."
        AppLanguage.DE -> "Keine Reserve-Notizbücher im internen Speicher (System_Backups) gefunden."
    }
    val backupNotebooksEmpty: String get() = when (language) {
        AppLanguage.EN -> "No backup notebooks found in selected backup folders."
        AppLanguage.AR -> "لم يتم العثور على دفاتر في مجلدات النسخ الاحتياطي (الباكاب)."
        AppLanguage.DE -> "Keine Backup-Notizbücher in den ausgewählten Backup-Ordnern gefunden."
    }
    val backupNotebooksLoading: String get() = when (language) {
        AppLanguage.EN -> "Scanning backup notebooks..."
        AppLanguage.AR -> "جارٍ فحص الدفاتر الاحتياطية..."
        AppLanguage.DE -> "Suche Backup-Notizbücher..."
    }
    val promoteBackupConfirmTitle: String get() = when (language) {
        AppLanguage.EN -> "Activate Backup as Primary?"
        AppLanguage.AR -> "تفعيل النسخة الاحتياطية كأساسي؟"
        AppLanguage.DE -> "Backup als Primär aktivieren?"
    }
    fun promoteBackupConfirmMessage(name: String, source: String, words: Int): String = when (language) {
        AppLanguage.EN -> "Do you want to promote '$name' ($words words) from '$source' as the active Primary notebook? Its contents will become the clean baseline for both Primary and Backups with no retroactive deletions."
        AppLanguage.AR -> "هل تريد تفعيل '$name' ($words كلمة) من '$source' كدفتر أساسي نشط؟ ستُعتمد محتوياته فوراً كخط أساس نظيف للتخزين الأساسي والاحتياطي دون أي حذف بأثر رجعي."
        AppLanguage.DE -> "Möchten Sie '$name' ($words Wörter) aus '$source' als aktives Primär-Notizbuch übernehmen? Der aktuelle Stand wird ohne rückwirkende Löschungen als neue saubere Basis für Primär und Backups gesetzt."
    }
    val exportTableColorTitle: String get() = when (language) {
        AppLanguage.EN -> "Table Color (Background)"
        AppLanguage.AR -> "لون الجدول (الخلفية)"
        AppLanguage.DE -> "Tabellenfarbe (Hintergrund)"
    }
    val exportTableColorDefaultNeutral: String get() = when (language) {
        AppLanguage.EN -> "Default Neutral"
        AppLanguage.AR -> "افتراضي محايد"
        AppLanguage.DE -> "Standard Neutral"
    }
    val exportTableColorWheelAction: String get() = when (language) {
        AppLanguage.EN -> "Color Wheel"
        AppLanguage.AR -> "عجلة الألوان"
        AppLanguage.DE -> "Farbrad"
    }
    val exportTableColorUntouchedTextHint: String get() = when (language) {
        AppLanguage.EN -> "4-Tier Hierarchy"
        AppLanguage.AR -> "نظام هرمي رباعي"
        AppLanguage.DE -> "4-Stufen-Hierarchie"
    }
    val exportTableHeaderCaption: String get() = when (language) {
        AppLanguage.EN -> "Header"
        AppLanguage.AR -> "الترويسة"
        AppLanguage.DE -> "Kopfzeile"
    }
    val exportTableColorModeCalm: String get() = when (language) {
        AppLanguage.EN -> "Calm Tones"
        AppLanguage.AR -> "الألوان الهادئة"
        AppLanguage.DE -> "Sanfte Töne"
    }
    val exportTableColorModeVivid: String get() = when (language) {
        AppLanguage.EN -> "Actual Color"
        AppLanguage.AR -> "اللون الفعلي"
        AppLanguage.DE -> "Originalfarbe"
    }
    val exportFontColorLabel: String get() = when (language) {
        AppLanguage.EN -> "Font Color"
        AppLanguage.AR -> "لون الخط"
        AppLanguage.DE -> "Schriftfarbe"
    }
    val exportColorResetDefault: String get() = when (language) {
        AppLanguage.EN -> "Reset"
        AppLanguage.AR -> "افتراضي"
        AppLanguage.DE -> "Standard"
    }

    // ------------------------------------------------------------------
    // Live Gemini Model Discovery & Dual Failure-Domain Localization (v48)
    // ------------------------------------------------------------------

    val unsavedKeySaveHint: String get() = when (language) {
        AppLanguage.EN -> "Using entered key for preview — tap Confirm to save."
        AppLanguage.AR -> "يتم استخدام المفتاح المُدخل للمعاينة — اضغط تأكيد لحفظه."
        AppLanguage.DE -> "Vorschau mit eingegebenem Schlüssel — zum Speichern Bestätigen tippen."
    }

    val refreshModelsTooltip: String get() = when (language) {
        AppLanguage.EN -> "Refresh live models"
        AppLanguage.AR -> "تحديث النماذج المباشر"
        AppLanguage.DE -> "Live-Modelle aktualisieren"
    }

    val retryActionLabel: String get() = when (language) {
        AppLanguage.EN -> "Retry"
        AppLanguage.AR -> "إعادة المحاولة"
        AppLanguage.DE -> "Erneut"
    }

    val detailsToggleShow: String get() = when (language) {
        AppLanguage.EN -> "Tap for details"
        AppLanguage.AR -> "عرض التفاصيل"
        AppLanguage.DE -> "Details anzeigen"
    }

    val detailsToggleHide: String get() = when (language) {
        AppLanguage.EN -> "Hide details"
        AppLanguage.AR -> "إخفاء التفاصيل"
        AppLanguage.DE -> "Details ausblenden"
    }

    val copyDiagnosticsLabel: String get() = when (language) {
        AppLanguage.EN -> "Copy diagnostics"
        AppLanguage.AR -> "نسخ التشخيص"
        AppLanguage.DE -> "Diagnose kopieren"
    }

    val diagnosticsCopiedLabel: String get() = when (language) {
        AppLanguage.EN -> "Diagnostics copied"
        AppLanguage.AR -> "تم نسخ التشخيص"
        AppLanguage.DE -> "Diagnose kopiert"
    }

    val aliasBadgeLabel: String get() = when (language) {
        AppLanguage.EN -> "Alias"
        AppLanguage.AR -> "مستعار"
        AppLanguage.DE -> "Alias"
    }

    val previewBadgeLabel: String get() = when (language) {
        AppLanguage.EN -> "Preview"
        AppLanguage.AR -> "معاينة"
        AppLanguage.DE -> "Vorschau"
    }

    val defaultBadgeLabel: String get() = when (language) {
        AppLanguage.EN -> "Default"
        AppLanguage.AR -> "افتراضي"
        AppLanguage.DE -> "Standard"
    }

    val defaultModelUnavailableNotice: String get() = when (language) {
        AppLanguage.EN -> "Default model unavailable — using active working model."
        AppLanguage.AR -> "النموذج الافتراضي غير متاح حالياً — يتم استخدام النموذج النشط."
        AppLanguage.DE -> "Standardmodell nicht verfügbar — aktives Modell wird verwendet."
    }

    fun failoverSwitchMessage(activeModel: String, requestedModel: String): String = when (language) {
        AppLanguage.EN -> "Automatically switched to $activeModel"
        AppLanguage.AR -> "تم التبديل تلقائياً إلى $activeModel"
        AppLanguage.DE -> "Automatisch zu $activeModel gewechselt"
    }

    fun keySourceDisplayName(keySource: com.example.data.KeySource): String = when (keySource) {
        com.example.data.KeySource.BUILT_IN -> when (language) {
            AppLanguage.EN -> "the built-in Gemini key"
            AppLanguage.AR -> "مفتاح Gemini المدمج"
            AppLanguage.DE -> "der integrierte Gemini-Schlüssel"
        }
        com.example.data.KeySource.USER -> when (language) {
            AppLanguage.EN -> "your Gemini API key"
            AppLanguage.AR -> "مفتاح Gemini الخاص بك"
            AppLanguage.DE -> "Ihr Gemini-API-Schlüssel"
        }
        com.example.data.KeySource.NONE -> when (language) {
            AppLanguage.EN -> "a Gemini API key"
            AppLanguage.AR -> "مفتاح Gemini API"
            AppLanguage.DE -> "ein Gemini-API-Schlüssel"
        }
    }

    fun formatCatalogAge(timestampMillis: Long, nowMillis: Long): String {
        if (timestampMillis <= 0L) {
            return when (language) {
                AppLanguage.EN -> "unknown time"
                AppLanguage.AR -> "وقت غير معروف"
                AppLanguage.DE -> "unbekannt"
            }
        }
        val elapsedMinutes = ((nowMillis - timestampMillis).coerceAtLeast(0L)) / 60_000L
        return when {
            elapsedMinutes < 1L -> when (language) {
                AppLanguage.EN -> "just now"
                AppLanguage.AR -> "الآن"
                AppLanguage.DE -> "gerade eben"
            }
            elapsedMinutes < 60L -> when (language) {
                AppLanguage.EN -> "${elapsedMinutes}m ago"
                AppLanguage.AR -> "منذ $elapsedMinutes د"
                AppLanguage.DE -> "vor $elapsedMinutes Min."
            }
            elapsedMinutes < 24L * 60L -> {
                val hours = elapsedMinutes / 60L
                when (language) {
                    AppLanguage.EN -> "${hours}h ago"
                    AppLanguage.AR -> "منذ $hours س"
                    AppLanguage.DE -> "vor $hours Std."
                }
            }
            else -> {
                val days = elapsedMinutes / (24L * 60L)
                when (language) {
                    AppLanguage.EN -> "${days}d ago"
                    AppLanguage.AR -> "منذ $days ي"
                    AppLanguage.DE -> "vor $days T."
                }
            }
        }
    }

    fun catalogStatusMessage(
        state: com.example.data.CatalogUiState,
        nowMillis: Long = System.currentTimeMillis()
    ): String = when (state) {
        is com.example.data.CatalogUiState.Saved -> when (language) {
            AppLanguage.AR -> "قائمة محفوظة • ${formatCatalogAge(state.fetchedAtMillis, nowMillis)}"
            AppLanguage.DE -> "Gespeicherte Liste • ${formatCatalogAge(state.fetchedAtMillis, nowMillis)}"
            AppLanguage.EN -> "Saved list • ${formatCatalogAge(state.fetchedAtMillis, nowMillis)}"
        }
        is com.example.data.CatalogUiState.Loading -> loadingModelsStatus

        is com.example.data.CatalogUiState.Fresh -> {
            val age = formatCatalogAge(state.fetchedAtMillis, nowMillis)
            when (language) {
                AppLanguage.EN -> "${state.count} live models • Updated $age"
                AppLanguage.AR -> "${state.count} نموذجاً متاحاً • التحديث: $age"
                AppLanguage.DE -> "${state.count} Live-Modelle • Aktualisiert $age"
            }
        }

        is com.example.data.CatalogUiState.CachedFallback -> {
            val age = formatCatalogAge(state.cachedAtMillis, nowMillis)
            val staleTag = if (state.isStale) {
                when (language) {
                    AppLanguage.EN -> " (Stale cache)"
                    AppLanguage.AR -> " (قائمة قديمة)"
                    AppLanguage.DE -> " (Veraltet)"
                }
            } else ""
            when (state.reason) {
                com.example.data.CatalogFallbackReason.KEY_CHANGED -> when (language) {
                    AppLanguage.EN -> "API key changed — showing previously saved list ($age) until refreshed."
                    AppLanguage.AR -> "تم تغيير مفتاح API — يتم عرض القائمة المحفوظة مسبقاً ($age) حتى يتم التحديث."
                    AppLanguage.DE -> "API-Schlüssel geändert — zeige zuvor gespeicherte Liste ($age) bis zur Aktualisierung."
                }
                com.example.data.CatalogFallbackReason.OFFLINE -> when (language) {
                    AppLanguage.EN -> "Offline — showing saved list ($age)$staleTag. Text generation requires an internet connection."
                    AppLanguage.AR -> "غير متصل — يتم عرض القائمة المحفوظة ($age)$staleTag. توليد النصوص يتطلب اتصالاً بالإنترنت."
                    AppLanguage.DE -> "Offline — gespeicherte Liste ($age)$staleTag. Textgenerierung erfordert eine Internetverbindung."
                }
                com.example.data.CatalogFallbackReason.AUTH_ERROR -> {
                    val keyDesc = keySourceDisplayName(state.keySource)
                    when (language) {
                        AppLanguage.EN -> "Key rejected ($keyDesc) — showing saved list ($age)$staleTag. Update key to generate text."
                        AppLanguage.AR -> "تم رفض المفتاح ($keyDesc) — يتم عرض القائمة المحفوظة ($age)$staleTag. حدّث المفتاح لتوليد النصوص."
                        AppLanguage.DE -> "Schlüssel abgelehnt ($keyDesc) — gespeicherte Liste ($age)$staleTag. Gültigen Schlüssel für Textgenerierung eingeben."
                    }
                }
                com.example.data.CatalogFallbackReason.MISSING_KEY -> when (language) {
                    AppLanguage.EN -> "No API key configured — showing saved list ($age)$staleTag. Text generation requires a key and connection."
                    AppLanguage.AR -> "لا يوجد مفتاح API — يتم عرض القائمة المحفوظة ($age)$staleTag. توليد النصوص يتطلب مفتاحاً واتصالاً."
                    AppLanguage.DE -> "Kein API-Schlüssel — gespeicherte Liste ($age)$staleTag. Textgenerierung erfordert Schlüssel und Verbindung."
                }
                com.example.data.CatalogFallbackReason.SERVER_ERROR -> when (language) {
                    AppLanguage.EN -> "Refresh failed • Saved list ($age)"
                    AppLanguage.AR -> "تعذّر التحديث • آخر قائمة محفوظة ($age)"
                    AppLanguage.DE -> "Abruf fehlgeschlagen • Gespeicherte Liste ($age)"
                } + state.detailMessage?.let { " • $it" }.orEmpty()
                com.example.data.CatalogFallbackReason.EMPTY_COMPATIBLE -> when (language) {
                    AppLanguage.EN -> "No compatible text models returned by Google — showing your last saved list."
                    AppLanguage.AR -> "لم يُرجع Google نماذج نصوص متوافقة — يتم عرض آخر قائمة محفوظة."
                    AppLanguage.DE -> "Keine kompatiblen Textmodelle von Google zurückgegeben — zeige zuletzt gespeicherte Liste."
                }
            }
        }

        is com.example.data.CatalogUiState.MissingKey -> when (language) {
            AppLanguage.EN -> "Add a Gemini API key to load live models."
            AppLanguage.AR -> "أضف مفتاح Gemini API لجلب النماذج المتاحة مباشرة."
            AppLanguage.DE -> "Fügen Sie einen Gemini-API-Schlüssel hinzu, um Live-Modelle zu laden."
        }

        is com.example.data.CatalogUiState.AuthError -> {
            val keyDesc = keySourceDisplayName(state.keySource)
            when (language) {
                AppLanguage.EN -> "Authentication failed (401/403): $keyDesc was rejected."
                AppLanguage.AR -> "فشلت المصادقة (401/403): تم رفض $keyDesc."
                AppLanguage.DE -> "Authentifizierung fehlgeschlagen (401/403): $keyDesc wurde abgelehnt."
            }
        }

        is com.example.data.CatalogUiState.Offline -> when (language) {
            AppLanguage.EN -> "Offline — connect to the internet to load live Gemini models. Text generation requires a connection."
            AppLanguage.AR -> "غير متصل — اتصل بالإنترنت لجلب نماذج Gemini المتاحة. توليد النصوص يتطلب اتصالاً بالإنترنت."
            AppLanguage.DE -> "Offline — Internetverbindung herstellen, um Live-Modelle zu laden. Textgenerierung erfordert eine Verbindung."
        }

        is com.example.data.CatalogUiState.ServerError -> {
            val codeSuffix = state.statusCode?.let { " ($it)" }.orEmpty()
            when (language) {
                AppLanguage.EN -> "Catalog request failed$codeSuffix"
                AppLanguage.AR -> "تعذّر جلب القائمة$codeSuffix"
                AppLanguage.DE -> "Katalogabruf fehlgeschlagen$codeSuffix"
            } + state.message?.let { " • $it" }.orEmpty()
        }

        is com.example.data.CatalogUiState.EmptyCompatible -> if (state.hasPreviousCache) {
            when (language) {
                AppLanguage.EN -> "No compatible text models returned by Google — showing your last saved list."
                AppLanguage.AR -> "لم يُرجع Google نماذج نصوص متوافقة — يتم عرض آخر قائمة محفوظة."
                AppLanguage.DE -> "Keine kompatiblen Textmodelle von Google zurückgegeben — zeige zuletzt gespeicherte Liste."
            }
        } else {
            when (language) {
                AppLanguage.EN -> "No models available — connect or add a key."
                AppLanguage.AR -> "لا توجد نماذج متاحة — اتصل بالإنترنت أو أضف مفتاحاً."
                AppLanguage.DE -> "Keine Modelle verfügbar — Verbindung herstellen oder Schlüssel hinzufügen."
            }
        }

        is com.example.data.CatalogUiState.CorruptCache -> when (language) {
            AppLanguage.EN -> "Saved model cache was corrupted and cleared. Refresh to fetch live models."
            AppLanguage.AR -> "تلفَت ذاكرة النماذج المحفوظة وتم مسحها. حدّث القائمة لجلب النماذج الحية."
            AppLanguage.DE -> "Gespeicherter Modell-Cache war beschädigt und wurde gelöscht. Bitte aktualisieren."
        }
    }

    fun generationErrorMessage(state: com.example.data.GenerationErrorState,
        provider: com.example.data.ModelProvider = com.example.data.ModelProvider.GEMINI): String = when (state) {
        is com.example.data.GenerationErrorState.MissingKey -> apiKeyRequiredTitle(provider)

        is com.example.data.GenerationErrorState.Offline,
        is com.example.data.GenerationErrorState.Timeout -> when (language) {
            AppLanguage.EN -> "Unable to reach ${provider.displayName}. Check your connection."
            AppLanguage.AR -> "تعذر الاتصال بـ ${provider.displayName}. تحقق من الإنترنت."
            AppLanguage.DE -> "Keine Verbindung zu ${provider.displayName}. Prüfe dein Internet."
        }

        is com.example.data.GenerationErrorState.AuthError -> {
            val keyDesc = if (provider == com.example.data.ModelProvider.GEMINI) keySourceDisplayName(state.keySource) else provider.displayName
            when (language) {
                AppLanguage.EN -> "API key rejected ($keyDesc). Update key in Settings."
                AppLanguage.AR -> "تم رفض مفتاح API ($keyDesc). يرجى تحديث المفتاح في الإعدادات."
                AppLanguage.DE -> "API-Schlüssel abgelehnt ($keyDesc). Bitte in den Einstellungen prüfen."
            }
        }

        is com.example.data.GenerationErrorState.SafetyBlocked -> when (language) {
            AppLanguage.EN -> "Response was blocked by safety filters."
            AppLanguage.AR -> "تم حظر الرد بواسطة فلاتر الأمان."
            AppLanguage.DE -> "Antwort wurde durch Sicherheitsfilter blockiert."
        }

        is com.example.data.GenerationErrorState.QuotaExceeded -> when (language) {
            AppLanguage.EN -> "Rate limit reached. Please wait a moment and try again."
            AppLanguage.AR -> "تم بلوغ حد الطلبات مؤقتاً. يرجى المحاولة بعد قليل."
            AppLanguage.DE -> "Anfragelimit vorübergehend erreicht. Bitte kurz warten."
        }

        is com.example.data.GenerationErrorState.ServerOverloaded -> when (language) {
            AppLanguage.EN -> "${provider.displayName} servers are temporarily experiencing high demand. All available models were tried — please try again shortly."
            AppLanguage.AR -> "خادم ${provider.displayName} مزدحم مؤقتاً. تمت تجربة جميع النماذج المتاحة، يرجى المحاولة بعد قليل."
            AppLanguage.DE -> "${provider.displayName}-Server vorübergehend überlastet. Alle verfügbaren Modelle wurden getestet – bitte später erneut versuchen."
        }

        is com.example.data.GenerationErrorState.FormatRejected -> when (language) {
            AppLanguage.EN -> "Request format rejected by ${provider.displayName}. Check details or choose another model."
            AppLanguage.AR -> "تم رفض صيغة الطلب من ${provider.displayName}. تحقق من التفاصيل أو اختر نموذجاً آخر."
            AppLanguage.DE -> "Anfrageformat abgelehnt. Details prüfen oder ein anderes Modell wählen."
        }

        is com.example.data.GenerationErrorState.ModelNotFound,
        is com.example.data.GenerationErrorState.BadRequest,
        is com.example.data.GenerationErrorState.ServerError,
        is com.example.data.GenerationErrorState.AllCandidatesFailed -> when (language) {
            AppLanguage.EN -> "Generation failed. Please try again."
            AppLanguage.AR -> "فشل التوليد. يرجى المحاولة مرة أخرى."
            AppLanguage.DE -> "Generierung fehlgeschlagen. Bitte erneut versuchen."
        }
    }

    val syncNowButton: String get() = when (language) {
        AppLanguage.EN -> "Sync"
        AppLanguage.AR -> "مزامنة"
        AppLanguage.DE -> "Sync"
    }
    val syncNowDesc: String get() = when (language) {
        AppLanguage.EN -> "Full synchronization"
        AppLanguage.AR -> "مزامنة شاملة"
        AppLanguage.DE -> "Vollständige Synchronisierung"
    }
    val syncingStatusLabel: String get() = when (language) {
        AppLanguage.EN -> "Syncing..."
        AppLanguage.AR -> "جارٍ المزامنة..."
        AppLanguage.DE -> "Synchronisiere..."
    }
    val syncSummarySuccessTitle: String get() = when (language) {
        AppLanguage.EN -> "Synchronization Complete"
        AppLanguage.AR -> "اكتملت المزامنة بنجاح"
        AppLanguage.DE -> "Synchronisierung abgeschlossen"
    }
    val syncSummaryFailureTitle: String get() = when (language) {
        AppLanguage.EN -> "Synchronization Incomplete"
        AppLanguage.AR -> "المزامنة غير مكتملة"
        AppLanguage.DE -> "Synchronisierung unvollständig"
    }
    fun syncSummarySuccessSubtitle(locationCount: Int): String = when (language) {
        AppLanguage.EN -> "All $locationCount storage locations verified and synchronized."
        AppLanguage.AR -> "تم التحقق من جميع مواقع التخزين ($locationCount) ومزامنتها بالكامل."
        AppLanguage.DE -> "Alle $locationCount Speicherorte wurden verifiziert und synchronisiert."
    }
    fun syncSummaryFailureSubtitle(failedCount: Int, totalCount: Int): String = when (language) {
        AppLanguage.EN -> "$failedCount of $totalCount locations failed or could not be reached."
        AppLanguage.AR -> "فشل أو تعذر الوصول إلى $failedCount من أصل $totalCount موقع تخزين."
        AppLanguage.DE -> "$failedCount von $totalCount Speicherorten fehlgeschlagen oder nicht erreichbar."
    }
    fun syncTargetLabel(type: com.example.data.notebook.SyncTargetType): String = when (type) {
        com.example.data.notebook.SyncTargetType.MAIN_DATABASE -> when (language) {
            AppLanguage.EN -> "Main History"
            AppLanguage.AR -> "السجل الرئيسي"
            AppLanguage.DE -> "Hauptverlauf"
        }
        com.example.data.notebook.SyncTargetType.INTERNAL_NOTEBOOKS -> when (language) {
            AppLanguage.EN -> "Internal Notebooks"
            AppLanguage.AR -> "الدفاتر الداخلية"
            AppLanguage.DE -> "Interne Notizbücher"
        }
        com.example.data.notebook.SyncTargetType.SYSTEM_BACKUPS -> when (language) {
            AppLanguage.EN -> "Internal System Backups"
            AppLanguage.AR -> "النسخ الاحتياطي الداخلي للنظام"
            AppLanguage.DE -> "Interne System-Backups"
        }
        com.example.data.notebook.SyncTargetType.EXTERNAL_HISTORY -> when (language) {
            AppLanguage.EN -> "History Storage File"
            AppLanguage.AR -> "ملف تخزين السجل"
            AppLanguage.DE -> "Verlaufsspeicher"
        }
        com.example.data.notebook.SyncTargetType.EXTERNAL_PRIMARY_FOLDER -> when (language) {
            AppLanguage.EN -> "External Primary Folder"
            AppLanguage.AR -> "المجلد الأساسي الخارجي"
            AppLanguage.DE -> "Externer Primär-Ordner"
        }
        com.example.data.notebook.SyncTargetType.EXTERNAL_BACKUP_FOLDER -> when (language) {
            AppLanguage.EN -> "External Backup Folder"
            AppLanguage.AR -> "مجلد النسخ الاحتياطي الخارجي"
            AppLanguage.DE -> "Externer Backup-Ordner"
        }
    }
    fun syncTargetItemsCount(items: Int, notebooks: Int): String = when (language) {
        AppLanguage.EN -> if (notebooks > 1) "$items items • $notebooks notebooks" else "$items items synced"
        AppLanguage.AR -> if (notebooks > 1) "$items عنصر • $notebooks دفاتر" else "$items عنصر متزامن"
        AppLanguage.DE -> if (notebooks > 1) "$items Einträge • $notebooks Notizbücher" else "$items Einträge synchronisiert"
    }
    val syncStatusVerified: String get() = when (language) {
        AppLanguage.EN -> "Verified"
        AppLanguage.AR -> "تم التحقق"
        AppLanguage.DE -> "Verifiziert"
    }
    val syncStatusFailed: String get() = when (language) {
        AppLanguage.EN -> "Failed"
        AppLanguage.AR -> "فشل"
        AppLanguage.DE -> "Fehlgeschlagen"
    }
    val firstSearchNotebookNameEmptyError: String get() = when (language) {
        AppLanguage.EN -> "Please enter a name for the notebook."
        AppLanguage.AR -> "يرجى إدخال اسم لدفتر الملاحظات."
        AppLanguage.DE -> "Bitte geben Sie einen Namen für das Notizbuch ein."
    }
    val firstSearchNotebookSaveFailed: String get() = when (language) {
        AppLanguage.EN -> "Failed to create notebook."
        AppLanguage.AR -> "تعذر إنشاء دفتر الملاحظات."
        AppLanguage.DE -> "Notizbuch konnte nicht erstellt werden."
    }
    fun duplicateNotebookRenameError(existingName: String): String = when (language) {
        AppLanguage.EN -> "A notebook named '$existingName' already exists."
        AppLanguage.AR -> "يوجد دفتر ملاحظات باسم '$existingName' بالفعل."
        AppLanguage.DE -> "Ein Notizbuch mit dem Namen '$existingName' existiert bereits."
    }
    val reservedDekloPlaceholderError: String get() = when (language) {
        AppLanguage.EN -> "'Deklo' is reserved for the placeholder. Please choose another name."
        AppLanguage.AR -> "'Deklo' محجوز للعنصر النائب. يرجى اختيار اسم آخر."
        AppLanguage.DE -> "'Deklo' ist als Platzhalter reserviert. Bitte wählen Sie einen anderen Namen."
    }
    fun deleteNotebookVerificationFailed(reason: String): String = when (language) {
        AppLanguage.EN -> "Deletion failed: $reason"
        AppLanguage.AR -> "فشل الحذف: $reason"
        AppLanguage.DE -> "Löschen fehlgeschlagen: $reason"
    }
    val deletePermissionWrongFolderError: String get() = when (language) {
        AppLanguage.EN -> "Selected folder does not match the configured primary storage folder."
        AppLanguage.AR -> "المجلد المحدد لا يتطابق مع مجلد التخزين الأساسي المخصص."
        AppLanguage.DE -> "Der ausgewählte Ordner stimmt nicht mit dem konfigurierten Primärordner überein."
    }
    val dekloEmptyPlaceholderSubtitle: String get() = when (language) {
        AppLanguage.EN -> "Empty placeholder • First search creates a notebook"
        AppLanguage.AR -> "عنصر نائب فارغ • أول بحث ينشئ دفتراً"
        AppLanguage.DE -> "Leerer Platzhalter • Erste Suche legt ein Notizbuch an"
    }
    val loadingNotebooksLabel: String get() = when (language) {
        AppLanguage.EN -> "Loading..."
        AppLanguage.AR -> "جارٍ التحميل..."
        AppLanguage.DE -> "Lädt..."
    }
    val primaryStorageUnavailableTitle: String get() = when (language) {
        AppLanguage.EN -> "Primary storage unavailable"
        AppLanguage.AR -> "التخزين الأساسي غير متاح"
        AppLanguage.DE -> "Primärspeicher nicht verfügbar"
    }
    val primaryStorageUnavailableMessage: String get() = when (language) {
        AppLanguage.EN -> "Configured primary storage could not be read. Re-select the folder under Storage & Backups or check permissions."
        AppLanguage.AR -> "تعذر قراءة موقع التخزين الأساسي المحدد. أعد تحديد المجلد أو تحقق من الصلاحيات."
        AppLanguage.DE -> "Der konfigurierte Primärspeicher konnte nicht gelesen werden. Ordner erneut auswählen oder Berechtigung prüfen."
    }
    val primaryNotebooksEmptyMessage: String get() = when (language) {
        AppLanguage.EN -> "No saved notebooks yet"
        AppLanguage.AR -> "لا توجد دفاتر محفوظة بعد"
        AppLanguage.DE -> "Noch keine Notizbücher gespeichert"
    }
    val retryLoadButton: String get() = when (language) {
        AppLanguage.EN -> "Retry"
        AppLanguage.AR -> "إعادة المحاولة"
        AppLanguage.DE -> "Erneut laden"
    }
    val volumeControlDesc: String get() = when (language) {
        AppLanguage.EN -> "Volume"
        AppLanguage.AR -> "مستوى الصوت"
        AppLanguage.DE -> "Lautstärke"
    }
    val volumeMuteDesc: String get() = when (language) {
        AppLanguage.EN -> "Mute or unmute volume"
        AppLanguage.AR -> "كتم أو تشغيل الصوت"
        AppLanguage.DE -> "Ton aus oder an"
    }
    val exitDialogDesc: String get() = when (language) {
        AppLanguage.EN -> "Exit"
        AppLanguage.AR -> "إغلاق"
        AppLanguage.DE -> "Schließen"
    }
    val syncDiscoverDesc: String get() = when (language) {
        AppLanguage.EN -> "Scan storage locations"
        AppLanguage.AR -> "فحص مواقع التخزين"
        AppLanguage.DE -> "Speicherorte scannen"
    }
    val syncDiscoveryDialogTitle: String get() = when (language) {
        AppLanguage.EN -> "Discovered Notebooks"
        AppLanguage.AR -> "الدفاتر المكتشفة"
        AppLanguage.DE -> "Gefundene Notizbücher"
    }
    val syncDiscoveryDialogSubtitle: String get() = when (language) {
        AppLanguage.EN -> "Select newly discovered files to show in their matching tab:"
        AppLanguage.AR -> "اختر الملفات المكتشفة حديثاً لإظهارها في التبويب المطابق:"
        AppLanguage.DE -> "Wählen Sie neu gefundene Dateien für den jeweiligen Tab:"
    }
    val syncGroupPrimaryTitle: String get() = when (language) {
        AppLanguage.EN -> "Primary Notebooks"
        AppLanguage.AR -> "الدفاتر الأساسية"
        AppLanguage.DE -> "Primär-Notizbücher"
    }
    val syncGroupExternalBackupsTitle: String get() = when (language) {
        AppLanguage.EN -> "External Backups"
        AppLanguage.AR -> "النسخ الاحتياطية الخارجية"
        AppLanguage.DE -> "Externe Backups"
    }
    val syncGroupSystemBackupTitle: String get() = when (language) {
        AppLanguage.EN -> "System-Backup"
        AppLanguage.AR -> "النسخ الاحتياطي للنظام"
        AppLanguage.DE -> "System-Backup"
    }
    val syncNothingNewMessage: String get() = when (language) {
        AppLanguage.EN -> "No new notebooks found."
        AppLanguage.AR -> "لم يتم العثور على دفاتر جديدة."
        AppLanguage.DE -> "Keine neuen Notizbücher gefunden."
    }
    fun syncUnavailableFoldersNote(folders: String): String = when (language) {
        AppLanguage.EN -> "Unavailable folders: $folders"
        AppLanguage.AR -> "مجلدات غير متاحة: $folders"
        AppLanguage.DE -> "Nicht erreichbar: $folders"
    }
    fun syncDiscoveryConfirmedCount(count: Int): String = when (language) {
        AppLanguage.EN -> "Updated $count discovered notebook(s)."
        AppLanguage.AR -> "تم تحديث $count من الدفاتر المكتشفة."
        AppLanguage.DE -> "$count gefundene(s) Notizbuch/Notizbücher übernommen."
    }
    fun selectionCountLabel(count: Int): String = when (language) {
        AppLanguage.EN -> "$count selected"
        AppLanguage.AR -> "تم تحديد $count"
        AppLanguage.DE -> "$count ausgewählt"
    }
    val selectAllButton: String get() = when (language) {
        AppLanguage.EN -> "Select all"
        AppLanguage.AR -> "تحديد الكل"
        AppLanguage.DE -> "Alle auswählen"
    }
    val deleteSelectedButton: String get() = when (language) {
        AppLanguage.EN -> "Delete selected"
        AppLanguage.AR -> "حذف المحدد"
        AppLanguage.DE -> "Ausgewählte löschen"
    }
    val deleteAllSelectionButton: String get() = when (language) {
        AppLanguage.EN -> "Delete all"
        AppLanguage.AR -> "حذف الكل"
        AppLanguage.DE -> "Alle löschen"
    }
    val bulkDeletePrimaryConfirmTitle: String get() = when (language) {
        AppLanguage.EN -> "Delete selected notebooks?"
        AppLanguage.AR -> "حذف الدفاتر المحددة؟"
        AppLanguage.DE -> "Notizbücher löschen?"
    }
    fun bulkDeletePrimaryConfirmMessage(count: Int): String = when (language) {
        AppLanguage.EN -> "$count primary notebook(s) will be physically removed from this device. Backup copies remain untouched."
        AppLanguage.AR -> "سيتم حذف $count دفتر أساسي فعلياً من هذا الجهاز. ستبقى النسخ الاحتياطية دون مساس."
        AppLanguage.DE -> "$count Primär-Notizbuch/Notizbücher werden dauerhaft von diesem Gerät gelöscht. Backup-Kopien bleiben unberührt."
    }
    val bulkDeleteExternalConfirmTitle: String get() = when (language) {
        AppLanguage.EN -> "Delete external backups?"
        AppLanguage.AR -> "حذف النسخ الخارجية؟"
        AppLanguage.DE -> "Externe Backups löschen?"
    }
    fun bulkDeleteExternalConfirmMessage(count: Int): String = when (language) {
        AppLanguage.EN -> "$count selected backup file(s) will be physically deleted from disk."
        AppLanguage.AR -> "سيتم حذف $count ملف نسخ احتياطي محدد فعلياً من وحدة التخزين."
        AppLanguage.DE -> "$count ausgewählte Backup-Datei(en) werden dauerhaft gelöscht."
    }
    val externalFolderUnavailableBadge: String get() = when (language) {
        AppLanguage.EN -> "Folder unavailable"
        AppLanguage.AR -> "المجلد غير متاح"
        AppLanguage.DE -> "Ordner nicht erreichbar"
    }
    fun deleteExternalBackupFailed(names: String): String = when (language) {
        AppLanguage.EN -> "Could not delete file(s): $names"
        AppLanguage.AR -> "تعذر حذف الملف(ات): $names"
        AppLanguage.DE -> "Konnte nicht gelöscht werden: $names"
    }
    val sharedPrimaryLabel: String get() = when (language) {
        AppLanguage.EN -> "Primary Storage (Documents)"
        AppLanguage.AR -> "التخزين الأساسي (المستندات)"
        AppLanguage.DE -> "Primärspeicher (Dokumente)"
    }
    val shieldProtectedBadge: String get() = when (language) {
        AppLanguage.EN -> "Shield Backup"
        AppLanguage.AR -> "نسخة الدرع"
        AppLanguage.DE -> "Schutz-Backup"
    }
    val backupNoSavedNotebooksError: String get() = when (language) {
        AppLanguage.EN -> "No saved notebooks to back up."
        AppLanguage.AR -> "لا توجد دفاتر محفوظة للنسخ الاحتياطي."
        AppLanguage.DE -> "Keine gespeicherten Notizbücher zum Sichern vorhanden."
    }
    fun backupCombinedSuccess(destinationCount: Int): String = when (language) {
        AppLanguage.EN -> "Combined Shield backup saved to $destinationCount location(s)"
        AppLanguage.AR -> "تم حفظ نسخة الدرع المجمعة في $destinationCount موقع/مواقع"
        AppLanguage.DE -> "Kombiniertes Schutz-Backup in $destinationCount Speicherort(en) gespeichert"
    }
    fun backupCombinedPartialFailure(succeededCount: Int, totalCount: Int, failedNames: String): String = when (language) {
        AppLanguage.EN -> "Shield backup incomplete ($succeededCount/$totalCount): failed for $failedNames"
        AppLanguage.AR -> "النسخ الاحتياطي غير مكتمل ($succeededCount/$totalCount): تعذر في $failedNames"
        AppLanguage.DE -> "Schutz-Backup unvollständig ($succeededCount/$totalCount): Fehler in $failedNames"
    }
    val reselectPrimaryFolderAction: String get() = when (language) {
        AppLanguage.EN -> "Select Primary Folder"
        AppLanguage.AR -> "تحديد المجلد الأساسي"
        AppLanguage.DE -> "Primärordner wählen"
    }
}

/**
 * Retrieves the localized strings dictionary based on the selected language code.
 */
object AppStrings {
    private val DE_STRINGS = SettingsStrings(
        language = AppLanguage.DE,
        confirm = "Bestätigen",
        cancel = "Abbrechen",
        save = "Bestätigen",
        delete = "Bestätigen",
        close = "Abbrechen",
        back = "Zurück",
        searchPlaceholder = "Suche...",
        all = "Alle",
        none = "Keine",
        words = "Wörter",
        share = "Teilen",
        saveToFile = "In Datei speichern",
        freeBadge = "Free",

        languageSectionTitle = "App-Sprache",
        languageSectionSubtitle = "App-Sprache",
        langGermanName = "Deutsch",
        langEnglishName = "English",
        langArabicName = "العربية",

        translationLanguageSectionTitle = "Übersetzungssprache",
        translationLanguageEnglish = "Englisch",
        translationLanguageArabic = "Arabisch",

        voiceSearchLanguageSectionTitle = "Sprachsuche-Sprache",
        voiceSearchLanguageGerman = "Deutsch",
        voiceSearchLanguageEnglish = "Englisch",

        settingsTitle = "KI-Einstellungen",
        aiSettingsSubtitle = "Modelle und Schlüssel",
        settingsBackDesc = "Zurück zum Hauptbildschirm",
        notebookLabelPrefix = "Notizbuch:",
        manageAllNotebooks = "Alle verwalten",
        themeModeTitle = "Darstellung",
        themeModeAuto = "System",
        themeModeLight = "Hell",
        themeModeDark = "Dunkel",
        aiProviderTitle = "KI-Anbieter",
        geminiKeyLabel = "Gemini-Key",
        openRouterKeyLabel = "OpenRouter-Key",
        geminiKeyHint = "(von ai.google.dev)",
        openRouterKeyHint = "(von openrouter.ai/keys)",
        apiKeyPlaceholder = "Hier API-Schlüssel einfügen...",
        secureStorageNotice = "Sicher gespeichert auf dem Gerät",
        statusConfigured = "Konfiguriert",
        statusNotConfigured = "Nicht konfiguriert",
        pasteKeyButton = "Einfügen",
        clearKeyButton = "Löschen",
        showHideKeyDesc = "Schlüssel anzeigen / verbergen",
        activeModelTitle = "Aktives Modell",
        selectModelButton = "Modell auswählen",
        refreshModelsButton = "Modelle aktualisieren",
        loadingModelsStatus = "Lädt Modelle...",
        filterFreeOnly = "Nur Free",
        filterFlashOnly = "Nur Flash",
        filterAllModels = "Alle Modelle",
        noModelsFound = "Keine Modelle",
        colorSchemeTitle = "Farbschema",
        themeMainColors = "Material-3-Farben",
        themeBoldColors = "Kräftige Farben",
        themeWarmEarth = "Rotbraun & Terracotta",
        themeSlateSand = "Schiefer & Sand",
        themeMossSage = "Moos & Salbei",
        themeOceanPetrol = "Tiefsee und Petrol",
        themePlumLavender = "Pflaume & Lavendel",
        historyStorageTitle = "Speicherort für Verlauf",
        currentFolderLabel = "Aktueller Ordner:",
        noFolderSelected = "Kein Ordner ausgewählt",
        changeFolderButton = "Ordner ändern",
        defaultStorageNotice = "Standard-Speicher: Lokaler App-Ordner (geschützt)",
        exportHistoryButton = "Verlauf exportieren",
        importHistoryButton = "Verlauf importieren",
        replaceHistoryCheckbox = "Verlauf ersetzen",
        clearHistoryButton = "Verlauf leeren",
        clearHistoryDialogTitle = "Verlauf leeren?",
        clearHistoryDialogMessage = { count -> "Möchten Sie wirklich alle $count Einträge im Verlauf löschen?" },
        testKeyButton = "Testen",
        saveAndCloseButton = "Bestätigen",
        testingKeyStatus = "Wird getestet...",
        testKeySuccess = "Schlüssel gültig!",
        testKeyFailure = "Test fehlgeschlagen",
        remainingUsageLabel = "Verbleibende Anfragen",
        remainingDailyRequests = { remaining, total -> "$remaining / $total" },

        myNotebooksTitle = "Meine Notizbücher",
        activeNotebookBadge = "Aktiv",
        newNotebookButton = "Neues Buch",
        newNotebookSubtitle = "Leeres Notizbuch anlegen",
        manageNotebooksButton = "Notizbücher verwalten",
        createNotebookTitle = "Neues Notizbuch erstellen",
        createNotebookPrompt = "Geben Sie einen Namen für das neue Notizbuch ein (z. B. 'A1.1 - Grundlagen' oder 'A2 - Verben'):",
        notebookNameFieldLabel = "Name des Notizbuchs",
        notebookColorLabel = "Farbe:",
        createButton = "Bestätigen",
        notebookManagerTitle = "Notizbücher",
        loadFromJsonButton = "JSON Import",
        loadFromJsonSubtitle = "Notizbuch mit Einstellungen",
        exportOptionsSectionTitle = "Export-Optionen",
        exportSecurityNote = "",
        exportAllCombinedTitle = "Eine Datei",
        exportAllCombinedSubtitle = "Alle Bücher zusammen",
        exportAllSeparateTitle = "Einzeldateien",
        exportAllSeparateSubtitle = "Pro Notizbuch",
        exportSelectedTitle = "Auswahl",
        exportSelectedSubtitle = "Ausgewählte separat",
        activateNotebookAction = "Aktivieren",
        renameNotebookAction = "Umbenennen",
        exportNotebookJsonAction = "Als JSON exportieren",
        renameDialogTitle = "Notizbuch umbenennen",
        renameDialogFieldLabel = "Neuer Name",
        deleteNotebookDialogTitle = "Notizbuch löschen?",
        deleteNotebookDialogMessage = { name -> "Möchten Sie das Notizbuch '$name' mit allen gespeicherten Wörtern und Einstellungen wirklich unwiderruflich löschen?" },
        jsonExportDialogTitle = "Notizbuch exportieren",
        jsonExportPrompt = "Möchten Sie die JSON-Datei auf Ihrem Gerät speichern oder direkt über eine andere App teilen?",
        selectNotebooksDialogTitle = "Ausgewählte Notizbücher",
        selectNotebooksCount = { selected, total -> "$selected von $total ausgewählt" },
        exportFormatLabel = "Export-Format:",
        formatCombinedTitle = "Eine Datei",
        formatCombinedSubtitle = "Ausgewählte Notizbücher.json",
        formatSeparateTitle = "Als separate Dateien",
        formatSeparateSubtitle = "Zielordner auswählen",
        exportCountButton = { count -> "Exportieren ($count)" },
        importSingleTitle = "Notizbuch importieren",
        importSinglePrompt = { words -> "$words Wörter gefunden." },
        importSingleNewNameLabel = "Name",
        importSingleCreateNewButton = "Neues Notizbuch",
        importSingleMergeButton = "Zusammenführen",
        importMultiTitle = "Mehrere Notizbücher",
        importMultiPrompt = { count, words, preview -> "Die Datei enthält $count Notizbücher mit insgesamt $words Wörtern:\n• $preview" },
        importMultiCombinedNameLabel = "Name nach Zusammenfassung",
        importMultiSeparateButton = { count -> "Alle importieren ($count separate Notizbücher)" },
        importMultiCombinedButton = "Als Notizbuch importieren",
        postImportKeyTitle = "API-Schlüssel einrichten",
        postImportKeyPrompt = { name -> "Notizbuch '$name' wurde mit Einstellungen importiert. Möchten Sie den API-Schlüssel für KI-Funktionen jetzt eingeben?" },
        postImportKeySkip = "Überspringen",
        postImportKeySave = "Schlüssel speichern",
        postImportKeyOpenSettings = "Einstellungen öffnen",
        postImportSecurityNote = "Sicherheitshinweis: API-Schlüssel werden beim Export nie mitgespeichert.",

        colorPickerTitle = "Farbe auswählen",
        colorPickerTabPalette = "Palette",
        colorPickerTabWheel = "Farbrad",
        colorPickerStandardColors = "Standardfarben:",
        colorPickerCustomColors = "Eigene Farben:",
        colorPickerNoCustomColors = "Keine eigenen Farben",
        colorPickerAddCustomColor = "Eigene Farbe hinzufügen:",
        colorPickerAddButton = "Hinzufügen",
        colorPickerSaturation = "Sättigung",
        colorPickerBrightness = "Helligkeit",
        colorPickerCancel = "Abbrechen",
        colorPickerApply = "Bestätigen",
        colorPickerInvalidHex = "Ungültiger Hex-Code",
        colorPickerDeleteTitle = "Farbe löschen",
        colorPickerDeleteMessage = "Möchten Sie diese Farbe wirklich löschen?",
        colorPickerDeleteConfirm = "Bestätigen",

        primaryStorageBadge = "Primär",
        backupStorageBadge = "Backup",
        setAsPrimaryAction = "Als Primär festlegen",
        setPrimaryConfirmTitle = "Speicherort ändern?",
        setPrimaryConfirmMessage = { name -> "Möchten Sie '$name' als primären Speicherort festlegen? Dieser Ort wird die Hauptquelle für die Historie des Notizbuchs." },
        setPrimaryConfirmButton = "Bestätigen",
        backupFoldersTitle = "Backup-Ordner",
        backingUpStatus = "Sichern...",
        backupEmptyNotice = "Keine Backup-Ordner eingerichtet. Fügen Sie Ordner hinzu, um Notizbücher automatisch als JSON zu spiegeln.",
        backupStatusActive = "✅ Aktiv",
        backupStatusUnreachable = "⚠️ Nicht erreichbar",
        addFolderButton = "Ordner hinzufügen",
        backupNowButton = "Jetzt sichern",
        removeFolderDesc = "Ordner entfernen",
        collapseDesc = "Einklappen",
        expandDesc = "Ausklappen",

        colorSheetTitle = "Farbschema auswählen",
        colorSheetSubtitle = "100 Farbgruppen",
        colorModeLabel = "Modus:",
        chooseColorGroupsLabel = "Farbgruppen wählen:",
        livePreviewLabel = "Live-Vorschau:",
        designRecommendationsTitle = "Design-Empfehlungen:",
        designRecommendationsBody = "• Maximal 3 Farben pro Ansicht für optimale Lesbarkeit.\n• Feste grammatikalische Farbkennzeichnung (Maskulin/Feminin/Neutrum) bleibt unverändert.\n• Kontrastverhältnis von mind. 4.5:1 für entspanntes Lesen garantiert.",
        applyButton = "Bestätigen",
        confirmApplyButton = "Bestätigen",
        doneButton = "Bestätigen",
        defaultResetButton = "Standard",

        exportDialogTitle = "Exportieren",
        exportScopeLabel = "Verlauf:",
        exportFormatSectionLabel = "Format:",
        paperSizeOrientationLabel = "Größe und Ausrichtung",
        portraitOrientation = "Hochformat",
        landscapeOrientation = "Querformat",
        typographyBodyTitle = "Textschrift und Größe",
        typographyHeaderTitle = "Überschriften und Schrift",
        fileNameLabel = "Dateiname:",
        fontSizeDialogTitle = "Schriftgröße wählen",
        standardSizesLabel = "Standardgrößen:",
        customSizeLabel = "Eigene Größe:",
        fileSavedToast = "Datei erfolgreich gespeichert!",
        naturePickerTitle = "Farbkugel",
        naturePickerSubtitle = "Organisch • Ruhig • Harmonisch",
        colorPreviewLabel = "Farbvorschau",
        colorModesLabel = "Farbmodi",
        harmonySuggestionsTitle = "Harmonie-Vorschläge",
        savedColorsTitle = "Gespeicherte Farben",
        savedColorsSubtitle = "Wählen oder löschen",
        noSavedColorsText = "Keine gespeicherten Farben",
        addNewColorLabel = "Neue Farbe hinzufügen:",
        enterHexCodeLabel = "HEX-Farbcode eingeben",
        hexInputHelperText = "Geben Sie einen 6-stelligen Hex-Code ein (z. B. FF5733). Die Farbwerte und das Farbrad aktualisieren sich sofort.",
        deleteColorPrompt = { hex -> "Möchten Sie die Farbe $hex wirklich aus den gespeicherten Farben entfernen?" },

        sortSheetTitle = "Sortieren",
        sortDirectionLabel = "Richtung",
        sortCriterionLabel = "Kriterium",
        sortDateModeLabel = "Datumsmodus",
        sortDateAutomatic = "Automatisch",
        sortDateManual = "Manuell",
        sortGenderSelectionLabel = "Genus-Auswahl",

        tabExpressions = "Ausdrücke",
        tabVerb = "Verb",
        tabVerbs = "Verben",
        tabNouns = "Nomen",
        tabSentences = "Sätze",
        tabWords = "Wörter",
        tabAdjectives = "Adjektive",
        searchPlaceholderExpressions = "Suche nach Ausdrücken",
        searchPlaceholderVerbs = "Suche nach Verben",
        searchPlaceholderWords = "Suche nach Wörter",
        searchPlaceholderAdjectives = "Suche nach Adjektiven",
        searchButton = "Suchen",
        stopButton = "Stoppen",
        speechSpeedTitle = "Sprech-Tempo",
        searchingWordsStatus = "Wörter werden übersetzt...",
        searchingAdjectivesStatus = "Adjektiv-Formen werden analysiert...",
        searchingSentenceStatus = "Satz wird übersetzt...",
        searchingVerbStatus = "Konjugationstabelle wird analysiert...",
        searchingNounStatus = "Deklinationstabelle wird analysiert...",
        historyHeaderTitle = "Suchverlauf",
        historyClearButton = "Leeren",
        historySearchPlaceholder = "Verlauf durchsuchen...",
        historyEmptyNoMatchesTitle = "Keine Treffer",
        historyEmptyTitle = "Kein Suchverlauf",
        historyEmptyNoMatchesSubtitle = { q -> "Kein Eintrag im Verlauf entspricht \"$q\"." },
        historyEmptySubtitle = "Noch keine Einträge",
        resetSearchButton = "Suche zurücksetzen",
        clearHistoryConfirmTitle = "Suchverlauf leeren",
        clearHistoryConfirmText = "Möchten Sie wirklich alle Einträge aus dem Verlauf entfernen?",
        deleteHistoryItemConfirmTitle = "Eintrag löschen?",
        deleteHistoryItemConfirmText = "Möchten Sie diesen Eintrag aus dem Verlauf entfernen?",
        apiKeyBannerTitle = "%s-Schlüssel erforderlich",
        apiKeyBannerSubtitle = "API-Schlüssel einrichten",
        apiKeyBannerButton = "Einstellungen",
        manualTranslationEditPlaceholder = "Übersetzung bearbeiten...",
        manualTranslationNewPlaceholder = "Eigene Übersetzung...",
        manualTranslationAddMorePlaceholder = "Weitere Übersetzung hinzufügen...",
        voiceSearchDesc = "Sprachsuche (Deutsch / Englisch)",
        voiceSearchPromptGerman = "Sprechen Sie jetzt auf Deutsch...",
        voiceSearchPromptEnglish = "Speak now in English...",
        voiceSearchNotAvailable = "Spracherkennung ist auf diesem Gerät nicht verfügbar."
    )

    private val EN_STRINGS = SettingsStrings(
        language = AppLanguage.EN,
        confirm = "Confirm",
        cancel = "Cancel",
        save = "Confirm",
        delete = "Confirm",
        close = "Cancel",
        back = "Back",
        searchPlaceholder = "Search...",
        all = "All",
        none = "None",
        words = "Words",
        share = "Share",
        saveToFile = "Save to file",
        freeBadge = "Free",

        languageSectionTitle = "App Language",
        languageSectionSubtitle = "App language",
        langGermanName = "Deutsch",
        langEnglishName = "English",
        langArabicName = "العربية",

        translationLanguageSectionTitle = "Translation Language",
        translationLanguageEnglish = "English",
        translationLanguageArabic = "Arabic",

        voiceSearchLanguageSectionTitle = "Voice Search Language",
        voiceSearchLanguageGerman = "German",
        voiceSearchLanguageEnglish = "English",

        settingsTitle = "AI Settings",
        aiSettingsSubtitle = "Models and keys",
        settingsBackDesc = "Back to main screen",
        notebookLabelPrefix = "Notebook:",
        manageAllNotebooks = "Manage all",
        themeModeTitle = "Theme mode",
        themeModeAuto = "System",
        themeModeLight = "Light",
        themeModeDark = "Dark",
        aiProviderTitle = "AI Provider",
        geminiKeyLabel = "Gemini Key",
        openRouterKeyLabel = "OpenRouter Key",
        geminiKeyHint = "(from ai.google.dev)",
        openRouterKeyHint = "(from openrouter.ai/keys)",
        apiKeyPlaceholder = "Paste API key here...",
        secureStorageNotice = "Stored securely on device",
        statusConfigured = "Configured",
        statusNotConfigured = "Not configured",
        pasteKeyButton = "Paste",
        clearKeyButton = "Clear",
        showHideKeyDesc = "Show / hide key",
        activeModelTitle = "Active Model",
        selectModelButton = "Select Model",
        refreshModelsButton = "Refresh models",
        loadingModelsStatus = "Loading models...",
        filterFreeOnly = "Free only",
        filterFlashOnly = "Flash only",
        filterAllModels = "All models",
        noModelsFound = "No models",
        colorSchemeTitle = "Color theme",
        themeMainColors = "Material 3 themes",
        themeBoldColors = "Bold colors",
        themeWarmEarth = "Red-Brown & Terracotta",
        themeSlateSand = "Slate & Sand",
        themeMossSage = "Moss & Sage",
        themeOceanPetrol = "Deep Sea Petrol",
        themePlumLavender = "Plum & Lavender",
        historyStorageTitle = "History Storage Location",
        currentFolderLabel = "Current Folder:",
        noFolderSelected = "No folder selected",
        changeFolderButton = "Change folder",
        defaultStorageNotice = "Default storage: Internal app storage (protected)",
        exportHistoryButton = "Export history",
        importHistoryButton = "Import history",
        replaceHistoryCheckbox = "Replace existing history",
        clearHistoryButton = "Clear history",
        clearHistoryDialogTitle = "Clear history?",
        clearHistoryDialogMessage = { count -> "Do you really want to delete all $count entries in history?" },
        testKeyButton = "Test",
        saveAndCloseButton = "Confirm",
        testingKeyStatus = "Testing key...",
        testKeySuccess = "Key valid!",
        testKeyFailure = "Test failed",
        remainingUsageLabel = "Requests left",
        remainingDailyRequests = { remaining, total -> "$remaining / $total" },

        myNotebooksTitle = "My Notebooks",
        activeNotebookBadge = "Active",
        newNotebookButton = "New Book",
        newNotebookSubtitle = "Create empty notebook",
        manageNotebooksButton = "Manage Notebooks",
        createNotebookTitle = "Create New Notebook",
        createNotebookPrompt = "Enter a name for the new notebook (e.g., 'A1.1 - Basics' or 'A2 - Verbs'):",
        notebookNameFieldLabel = "Notebook name",
        notebookColorLabel = "Color:",
        createButton = "Confirm",
        notebookManagerTitle = "Notebooks",
        loadFromJsonButton = "JSON Import",
        loadFromJsonSubtitle = "Notebook with settings",
        exportOptionsSectionTitle = "Export Options",
        exportSecurityNote = "",
        exportAllCombinedTitle = "Single file",
        exportAllCombinedSubtitle = "All notebooks together",
        exportAllSeparateTitle = "Separate files",
        exportAllSeparateSubtitle = "Per notebook",
        exportSelectedTitle = "Selection",
        exportSelectedSubtitle = "Selected separately",
        activateNotebookAction = "Activate",
        renameNotebookAction = "Rename",
        exportNotebookJsonAction = "Export as JSON",
        renameDialogTitle = "Rename Notebook",
        renameDialogFieldLabel = "New name",
        deleteNotebookDialogTitle = "Delete Notebook?",
        deleteNotebookDialogMessage = { name -> "Do you really want to permanently delete the notebook '$name' with all saved words and settings?" },
        jsonExportDialogTitle = "Export Notebook",
        jsonExportPrompt = "Would you like to save the JSON file to your device or share it directly via another app?",
        selectNotebooksDialogTitle = "Selected Notebooks",
        selectNotebooksCount = { selected, total -> "$selected of $total selected" },
        exportFormatLabel = "Export Format:",
        formatCombinedTitle = "Single file",
        formatCombinedSubtitle = "Selected Notebooks.json",
        formatSeparateTitle = "As separate files",
        formatSeparateSubtitle = "Choose destination folder",
        exportCountButton = { count -> "Export ($count)" },
        importSingleTitle = "Import Notebook",
        importSinglePrompt = { words -> if (words == 1) "1 word found." else "$words words found." },
        importSingleNewNameLabel = "Name",
        importSingleCreateNewButton = "New Notebook",
        importSingleMergeButton = "Merge",
        importMultiTitle = "Multiple Notebooks",
        importMultiPrompt = { count, words, preview -> "The file contains $count notebooks with a total of $words words:\n• $preview" },
        importMultiCombinedNameLabel = "Combined notebook name",
        importMultiSeparateButton = { count -> "Import all ($count separate notebooks)" },
        importMultiCombinedButton = "Import as one",
        postImportKeyTitle = "Set API key",
        postImportKeyPrompt = { name -> "Notebook '$name' was imported with settings. Would you like to enter the API key for AI features now?" },
        postImportKeySkip = "Skip",
        postImportKeySave = "Save Key",
        postImportKeyOpenSettings = "Open Settings",
        postImportSecurityNote = "Security note: API keys are never stored in export files.",

        colorPickerTitle = "Choose Color",
        colorPickerTabPalette = "Palette",
        colorPickerTabWheel = "Color Wheel",
        colorPickerStandardColors = "Standard Colors:",
        colorPickerCustomColors = "Custom Colors:",
        colorPickerNoCustomColors = "No custom colors",
        colorPickerAddCustomColor = "Add Custom Color:",
        colorPickerAddButton = "Add",
        colorPickerSaturation = "Saturation",
        colorPickerBrightness = "Brightness",
        colorPickerCancel = "Cancel",
        colorPickerApply = "Confirm",
        colorPickerInvalidHex = "Invalid Hex Code",
        colorPickerDeleteTitle = "Delete Color",
        colorPickerDeleteMessage = "Do you really want to delete this color?",
        colorPickerDeleteConfirm = "Confirm",

        primaryStorageBadge = "Primary",
        backupStorageBadge = "Backup",
        setAsPrimaryAction = "Set as Primary",
        setPrimaryConfirmTitle = "Change storage?",
        setPrimaryConfirmMessage = { name -> "Do you want to designate '$name' as the primary storage location? It will serve as the source of truth for history." },
        setPrimaryConfirmButton = "Confirm",
        backupFoldersTitle = "Backup Folders",
        backingUpStatus = "Backing up...",
        backupEmptyNotice = "No backup folders configured. Add folders to automatically mirror notebooks as JSON.",
        backupStatusActive = "✅ Active",
        backupStatusUnreachable = "⚠️ Unreachable",
        addFolderButton = "Add folder",
        backupNowButton = "Back up now",
        removeFolderDesc = "Remove folder",
        collapseDesc = "Collapse",
        expandDesc = "Expand",

        colorSheetTitle = "Select Color Theme",
        colorSheetSubtitle = "100 color groups",
        colorModeLabel = "Mode:",
        chooseColorGroupsLabel = "Choose color groups:",
        livePreviewLabel = "Live Preview:",
        designRecommendationsTitle = "Design Recommendations:",
        designRecommendationsBody = "• Maximum 3 colors per view for optimal readability.\n• Fixed grammatical gender color coding (Masculine/Feminine/Neuter) remains unchanged.\n• Contrast ratio of at least 4.5:1 guaranteed for comfortable reading.",
        applyButton = "Confirm",
        confirmApplyButton = "Confirm",
        doneButton = "Confirm",
        defaultResetButton = "Default",

        exportDialogTitle = "Export",
        exportScopeLabel = "History:",
        exportFormatSectionLabel = "Format:",
        paperSizeOrientationLabel = "Size and orientation",
        portraitOrientation = "Portrait",
        landscapeOrientation = "Landscape",
        typographyBodyTitle = "Body typography",
        typographyHeaderTitle = "Heading typography",
        fileNameLabel = "File name:",
        fontSizeDialogTitle = "Select Font Size",
        standardSizesLabel = "Standard sizes:",
        customSizeLabel = "Custom size:",
        fileSavedToast = "File saved successfully!",
        naturePickerTitle = "Color sphere",
        naturePickerSubtitle = "Organic • Calm • Beautiful",
        colorPreviewLabel = "Color Preview",
        colorModesLabel = "Color Modes",
        harmonySuggestionsTitle = "Harmony Suggestions",
        savedColorsTitle = "Saved Colors",
        savedColorsSubtitle = "Select or delete",
        noSavedColorsText = "No saved colors",
        addNewColorLabel = "Add new color:",
        enterHexCodeLabel = "Enter HEX code",
        hexInputHelperText = "Enter a 6-digit hex code (e.g., FF5733). Color values and the wheel update immediately.",
        deleteColorPrompt = { hex -> "Do you really want to remove $hex from your saved colors?" },

        sortSheetTitle = "Sort",
        sortDirectionLabel = "Direction",
        sortCriterionLabel = "Criterion",
        sortDateModeLabel = "Date Mode",
        sortDateAutomatic = "Automatic",
        sortDateManual = "Manual",
        sortGenderSelectionLabel = "Gender Selection",

        tabExpressions = "Expressions",
        tabVerb = "Verb",
        tabVerbs = "Verbs",
        tabNouns = "Nouns",
        tabSentences = "Sentences",
        tabWords = "Words",
        tabAdjectives = "Adjectives",
        searchPlaceholderExpressions = "Search expressions",
        searchPlaceholderVerbs = "Search verbs",
        searchPlaceholderWords = "Search words",
        searchPlaceholderAdjectives = "Search adjectives",
        searchButton = "Search",
        stopButton = "Stop",
        speechSpeedTitle = "Speech Speed",
        searchingWordsStatus = "Translating words...",
        searchingAdjectivesStatus = "Analyzing adjective forms...",
        searchingSentenceStatus = "Translating sentence...",
        searchingVerbStatus = "Analyzing conjugation table...",
        searchingNounStatus = "Analyzing declension table...",
        historyHeaderTitle = "Search History",
        historyClearButton = "Clear",
        historySearchPlaceholder = "Search history...",
        historyEmptyNoMatchesTitle = "No matches",
        historyEmptyTitle = "No search history",
        historyEmptyNoMatchesSubtitle = { q -> "No entry in history matches \"$q\"." },
        historyEmptySubtitle = "No entries yet",
        resetSearchButton = "Reset search",
        clearHistoryConfirmTitle = "Clear Search History",
        clearHistoryConfirmText = "Do you really want to remove all entries from the history?",
        deleteHistoryItemConfirmTitle = "Delete entry?",
        deleteHistoryItemConfirmText = "Do you want to remove this entry from the history?",
        apiKeyBannerTitle = "%s key required",
        apiKeyBannerSubtitle = "Set API key",
        apiKeyBannerButton = "Settings",
        manualTranslationEditPlaceholder = "Edit translation...",
        manualTranslationNewPlaceholder = "Custom translation...",
        manualTranslationAddMorePlaceholder = "Add another translation...",
        voiceSearchDesc = "Voice search (German / English)",
        voiceSearchPromptGerman = "Sprechen Sie jetzt auf Deutsch...",
        voiceSearchPromptEnglish = "Speak now in English...",
        voiceSearchNotAvailable = "Speech recognition is not available on this device."
    )

    private val AR_STRINGS = SettingsStrings(
        language = AppLanguage.AR,
        confirm = "تأكيد",
        cancel = "إلغاء",
        save = "تأكيد",
        delete = "تأكيد",
        close = "إلغاء",
        back = "رجوع",
        searchPlaceholder = "بحث...",
        all = "الكل",
        none = "لا شيء",
        words = "كلمات",
        share = "مشاركة",
        saveToFile = "حفظ في ملف",
        freeBadge = "مجاني",

        languageSectionTitle = "لغة التطبيق",
        languageSectionSubtitle = "لغة التطبيق",
        langGermanName = "Deutsch",
        langEnglishName = "English",
        langArabicName = "العربية",

        translationLanguageSectionTitle = "لغة الترجمة",
        translationLanguageEnglish = "الإنجليزية",
        translationLanguageArabic = "العربية",

        voiceSearchLanguageSectionTitle = "لغة البحث الصوتي",
        voiceSearchLanguageGerman = "الألمانية",
        voiceSearchLanguageEnglish = "الإنجليزية",

        settingsTitle = "إعدادات الذكاء",
        aiSettingsSubtitle = "نماذج الذكاء واللغة والمفاتيح",
        settingsBackDesc = "الرجوع إلى الشاشة الرئيسية",
        notebookLabelPrefix = "الدفتر:",
        manageAllNotebooks = "إدارة الكل",
        themeModeTitle = "وضع المظهر (فاتح / داكن):",
        themeModeAuto = "النظام",
        themeModeLight = "فاتح",
        themeModeDark = "داكن",
        aiProviderTitle = "مزود الذكاء",
        geminiKeyLabel = "مفتاح Gemini",
        openRouterKeyLabel = "مفتاح OpenRouter",
        geminiKeyHint = "(من ai.google.dev)",
        openRouterKeyHint = "(من openrouter.ai/keys)",
        apiKeyPlaceholder = "الصق مفتاح API هنا...",
        secureStorageNotice = "محفوظ بأمان على هذا الجهاز",
        statusConfigured = "تم التكوين",
        statusNotConfigured = "غير مكوّن",
        pasteKeyButton = "لصق",
        clearKeyButton = "مسح",
        showHideKeyDesc = "إظهار / إخفاء المفتاح",
        activeModelTitle = "النموذج النشط",
        selectModelButton = "اختر النموذج",
        refreshModelsButton = "تحديث النماذج",
        loadingModelsStatus = "جارٍ التحميل...",
        filterFreeOnly = "المجانية فقط",
        filterFlashOnly = "Flash فقط",
        filterAllModels = "جميع النماذج",
        noModelsFound = "لا توجد نماذج",
        colorSchemeTitle = "سمة الألوان (Material 3)",
        themeMainColors = "خيارات سمات Material 3 (6 سمات)",
        themeBoldColors = "ألوان زاهية ومعبرة (10 سمات قوية)",
        themeWarmEarth = "بني محمر وتراكوتا",
        themeSlateSand = "أردواز ورمال",
        themeMossSage = "طحلب وميرمية",
        themeOceanPetrol = "أعماق البحر وبترولي",
        themePlumLavender = "برقوق وخزامى",
        historyStorageTitle = "موقع حفظ السجل",
        currentFolderLabel = "المجلد الحالي:",
        noFolderSelected = "لم يتم تحديد مجلد",
        changeFolderButton = "تغيير المجلد",
        defaultStorageNotice = "التخزين الافتراضي: مجلد التطبيق المحلي (محمي)",
        exportHistoryButton = "تصدير السجل (PDF / Excel)",
        importHistoryButton = "استيراد السجل",
        replaceHistoryCheckbox = "استبدال السجل الحالي عند الاستيراد",
        clearHistoryButton = "مسح السجل",
        clearHistoryDialogTitle = "مسح السجل؟",
        clearHistoryDialogMessage = { count -> "هل تريد حقاً مسح جميع إدخالات السجل البالغ عددها $count؟" },
        testKeyButton = "اختبار",
        saveAndCloseButton = "تأكيد",
        testingKeyStatus = "جارٍ الاختبار...",
        testKeySuccess = "المفتاح صالح!",
        testKeyFailure = "فشل الاختبار",
        remainingUsageLabel = "الطلبات المتبقية",
        remainingDailyRequests = { remaining, total -> "$remaining / $total" },

        myNotebooksTitle = "دفاتر الملاحظات الخاصة بي",
        activeNotebookBadge = "نشط",
        newNotebookButton = "دفتر جديد",
        newNotebookSubtitle = "إنشاء دفتر فارغ",
        manageNotebooksButton = "إدارة الدفاتر",
        createNotebookTitle = "إنشاء دفتر جديد",
        createNotebookPrompt = "أدخل اسماً للدفتر الجديد (مثل 'A1.1 - أساسيات' أو 'A2 - أفعال'):",
        notebookNameFieldLabel = "اسم دفتر الملاحظات",
        notebookColorLabel = "اللون:",
        createButton = "تأكيد",
        notebookManagerTitle = "الدفاتر",
        loadFromJsonButton = "استيراد JSON",
        loadFromJsonSubtitle = "دفتر مع إعداداته",
        exportOptionsSectionTitle = "خيارات التصدير",
        exportSecurityNote = "",
        exportAllCombinedTitle = "ملف واحد",
        exportAllCombinedSubtitle = "كل الدفاتر معًا",
        exportAllSeparateTitle = "ملفات منفصلة",
        exportAllSeparateSubtitle = "ملف لكل دفتر",
        exportSelectedTitle = "دفاتر محددة",
        exportSelectedSubtitle = "ملفات منفصلة للمحدد",
        activateNotebookAction = "تفعيل",
        renameNotebookAction = "إعادة تسمية",
        exportNotebookJsonAction = "تصدير بصيغة JSON",
        renameDialogTitle = "إعادة تسمية دفتر الملاحظات",
        renameDialogFieldLabel = "الاسم الجديد",
        deleteNotebookDialogTitle = "حذف دفتر الملاحظات؟",
        deleteNotebookDialogMessage = { name -> "هل تريد حقاً حذف دفتر الملاحظات '$name' مع كافة الكلمات والإعدادات المحفوظة نهائياً؟" },
        jsonExportDialogTitle = "تصدير دفتر الملاحظات",
        jsonExportPrompt = "هل ترغب في حفظ ملف JSON على جهازك أو مشاركته مباشرة عبر تطبيق آخر؟",
        selectNotebooksDialogTitle = "دفاتر الملاحظات المحددة",
        selectNotebooksCount = { selected, total -> "تم تحديد $selected من أصل $total" },
        exportFormatLabel = "صيغة التصدير:",
        formatCombinedTitle = "كملف واحد (مدمج)",
        formatCombinedSubtitle = "Ausgewählte Notizbücher.json",
        formatSeparateTitle = "كملفات منفصلة",
        formatSeparateSubtitle = "حفظ في مجلد الوجهة المحدد",
        exportCountButton = { count -> "تصدير ($count)" },
        importSingleTitle = "استيراد دفتر الملاحظات",
        importSinglePrompt = { words ->
            when {
                words == 1 -> "تم العثور على كلمة واحدة."
                words == 2 -> "تم العثور على كلمتين."
                words in 3..10 -> "تم العثور على $words كلمات."
                else -> "تم العثور على $words كلمة."
            }
        },
        importSingleNewNameLabel = "الاسم",
        importSingleCreateNewButton = "دفتر جديد",
        importSingleMergeButton = "دمج",
        importMultiTitle = "دفاتر متعددة",
        importMultiPrompt = { count, words, preview -> "يحتوي الملف على $count دفاتر بإجمالي $words كلمة:\n• $preview" },
        importMultiCombinedNameLabel = "الاسم عند الدمج في دفتر واحد",
        importMultiSeparateButton = { count -> "استيراد الكل ($count دفاتر منفصلة)" },
        importMultiCombinedButton = "استيراد كدفتر واحد",
        postImportKeyTitle = "إعداد مفتاح API",
        postImportKeyPrompt = { name -> "تم استيراد الدفتر '$name' بالإعدادات. هل ترغب في إدخال مفتاح API لميزات الذكاء الاصطناعي الآن؟" },
        postImportKeySkip = "تخطي",
        postImportKeySave = "حفظ المفتاح",
        postImportKeyOpenSettings = "فتح الإعدادات",
        postImportSecurityNote = "ملاحظة أمان: لا يتم حفظ مفاتيح API في ملفات التصدير أبداً.",

        colorPickerTitle = "اختيار اللون",
        colorPickerTabPalette = "لوحة الألوان",
        colorPickerTabWheel = "عجلة الألوان",
        colorPickerStandardColors = "الألوان القياسية:",
        colorPickerCustomColors = "الألوان المخصصة:",
        colorPickerNoCustomColors = "لا توجد ألوان مخصصة بعد",
        colorPickerAddCustomColor = "إضافة لون مخصص:",
        colorPickerAddButton = "إضافة",
        colorPickerSaturation = "التشبع",
        colorPickerBrightness = "السطوع",
        colorPickerCancel = "إلغاء",
        colorPickerApply = "تأكيد",
        colorPickerInvalidHex = "رمز سداسي غير صالح",
        colorPickerDeleteTitle = "حذف اللون",
        colorPickerDeleteMessage = "هل تريد حقاً حذف هذا اللون؟",
        colorPickerDeleteConfirm = "تأكيد",

        primaryStorageBadge = "أساسي",
        backupStorageBadge = "احتياطي",
        setAsPrimaryAction = "تعيين كموقع أساسي",
        setPrimaryConfirmTitle = "تغيير موقع التخزين الأساسي؟",
        setPrimaryConfirmMessage = { name -> "هل تريد تعيين '$name' كموقع تخزين أساسي؟ سيكون هذا الموقع هو المصدر الرئيسي لسجل الدفتر." },
        setPrimaryConfirmButton = "تأكيد",
        backupFoldersTitle = "مجلدات النسخ الاحتياطي",
        backingUpStatus = "جارٍ النسخ...",
        backupEmptyNotice = "لم يتم إعداد مجلدات نسخ احتياطي. أضف مجلدات لنسخ الدفاتر تلقائياً بصيغة JSON.",
        backupStatusActive = "✅ نشط",
        backupStatusUnreachable = "⚠️ غير قابل للوصول",
        addFolderButton = "إضافة مجلد",
        backupNowButton = "نسخ احتياطي الآن",
        removeFolderDesc = "إزالة المجلد",
        collapseDesc = "طي",
        expandDesc = "توسيع",

        colorSheetTitle = "اختيار سمة الألوان",
        colorSheetSubtitle = "100 مجموعة لونية في 10 فئات",
        colorModeLabel = "الوضع:",
        chooseColorGroupsLabel = "اختر مجموعات الألوان:",
        livePreviewLabel = "معاينة مباشرة:",
        designRecommendationsTitle = "توصيات التصميم:",
        designRecommendationsBody = "• حد أقصى 3 ألوان لكل عرض لقراءة مثالية.\n• تبقى ألوان الجنس النحوي (مذكر/مؤنث/محايد) ثابتة.\n• نسبة تباين لا تقل عن 4.5:1 لقراءة مريحة.",
        applyButton = "تأكيد",
        confirmApplyButton = "تأكيد",
        doneButton = "تأكيد",
        defaultResetButton = "افتراضي",

        exportDialogTitle = "تصدير",
        exportScopeLabel = "السجل:",
        exportFormatSectionLabel = "الصيغة:",
        paperSizeOrientationLabel = "حجم الورق والاتجاه:",
        portraitOrientation = "عمودي",
        landscapeOrientation = "أفقي",
        typographyBodyTitle = "الخط والحجم (النص)",
        typographyHeaderTitle = "الخط والحجم (العناوين)",
        fileNameLabel = "اسم الملف:",
        fontSizeDialogTitle = "اختيار حجم الخط",
        standardSizesLabel = "الأحجام القياسية:",
        customSizeLabel = "حجم مخصص:",
        fileSavedToast = "تم حفظ الملف بنجاح!",
        naturePickerTitle = "كرة الألوان",
        naturePickerSubtitle = "عضوي • هادئ • جميل",
        colorPreviewLabel = "معاينة اللون",
        colorModesLabel = "أوضاع الألوان",
        harmonySuggestionsTitle = "اقتراحات التناغم اللوني",
        savedColorsTitle = "الألوان المحفوظة",
        savedColorsSubtitle = "اختيار أو حذف",
        noSavedColorsText = "لا توجد ألوان محفوظة بعد.",
        addNewColorLabel = "إضافة لون جديد:",
        enterHexCodeLabel = "أدخل رمز اللون السداسي HEX:",
        hexInputHelperText = "أدخل رمزاً سداسياً من 6 خانات (مثل FF5733). تتحدث القيم وعجلة الألوان فوراً.",
        deleteColorPrompt = { hex -> "هل تريد حقاً إزالة اللون $hex من الألوان المحفوظة؟" },

        sortSheetTitle = "فرز",
        sortDirectionLabel = "الاتجاه",
        sortCriterionLabel = "المعيار",
        sortDateModeLabel = "وضع التاريخ",
        sortDateAutomatic = "تلقائي",
        sortDateManual = "يدوي",
        sortGenderSelectionLabel = "اختيار الجنس",

        tabExpressions = "تعبيرات",
        tabVerb = "فعل",
        tabVerbs = "أفعال",
        tabNouns = "أسماء",
        tabSentences = "جمل",
        tabWords = "كلمات",
        tabAdjectives = "صفات",
        searchPlaceholderExpressions = "ابحث عن تعبيرات",
        searchPlaceholderVerbs = "ابحث عن أفعال",
        searchPlaceholderWords = "ابحث عن كلمات",
        searchPlaceholderAdjectives = "ابحث عن صفات",
        searchButton = "بحث",
        stopButton = "إيقاف",
        speechSpeedTitle = "سرعة النطق",
        searchingWordsStatus = "جارٍ ترجمة الكلمات...",
        searchingAdjectivesStatus = "جارٍ تحليل صيغ الصفات...",
        searchingSentenceStatus = "جارٍ ترجمة الجملة...",
        searchingVerbStatus = "جارٍ تحليل جدول التصريف...",
        searchingNounStatus = "جارٍ تحليل جدول الإعراب...",
        historyHeaderTitle = "سجل البحث",
        historyClearButton = "مسح",
        historySearchPlaceholder = "البحث في السجل...",
        historyEmptyNoMatchesTitle = "لا توجد نتائج",
        historyEmptyTitle = "لا يوجد سجل بحث",
        historyEmptyNoMatchesSubtitle = { q -> "لا يوجد إدخال في السجل يطابق \"$q\"." },
        historyEmptySubtitle = "لا توجد مدخلات",
        resetSearchButton = "إعادة ضبط البحث",
        clearHistoryConfirmTitle = "مسح سجل البحث",
        clearHistoryConfirmText = "هل تريد حقاً إزالة جميع الإدخالات من السجل؟",
        deleteHistoryItemConfirmTitle = "حذف الإدخال؟",
        deleteHistoryItemConfirmText = "هل تريد إزالة هذا الإدخال من السجل؟",
        apiKeyBannerTitle = "مفتاح %s مطلوب",
        apiKeyBannerSubtitle = "أدخل مفتاح API",
        apiKeyBannerButton = "الإعدادات",
        manualTranslationEditPlaceholder = "تعديل الترجمة...",
        manualTranslationNewPlaceholder = "ترجمة خاصة...",
        manualTranslationAddMorePlaceholder = "إضافة ترجمة أخرى...",
        voiceSearchDesc = "البحث الصوتي (ألماني / إنجليزي)",
        voiceSearchPromptGerman = "تحدث الآن بالألمانية...",
        voiceSearchPromptEnglish = "تحدث الآن بالإنجليزية...",
        voiceSearchNotAvailable = "التعرف على الصوت غير متوفر على هذا الجهاز."
    )

    fun get(language: AppLanguage): SettingsStrings = when (language) {
        AppLanguage.DE -> DE_STRINGS
        AppLanguage.EN -> EN_STRINGS
        AppLanguage.AR -> AR_STRINGS
    }

    fun get(languageCode: String?): SettingsStrings = get(AppLanguage.fromCode(languageCode))
}
