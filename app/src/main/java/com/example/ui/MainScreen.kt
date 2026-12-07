package com.example.ui

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.IosShare
import com.example.R
import com.example.ui.theme.ControlMetrics
import androidx.lifecycle.repeatOnLifecycle
import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Translate
import com.example.data.GenerationErrorState
import com.example.data.extractAttemptReport
import com.example.data.local.WordHistoryEntity
import com.example.ui.components.entryFrame
import com.example.ui.components.EntryAction
import com.example.ui.components.AdaptiveDialogActionBar
import com.example.ui.components.DialogActionItem
import com.example.ui.components.DialogActionStyle
import com.example.ui.components.DialogSingleLineButtonText
import com.example.ui.components.FailoverNoticeBanner
import com.example.ui.components.GenerationErrorBanner
import com.example.ui.components.HistoryFormatterCache
import com.example.ui.components.HistorySortBottomSheet
import com.example.util.HistorySortOption
import com.example.ui.components.NomenListResultView
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import kotlin.math.roundToInt
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.GrammarResult
import com.example.data.model.GrammarType
import com.example.ui.components.ApiKeyDialog
import com.example.ui.components.ColorBottomSheet
import com.example.ui.components.AdjektivResultView
import com.example.ui.components.ClearHistoryConfirmDialog
import com.example.ui.components.CreateNotebookDialog
import com.example.ui.components.DeclensionResultView
import com.example.ui.components.DeleteHistoryItemConfirmDialog
import com.example.ui.components.DeletionPermissionDialog
import com.example.ui.components.FirstSearchNameNotebookDialog
import com.example.ui.components.GrammarTablesSheet
import com.example.ui.components.HistoryQuickDetailsCache
import com.example.ui.components.ImportMultiChoiceDialog
import com.example.ui.components.ImportSingleChoiceDialog
import com.example.ui.components.JsonExportActionDialog
import com.example.ui.components.NotebookManagerDialog
import com.example.ui.components.NotebookSwitcher
import com.example.ui.components.PrintExportDialog
import com.example.ui.components.SelectNotebooksExportDialog
import com.example.ui.components.SentenceResultView
import com.example.ui.components.UnifiedSpeechSpeedControl
import com.example.ui.components.VerbConjugationResultView
import com.example.ui.components.historySectionItems
import com.example.util.ExportSharingManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import androidx.compose.ui.graphics.Brush
import com.example.ui.theme.GeoBannerGradient
import com.example.ui.theme.GeoCardRibbonColor
import com.example.ui.theme.GeoGlowColor
import com.example.ui.theme.GeoIsBoldTheme
import com.example.ui.theme.GeoBackground
import com.example.ui.theme.GeoBorder
import com.example.ui.theme.GeoOnPrimaryContainer
import com.example.ui.theme.GeoOnSurface
import com.example.ui.theme.GeoOnSurfaceVariant
import com.example.ui.theme.GeoOutline
import com.example.ui.theme.GeoPrimary
import com.example.ui.theme.GeoPrimaryContainer
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.SettingsStrings
import com.example.ui.theme.GeoSecondary
import com.example.ui.theme.GeoSurface
import com.example.ui.theme.GeoSurfaceVariant

private val SCREEN_WORD_SPLIT_REGEX = Regex("[\\s,;]+")

internal data class VoiceSearchLaunchConfig(
    val languageTag: String,
    val prompt: String
)

internal fun resolveVoiceSearchConfig(
    voiceSearchLanguage: String,
    strings: SettingsStrings
): VoiceSearchLaunchConfig {
    return when (com.example.ui.theme.ThemePreferences.normalizeVoiceSearchLanguage(voiceSearchLanguage)) {
        "en" -> VoiceSearchLaunchConfig(
            languageTag = "en-US",
            prompt = strings.voiceSearchPromptEnglish
        )
        else -> VoiceSearchLaunchConfig(
            languageTag = "de-DE",
            prompt = strings.voiceSearchPromptGerman
        )
    }
}

internal fun buildVoiceSearchIntent(
    voiceSearchLanguage: String,
    strings: SettingsStrings
): Intent {
    val config = resolveVoiceSearchConfig(voiceSearchLanguage, strings)
    return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, config.languageTag)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, config.languageTag)
        putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, config.languageTag)
        putExtra(RecognizerIntent.EXTRA_PROMPT, config.prompt)
    }
}

internal fun handleVoiceRecognitionResult(
    resultCode: Int,
    data: Intent?,
    target: String?,
    onMainVoiceResult: (String) -> Unit,
    onHistoryVoiceResult: (String) -> Unit
): Boolean {
    if (resultCode != Activity.RESULT_OK) return false
    val spokenText = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        ?.firstOrNull()
        ?.trim()
    if (spokenText.isNullOrBlank()) return false
    if (target == "history") {
        onHistoryVoiceResult(spokenText)
    } else {
        onMainVoiceResult(spokenText)
    }
    return true
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val historyList by viewModel.historyList.collectAsStateWithLifecycle()
    val ttsSpeed by viewModel.ttsSpeedRate.collectAsStateWithLifecycle()
    val currentlySpokenText by viewModel.currentlySpokenText.collectAsStateWithLifecycle()
    val currentlySpokenId by viewModel.currentlySpokenId.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val strings = remember(uiState.appLanguage) { AppStrings.get(uiState.appLanguage) }

    val activeModelInfo = remember(uiState.selectedModel, uiState.availableModels) {
        uiState.availableModels.find { it.id.equals(uiState.selectedModel, ignoreCase = true) }
            ?: uiState.availableModels.firstOrNull()
    }

    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var historyItemToDeleteId by remember { mutableStateOf<Long?>(null) }
    var historySearchQuery by rememberSaveable { mutableStateOf("") }
    var isSortSheetOpen by rememberSaveable { mutableStateOf(false) }
    var voiceSearchTarget by rememberSaveable { mutableStateOf<String?>(null) }

    val currentSortOption = uiState.historySortOptions[uiState.selectedHistoryFilter] ?: HistorySortOption()
    val isSortActive = !currentSortOption.isDefault

    val speechRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        handleVoiceRecognitionResult(
            resultCode = result.resultCode,
            data = result.data,
            target = voiceSearchTarget,
            onMainVoiceResult = { spokenText ->
                viewModel.onQueryChange(spokenText)
                focusManager.clearFocus()
                keyboardController?.hide()
                viewModel.onSearch(spokenText)
            },
            onHistoryVoiceResult = { spokenText ->
                historySearchQuery = spokenText
                focusManager.clearFocus()
                keyboardController?.hide()
            }
        )
    }

    val launchVoiceSearch: (String) -> Unit = { target ->
        voiceSearchTarget = target
        try {
            val intent = buildVoiceSearchIntent(uiState.voiceSearchLanguage, strings)
            speechRecognizerLauncher.launch(intent)
        } catch (e: Exception) {
            Toast.makeText(context, strings.voiceSearchNotAvailable, Toast.LENGTH_SHORT).show()
        }
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.executeSaveJsonToUri(uri, context)
        }
    }

    val treeFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.executeTreeExport(uri, context, uiState.pendingTreeExportNotebookIds)
        }
    }

    val deletePermissionFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        viewModel.onExternalPrimaryPermissionTreeResult(uri)
    }

    val resumeLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(resumeLifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        resumeLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { resumeLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val filteredHistoryList by produceState(
        initialValue = historyList,
        keys = arrayOf(historyList, uiState.selectedHistoryFilter, historySearchQuery, currentSortOption)
    ) {
        if (historySearchQuery.isNotBlank()) {
            kotlinx.coroutines.delay(50)
        }
        withContext(Dispatchers.Default) {
            val filtered = com.example.util.HistoryFilterHelper.filterAndSortHistory(
                items = historyList,
                filterIndex = uiState.selectedHistoryFilter,
                query = historySearchQuery,
                sortOption = currentSortOption
            )
            val seenCompositeKeys = HashSet<String>(filtered.size * 2)
            val sanitized = ArrayList<WordHistoryEntity>(filtered.size)
            var syntheticIdCounter = -1L
            for (item in filtered) {
                val cleanWord = com.example.data.model.sanitizeHistoryWord(
                    item.word,
                    item.data.ifBlank { item.rawJsonResult },
                    item.type
                )
                if (cleanWord.isBlank() || cleanWord.equals("null", ignoreCase = true)) continue
                var repaired = item
                if (cleanWord != item.word) repaired = repaired.copy(word = cleanWord)
                if (repaired.genderArticle.equals("null", ignoreCase = true)) repaired = repaired.copy(genderArticle = "")
                if (repaired.gender.equals("null", ignoreCase = true)) repaired = repaired.copy(gender = "")
                if (repaired.id == 0L) {
                    repaired = repaired.copy(id = syntheticIdCounter--)
                }
                val compositeKey = "${repaired.id}_${repaired.word.lowercase(Locale.ROOT)}_${repaired.type.lowercase(Locale.ROOT)}_${repaired.timestamp}"
                if (seenCompositeKeys.add(compositeKey)) {
                    sanitized.add(repaired)
                }
            }
            HistoryQuickDetailsCache.prewarm(sanitized, maxItems = minOf(sanitized.size, 500))
            value = sanitized
        }
    }

    LaunchedEffect(uiState.errorMessage, uiState.generationErrorState) {
        val errorMsg = uiState.errorMessage
        if (errorMsg != null && uiState.generationErrorState == null) {
            snackbarHostState.showSnackbar(errorMsg)
            viewModel.onDismissError()
        }
    }

    // Text direction is strictly English / Latin LTR (No Arabic RTL)
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Ltr,
        LocalAppLanguage provides uiState.appLanguage,
        com.example.ui.theme.LocalTranslationLanguage provides uiState.translationLanguage
    ) {
        BackHandler(enabled = true) {
            if (isSortSheetOpen) {
                isSortSheetOpen = false
            } else if (showClearHistoryDialog) {
                showClearHistoryDialog = false
            } else if (historyItemToDeleteId != null) {
                historyItemToDeleteId = null
            } else {
                val handled = viewModel.handleBackPress()
                if (!handled) {
                    (context as? Activity)?.moveTaskToBack(true)
                }
            }
        }

        Scaffold(
            modifier = modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surfaceContainerHigh, GeoBackground, GeoBackground))),
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        NotebookSwitcher(
                            activeNotebook = uiState.activeNotebook,
                            allNotebooks = uiState.allNotebooks,
                            onSelectNotebook = { viewModel.selectNotebook(it) },
                            onCreateNotebookClick = { viewModel.openCreateNotebookDialog() },
                            onManageNotebooksClick = { viewModel.openManageNotebooksDialog() },
                            appLanguage = uiState.appLanguage,
                            backupNotebooks = uiState.backupNotebooks,
                            onPromoteBackupNotebook = { viewModel.promoteBackupNotebook(it) },
                            onOpenDropdown = { viewModel.refreshBackupNotebooks() },
                            primaryNotebooksLoadState = uiState.primaryNotebooksLoadState,
                            onRetryLoadPrimary = { viewModel.retryLoadPrimaryNotebooks() }
                        )
                    },
                    navigationIcon = {
                        val showBack = uiState.currentGrammarResult != null ||
                                       uiState.currentResult != null
                        if (showBack) {
                            IconButton(
                                onClick = { viewModel.handleBackPress() },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("toolbar_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = strings.back,
                                    tint = GeoOnSurface
                                )
                            }
                        }
                    },
                    actions = {
                        val surface = MaterialTheme.colorScheme.surfaceContainerHigh
                        val shape = RoundedCornerShape(22.dp)
                        Row(
                            modifier = Modifier.padding(end = 8.dp).clip(shape)
                                .background(surface).border(1.dp, GeoBorder, shape)
                                .padding(horizontal = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { viewModel.onOpenApiKeyDialog() },
                                modifier = Modifier.size(42.dp).testTag("active_model_pill")) {
                                val logo = when (uiState.selectedProvider) {
                                    com.example.data.ModelProvider.GEMINI -> R.drawable.provider_gemini
                                    com.example.data.ModelProvider.OPENROUTER -> if (surface.luminance() < 0.45f)
                                        R.drawable.provider_router_cloud else R.drawable.provider_router_ink
                                }
                                androidx.compose.foundation.Image(
                                    painterResource(logo), "${uiState.selectedProvider.displayName} · ${activeModelInfo?.name ?: uiState.selectedModel}",
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            IconButton(onClick = { viewModel.onOpenColorWindow() },
                                modifier = Modifier.size(42.dp).testTag("color_palette_button")) {
                                Icon(Icons.Outlined.ColorLens, strings.colorSchemeButtonDesc, Modifier.size(21.dp), tint = GeoPrimary)
                            }
                            IconButton(onClick = { viewModel.onOpenGrammarTables() },
                                modifier = Modifier.size(42.dp).testTag("grammar_tables_button")) {
                                Icon(Icons.Outlined.LibraryBooks, when (uiState.appLanguage) {
                                    "ar" -> "القواعد"
                                    "en" -> "Grammar"
                                    else -> "Grammatik"
                                }, Modifier.size(21.dp), tint = GeoPrimary)
                            }
                            IconButton(onClick = { viewModel.onOpenExportDialog() },
                                modifier = Modifier.size(42.dp).testTag("export_button")) {
                                Icon(Icons.Outlined.IosShare, strings.exportButtonDesc, Modifier.size(21.dp), tint = GeoPrimary)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
                    )
                )
            }
        ) { innerPadding ->
            val lazyListState = rememberLazyListState()
            val coroutineScope = rememberCoroutineScope()

            LaunchedEffect(uiState.activeNotebook?.id) {
                if (lazyListState.firstVisibleItemIndex > 0) {
                    lazyListState.scrollToItem(0)
                }
            }

            // Quick Scroll conditions: stable and independent of layout jitter
            val showScrollToTop by remember {
                derivedStateOf {
                    lazyListState.firstVisibleItemIndex >= 4
                }
            }

            val showScrollToBottom by remember {
                derivedStateOf {
                    val total = lazyListState.layoutInfo.totalItemsCount
                    total > 6 && lazyListState.firstVisibleItemIndex < total - 4
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = lazyListState
                ) {
                    item(key = "top_spacer") {
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                // Warning Banner if API Key is genuinely not configured after startup settings load
                if (uiState.isStartupSettingsLoaded && !uiState.hasApiKey) {
                    item(key = "api_key_warning_banner") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            shape = ControlMetrics.panel,
                            border = BorderStroke(1.dp, GeoBorder),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column {
                                        Text(
                                            text = strings.apiKeyRequiredTitle(uiState.selectedProvider),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Text(
                                            text = strings.apiKeyRequiredSubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { viewModel.onOpenApiKeyDialog() },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = GeoSurface,
                                        contentColor = GeoOnSurface
                                    ),
                                    border = BorderStroke(1.dp, GeoBorder),
                                    shape = ControlMetrics.shape,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("setup_api_key_banner_button")
                                ) {
                                    DialogSingleLineButtonText(
                                        text = strings.settingsButtonLabel,
                                        color = GeoOnSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Nomen / Verb / Wörter / Adjektive Capsule Tape (matches notebook settings segmented capsules)
                item(key = "search_panel") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(20.dp)).background(GeoSurface)
                        .border(1.dp, GeoBorder, RoundedCornerShape(20.dp)).padding(vertical = 4.dp)) {
                        SearchCategoryCapsuleBar(
                            selectedGrammarType = uiState.selectedGrammarType,
                            strings = strings,
                            onSelectType = { type -> viewModel.onGrammarTypeSelected(type) }
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Search Input Field Container (match_parent remaining width, inner left/right padding)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .entryFrame(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Leading search icon
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = GeoPrimary,
                                    modifier = Modifier.size(18.dp)
                                )

                                Spacer(modifier = Modifier.width(5.dp))

                                // Text Field + Placeholder Area
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (uiState.searchQuery.isEmpty()) {
                                        Text(
                                            text = when (uiState.selectedGrammarType) {
                                                GrammarType.VERB -> strings.searchPlaceholderVerbs
                                                GrammarType.NOMEN_LIST -> strings.searchPlaceholderWords
                                                GrammarType.ADJEKTIV -> strings.searchPlaceholderAdjectives
                                                else -> strings.searchPlaceholderExpressions
                                            },
                                            fontSize = 12.sp, lineHeight = 15.sp,
                                            color = GeoOnSurfaceVariant
                                        )
                                    }

                                    BasicTextField(
                                        value = uiState.searchQuery,
                                        onValueChange = { viewModel.onQueryChange(it) },
                                        singleLine = true,
                                        maxLines = 1,
                                        textStyle = TextStyle(
                                            fontSize = 13.sp,
                                            color = GeoOnSurface
                                        ),
                                        cursorBrush = SolidColor(GeoPrimary),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(onSearch = { viewModel.onSearch() }),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("search_input_field")
                                    )
                                }

                                // Voice Search Microphone Button inside search field
                                IconButton(
                                    onClick = { launchVoiceSearch("main") },
                                    modifier = Modifier
                                        .size(28.dp)
                                        .testTag("main_voice_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = strings.voiceSearchDesc,
                                        tint = GeoPrimary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }

                                // Clear Button if search query is not empty
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { viewModel.onQueryChange("") },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = strings.clearSearchInputDesc,
                                            tint = GeoOutline,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            // Margin between elements: 8dp between the search field and the search button
                            Spacer(modifier = Modifier.width(8.dp))

                            // Search Submit Button (Standardized decline-button outlined style with fully visible label)
                            EntryAction(if (uiState.isSearching) strings.stopButton else strings.searchButton, "search_submit_button") {
                                if (uiState.isSearching) viewModel.cancelSearch() else viewModel.onSearch()
                            }
                        }

                        UnifiedSpeechSpeedControl(
                            speed = ttsSpeed,
                            onSpeedChange = { viewModel.setTtsSpeed(it) },
                            modifier = Modifier.padding(vertical = 2.dp),
                            appLanguage = uiState.appLanguage
                        )


                    // B4: Subtle auto-dismissing Failover Switch Notice Banner
                    uiState.failoverNotice?.let { notice ->
                        run {
                            FailoverNoticeBanner(
                                notice = notice,
                                strings = strings,
                                containerColor = GeoPrimaryContainer.copy(alpha = 0.72f),
                                contentColor = GeoOnPrimaryContainer,
                                accentColor = GeoPrimary,
                                borderColor = GeoBorder,
                                onDismiss = { viewModel.onDismissFailoverNotice() }
                            )
                        }
                    }

                    // Failure Domain B: User-centric Generation Error Banner with hidden-by-default redacted diagnostics
                    uiState.generationErrorState?.let { genError ->
                        run {
                            val diagnostics = remember(genError) {
                                viewModel.getRedactedDiagnostics(genError.extractAttemptReport())
                            }
                            GenerationErrorBanner(
                                errorState = genError,
                                provider = uiState.selectedProvider,
                                strings = strings,
                                redactedDiagnosticsText = diagnostics,
                                onRetry = { viewModel.onRetryLastSearch() },
                                onOpenSettings = { viewModel.onOpenApiKeyDialog() },
                                onDismiss = { viewModel.onDismissGenerationError() }
                            )
                        }
                    }

                    // Searching Indicator
                    if (uiState.isSearching) {
                        androidx.compose.runtime.key("searching_indicator") {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                shape = ControlMetrics.panel,
                                border = BorderStroke(1.dp, GeoBorder),
                                colors = CardDefaults.cardColors(containerColor = GeoSurfaceVariant),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp,
                                        color = GeoPrimary
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Text(
                                        text = if (uiState.selectedGrammarType == GrammarType.NOMEN_LIST) {
                                            strings.translatingWordsStatus
                                        } else if (uiState.selectedGrammarType == GrammarType.ADJEKTIV) {
                                            strings.analyzingAdjectivesStatus
                                        } else if (uiState.searchQuery.trim().split(SCREEN_WORD_SPLIT_REGEX).filter { it.isNotBlank() }.size >= 2) {
                                            strings.translatingSentenceStatus
                                        } else if (uiState.selectedGrammarType == GrammarType.VERB) {
                                            strings.analyzingConjugationStatus
                                        } else {
                                            strings.analyzingDeclensionStatus
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = GeoOnSurface
                                    )
                                }
                            }
                        }
                    }

                    // Grammar Result View: Noun, Verb, or Sentence
                    val hasActiveResult = (uiState.currentGrammarResult != null || uiState.currentResult != null) && !uiState.isSearching
                    if (hasActiveResult) {
                        androidx.compose.runtime.key("active_grammar_result") {
                            when (val grammarRes = uiState.currentGrammarResult) {
                                is GrammarResult.Adjektiv -> {
                                    AdjektivResultView(
                                        result = grammarRes.result,
                                        onSpeak = { text, id -> viewModel.speakGerman(text, id) },
                                        ttsSpeed = ttsSpeed,
                                        onTtsSpeedChange = { viewModel.setTtsSpeed(it) },
                                        currentlySpokenText = currentlySpokenText,
                                        currentlySpokenId = currentlySpokenId,
                                        currentManualTranslation = uiState.currentManualTranslation,
                                        onSaveManualTranslation = { viewModel.saveManualTranslation(it, GrammarType.ADJEKTIV.displayName, grammarRes.result.word) },
                                        inputQuery = uiState.searchQuery
                                    )
                                }
                                is GrammarResult.Verb -> {
                                    VerbConjugationResultView(
                                        result = grammarRes.conjugation,
                                        onSpeak = { text, id -> viewModel.speakGerman(text, id) },
                                        ttsSpeed = ttsSpeed,
                                        onTtsSpeedChange = { viewModel.setTtsSpeed(it) },
                                        currentlySpokenText = currentlySpokenText,
                                        currentlySpokenId = currentlySpokenId,
                                        currentManualTranslation = uiState.currentManualTranslation,
                                        onSaveManualTranslation = { viewModel.saveManualTranslation(it, GrammarType.VERB.displayName, grammarRes.conjugation.word) },
                                        inputQuery = uiState.searchQuery
                                    )
                                }
                                is GrammarResult.Noun -> {
                                    DeclensionResultView(
                                        result = grammarRes.declension,
                                        selectedTab = uiState.selectedNumberTab,
                                        onTabSelected = { viewModel.onSelectTab(it) },
                                        onSpeak = { text, id -> viewModel.speakGerman(text, id) },
                                        onSpeakTranslation = { text, id, lang -> viewModel.speakText(text, id, lang) },
                                        onExport = { viewModel.onOpenExportDialog() },
                                        ttsSpeed = ttsSpeed,
                                        onTtsSpeedChange = { viewModel.setTtsSpeed(it) },
                                        currentlySpokenText = currentlySpokenText,
                                        currentlySpokenId = currentlySpokenId,
                                        currentManualTranslation = uiState.currentManualTranslation,
                                        onSaveManualTranslation = { viewModel.saveManualTranslation(it, GrammarType.NOMEN.displayName, grammarRes.declension.word) },
                                        inputQuery = uiState.searchQuery
                                    )
                                }
                                is GrammarResult.Sentence -> {
                                    SentenceResultView(
                                        result = grammarRes.declension,
                                        onSpeak = { text, id -> viewModel.speakGerman(text, id) },
                                        currentlySpokenText = currentlySpokenText,
                                        currentlySpokenId = currentlySpokenId,
                                        currentManualTranslation = uiState.currentManualTranslation,
                                        onSaveManualTranslation = { viewModel.saveManualTranslation(it, GrammarType.SENTENCE.displayName, grammarRes.declension.word) },
                                        inputQuery = uiState.searchQuery
                                    )
                                }
                                is GrammarResult.NomenList -> {
                                    NomenListResultView(
                                        result = grammarRes.declension,
                                        onSpeak = { text, id -> viewModel.speakGerman(text, id) },
                                        currentlySpokenText = currentlySpokenText,
                                        currentlySpokenId = currentlySpokenId,
                                        currentManualTranslation = uiState.currentManualTranslation,
                                        onSaveManualTranslation = { viewModel.saveManualTranslation(it, GrammarType.NOMEN_LIST.displayName, grammarRes.declension.word) },
                                        inputQuery = uiState.searchQuery
                                    )
                                }
                                null -> {
                                    uiState.currentResult?.let { nounRes ->
                                        val isNomenList = uiState.selectedGrammarType == GrammarType.NOMEN_LIST ||
                                            nounRes.gender.equals("Wörter", ignoreCase = true) ||
                                            nounRes.gender.equals("Wort", ignoreCase = true) ||
                                            nounRes.gender.equals("Nomen", ignoreCase = true)
                                        val isSentence = !isNomenList && (nounRes.gender.equals("Satz", ignoreCase = true) ||
                                            nounRes.gender == "–" ||
                                            nounRes.word.trim().split(SCREEN_WORD_SPLIT_REGEX).filter { it.isNotBlank() }.size >= 2)
                                        if (isNomenList) {
                                            NomenListResultView(
                                                result = nounRes,
                                                onSpeak = { text, id -> viewModel.speakGerman(text, id) },
                                                currentlySpokenText = currentlySpokenText,
                                                currentlySpokenId = currentlySpokenId,
                                                currentManualTranslation = uiState.currentManualTranslation,
                                                onSaveManualTranslation = { viewModel.saveManualTranslation(it, GrammarType.NOMEN_LIST.displayName, nounRes.word) },
                                                inputQuery = uiState.searchQuery
                                            )
                                        } else if (isSentence) {
                                            SentenceResultView(
                                                result = nounRes,
                                                onSpeak = { text, id -> viewModel.speakGerman(text, id) },
                                                currentlySpokenText = currentlySpokenText,
                                                currentlySpokenId = currentlySpokenId,
                                                currentManualTranslation = uiState.currentManualTranslation,
                                                onSaveManualTranslation = { viewModel.saveManualTranslation(it, GrammarType.SENTENCE.displayName, nounRes.word) },
                                                inputQuery = uiState.searchQuery
                                            )
                                        } else {
                                            DeclensionResultView(
                                                result = nounRes,
                                                selectedTab = uiState.selectedNumberTab,
                                                onTabSelected = { viewModel.onSelectTab(it) },
                                                onSpeak = { text, id -> viewModel.speakGerman(text, id) },
                                                onExport = { viewModel.onOpenExportDialog() },
                                                ttsSpeed = ttsSpeed,
                                                onTtsSpeedChange = { viewModel.setTtsSpeed(it) },
                                                currentlySpokenText = currentlySpokenText,
                                                currentlySpokenId = currentlySpokenId,
                                                currentManualTranslation = uiState.currentManualTranslation,
                                                onSaveManualTranslation = { viewModel.saveManualTranslation(it, GrammarType.NOMEN.displayName, nounRes.word) },
                                                inputQuery = uiState.searchQuery
                                            )
                                        }
                                    }
                                }
                            }
                        }

                    }
                    }
                }

                if (!uiState.isSearching) {
                    historySectionItems(
                        historyList = historyList,
                        filteredList = filteredHistoryList,
                        selectedFilterIndex = uiState.selectedHistoryFilter,
                        historySearchQuery = historySearchQuery,
                        onSearchQueryChange = { historySearchQuery = it },
                        onFilterChanged = { viewModel.onSelectHistoryFilter(it) },
                        onSelectWord = { viewModel.onSelectHistoryItem(it) },
                        onDeleteItem = { historyItemToDeleteId = it },
                        onRequestClearAll = { showClearHistoryDialog = true },
                        onOpenSortSheet = { isSortSheetOpen = true },
                        isSortActive = isSortActive,
                        onSpeak = { text, id -> viewModel.speakGerman(text, id) },
                        currentlySpokenText = currentlySpokenText,
                        currentlySpokenId = currentlySpokenId,
                        onVoiceSearchClick = {
                            launchVoiceSearch("history")
                        }
                    )
                }
            }

            if (!uiState.isSearching) {
                DekloHistoryScrollbar(
                    state = lazyListState,
                    total = lazyListState.layoutInfo.totalItemsCount,
                    modifier = Modifier.align(Alignment.BottomEnd)
                        .historyTrack(lazyListState)
                        .padding(end = 2.dp, bottom = 4.dp)
                )
            }

            // Refined, stable Floating Dock for Quick Scroll navigation
            QuickScrollFloatingDock(
                showScrollToTop = showScrollToTop,
                showScrollToBottom = showScrollToBottom,
                onScrollToTop = {
                    coroutineScope.launch {
                        lazyListState.animateScrollToItem(0)
                    }
                },
                onScrollToBottom = {
                    coroutineScope.launch {
                        val total = lazyListState.layoutInfo.totalItemsCount
                        if (total > 0) {
                            lazyListState.animateScrollToItem(total - 1)
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 12.dp)
            )
        }
    }

    if (showClearHistoryDialog) {
        ClearHistoryConfirmDialog(
            onConfirm = {
                viewModel.onClearHistory()
                showClearHistoryDialog = false
            },
            onDismiss = { showClearHistoryDialog = false }
        )
    }

    if (isSortSheetOpen) {
        HistorySortBottomSheet(
            currentSortOption = currentSortOption,
            selectedCategoryIndex = uiState.selectedHistoryFilter,
            onSortOptionChanged = { newOption ->
                viewModel.onUpdateHistorySort(uiState.selectedHistoryFilter, newOption)
            },
            onDismissRequest = { isSortSheetOpen = false }
        )
    }

    historyItemToDeleteId?.let { id ->
        DeleteHistoryItemConfirmDialog(
            onConfirm = {
                viewModel.onDeleteHistoryItem(id)
                historyItemToDeleteId = null
            },
            onDismiss = { historyItemToDeleteId = null }
        )
    }

    // Settings & AI Models Dialog
    if (uiState.isApiKeyDialogOpen) {
        val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle, uiState.selectedProvider, uiState.geminiApiKeyInput) {
            lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                // Debounce typing and refresh again on return to the foreground.
                kotlinx.coroutines.delay(900)
                while (true) {
                    viewModel.onModelDropdownOpened()
                    kotlinx.coroutines.delay(60_000)
                }
            }
        }
        ApiKeyDialog(
            selectedProvider = uiState.selectedProvider,
            geminiKey = uiState.geminiApiKeyInput,
            openRouterKey = uiState.openRouterApiKeyInput,
            selectedModel = uiState.selectedModel,
            defaultModel = uiState.defaultModel,
            isDefaultModelUnavailable = uiState.isDefaultModelUnavailable,
            availableModels = uiState.availableModels,
            selectedTheme = uiState.selectedTheme,
            isTestingKey = uiState.isTestingKey,
            testKeyResult = uiState.testKeyResult,
            isRefreshingModels = uiState.isRefreshingModels,
            refreshModelsStatus = uiState.refreshModelsStatus,
            catalogUiState = uiState.catalogUiState,
            showSaveUnsavedKeyHint = uiState.showSaveUnsavedKeyHint,
            remainingDailyRequests = uiState.remainingDailyRequests,
            totalDailyQuota = uiState.totalDailyQuota,
            savedHistoryCount = historyList.size,
            selectedHistoryFolderName = uiState.selectedHistoryFolderName,
            replaceHistoryOnImport = uiState.replaceHistoryOnImport,
            importStatusMessage = uiState.importStatusMessage,
            onDismiss = { viewModel.onCloseApiKeyDialog() },
            onSelectProvider = { provider -> viewModel.onSelectProvider(provider) },
            onGeminiKeyChange = { key -> viewModel.onGeminiApiKeyInputChange(key) },
            onOpenRouterKeyChange = { key -> viewModel.onOpenRouterApiKeyInputChange(key) },
            onSelectModel = { modelId -> viewModel.onSelectModel(modelId) },
            onModelDropdownOpened = { viewModel.onModelDropdownOpened() },
            onRefreshOpenRouterModels = { viewModel.onRefreshOpenRouterModels() },
            onRefreshGeminiModels = { viewModel.onRefreshGeminiModels() },
            onSelectTheme = { theme -> viewModel.onThemeSelected(theme) },
            onTestKey = { viewModel.onTestApiKey() },
            onSaveAll = { viewModel.onSaveApiKey() },
            onClearKey = { viewModel.onClearApiKey() },
            onOpenExport = { viewModel.onOpenExportDialog(fromSettings = true) },
            onClearHistory = { viewModel.onClearHistory() },
            onSelectHistoryFolder = { uri -> viewModel.onSelectHistoryFolder(uri) },
            onImportHistoryFile = { uri -> viewModel.onImportHistoryFile(uri) },
            onReplaceHistoryOnImportChange = { replace -> viewModel.setReplaceHistoryOnImport(replace) },
            onDismissImportStatus = { viewModel.clearImportStatusMessage() },
            activeNotebookName = uiState.activeNotebook?.name
                ?: if (uiState.primaryNotebooksLoadState == com.example.data.notebook.PrimaryNotebooksLoadState.LOADED) {
                    com.example.data.notebook.NotebookRepository.PLACEHOLDER_NOTEBOOK_NAME
                } else {
                    ""
                },
            onRenameNotebook = { newName ->
                uiState.activeNotebook?.let { viewModel.renameNotebook(it.id, newName) }
            },
            themeMode = uiState.themeMode,
            onThemeModeChange = { mode -> viewModel.onThemeModeSelected(mode) },
            onOpenNotebookManager = { viewModel.onOpenNotebookManagerFromSettings() },
            appLanguage = uiState.appLanguage,
            onAppLanguageSelected = { lang -> viewModel.onAppLanguageSelected(lang) },
            translationLanguage = uiState.translationLanguage,
            onTranslationLanguageSelected = { lang -> viewModel.onTranslationLanguageSelected(lang) },
            voiceSearchLanguage = uiState.voiceSearchLanguage,
            onVoiceSearchLanguageSelected = { lang -> viewModel.onVoiceSearchLanguageSelected(lang) }
        )
    }

    // Separate 100-Color Window (Bottom Sheet)
    if (uiState.isColorWindowOpen) {
        ColorBottomSheet(
            currentTheme = uiState.selectedTheme,
            currentThemeMode = uiState.themeMode,
            onDismiss = { viewModel.onCloseColorWindow() },
            onApplyTheme = { theme, mode ->
                viewModel.onApplyColorTheme(theme, mode)
            },
            appLanguage = uiState.appLanguage
        )
    }

    // Create Notebook Dialog
    if (uiState.isCreateNotebookDialogOpen) {
        CreateNotebookDialog(
            onDismiss = { viewModel.closeCreateNotebookDialog() },
            onCreate = { name, themeColorId, themeMode ->
                viewModel.createNotebook(name, themeColorId, themeMode)
            },
            appLanguage = uiState.appLanguage,
            initialThemeColorId = uiState.selectedTheme.id,
            initialThemeMode = uiState.themeMode,
            errorMessage = uiState.createNotebookError
        )
    }

    // First Search Notebook Naming Dialog (when in empty Deklo placeholder state)
    if (uiState.showFirstSearchNameDialog) {
        FirstSearchNameNotebookDialog(
            onDismiss = { viewModel.cancelFirstNotebookFromSearch() },
            onSave = { name -> viewModel.confirmFirstNotebookFromSearch(name) },
            appLanguage = uiState.appLanguage,
            errorMessage = uiState.firstSearchNameError,
            isSaving = uiState.isSavingFirstNotebook
        )
    }

    // Deletion Permission Required Dialog
    val pendingDeleteName = uiState.pendingDeletePermissionNotebookName
    if (pendingDeleteName != null) {
        DeletionPermissionDialog(
            notebookName = pendingDeleteName,
            permissionState = uiState.deletionPermissionState,
            onConfirmAppOwned = {
                viewModel.grantAppOwnedDeletionPermission()
                val pendingIds = uiState.pendingDeletePrimaryNotebookIds
                if (pendingIds.size > 1) {
                    viewModel.deleteSelectedPrimaryNotebooks(pendingIds)
                } else if (pendingIds.size == 1) {
                    viewModel.deleteNotebook(pendingIds.first())
                } else {
                    val targetNb = uiState.allNotebooks.find { it.name == pendingDeleteName }
                    if (targetNb != null) {
                        viewModel.deleteNotebook(targetNb.id)
                    }
                }
            },
            onRequestExternalSaf = {
                deletePermissionFolderLauncher.launch(null)
            },
            onDismiss = { viewModel.dismissDeletePermissionRequiredDialog() },
            appLanguage = uiState.appLanguage
        )
    }

    // Rename Notebook Error Dialog
    val renameErr = uiState.renameNotebookError
    if (renameErr != null) {
        val strings = remember(uiState.appLanguage) { AppStrings.get(uiState.appLanguage) }
        AlertDialog(
            onDismissRequest = { viewModel.dismissRenameNotebookError() },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp),
            title = {
                Text(
                    text = strings.renameDialogTitle,
                    fontWeight = FontWeight.Bold
                )
            },
            text = { Text(text = renameErr) },
            confirmButton = {
                AdaptiveDialogActionBar(
                    actions = listOf(
                        DialogActionItem(
                            label = strings.confirm,
                            onClick = { viewModel.dismissRenameNotebookError() },
                            style = DialogActionStyle.PRIMARY
                        )
                    )
                )
            }
        )
    }

    // Delete Notebook Error Dialog
    val deleteErr = uiState.deleteNotebookError
    if (deleteErr != null) {
        val strings = remember(uiState.appLanguage) { AppStrings.get(uiState.appLanguage) }
        val deleteErrorActions = buildList {
            if (uiState.deletionPermissionState.storageType == com.example.data.notebook.PrimaryStorageType.EXTERNAL_SAF) {
                add(
                    DialogActionItem(
                        label = strings.reselectPrimaryFolderAction,
                        onClick = {
                            viewModel.dismissDeleteNotebookError()
                            deletePermissionFolderLauncher.launch(null)
                        },
                        style = DialogActionStyle.OUTLINED
                    )
                )
            }
            add(
                DialogActionItem(
                    label = strings.confirm,
                    onClick = { viewModel.dismissDeleteNotebookError() },
                    style = DialogActionStyle.PRIMARY
                )
            )
        }
        AlertDialog(
            onDismissRequest = { viewModel.dismissDeleteNotebookError() },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp),
            title = {
                Text(
                    text = strings.deleteNotebookDialogTitle,
                    fontWeight = FontWeight.Bold
                )
            },
            text = { Text(text = deleteErr) },
            confirmButton = {
                AdaptiveDialogActionBar(actions = deleteErrorActions)
            }
        )
    }

    // Manage Notebooks Dialog
    if (uiState.isManageNotebooksDialogOpen) {
        NotebookManagerDialog(
            notebooks = uiState.allNotebooks,
            activeNotebookId = uiState.activeNotebook?.id ?: "",
            onDismiss = { viewModel.closeManageNotebooksDialog() },
            onSelectNotebook = { id ->
                viewModel.selectNotebook(id)
            },
            onCreateNotebook = {
                viewModel.openCreateNotebookDialog()
            },
            onRenameNotebook = { id, newName ->
                viewModel.renameNotebook(id, newName)
            },
            onDeleteNotebook = { id ->
                viewModel.deleteNotebook(id)
            },
            onExportJson = { id ->
                viewModel.prepareSingleNotebookExport(id)
            },
            onImportJson = { uri ->
                viewModel.handleImportJsonUri(uri, context)
            },
            onExportAllCombined = {
                viewModel.prepareAllNotebooksCombinedExport()
            },
            onExportAllSeparate = {
                if (uiState.allNotebooks.isNotEmpty()) {
                    viewModel.setPendingTreeExport(null)
                    treeFolderLauncher.launch(null)
                }
            },
            onExportSelectedClick = {
                viewModel.openSelectNotebooksExportDialog()
            },
            backupFolders = uiState.backupFolders,
            backupNotebooks = uiState.backupNotebooks,
            externalFolderScans = uiState.externalFolderScans,
            primaryLoadState = uiState.primaryNotebooksLoadState,
            onRetryLoadPrimary = { viewModel.retryLoadPrimaryNotebooks() },
            isLoadingBackupNotebooks = uiState.isLoadingBackupNotebooks,
            isBackingUp = uiState.isBackingUp,
            onAddBackupFolder = { uri ->
                viewModel.addBackupFolder(uri)
            },
            onSetPrimaryBackupFolder = { uriString ->
                viewModel.setPrimaryBackupFolder(uriString)
            },
            onRemoveBackupFolder = { uriString ->
                viewModel.removeBackupFolder(uriString)
            },
            onBackupNow = {
                viewModel.backupNow { success, message ->
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            },
            onPromoteBackupNotebook = { entry ->
                viewModel.promoteBackupNotebook(entry)
            },
            onExportBackupNotebookJson = { entry ->
                viewModel.prepareBackupNotebookExport(entry)
            },
            onDeleteBackupNotebook = { entry ->
                viewModel.deleteBackupNotebook(entry)
            },
            onDeleteSelectedPrimaryNotebooks = { ids ->
                viewModel.deleteSelectedPrimaryNotebooks(ids)
            },
            onDeleteSelectedExternalBackups = { entries ->
                viewModel.deleteSelectedExternalBackups(entries)
            },
            onStorageTabSelected = {
                viewModel.refreshBackupsSilentReadOnly()
            },
            syncStatusMessage = uiState.syncStatusMessage,
            onDismissSyncStatus = { viewModel.clearSyncStatusMessage() },
            isSyncing = uiState.isManualSyncing,
            onManualSyncClick = { viewModel.runSyncDiscoveryScan() },
            appLanguage = uiState.appLanguage
        )
    }

    // Grouped Read-Only Sync Discovery Confirmation Dialog
    uiState.syncDiscoveryResult?.let { discoveryResult ->
        com.example.ui.components.SyncDiscoveryConfirmationDialog(
            discoveryResult = discoveryResult,
            onConfirm = { selected -> viewModel.confirmSyncDiscovery(selected) },
            onDismiss = { viewModel.dismissSyncDiscovery() },
            appLanguage = uiState.appLanguage
        )
    }

    // JSON Action Dialog (Speichern unter / Teilen)
    uiState.activeJsonExportTarget?.let { target ->
        JsonExportActionDialog(
            fileName = target.fileName,
            title = target.title,
            onSaveToFile = {
                saveJsonLauncher.launch(target.fileName)
            },
            onShare = {
                viewModel.shareActiveJsonExport(context)
            },
            onDismiss = {
                viewModel.dismissJsonExportDialog()
            },
            appLanguage = uiState.appLanguage
        )
    }

    // Select Notebooks Export Dialog (Mode 2: Selected notebooks separately)
    if (uiState.isSelectNotebooksExportDialogOpen) {
        SelectNotebooksExportDialog(
            notebooks = uiState.allNotebooks,
            onDismiss = { viewModel.closeSelectNotebooksExportDialog() },
            onExportSeparate = { selectedIds ->
                viewModel.closeSelectNotebooksExportDialog()
                viewModel.setPendingTreeExport(selectedIds)
                treeFolderLauncher.launch(null)
            },
            appLanguage = uiState.appLanguage
        )
    }

    // Single Notebook Import Choice Dialog
    uiState.importSingleChoice?.let { singleChoice ->
        ImportSingleChoiceDialog(
            detectedName = singleChoice.detectedName,
            wordCount = singleChoice.words.size,
            onMergeIntoActive = {
                viewModel.executeImportSingleMerge()
            },
            onCreateAsNew = { newName ->
                viewModel.executeImportSingleAsNew(newName)
            },
            onDismiss = {
                viewModel.dismissImportSingleChoice()
            },
            appLanguage = uiState.appLanguage
        )
    }

    // Multi-Notebook Import Choice Dialog
    uiState.importMultiChoice?.let { multiChoice ->
        ImportMultiChoiceDialog(
            notebookNames = multiChoice.notebooksMap.keys.toList(),
            totalWordCount = multiChoice.notebooksMap.values.sumOf { it.size },
            fallbackName = multiChoice.fallbackName,
            onImportAllSeparate = {
                viewModel.executeImportMultiSeparate()
            },
            onImportAsSingle = { name ->
                viewModel.executeImportMultiAsSingle(name)
            },
            onDismiss = {
                viewModel.dismissImportMultiChoice()
            },
            appLanguage = uiState.appLanguage
        )
    }

    // Grammar Tables & Pronunciation Sheet
    if (uiState.isGrammarTablesOpen) {
        GrammarTablesSheet(
            onDismiss = { viewModel.onCloseGrammarTables() },
            onSpeak = { text, id -> viewModel.speakGerman(text, id) },
            currentlySpokenId = currentlySpokenId,
            ttsSpeed = ttsSpeed,
            onTtsSpeedChange = { viewModel.setTtsSpeed(it) },
            verbResult = uiState.grammarVerbResult,
            isVerbLoading = uiState.isGrammarVerbLoading,
            verbError = uiState.grammarVerbError,
            onSearchVerb = { viewModel.searchGrammarVerb(it) },
            onClearVerb = { viewModel.clearGrammarVerb() },
            appLanguage = uiState.appLanguage
        )
    }

    // Print & Export Dialog (Unified PDF / Excel)
    if (uiState.isExportDialogOpen) {
        val unifiedExportData by produceState(
            initialValue = MainViewModel.UnifiedExportData(emptyList(), emptyList(), emptyList()),
            keys = arrayOf(historyList, uiState.currentGrammarResult, uiState.currentResult, uiState.currentManualTranslation)
        ) {
            value = withContext(Dispatchers.IO) {
                viewModel.getUnifiedHistoryForExport()
            }
        }
        val initialScope = when (uiState.selectedGrammarType) {
            GrammarType.NOMEN -> com.example.util.DeclensionHistoryExportHelper.ExportScope.NOMEN
            GrammarType.VERB -> com.example.util.DeclensionHistoryExportHelper.ExportScope.VERB
            GrammarType.ADJEKTIV -> com.example.util.DeclensionHistoryExportHelper.ExportScope.ADJEKTIV
            GrammarType.SENTENCE -> com.example.util.DeclensionHistoryExportHelper.ExportScope.NOMEN
            GrammarType.NOMEN_LIST -> com.example.util.DeclensionHistoryExportHelper.ExportScope.NOMEN
        }
        PrintExportDialog(
            currentGrammarResult = uiState.currentGrammarResult,
            nounHistory = unifiedExportData.nouns,
            verbHistory = unifiedExportData.verbs,
            adjektivHistory = unifiedExportData.adjectives,
            initialScope = initialScope,
            notebookName = uiState.activeNotebook?.name ?: "",
            appLanguage = uiState.appLanguage,
            onDismiss = { viewModel.onCloseExportDialog() }
        )
    }

    }
}

private val DekloCategoryBoltIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "DekloCategoryBolt",
        defaultWidth = 8.dp,
        defaultHeight = 14.dp,
        viewportWidth = 10.2f,
        viewportHeight = 18f
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(4.1f, 18f)
            horizontalLineTo(3.1f)
            lineTo(4.1f, 11f)
            horizontalLineTo(0.6f)
            curveTo(0.02f, 11f, 0.03f, 10.68f, 0.22f, 10.34f)
            lineTo(6.1f, 0f)
            horizontalLineTo(7.1f)
            lineTo(6.1f, 7f)
            horizontalLineTo(9.6f)
            curveTo(10.09f, 7f, 10.16f, 7.33f, 10.07f, 7.51f)
            lineTo(4.1f, 18f)
            close()
        }
    }.build()
}

private val DekloCategoryDescriptionIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "DekloCategoryDescription",
        defaultWidth = 11.2.dp,
        defaultHeight = 14.dp,
        viewportWidth = 16f,
        viewportHeight = 20f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd
        ) {
            moveTo(10f, 0f)
            horizontalLineTo(2f)
            curveTo(0.9f, 0f, 0f, 0.9f, 0f, 2f)
            verticalLineTo(18f)
            curveTo(0f, 19.1f, 0.9f, 20f, 2f, 20f)
            horizontalLineTo(14f)
            curveTo(15.1f, 20f, 16f, 19.1f, 16f, 18f)
            verticalLineTo(6f)
            lineTo(10f, 0f)
            close()
            moveTo(12f, 14f)
            horizontalLineTo(4f)
            verticalLineTo(12f)
            horizontalLineTo(12f)
            verticalLineTo(14f)
            close()
            moveTo(12f, 10f)
            horizontalLineTo(4f)
            verticalLineTo(8f)
            horizontalLineTo(12f)
            verticalLineTo(10f)
            close()
            moveTo(9f, 7f)
            verticalLineTo(1.5f)
            lineTo(14.5f, 7f)
            horizontalLineTo(9f)
            close()
        }
    }.build()
}

private val DekloCategoryTagIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "DekloCategoryTag",
        defaultWidth = 14.dp,
        defaultHeight = 14.dp,
        viewportWidth = 20.2f,
        viewportHeight = 20.2f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd
        ) {
            moveTo(19.41f, 9.41f)
            lineTo(10.58f, 0.58f)
            curveTo(10.21f, 0.21f, 9.7f, 0f, 9.17f, 0f)
            horizontalLineTo(2f)
            curveTo(0.9f, 0f, 0f, 0.9f, 0f, 2f)
            verticalLineTo(9.17f)
            curveTo(0f, 9.7f, 0.21f, 10.21f, 0.59f, 10.58f)
            lineTo(9.42f, 19.41f)
            curveTo(10.2f, 20.19f, 11.47f, 20.19f, 12.25f, 19.41f)
            lineTo(19.42f, 12.24f)
            curveTo(20.2f, 11.46f, 20.2f, 10.19f, 19.41f, 9.41f)
            close()
            moveTo(4.5f, 6f)
            curveTo(3.67f, 6f, 3f, 5.33f, 3f, 4.5f)
            curveTo(3f, 3.67f, 3.67f, 3f, 4.5f, 3f)
            curveTo(5.33f, 3f, 6f, 3.67f, 6f, 4.5f)
            curveTo(6f, 5.33f, 5.33f, 6f, 4.5f, 6f)
            close()
        }
    }.build()
}

@Composable
internal fun SearchCategoryCapsuleBar(
    selectedGrammarType: GrammarType,
    strings: com.example.ui.i18n.SettingsStrings,
    onSelectType: (GrammarType) -> Unit,
    modifier: Modifier = Modifier
) {
    val searchTypes = listOf(
        GrammarType.NOMEN to strings.tabExpressions,
        GrammarType.VERB to strings.tabVerb,
        GrammarType.NOMEN_LIST to strings.tabWords,
        GrammarType.ADJEKTIV to strings.tabAdjectives
    )
    val selected = searchTypes.indexOfFirst { it.first == selectedGrammarType }.coerceAtLeast(0)
    com.example.ui.components.LabeledCapsules(
        searchTypes.map { it.second }, selected, { onSelectType(searchTypes[it].first) },
        modifier.padding(horizontal = 16.dp, vertical = 4.dp).testTag("grammar_type_toggle_bar"),
        iconAndGap = 17.dp, tag = { "grammar_type_tab_${searchTypes[it].first.name.lowercase()}" }
    ) { index, isSelected ->
        val (type, label) = searchTypes[index]
        val contentTint = MaterialTheme.colorScheme.onSurface
        val icon = when (type) {
            GrammarType.NOMEN -> DekloCategoryDescriptionIcon
            GrammarType.VERB -> DekloCategoryBoltIcon
            GrammarType.ADJEKTIV -> DekloCategoryTagIcon
            else -> Icons.Default.Translate
        }
        val iconSizeModifier = Modifier.size(14.dp)
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentTint,
                modifier = iconSizeModifier
                    .testTag("grammar_type_icon_${type.name.lowercase()}")
            )
            com.example.ui.components.CapsuleLabel(label)
        }
    }
}

@Composable
private fun QuickScrollFloatingDock(
    showScrollToTop: Boolean,
    showScrollToBottom: Boolean,
    onScrollToTop: () -> Unit,
    onScrollToBottom: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isVisible = showScrollToTop || showScrollToBottom

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.85f, animationSpec = tween(200)),
        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.85f, animationSpec = tween(150)),
        modifier = modifier
    ) {
        Surface(
            shape = ControlMetrics.dialog,
            color = if (GeoIsBoldTheme) GeoSurfaceVariant else MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, if (GeoIsBoldTheme) GeoCardRibbonColor else GeoPrimary.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier.padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (showScrollToTop) {
                    IconButton(
                        onClick = onScrollToTop,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("scroll_to_top_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = "Nach ganz oben scrollen",
                            tint = if (GeoIsBoldTheme) GeoPrimary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                if (showScrollToTop && showScrollToBottom) {
                    HorizontalDivider(
                        modifier = Modifier.width(24.dp),
                        thickness = 1.dp,
                        color = GeoOnSurfaceVariant.copy(alpha = 0.2f)
                    )
                }

                if (showScrollToBottom) {
                    IconButton(
                        onClick = onScrollToBottom,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("scroll_to_bottom_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Nach ganz unten scrollen",
                            tint = if (GeoIsBoldTheme) GeoPrimary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

