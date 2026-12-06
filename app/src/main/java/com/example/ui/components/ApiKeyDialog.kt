package com.example.ui.components

import com.example.ui.theme.ControlMetrics
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.fillMaxHeight
import com.example.R
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.luminance
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.data.AiModelInfo
import com.example.data.CatalogFallbackReason
import com.example.data.CatalogUiState
import com.example.data.ModelProvider
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.AppThemePackage

/**
 * AI & Language Settings Bottom Sheet styled identically to the Export Bottom Sheet:
 * - Full-width bottom sheet (`topStart = 20.dp, topEnd = 20.dp`) with top drag handle & close `×`
 * - 3-tier tonal M3 hierarchy (`surfaceContainerLow` -> `surfaceContainer` -> `surfaceContainerHigh`)
 * - Export-matched `40.dp` dropdown rows & `12.dp` `DropdownMenu` popups for Provider, Model (searchable & filterable), App Language, and Translation Language
 * - Clean API Key field, Test Key action, Daily Quota summary, and `48.dp` bottom Cancel / Confirm buttons
 */
@Composable
fun ApiKeyDialog(
    selectedProvider: ModelProvider,
    geminiKey: String,
    openRouterKey: String,
    selectedModel: String,
    defaultModel: String = selectedModel,
    isDefaultModelUnavailable: Boolean = false,
    availableModels: List<AiModelInfo>,
    selectedTheme: AppThemePackage = AppThemePackage.NAT_FERN,
    isTestingKey: Boolean,
    testKeyResult: Pair<Boolean, String>?,
    isRefreshingModels: Boolean = false,
    refreshModelsStatus: String? = null,
    catalogUiState: CatalogUiState? = null,
    showSaveUnsavedKeyHint: Boolean = false,
    currentClockMillis: Long = System.currentTimeMillis(),
    remainingDailyRequests: Int,
    totalDailyQuota: Int,
    savedHistoryCount: Int = 0,
    selectedHistoryFolderName: String = "Kein Ordner ausgewählt",
    replaceHistoryOnImport: Boolean = false,
    importStatusMessage: String? = null,
    onDismiss: () -> Unit,
    onSelectProvider: (ModelProvider) -> Unit,
    onGeminiKeyChange: (String) -> Unit,
    onOpenRouterKeyChange: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    onModelDropdownOpened: () -> Unit = {},
    onRefreshOpenRouterModels: () -> Unit = {},
    onRefreshGeminiModels: () -> Unit = {},
    onSelectTheme: ((AppThemePackage) -> Unit)? = null,
    onTestKey: () -> Unit,
    onSaveAll: () -> Unit,
    onClearKey: () -> Unit,
    onOpenExport: () -> Unit = {},
    onClearHistory: () -> Unit = {},
    onSelectHistoryFolder: ((android.net.Uri) -> Unit)? = null,
    onImportHistoryFile: ((android.net.Uri) -> Unit)? = null,
    onReplaceHistoryOnImportChange: ((Boolean) -> Unit)? = null,
    onDismissImportStatus: (() -> Unit)? = null,
    activeNotebookName: String = "",
    onRenameNotebook: ((String) -> Unit)? = null,
    themeMode: String = "auto",
    onThemeModeChange: ((String) -> Unit)? = null,
    onOpenNotebookManager: (() -> Unit)? = null,
    appLanguage: String = "de",
    onAppLanguageSelected: ((String) -> Unit)? = null,
    onLanguageChange: ((String) -> Unit)? = null,
    translationLanguage: String = "en",
    onTranslationLanguageSelected: ((String) -> Unit)? = null,
    voiceSearchLanguage: String = "de",
    onVoiceSearchLanguageSelected: ((String) -> Unit)? = null
) {
    var isKeyVisible by remember { mutableStateOf(false) }
    var providerDropdownExpanded by remember { mutableStateOf(false) }
    var modelDropdownExpanded by remember { mutableStateOf(false) }
    var appLanguageDropdownExpanded by remember { mutableStateOf(false) }
    var translationLanguageDropdownExpanded by remember { mutableStateOf(false) }
    var voiceLanguageDropdownExpanded by remember { mutableStateOf(false) }
    var modelSearchQuery by remember { mutableStateOf("") }
    var showFreeOnly by remember(selectedProvider) { mutableStateOf(false) }

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val strings = remember(appLanguage) { AppStrings.get(appLanguage) }

    // 3 Distinct Dark/Light Surface Levels matching Export Bottom Sheet
    val sheetSurface = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f)
    val cardSurface = MaterialTheme.colorScheme.surfaceContainer
    val controlSurface = MaterialTheme.colorScheme.surfaceContainerHigh
    val accentColor = MaterialTheme.colorScheme.primary
    val primaryText = MaterialTheme.colorScheme.onSurface
    val mutedText = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.74f)
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    CompositionLocalProvider(
        LocalLayoutDirection provides strings.language.layoutDirection,
        LocalAppLanguage provides appLanguage
    ) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = true
            )
        ) {
            com.example.ui.theme.FrostedWindowBackdrop()
            val localView = LocalView.current
            val density = LocalDensity.current
            val dialogWindow = (localView.parent as? DialogWindowProvider)?.window
            SideEffect {
                dialogWindow?.let { win ->
                    win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    win.setBackgroundDrawableResource(android.R.color.transparent)
                    win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    win.setDimAmount(0.46f)
                    @Suppress("DEPRECATION")
                    win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                }
            }

            // Fallback read of host Activity bottom system insets
            val dialogNavBottomPx = WindowInsets.navigationBars.getBottom(density)
            val activityNavBottomPx = remember(context, localView) {
                val targetView = context.findHostActivity()?.window?.decorView ?: localView.rootView
                val rootInsets = ViewCompat.getRootWindowInsets(targetView)
                if (rootInsets != null) {
                    val navBottom = rootInsets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
                    val gestureBottom = rootInsets.getInsets(WindowInsetsCompat.Type.mandatorySystemGestures()).bottom
                    maxOf(navBottom, gestureBottom)
                } else {
                    0
                }
            }
            val unconsumedNavBottomDp = with(density) {
                (activityNavBottomPx - dialogNavBottomPx).coerceAtLeast(0).toDp()
            }

            BackHandler(enabled = true) {
                onDismiss()
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Transparent)
                    .pointerInput(Unit) {
                        detectTapGestures {
                            focusManager.clearFocus()
                            onDismiss()
                        }
                    }
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
                contentAlignment = Alignment.BottomCenter
            ) {
                val sheetMaxHeight = (maxHeight - 16.dp).coerceAtLeast(220.dp)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = sheetMaxHeight)
                        .pointerInput(Unit) {
                            detectTapGestures { focusManager.clearFocus() }
                        }
                        .testTag("api_key_dialog"),
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    color = sheetSurface,
                    tonalElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = unconsumedNavBottomDp)
                    ) {
                        // Top Drag Handle + Sheet Header
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 10.dp, start = 16.dp, end = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(36.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(mutedText.copy(alpha = 0.45f))
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = strings.settingsTitle,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryText,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 2.dp)
                                )
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("settings_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = strings.close,
                                        tint = mutedText,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = dividerColor, thickness = 1.dp)

                        // Scrollable Body matching Export's rhythm & card nesting
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // 1. Combined AI Configuration Card (Provider -> Model -> API Key & Connection Test)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ControlMetrics.shape)
                                    .background(cardSurface)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // A. AI Provider Dropdown
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SheetSectionLabel(
                                        provider = selectedProvider,
                                        title = strings.aiProviderTitle,
                                        accentColor = accentColor,
                                        primaryText = primaryText
                                    )

                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(ControlMetrics.standard)
                                                .clip(ControlMetrics.shape)
                                                .background(controlSurface)
                                                .clickable { providerDropdownExpanded = true }
                                                .padding(horizontal = 12.dp)
                                                .testTag("provider_dropdown_button"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ProviderMark(selectedProvider, Modifier.size(16.dp))
                                            Text(
                                                text = selectedProvider.displayName,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                imageVector = Icons.Default.KeyboardArrowDown,
                                                contentDescription = null,
                                                tint = mutedText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        DropdownMenu(
                                            expanded = providerDropdownExpanded,
                                            onDismissRequest = { providerDropdownExpanded = false },
                                            shape = ControlMetrics.shape,
                                            containerColor = cardSurface,
                                            border = BorderStroke(1.dp, dividerColor)
                                        ) {
                                            ModelProvider.entries.forEach { provider ->
                                                val isSelected = provider == selectedProvider
                                                DropdownMenuItem(
                                                    modifier = Modifier.testTag("provider_${provider.id}_button"),
                                                    text = {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                        ) {
                                                            ProviderMark(provider, Modifier.size(16.dp))
                                                            Text(
                                                                text = provider.displayName,
                                                                fontSize = 13.sp,
                                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                                color = if (isSelected) accentColor else primaryText,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            if (isSelected) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Check,
                                                                    contentDescription = null,
                                                                    tint = accentColor,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                            }
                                                        }
                                                    },
                                                    onClick = {
                                                        onSelectProvider(provider)
                                                        providerDropdownExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(color = dividerColor, thickness = 1.dp)

                                // B. Active Model Searchable & Filterable Dropdown
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val modelControlHeight = ControlMetrics.standard
                                    val activeModelInfo = availableModels.find { it.id.equals(selectedModel, ignoreCase = true) }
                                    val effectiveId = if (selectedModel.isNotBlank()) {
                                        selectedModel
                                    } else if (availableModels.isNotEmpty()) {
                                        availableModels.first().id
                                    } else {
                                        strings.noModelsFound
                                    }
                                    SheetSectionLabel(
                                        provider = selectedProvider,
                                        title = strings.activeModelTitle,
                                        accentColor = accentColor,
                                        primaryText = primaryText
                                    )

                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        Row(modifier = Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = modelControlHeight).fillMaxHeight()
                                                    .clip(ControlMetrics.shape)
                                                    .background(controlSurface)
                                                    .clickable {
                                                        modelDropdownExpanded = true
                                                        onModelDropdownOpened()
                                                    }
                                                    .testTag("model_dropdown_button")
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                ProviderMark(selectedProvider, Modifier.size(16.dp))
                                                Text(
                                                    text = activeModelInfo?.name ?: effectiveId,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = primaryText,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Icon(
                                                    imageVector = Icons.Default.KeyboardArrowDown,
                                                    contentDescription = null,
                                                    tint = mutedText,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }

                                            IconButton(
                                                onClick = {
                                                    if (selectedProvider == ModelProvider.GEMINI) {
                                                        onRefreshGeminiModels()
                                                    } else {
                                                        onRefreshOpenRouterModels()
                                                    }
                                                },
                                                enabled = !isRefreshingModels,
                                                modifier = Modifier
                                                    .width(modelControlHeight).fillMaxHeight()
                                                    .clip(ControlMetrics.shape)
                                                    .background(controlSurface)
                                                    .testTag("dropdown_refresh_models_button")
                                            ) {
                                                if (isRefreshingModels) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(18.dp),
                                                        strokeWidth = 2.dp,
                                                        color = accentColor
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Default.Refresh,
                                                        contentDescription = strings.refreshModelsTooltip,
                                                        tint = accentColor,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                        val filteredModels = remember(availableModels, modelSearchQuery, showFreeOnly, selectedProvider) {
                                            availableModels.filter { model ->
                                                val matchesQuery = model.name.contains(modelSearchQuery, ignoreCase = true) ||
                                                    model.id.contains(modelSearchQuery, ignoreCase = true)
                                                val matchesTier = !showFreeOnly || when (selectedProvider) {
                                                    ModelProvider.OPENROUTER -> model.isFreeTier
                                                    ModelProvider.GEMINI -> com.example.data.ApiKeyManager.isFlashOrLiteModelId(model.id)
                                                }
                                                matchesQuery && matchesTier
                                            }
                                        }
                                        // Searchable model menu
                                        DropdownMenu(
                                            expanded = modelDropdownExpanded,
                                            onDismissRequest = {
                                                modelDropdownExpanded = false
                                                modelSearchQuery = ""
                                            },
                                            shape = ControlMetrics.shape,
                                            containerColor = cardSurface,
                                            border = BorderStroke(1.dp, dividerColor),
                                            modifier = Modifier
                                                .widthIn(min = 270.dp, max = 380.dp)
                                                .fillMaxWidth(0.90f)
                                                .heightIn(max = 380.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                // Model search
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    BasicTextField(
                                                        value = modelSearchQuery,
                                                        onValueChange = { modelSearchQuery = it },
                                                        singleLine = true,
                                                        textStyle = TextStyle(
                                                            fontSize = 13.sp,
                                                            color = primaryText
                                                        ),
                                                        cursorBrush = SolidColor(accentColor),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("model_search_input"),
                                                        decorationBox = { innerTextField ->
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .height(modelControlHeight)
                                                                    .clip(ControlMetrics.shape)
                                                                    .background(controlSurface)
                                                                    .padding(horizontal = 10.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Search,
                                                                    contentDescription = null,
                                                                    tint = mutedText,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                                Box(
                                                                    modifier = Modifier.weight(1f),
                                                                    contentAlignment = Alignment.CenterStart
                                                                ) {
                                                                    if (modelSearchQuery.isEmpty()) {
                                                                        Text(
                                                                            text = strings.searchPlaceholder,
                                                                            fontSize = 12.sp,
                                                                            color = mutedText,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis
                                                                        )
                                                                    }
                                                                    innerTextField()
                                                                }
                                                                if (modelSearchQuery.isNotEmpty()) {
                                                                    Icon(
                                                                        imageVector = Icons.Default.Clear,
                                                                        contentDescription = strings.clearKeyButton,
                                                                        tint = mutedText,
                                                                        modifier = Modifier
                                                                            .size(16.dp)
                                                                            .clickable { modelSearchQuery = "" }
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    )


                                                }

                                                // Clean Filter Toggle Pill + Count
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    val filterLabel = when (selectedProvider) {
                                                        ModelProvider.GEMINI -> strings.filterFlashOnly
                                                        ModelProvider.OPENROUTER -> strings.filterFreeOnly
                                                    }
                                                    Box(modifier = Modifier.weight(1f)) {
                                                        Row(
                                                            modifier = Modifier
                                                                .clip(ControlMetrics.shape)
                                                                .background(
                                                                    if (showFreeOnly) accentColor.copy(alpha = 0.14f) else controlSurface
                                                                )
                                                                .border(
                                                                    width = 1.dp,
                                                                    color = if (showFreeOnly) accentColor.copy(alpha = 0.45f) else Color.Transparent,
                                                                    shape = ControlMetrics.shape
                                                                )
                                                                .clickable { showFreeOnly = !showFreeOnly }
                                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                                                .testTag("model_filter_chip"),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.FilterList,
                                                                contentDescription = null,
                                                                tint = if (showFreeOnly) accentColor else mutedText,
                                                                modifier = Modifier.size(13.dp)
                                                            )
                                                            Text(
                                                                text = filterLabel,
                                                                fontSize = 11.sp,
                                                                fontWeight = if (showFreeOnly) FontWeight.SemiBold else FontWeight.Medium,
                                                                color = if (showFreeOnly) accentColor else mutedText,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }

                                                    Text(
                                                        text = "${filteredModels.size} / ${availableModels.size}",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = mutedText,
                                                        maxLines = 1
                                                    )
                                                }

                                                val dropdownBannerText = when {
                                                    selectedProvider == ModelProvider.GEMINI && catalogUiState != null ->
                                                        strings.catalogStatusMessage(catalogUiState, currentClockMillis)
                                                    !refreshModelsStatus.isNullOrBlank() -> refreshModelsStatus
                                                    else -> null
                                                }
                                                if (!dropdownBannerText.isNullOrBlank()) {
                                                    CatalogStatusStrip(
                                                    provider = selectedProvider,                                                        text = dropdownBannerText,
                                                        catalogUiState = catalogUiState,
                                                        accentColor = accentColor,
                                                        mutedText = mutedText,
                                                        controlSurface = controlSurface,
                                                        testTag = "dropdown_catalog_status_banner"
                                                    )
                                                }
                                            }

                                            HorizontalDivider(color = dividerColor, thickness = 1.dp)

                                            if (availableModels.isEmpty()) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = when {
                                                                isRefreshingModels -> strings.loadingModelsStatus
                                                                selectedProvider == ModelProvider.GEMINI && catalogUiState != null ->
                                                                    strings.catalogStatusMessage(catalogUiState, currentClockMillis)
                                                                else -> strings.noModelsFound
                                                            },
                                                            fontSize = 12.sp,
                                                            color = mutedText
                                                        )
                                                    },
                                                    onClick = {}
                                                )
                                            } else if (filteredModels.isEmpty()) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = strings.noModelsFound,
                                                            fontSize = 12.sp,
                                                            color = mutedText
                                                        )
                                                    },
                                                    onClick = {}
                                                )
                                            } else {
                                                val viewportWidth = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp * 0.88f).coerceAtMost(374.dp)
                                                androidx.compose.foundation.lazy.LazyColumn(
                                                    Modifier.width(viewportWidth).height((filteredModels.size.coerceAtMost(4) * 76).dp.coerceAtMost(220.dp))
                                                ) {
                                                    items(filteredModels.size, key = { filteredModels[it].id }) { index ->
                                                        val model = filteredModels[index]
                                                        val isActiveWorking = model.id.equals(selectedModel, ignoreCase = true)
                                                        val isDefault = selectedProvider == ModelProvider.GEMINI &&
                                                            defaultModel.isNotBlank() &&
                                                            model.id.equals(defaultModel, ignoreCase = true)
                                                        val hasAnyBadge = isDefault || model.isFreeTier || model.isAlias || model.isPreview
                                                        DropdownMenuItem(
                                                            modifier = Modifier
                                                                .defaultMinSize(minHeight = 48.dp)
                                                                .testTag("model_row_${model.id}"),
                                                            trailingIcon = if (isActiveWorking) {
                                                                {
                                                                    Icon(
                                                                        imageVector = Icons.Default.Check,
                                                                        contentDescription = strings.activeModelTitle,
                                                                        tint = accentColor,
                                                                        modifier = Modifier
                                                                            .size(16.dp)
                                                                            .testTag("model_active_checkmark")
                                                                    )
                                                                }
                                                            } else {
                                                                null
                                                            },
                                                            text = {
                                                                Column(
                                                                    modifier = Modifier.fillMaxWidth(),
                                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                                ) {
                                                                    Row(
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                                    ) {
                                                                        ProviderMark(model.provider, Modifier.size(14.dp))
                                                                        Text(
                                                                            text = model.name,
                                                                            fontWeight = if (isActiveWorking || isDefault) FontWeight.SemiBold else FontWeight.Medium,
                                                                            fontSize = 12.5.sp,
                                                                            color = if (isActiveWorking) accentColor else primaryText,
                                                                            maxLines = 2,
                                                                            overflow = TextOverflow.Ellipsis
                                                                        )
                                                                    }
                                                                    if (hasAnyBadge) {
                                                                        @OptIn(ExperimentalLayoutApi::class)
                                                                        FlowRow(
                                                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                                                        ) {
                                                                            if (isDefault) {
                                                                                CompactModelBadge(
                                                                                    label = strings.defaultBadgeLabel,
                                                                                    bgColor = accentColor.copy(alpha = 0.16f),
                                                                                    fgColor = accentColor,
                                                                                    modifier = Modifier.testTag("model_default_badge")
                                                                                )
                                                                            }
                                                                            if (model.provider == ModelProvider.OPENROUTER && model.isFreeTier) {
                                                                                FreeBadge(accentColor = accentColor)
                                                                            }
                                                                            if (model.isAlias) {
                                                                                CompactModelBadge(
                                                                                    label = strings.aliasBadgeLabel,
                                                                                    bgColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                                                                                    fgColor = MaterialTheme.colorScheme.onTertiaryContainer
                                                                                )
                                                                            }
                                                                            if (model.isPreview) {
                                                                                CompactModelBadge(
                                                                                    label = strings.previewBadgeLabel,
                                                                                    bgColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                                                                    fgColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                                                )
                                                                            }
                                                                        }
                                                                    }
                                                                    Text(
                                                                        text = model.id,
                                                                        fontSize = 10.5.sp,
                                                                        fontFamily = FontFamily.Monospace,
                                                                        color = mutedText,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                    if (model.provider == ModelProvider.OPENROUTER && model.functionalDescription.isNotBlank()) {
                                                                        Text(
                                                                            text = model.functionalDescription,
                                                                            fontSize = 11.sp,
                                                                            color = mutedText,
                                                                            maxLines = 2,
                                                                            overflow = TextOverflow.Ellipsis,
                                                                            modifier = Modifier.padding(top = 1.dp)
                                                                        )
                                                                    }
                                                                }
                                                            },
                                                            onClick = {
                                                                onSelectModel(model.id)
                                                                modelDropdownExpanded = false
                                                                modelSearchQuery = ""
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Dedicated uncrowded container for full technical Model ID (no long Gemini description)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(ControlMetrics.shape)
                                            .background(controlSurface.copy(alpha = 0.5f))
                                            .padding(horizontal = 10.dp, vertical = 7.dp)
                                            .testTag("active_model_details_box"),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = effectiveId,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = primaryText.copy(alpha = 0.85f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (selectedProvider == ModelProvider.GEMINI &&
                                            defaultModel.isNotBlank() &&
                                            !defaultModel.equals(effectiveId, ignoreCase = true)
                                        ) {
                                            Text(
                                                text = "${strings.defaultBadgeLabel}: $defaultModel",
                                                fontSize = 10.5.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = mutedText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.testTag("default_model_summary_text")
                                            )
                                        }
                                        if (selectedProvider == ModelProvider.OPENROUTER &&
                                            activeModelInfo != null &&
                                            activeModelInfo.functionalDescription.isNotBlank()
                                        ) {
                                            Text(
                                                text = activeModelInfo.functionalDescription,
                                                fontSize = 11.sp,
                                                color = mutedText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    if (selectedProvider == ModelProvider.GEMINI &&
                                        isDefaultModelUnavailable &&
                                        defaultModel.isNotBlank()
                                    ) {
                                        CatalogStatusStrip(
                                                    provider = selectedProvider,                                            text = "${strings.defaultModelUnavailableNotice}: $defaultModel",
                                            catalogUiState = CatalogUiState.EmptyCompatible(hasPreviousCache = true),
                                            accentColor = accentColor,
                                            mutedText = mutedText,
                                            controlSurface = controlSurface,
                                            testTag = "default_model_unavailable_notice"
                                        )
                                    }

                                    // Conditional Catalog Status Alert Banner (Failure Domain A)
                                    val statusTextForBanner = when {
                                        selectedProvider == ModelProvider.GEMINI && catalogUiState != null ->
                                            strings.catalogStatusMessage(catalogUiState, currentClockMillis)
                                        !refreshModelsStatus.isNullOrBlank() -> refreshModelsStatus
                                        else -> null
                                    }
                                    if (!statusTextForBanner.isNullOrBlank()) {
                                        CatalogStatusStrip(
                                                    provider = selectedProvider,                                            text = statusTextForBanner,
                                            catalogUiState = catalogUiState,
                                            accentColor = accentColor,
                                            mutedText = mutedText,
                                            controlSurface = controlSurface,
                                            testTag = "catalog_status_banner"
                                        )
                                    }

                                    // B10: Unsaved-key preview hint prompting Confirm to save
                                    if (selectedProvider == ModelProvider.GEMINI && showSaveUnsavedKeyHint) {
                                        CatalogStatusStrip(
                                                    provider = selectedProvider,                                            text = strings.unsavedKeySaveHint,
                                            catalogUiState = CatalogUiState.CachedFallback(
                                                reason = CatalogFallbackReason.KEY_CHANGED,
                                                cachedAtMillis = currentClockMillis,
                                                isStale = false
                                            ),
                                            accentColor = accentColor,
                                            mutedText = mutedText,
                                            controlSurface = controlSurface,
                                            testTag = "unsaved_key_hint_banner"
                                        )
                                    }
                                }

                                HorizontalDivider(color = dividerColor, thickness = 1.dp)

                                // C. API Key Input + Test Action + Result Banner
                                val keyLabel = when (selectedProvider) {
                                    ModelProvider.GEMINI -> strings.geminiKeyLabel
                                    ModelProvider.OPENROUTER -> strings.openRouterKeyLabel
                                }
                                val keyHint = when (selectedProvider) {
                                    ModelProvider.GEMINI -> strings.geminiKeyHint
                                    ModelProvider.OPENROUTER -> strings.openRouterKeyHint
                                }
                                val currentKey = when (selectedProvider) {
                                    ModelProvider.GEMINI -> geminiKey
                                    ModelProvider.OPENROUTER -> openRouterKey
                                }
                                val onKeyChange = when (selectedProvider) {
                                    ModelProvider.GEMINI -> onGeminiKeyChange
                                    ModelProvider.OPENROUTER -> onOpenRouterKeyChange
                                }
                                val inputTestTag = when (selectedProvider) {
                                    ModelProvider.GEMINI -> "gemini_key_input"
                                    ModelProvider.OPENROUTER -> "openrouter_key_input"
                                }
                                val placeholderText = when (selectedProvider) {
                                    ModelProvider.GEMINI -> "AIzaSy..."
                                    ModelProvider.OPENROUTER -> "sk-or-..."
                                }
                                val testButtonTag = when (selectedProvider) {
                                    ModelProvider.GEMINI -> "test_gemini_key_button"
                                    ModelProvider.OPENROUTER -> "test_openrouter_key_button"
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SheetSectionLabel(
                                        icon = Icons.Default.Key,
                                        title = keyLabel,
                                        accentColor = accentColor,
                                        primaryText = primaryText
                                    )

                                    // Borderless Export-style input box with focus outline only on active focus
                                    var isKeyFocused by remember { mutableStateOf(false) }
                                    BasicTextField(
                                        value = currentKey,
                                        onValueChange = onKeyChange,
                                        singleLine = true,
                                        visualTransformation = if (isKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Password,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(onDone = {
                                            focusManager.clearFocus()
                                            onSaveAll()
                                        }),
                                        textStyle = TextStyle(
                                            fontSize = 13.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = primaryText
                                        ),
                                        cursorBrush = SolidColor(accentColor),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { isKeyFocused = it.isFocused }
                                            .testTag(inputTestTag),
                                        decorationBox = { innerTextField ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(ControlMetrics.primary)
                                                    .clip(ControlMetrics.shape)
                                                    .background(controlSurface)
                                                    .border(
                                                        width = if (isKeyFocused) 1.5.dp else 1.dp,
                                                        color = if (isKeyFocused) accentColor else Color.Transparent,
                                                        shape = ControlMetrics.shape
                                                    )
                                                    .padding(start = 12.dp, end = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier.weight(1f),
                                                    contentAlignment = Alignment.CenterStart
                                                ) {
                                                    if (currentKey.isEmpty()) {
                                                        Text(
                                                            text = placeholderText,
                                                            fontSize = 13.sp,
                                                            fontFamily = FontFamily.Monospace,
                                                            color = mutedText.copy(alpha = 0.6f),
                                                            maxLines = 1
                                                        )
                                                    }
                                                    innerTextField()
                                                }
                                                IconButton(
                                                    onClick = { isKeyVisible = !isKeyVisible },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (isKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                        contentDescription = strings.showHideKeyDesc,
                                                        tint = mutedText,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                if (currentKey.isNotEmpty()) {
                                                    IconButton(
                                                        onClick = onClearKey,
                                                        modifier = Modifier.size(36.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Clear,
                                                            contentDescription = strings.clearKeyButton,
                                                            tint = mutedText,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    )

                                    // Dedicated uncrowded caption line for source hint
                                    Text(
                                        text = keyHint,
                                        fontSize = 11.sp,
                                        color = mutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 2.dp)
                                            .testTag("api_key_hint_text")
                                    )

                                    // Test Connection Button in Export's controlSurface pill
                                    val isTestEnabled = !isTestingKey && currentKey.trim().isNotEmpty()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(ControlMetrics.standard)
                                            .clip(ControlMetrics.shape)
                                            .background(controlSurface)
                                            .clickable(enabled = isTestEnabled) { onTestKey() }
                                            .padding(horizontal = 12.dp)
                                            .testTag(testButtonTag),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        if (isTestingKey) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(15.dp),
                                                strokeWidth = 2.dp,
                                                color = accentColor
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = strings.testingKeyStatus,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        } else {
                                            Text(
                                                text = strings.testKeyButton,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (isTestEnabled) accentColor else mutedText.copy(alpha = 0.55f),
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    // Result Banner
                                    AnimatedVisibility(visible = testKeyResult != null) {
                                        testKeyResult?.let { (isSuccess, message) ->
                                            val pillBg = if (isSuccess) {
                                                Color(0xFF2E7D32).copy(alpha = 0.14f)
                                            } else {
                                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
                                            }
                                            val pillFg = if (isSuccess) {
                                                Color(0xFF2E7D32)
                                            } else {
                                                MaterialTheme.colorScheme.onErrorContainer
                                            }
                                            val icon = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.Error

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(ControlMetrics.shape)
                                                    .background(pillBg)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = null,
                                                    tint = pillFg,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = message,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = pillFg,
                                                    maxLines = 3,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Daily Quota Card (Uncrowded 2-word label + compact counter pill)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ControlMetrics.shape)
                                    .background(cardSurface)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.remainingUsageLabel,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = primaryText,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(ControlMetrics.shape)
                                        .background(accentColor.copy(alpha = 0.12f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .testTag("daily_quota_badge")
                                ) {
                                    Text(
                                        text = strings.remainingDailyRequests(remainingDailyRequests, totalDailyQuota),
                                        style = TextStyle(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = accentColor,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }

                            // 3. Combined Language Settings Card (App Language, Translation Language & Voice Search Language dropdowns)
                            if (
                                onAppLanguageSelected != null ||
                                onLanguageChange != null ||
                                onTranslationLanguageSelected != null ||
                                onVoiceSearchLanguageSelected != null
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ControlMetrics.shape)
                                        .background(cardSurface)
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (onAppLanguageSelected != null || onLanguageChange != null) {
                                        val selectedAppLang = remember(appLanguage) { AppLanguage.fromCode(appLanguage) }
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            SheetSectionLabel(
                                                icon = Icons.Default.Language,
                                                title = strings.languageSectionTitle,
                                                accentColor = accentColor,
                                                primaryText = primaryText
                                            )

                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(ControlMetrics.standard)
                                                        .clip(ControlMetrics.shape)
                                                        .background(controlSurface)
                                                        .clickable { appLanguageDropdownExpanded = true }
                                                        .padding(horizontal = 12.dp)
                                                        .testTag("app_lang_dropdown_button"),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = selectedAppLang.nativeLabel,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = primaryText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Default.KeyboardArrowDown,
                                                        contentDescription = null,
                                                        tint = mutedText,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }

                                                DropdownMenu(
                                                    expanded = appLanguageDropdownExpanded,
                                                    onDismissRequest = { appLanguageDropdownExpanded = false },
                                                    shape = ControlMetrics.shape,
                                                    containerColor = cardSurface,
                                                    border = BorderStroke(1.dp, dividerColor)
                                                ) {
                                                    AppLanguage.entries.forEach { lang ->
                                                        val isSelected = appLanguage.equals(lang.code, ignoreCase = true)
                                                        DropdownMenuItem(
                                                            modifier = Modifier.testTag("app_lang_${lang.code}_button"),
                                                            text = {
                                                                Row(
                                                                    modifier = Modifier.fillMaxWidth(),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                                ) {
                                                                    Text(
                                                                        text = lang.nativeLabel,
                                                                        fontSize = 13.sp,
                                                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                                        color = if (isSelected) accentColor else primaryText
                                                                    )
                                                                    if (isSelected) {
                                                                        Spacer(modifier = Modifier.width(12.dp))
                                                                        Icon(
                                                                            imageVector = Icons.Default.Check,
                                                                            contentDescription = null,
                                                                            tint = accentColor,
                                                                            modifier = Modifier.size(16.dp)
                                                                        )
                                                                    }
                                                                }
                                                            },
                                                            onClick = {
                                                                onAppLanguageSelected?.invoke(lang.code)
                                                                onLanguageChange?.invoke(lang.code)
                                                                appLanguageDropdownExpanded = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if ((onAppLanguageSelected != null || onLanguageChange != null) && onTranslationLanguageSelected != null) {
                                        HorizontalDivider(color = dividerColor, thickness = 1.dp)
                                    }

                                    if (onTranslationLanguageSelected != null) {
                                        val translationOptions = listOf(
                                            "en" to strings.translationEnglishLabel,
                                            "ar" to strings.translationArabicLabel
                                        )
                                        val selectedTransLabel = translationOptions
                                            .firstOrNull { it.first.equals(translationLanguage, ignoreCase = true) }
                                            ?.second ?: strings.translationEnglishLabel

                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            SheetSectionLabel(
                                                icon = Icons.Default.Translate,
                                                title = strings.translationLanguageSectionTitle,
                                                accentColor = accentColor,
                                                primaryText = primaryText
                                            )

                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(ControlMetrics.standard)
                                                        .clip(ControlMetrics.shape)
                                                        .background(controlSurface)
                                                        .clickable { translationLanguageDropdownExpanded = true }
                                                        .padding(horizontal = 12.dp)
                                                        .testTag("trans_lang_dropdown_button"),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = selectedTransLabel,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = primaryText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Default.KeyboardArrowDown,
                                                        contentDescription = null,
                                                        tint = mutedText,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }

                                                DropdownMenu(
                                                    expanded = translationLanguageDropdownExpanded,
                                                    onDismissRequest = { translationLanguageDropdownExpanded = false },
                                                    shape = ControlMetrics.shape,
                                                    containerColor = cardSurface,
                                                    border = BorderStroke(1.dp, dividerColor)
                                                ) {
                                                    translationOptions.forEach { (code, label) ->
                                                        val isSelected = translationLanguage.equals(code, ignoreCase = true)
                                                        DropdownMenuItem(
                                                            modifier = Modifier.testTag("trans_lang_${code}_button"),
                                                            text = {
                                                                Row(
                                                                    modifier = Modifier.fillMaxWidth(),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                                ) {
                                                                    Text(
                                                                        text = label,
                                                                        fontSize = 13.sp,
                                                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                                        color = if (isSelected) accentColor else primaryText
                                                                    )
                                                                    if (isSelected) {
                                                                        Spacer(modifier = Modifier.width(12.dp))
                                                                        Icon(
                                                                            imageVector = Icons.Default.Check,
                                                                            contentDescription = null,
                                                                            tint = accentColor,
                                                                            modifier = Modifier.size(16.dp)
                                                                        )
                                                                    }
                                                                }
                                                            },
                                                            onClick = {
                                                                onTranslationLanguageSelected(code)
                                                                translationLanguageDropdownExpanded = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (
                                        (onAppLanguageSelected != null || onLanguageChange != null || onTranslationLanguageSelected != null) &&
                                        onVoiceSearchLanguageSelected != null
                                    ) {
                                        HorizontalDivider(color = dividerColor, thickness = 1.dp)
                                    }

                                    if (onVoiceSearchLanguageSelected != null) {
                                        val voiceOptions = listOf(
                                            "de" to strings.voiceSearchLanguageGerman,
                                            "en" to strings.voiceSearchLanguageEnglish
                                        )
                                        val normalizedVoiceLang = com.example.ui.theme.ThemePreferences.normalizeVoiceSearchLanguage(
                                            voiceSearchLanguage
                                        )
                                        val selectedVoiceLabel = voiceOptions
                                            .firstOrNull { it.first.equals(normalizedVoiceLang, ignoreCase = true) }
                                            ?.second ?: strings.voiceSearchLanguageGerman

                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            SheetSectionLabel(
                                                icon = Icons.Default.Mic,
                                                title = strings.voiceSearchLanguageSectionTitle,
                                                accentColor = accentColor,
                                                primaryText = primaryText
                                            )

                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .defaultMinSize(minHeight = 48.dp)
                                                        .clip(ControlMetrics.shape)
                                                        .background(controlSurface)
                                                        .clickable { voiceLanguageDropdownExpanded = true }
                                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                                        .testTag("voice_lang_dropdown_button"),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = selectedVoiceLabel,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = primaryText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Default.KeyboardArrowDown,
                                                        contentDescription = null,
                                                        tint = mutedText,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }

                                                DropdownMenu(
                                                    expanded = voiceLanguageDropdownExpanded,
                                                    onDismissRequest = { voiceLanguageDropdownExpanded = false },
                                                    shape = ControlMetrics.shape,
                                                    containerColor = cardSurface,
                                                    border = BorderStroke(1.dp, dividerColor)
                                                ) {
                                                    voiceOptions.forEach { (code, label) ->
                                                        val isSelected = normalizedVoiceLang.equals(code, ignoreCase = true)
                                                        DropdownMenuItem(
                                                            modifier = Modifier
                                                                .defaultMinSize(minHeight = 48.dp)
                                                                .testTag("voice_lang_${code}_button"),
                                                            text = {
                                                                Row(
                                                                    modifier = Modifier.fillMaxWidth(),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                                ) {
                                                                    Text(
                                                                        text = label,
                                                                        fontSize = 13.sp,
                                                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                                        color = if (isSelected) accentColor else primaryText
                                                                    )
                                                                    if (isSelected) {
                                                                        Spacer(modifier = Modifier.width(12.dp))
                                                                        Icon(
                                                                            imageVector = Icons.Default.Check,
                                                                            contentDescription = null,
                                                                            tint = accentColor,
                                                                            modifier = Modifier.size(16.dp)
                                                                        )
                                                                    }
                                                                }
                                                            },
                                                            onClick = {
                                                                onVoiceSearchLanguageSelected(code)
                                                                voiceLanguageDropdownExpanded = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = dividerColor, thickness = 1.dp)

                            // 4. Bottom Action Buttons (Equal 48.dp height, 10.dp shape inside scroll flow matching Export)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(ControlMetrics.primary)
                                        .testTag("close_api_key_dialog"),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = controlSurface,
                                        contentColor = primaryText
                                    ),
                                    shape = ControlMetrics.shape,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = null,
                                        tint = mutedText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    AutoSizingText(
                                        text = strings.cancel,
                                        maxFontSize = 12.sp,
                                        minFontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = primaryText
                                    )
                                }

                                Button(
                                    onClick = onSaveAll,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(ControlMetrics.primary)
                                        .testTag("save_api_key_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accentColor,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    shape = ControlMetrics.shape,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    AutoSizingText(
                                        text = strings.confirm,
                                        maxFontSize = 12.sp,
                                        minFontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetSectionLabel(
    icon: ImageVector? = null,
    provider: ModelProvider? = null,
    title: String,
    accentColor: Color,
    primaryText: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (provider != null) ProviderMark(provider, Modifier.size(18.dp)) else if (icon != null) Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProviderMark(provider: ModelProvider, modifier: Modifier) {
    val logo = when (provider) {
        ModelProvider.GEMINI -> R.drawable.provider_gemini
        ModelProvider.OPENROUTER -> if (MaterialTheme.colorScheme.surface.luminance() < 0.45f)
            R.drawable.provider_router_cloud else R.drawable.provider_router_ink
    }
    Image(painterResource(logo), null, modifier)
}

@Composable
private fun FreeBadge(accentColor: Color) {
    CompactModelBadge(
        label = "Free",
        bgColor = accentColor.copy(alpha = 0.14f),
        fgColor = accentColor
    )
}

@Composable
private fun CompactModelBadge(
    label: String,
    bgColor: Color,
    fgColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(ControlMetrics.smallShape)
            .background(bgColor)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            color = fgColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun CatalogStatusStrip(
    provider: ModelProvider,    text: String,
    catalogUiState: CatalogUiState?,
    accentColor: Color,
    mutedText: Color,
    controlSurface: Color,
    testTag: String
) {
    val isError = catalogUiState is CatalogUiState.AuthError ||
        catalogUiState is CatalogUiState.MissingKey ||
        catalogUiState is CatalogUiState.CorruptCache ||
        (catalogUiState is CatalogUiState.EmptyCompatible && !catalogUiState.hasPreviousCache)
    val isOfflineOrFallback = catalogUiState is CatalogUiState.Offline ||
        catalogUiState is CatalogUiState.ServerError ||
        catalogUiState is CatalogUiState.CachedFallback ||
        (catalogUiState is CatalogUiState.EmptyCompatible && catalogUiState.hasPreviousCache)
    val isFresh = catalogUiState is CatalogUiState.Fresh

    val bgColor = when {
        isError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
        isOfflineOrFallback -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        isFresh -> accentColor.copy(alpha = 0.10f)
        else -> controlSurface
    }
    val fgColor = when {
        isError -> MaterialTheme.colorScheme.onErrorContainer
        isOfflineOrFallback -> MaterialTheme.colorScheme.onSecondaryContainer
        isFresh -> accentColor
        else -> mutedText
    }
    val icon = when {
        isError -> Icons.Default.Error
        catalogUiState is CatalogUiState.Offline ||
            (catalogUiState as? CatalogUiState.CachedFallback)?.reason == CatalogFallbackReason.OFFLINE ->
            Icons.Default.CloudOff
        isOfflineOrFallback -> Icons.Default.WarningAmber
        isFresh -> Icons.Default.CheckCircle
        else -> null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ControlMetrics.shape)
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics(mergeDescendants = true) {}
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (catalogUiState is CatalogUiState.Loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = accentColor
            )
        } else if (icon == null) {
            ProviderMark(provider, Modifier.size(15.dp))
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = text,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = fgColor,
            lineHeight = 15.sp,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
