package com.example.ui.components

import com.example.ui.theme.ControlMetrics
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.notebook.BackupFolder
import com.example.data.notebook.BackupNotebookEntry
import com.example.data.notebook.BackupNotebookSourceType
import com.example.data.notebook.ExternalBackupFolderScan
import com.example.data.notebook.Notebook
import com.example.data.notebook.NotebookBackupManager
import com.example.data.notebook.PrimaryNotebooksLoadState
import com.example.data.notebook.NotebookRepository
import com.example.data.notebook.SyncDiscoveryCandidate
import com.example.data.notebook.SyncDiscoveryResult
import com.example.data.notebook.SyncDiscoverySource
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.SettingsStrings
import com.example.ui.theme.AppThemePackage
import com.example.ui.theme.GeoBannerGradient
import com.example.ui.theme.GeoCardRibbonColor
import com.example.ui.theme.GeoIsBoldTheme
import com.example.ui.theme.GeoOnTier1Container
import com.example.ui.theme.GeoOnTier2Container
import com.example.ui.theme.GeoTier1Container
import com.example.ui.theme.GeoTier2Container
import com.example.ui.theme.GeoTier4Border
import com.example.ui.theme.GeoTierPrimary
import com.example.ui.theme.GeoTierTertiary
import com.example.ui.theme.LocalIsDarkTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Single unified palette & styling system for the Notebook Manager and its sub-dialogs.
 * Resolves every surface, border, pill tab, badge, and status role strictly from
 * Deklo's active Material 3 ColorScheme & 4-Tier Color Hierarchy to prevent visual anomalies.
 */
@Immutable
data class NotebookDialogPalette(
    val dialogSurface: Color,
    val dialogBorder: Color,
    val dialogBorderWidth: Dp,
    val sectionSurface: Color,
    val sectionBorder: Color,
    val cardSurface: Color,
    val cardSurfaceSubtle: Color,
    val cardBorder: Color,
    val pillTrackSurface: Color,
    val pillTrackBorder: Color,
    val pillSelectedSurface: Color,
    val pillSelectedBorder: Color,
    val pillSelectedContent: Color,
    val pillSelectedIcon: Color,
    val pillSelectedBadgeSurface: Color,
    val pillSelectedBadgeText: Color,
    val pillUnselectedContent: Color,
    val pillUnselectedBadgeSurface: Color,
    val pillUnselectedBadgeText: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val surface: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val divider: Color,
    val activeStatus: Color,
    val error: Color,
    val errorContainer: Color,
    val onError: Color,
    val isBoldTheme: Boolean,
    val bannerGradient: List<Color>
)

@Composable
fun rememberNotebookDialogPalette(): NotebookDialogPalette {
    val cs = MaterialTheme.colorScheme
    val isBold = GeoIsBoldTheme
    val ribbon = GeoCardRibbonColor
    val gradient = GeoBannerGradient
    val tier1Primary = GeoTierPrimary
    val tier3Tertiary = GeoTierTertiary
    val tier1Container = GeoTier1Container
    val onTier1Container = GeoOnTier1Container
    val tier2Container = GeoTier2Container
    val onTier2Container = GeoOnTier2Container
    val tier4Border = GeoTier4Border

    return NotebookDialogPalette(
        dialogSurface = cs.surfaceContainer,
        dialogBorder = if (isBold) ribbon.copy(alpha = 0.55f) else tier4Border,
        dialogBorderWidth = if (isBold) 1.5.dp else 1.dp,
        sectionSurface = cs.surfaceContainerLow,
        sectionBorder = tier4Border,
        cardSurface = cs.surfaceContainerHigh,
        cardSurfaceSubtle = cs.surfaceContainer,
        cardBorder = tier4Border,
        pillTrackSurface = cs.surfaceContainerLowest,
        pillTrackBorder = tier4Border.copy(alpha = 0.8f),
        pillSelectedSurface = tier1Container,
        pillSelectedBorder = tier1Primary.copy(alpha = 0.28f),
        pillSelectedContent = onTier1Container,
        pillSelectedIcon = tier1Primary,
        pillSelectedBadgeSurface = cs.surface,
        pillSelectedBadgeText = tier1Primary,
        pillUnselectedContent = cs.onSurfaceVariant,
        pillUnselectedBadgeSurface = cs.surfaceContainerHigh,
        pillUnselectedBadgeText = cs.onSurfaceVariant,
        primary = tier1Primary,
        onPrimary = cs.onPrimary,
        primaryContainer = tier1Container,
        onPrimaryContainer = onTier1Container,
        secondaryContainer = tier2Container,
        onSecondaryContainer = onTier2Container,
        surface = cs.surface,
        onSurface = cs.onSurface,
        onSurfaceVariant = cs.onSurfaceVariant,
        divider = tier4Border.copy(alpha = 0.45f),
        activeStatus = tier3Tertiary,
        error = cs.error,
        errorContainer = cs.errorContainer,
        onError = cs.onError,
        isBoldTheme = isBold,
        bannerGradient = gradient
    )
}

private enum class NotebookManagerSection {
    NOTEBOOKS,
    BACKUPS,
    EXPORT
}

private enum class NotebookStorageTab {
    PRIMARY,
    RESERVE,
    BACKUP
}

internal val DekloBookFilledIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "DekloBookFilled",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd
        ) {
            // Outer book cover
            moveTo(18f, 2f)
            horizontalLineTo(6f)
            curveTo(4.9f, 2f, 4f, 2.9f, 4f, 4f)
            verticalLineTo(20f)
            curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
            horizontalLineTo(18f)
            curveTo(19.1f, 22f, 20f, 21.1f, 20f, 20f)
            verticalLineTo(4f)
            curveTo(20f, 2.9f, 19.1f, 2f, 18f, 2f)
            close()
            // Clean bookmark cutout with identical geometry to Outlined variant
            moveTo(7f, 4f)
            horizontalLineTo(13f)
            verticalLineTo(13f)
            lineTo(10f, 11f)
            lineTo(7f, 13f)
            verticalLineTo(4f)
            close()
        }
    }.build()
}

internal val DekloBookOutlinedIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "DekloBookOutlined",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd
        ) {
            // Outer book cover
            moveTo(18f, 2f)
            horizontalLineTo(6f)
            curveTo(4.9f, 2f, 4f, 2.9f, 4f, 4f)
            verticalLineTo(20f)
            curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
            horizontalLineTo(18f)
            curveTo(19.1f, 22f, 20f, 21.1f, 20f, 20f)
            verticalLineTo(4f)
            curveTo(20f, 2.9f, 19.1f, 2f, 18f, 2f)
            close()
            // Single U-shaped inner page cutout around the bookmark (zero overlapping edges)
            moveTo(6f, 4f)
            horizontalLineTo(7f)
            verticalLineTo(13f)
            lineTo(10f, 11f)
            lineTo(13f, 13f)
            verticalLineTo(4f)
            horizontalLineTo(18f)
            verticalLineTo(20f)
            horizontalLineTo(6f)
            verticalLineTo(4f)
            close()
            // Bookmark inner hollow pocket (uniform 1.6.dp stroke matching outer bookmark)
            moveTo(8.6f, 4f)
            horizontalLineTo(11.4f)
            verticalLineTo(10f)
            lineTo(10f, 9.07f)
            lineTo(8.6f, 10f)
            verticalLineTo(4f)
            close()
        }
    }.build()
}

@Immutable
data class SegmentedPillItem(
    val id: String,
    val label: String,
    val count: Int? = null,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

/**
 * Reusable Deklo-adapted segmented capsule tab bar:
 * - Full capsule/pill geometry (CircleShape) on both the outer track and active indicator.
 * - Clean open track without internal dividers, underline bars, outer icon boxes, or mini-badges.
 * - Strictly icon-only (single centered 26.dp Outline-to-Fill icon, 52.dp minimum capsule height).
 */
@Composable
fun UnifiedSegmentedPillBar(
    items: List<SegmentedPillItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    palette: NotebookDialogPalette,
    modifier: Modifier = Modifier
) {
    FrostedSegments(items.size, items.indexOfFirst { it.id == selectedId }, { onSelect(items[it].id) },
        modifier, tag = { items[it].testTag }) { index, active ->
        val item = items[index]
        Icon(if (active) item.selectedIcon else item.unselectedIcon, item.label,
            Modifier.size(26.dp), tint = if (active) palette.pillSelectedContent else palette.pillUnselectedContent)
    }
}

/**
 * Redesigned Notebook Manager Dialog:
 * - Top section tabs cleanly separate **Notebooks**, **Backups**, and **Export** (icon-only, zero vertical stacking).
 * - Inside **Notebooks**, a compact quick-action row sits above a dedicated bordered Notebooks window
 *   with three icon-only segmented storage tabs (**Primary**, **Reserve**, and **Backup**) styled in Deklo's 4-tier color palette.
 * - Preserves the exact 72.dp notebook item card design cleanly across all listings.
 */
@Composable
fun NotebookManagerDialog(
    notebooks: List<Notebook>,
    activeNotebookId: String,
    onDismiss: () -> Unit,
    onSelectNotebook: (String) -> Unit,
    onCreateNotebook: () -> Unit,
    onRenameNotebook: (id: String, newName: String) -> Unit,
    onDeleteNotebook: (id: String) -> Unit,
    onExportJson: (notebookId: String) -> Unit,
    onImportJson: (uri: Uri) -> Unit,
    onExportAllCombined: () -> Unit,
    onExportAllSeparate: () -> Unit,
    onExportSelectedClick: () -> Unit,
    backupFolders: List<BackupFolder> = emptyList(),
    backupNotebooks: List<BackupNotebookEntry> = emptyList(),
    externalFolderScans: List<ExternalBackupFolderScan> = emptyList(),
    primaryLoadState: PrimaryNotebooksLoadState = PrimaryNotebooksLoadState.LOADED,
    onRetryLoadPrimary: () -> Unit = {},
    isLoadingBackupNotebooks: Boolean = false,
    isBackingUp: Boolean = false,
    onAddBackupFolder: (Uri) -> Unit = {},
    onSetPrimaryBackupFolder: (String) -> Unit = {},
    onRemoveBackupFolder: (String) -> Unit = {},
    onBackupNow: () -> Unit = {},
    onPromoteBackupNotebook: (BackupNotebookEntry) -> Unit = {},
    onExportBackupNotebookJson: (BackupNotebookEntry) -> Unit = {},
    onDeleteBackupNotebook: (BackupNotebookEntry) -> Unit = {},
    onDeleteSelectedPrimaryNotebooks: (List<String>) -> Unit = {},
    onDeleteSelectedExternalBackups: (List<BackupNotebookEntry>) -> Unit = {},
    onStorageTabSelected: () -> Unit = {},
    syncStatusMessage: String? = null,
    onDismissSyncStatus: () -> Unit = {},
    isSyncing: Boolean = false,
    onManualSyncClick: (() -> Unit)? = null,
    appLanguage: String = "de"
) {
    var selectedSection by remember { mutableStateOf(NotebookManagerSection.NOTEBOOKS) }
    var selectedStorageTab by remember { mutableStateOf(NotebookStorageTab.PRIMARY) }

    var notebookToRename by remember { mutableStateOf<Notebook?>(null) }
    var notebookToDelete by remember { mutableStateOf<Notebook?>(null) }
    var folderToSetPrimary by remember { mutableStateOf<BackupFolder?>(null) }
    var backupToPromote by remember { mutableStateOf<BackupNotebookEntry?>(null) }
    var backupToDelete by remember { mutableStateOf<BackupNotebookEntry?>(null) }

    val strings = remember(appLanguage) { AppStrings.get(appLanguage) }
    val palette = rememberNotebookDialogPalette()

    var skipInitialTabRefresh by remember { mutableStateOf(true) }
    LaunchedEffect(selectedSection, selectedStorageTab) {
        if (skipInitialTabRefresh) {
            skipInitialTabRefresh = false
        } else {
            onStorageTabSelected()
        }
    }

    val jsonPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportJson(uri)
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            onAddBackupFolder(uri)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        val configuration = LocalConfiguration.current
        val maxDialogHeight = remember(configuration.screenHeightDp) { (configuration.screenHeightDp * 0.88f).dp }

        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            com.example.ui.theme.FrostedWindowBackdrop()
            CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth(0.95f)
                        .heightIn(max = maxDialogHeight)
                        .testTag("notebook_manager_dialog"),
                    shape = ControlMetrics.panel,
                    colors = CardDefaults.cardColors(containerColor = palette.dialogSurface),
                    border = BorderStroke(palette.dialogBorderWidth, palette.dialogBorder)
                ) {
                    if (palette.isBoldTheme) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.5.dp)
                                .background(Brush.horizontalGradient(palette.bannerGradient))
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Dialog Header with matching bordered icon-only Sync and Exit pills
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(palette.primaryContainer)
                                        .border(1.dp, palette.primary.copy(alpha = 0.25f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                Text(
                                    text = strings.notebookManagerTitle,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (onManualSyncClick != null) {
                                    IconButton(
                                        onClick = { if (!isSyncing) onManualSyncClick() },
                                        enabled = !isSyncing,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .testTag("sync_all_notebook_manager_button")
                                    ) {
                                        if (isSyncing) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp,
                                                color = palette.primary
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.Sync,
                                                contentDescription = strings.syncDiscoverDesc,
                                                tint = palette.primary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("close_notebook_manager_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = strings.exitDialogDesc,
                                        tint = palette.onSurfaceVariant,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }

                        // Inline Read-Only Sync Status Banner
                        if (!syncStatusMessage.isNullOrBlank()) {
                            Surface(
                                shape = ControlMetrics.shape,
                                color = palette.primaryContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sync_status_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Sync,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = syncStatusMessage,
                                        fontSize = 12.sp,
                                        color = palette.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = onDismissSyncStatus,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("dismiss_sync_status_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = strings.exitDialogDesc,
                                            tint = palette.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Top-Level Section Navigation (Notebooks | Backups | Export) - Strictly Icon-Only
                        UnifiedSegmentedPillBar(
                            items = listOf(
                                SegmentedPillItem(
                                    id = NotebookManagerSection.NOTEBOOKS.name,
                                    label = strings.managerTabNotebooks,
                                    count = null,
                                    selectedIcon = Icons.AutoMirrored.Filled.MenuBook,
                                    unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
                                    testTag = "manager_section_notebooks"
                                ),
                                SegmentedPillItem(
                                    id = NotebookManagerSection.BACKUPS.name,
                                    label = strings.managerTabBackups,
                                    count = null,
                                    selectedIcon = Icons.Filled.Folder,
                                    unselectedIcon = Icons.Outlined.Folder,
                                    testTag = "manager_section_backups"
                                ),
                                SegmentedPillItem(
                                    id = NotebookManagerSection.EXPORT.name,
                                    label = strings.managerTabExport,
                                    count = null,
                                    selectedIcon = Icons.Filled.UploadFile,
                                    unselectedIcon = Icons.Outlined.UploadFile,
                                    testTag = "manager_section_export"
                                )
                            ),
                            selectedId = selectedSection.name,
                            onSelect = { id ->
                                selectedSection = NotebookManagerSection.valueOf(id)
                            },
                            palette = palette
                        )

                        // Dedicated Workspace Body (No stacked piling)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                        ) {
                            AnimatedContent(
                                targetState = selectedSection,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(150))
                                },
                                label = "notebook_manager_section"
                            ) { section ->
                                when (section) {
                                    NotebookManagerSection.NOTEBOOKS -> {
                                        NotebooksWorkspaceSection(
                                            notebooks = notebooks,
                                            activeNotebookId = activeNotebookId,
                                            primaryLoadState = primaryLoadState,
                                            onRetryLoadPrimary = onRetryLoadPrimary,
                                            backupNotebooks = backupNotebooks,
                                            externalFolderScans = externalFolderScans,
                                            isLoadingBackupNotebooks = isLoadingBackupNotebooks,
                                            selectedStorageTab = selectedStorageTab,
                                            onSelectStorageTab = { selectedStorageTab = it },
                                            onCreateNotebook = onCreateNotebook,
                                            onImportJsonClick = {
                                                jsonPickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                            },
                                            onSelectNotebook = onSelectNotebook,
                                            onRenameRequest = { notebookToRename = it },
                                            onExportJson = onExportJson,
                                            onDeleteRequest = { notebookToDelete = it },
                                            onPromoteBackupRequest = { backupToPromote = it },
                                            onExportBackupNotebookJson = onExportBackupNotebookJson,
                                            onDeleteBackupRequest = { backupToDelete = it },
                                            onDeleteSelectedPrimaryNotebooks = onDeleteSelectedPrimaryNotebooks,
                                            onDeleteSelectedExternalBackups = onDeleteSelectedExternalBackups,
                                            palette = palette,
                                            strings = strings
                                        )
                                    }

                                    NotebookManagerSection.BACKUPS -> {
                                        BackupsWorkspaceSection(
                                            backupFolders = backupFolders,
                                            isBackingUp = isBackingUp,
                                            onAddFolderClick = { folderPickerLauncher.launch(null) },
                                            onSetPrimaryRequest = { folderToSetPrimary = it },
                                            onRemoveBackupFolder = onRemoveBackupFolder,
                                            onBackupNow = onBackupNow,
                                            palette = palette,
                                            strings = strings,
                                            appLanguage = appLanguage
                                        )
                                    }

                                    NotebookManagerSection.EXPORT -> {
                                        ExportWorkspaceSection(
                                            hasSavedNotebooks = notebooks.isNotEmpty(),
                                            onExportAllCombined = onExportAllCombined,
                                            onExportAllSeparate = onExportAllSeparate,
                                            onExportSelectedClick = onExportSelectedClick,
                                            palette = palette,
                                            strings = strings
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

    // Rename Notebook Dialog
    if (notebookToRename != null) {
        val target = notebookToRename!!
        var newTitle by remember(target.id) { mutableStateOf(target.name) }

        CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
            AlertDialog(
                onDismissRequest = { notebookToRename = null },
                shape = ControlMetrics.dialog,
                containerColor = palette.dialogSurface,
                title = {
                    Text(
                        text = strings.renameDialogTitle,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                text = {
                    OutlinedTextField(
                        shape = ControlMetrics.shape,
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = {
                            Text(
                                text = strings.renameDialogFieldLabel,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        singleLine = true,
                        maxLines = 1,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primary,
                            unfocusedBorderColor = palette.cardBorder,
                            focusedLabelColor = palette.primary,
                            cursorColor = palette.primary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    UnifiedTwoButtonBar(
                        cancelLabel = strings.cancel,
                        confirmLabel = strings.confirm,
                        onCancel = { notebookToRename = null },
                        onConfirm = {
                            val name = newTitle.trim()
                            if (name.isNotBlank()) {
                                onRenameNotebook(target.id, name)
                            }
                            notebookToRename = null
                        },
                        palette = palette
                    )
                }
            )
        }
    }

    // Delete Notebook Confirmation Dialog
    if (notebookToDelete != null) {
        val target = notebookToDelete!!
        CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
            AlertDialog(
                onDismissRequest = { notebookToDelete = null },
                shape = ControlMetrics.dialog,
                containerColor = palette.dialogSurface,
                title = {
                    Text(
                        text = strings.deleteNotebookDialogTitle,
                        fontWeight = FontWeight.Bold,
                        color = palette.error,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                text = {
                    Text(
                        text = strings.deleteNotebookDialogMessage(target.name),
                        fontSize = 13.sp,
                        color = palette.onSurfaceVariant
                    )
                },
                confirmButton = {
                    UnifiedTwoButtonBar(
                        cancelLabel = strings.cancel,
                        confirmLabel = strings.confirm,
                        onCancel = { notebookToDelete = null },
                        onConfirm = {
                            onDeleteNotebook(target.id)
                            notebookToDelete = null
                        },
                        palette = palette,
                        confirmIsDestructive = true
                    )
                }
            )
        }
    }

    // Set Primary Storage Confirmation Dialog
    if (folderToSetPrimary != null) {
        val targetFolder = folderToSetPrimary!!
        CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
            AlertDialog(
                onDismissRequest = { folderToSetPrimary = null },
                shape = ControlMetrics.dialog,
                containerColor = palette.dialogSurface,
                title = {
                    Text(
                        text = strings.setPrimaryConfirmTitle,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                text = {
                    Text(
                        text = strings.setPrimaryConfirmMessage(targetFolder.displayName),
                        fontSize = 13.sp,
                        color = palette.onSurfaceVariant
                    )
                },
                confirmButton = {
                    UnifiedTwoButtonBar(
                        cancelLabel = strings.cancel,
                        confirmLabel = strings.confirm,
                        onCancel = { folderToSetPrimary = null },
                        onConfirm = {
                            onSetPrimaryBackupFolder(targetFolder.uriString)
                            folderToSetPrimary = null
                        },
                        palette = palette
                    )
                }
            )
        }
    }

    // Promote Backup Notebook Confirmation Dialog (Fresh Baseline Rule)
    if (backupToPromote != null) {
        val targetEntry = backupToPromote!!
        CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
            AlertDialog(
                onDismissRequest = { backupToPromote = null },
                shape = ControlMetrics.dialog,
                containerColor = palette.dialogSurface,
                icon = {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Restore,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                title = {
                    Text(
                        text = strings.promoteBackupConfirmTitle,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                text = {
                    Text(
                        text = strings.promoteBackupConfirmMessage(
                            targetEntry.displayName,
                            targetEntry.sourceLabel,
                            targetEntry.wordCount
                        ),
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = palette.onSurfaceVariant
                    )
                },
                confirmButton = {
                    UnifiedTwoButtonBar(
                        cancelLabel = strings.cancel,
                        confirmLabel = strings.confirm,
                        onCancel = { backupToPromote = null },
                        onConfirm = {
                            onPromoteBackupNotebook(targetEntry)
                            backupToPromote = null
                        },
                        palette = palette
                    )
                }
            )
        }
    }

    // Delete Backup Notebook Confirmation Dialog
    if (backupToDelete != null) {
        val targetEntry = backupToDelete!!
        CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
            AlertDialog(
                onDismissRequest = { backupToDelete = null },
                shape = ControlMetrics.dialog,
                containerColor = palette.dialogSurface,
                title = {
                    Text(
                        text = strings.deleteNotebookDialogTitle,
                        fontWeight = FontWeight.Bold,
                        color = palette.error,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                text = {
                    Text(
                        text = strings.deleteNotebookDialogMessage(targetEntry.displayName),
                        fontSize = 13.sp,
                        color = palette.onSurfaceVariant
                    )
                },
                confirmButton = {
                    UnifiedTwoButtonBar(
                        cancelLabel = strings.cancel,
                        confirmLabel = strings.confirm,
                        onCancel = { backupToDelete = null },
                        onConfirm = {
                            onDeleteBackupNotebook(targetEntry)
                            backupToDelete = null
                        },
                        palette = palette,
                        confirmIsDestructive = true
                    )
                }
            )
        }
    }
}

@Composable
private fun NotebooksWorkspaceSection(
    notebooks: List<Notebook>,
    activeNotebookId: String,
    primaryLoadState: PrimaryNotebooksLoadState,
    onRetryLoadPrimary: () -> Unit,
    backupNotebooks: List<BackupNotebookEntry>,
    externalFolderScans: List<ExternalBackupFolderScan>,
    isLoadingBackupNotebooks: Boolean,
    selectedStorageTab: NotebookStorageTab,
    onSelectStorageTab: (NotebookStorageTab) -> Unit,
    onCreateNotebook: () -> Unit,
    onImportJsonClick: () -> Unit,
    onSelectNotebook: (String) -> Unit,
    onRenameRequest: (Notebook) -> Unit,
    onExportJson: (String) -> Unit,
    onDeleteRequest: (Notebook) -> Unit,
    onPromoteBackupRequest: (BackupNotebookEntry) -> Unit,
    onExportBackupNotebookJson: (BackupNotebookEntry) -> Unit,
    onDeleteBackupRequest: (BackupNotebookEntry) -> Unit,
    onDeleteSelectedPrimaryNotebooks: (List<String>) -> Unit,
    onDeleteSelectedExternalBackups: (List<BackupNotebookEntry>) -> Unit,
    palette: NotebookDialogPalette,
    strings: SettingsStrings
) {
    var selectedPrimaryIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedExternalKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingBulkDeletePrimaryIds by remember { mutableStateOf<List<String>?>(null) }
    var pendingBulkDeleteExternalEntries by remember { mutableStateOf<List<BackupNotebookEntry>?>(null) }

    LaunchedEffect(selectedStorageTab) {
        selectedPrimaryIds = emptySet()
        selectedExternalKeys = emptySet()
    }

    LaunchedEffect(notebooks) {
        val validIds = notebooks.map { it.id }.toSet()
        selectedPrimaryIds = selectedPrimaryIds.intersect(validIds)
    }

    val reserveNotebooks = remember(backupNotebooks, activeNotebookId) {
        backupNotebooks
            .filter { it.sourceType == BackupNotebookSourceType.SYSTEM_BACKUP }
            .sortedWith(
                compareByDescending<BackupNotebookEntry> {
                    it.notebookId.equals(activeNotebookId, ignoreCase = true)
                }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayName.trim() }
            )
    }

    val allExternalEntries = remember(externalFolderScans, backupNotebooks) {
        val raw = if (externalFolderScans.isNotEmpty()) {
            externalFolderScans.flatMap { it.entries }
        } else {
            backupNotebooks.filter { it.sourceType == BackupNotebookSourceType.EXTERNAL_FOLDER }
        }
        raw.filter { entry ->
            entry.sourceType == BackupNotebookSourceType.EXTERNAL_FOLDER &&
                !entry.uniqueKey.startsWith("shield::", ignoreCase = true) &&
                !NotebookRepository.isCombinedShieldBackupFileName(entry.fileName) &&
                entry.displayName.isNotBlank()
        }
    }

    LaunchedEffect(allExternalEntries) {
        val validKeys = allExternalEntries.map { it.uniqueKey }.toSet()
        selectedExternalKeys = selectedExternalKeys.intersect(validKeys)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Compact Horizontal Quick-Action Strip (New Book | JSON Import)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickActionPillCard(
                icon = Icons.Default.Add,
                label = strings.newNotebookButton,
                onClick = onCreateNotebook,
                palette = palette,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_new_notebook_button")
            )
            QuickActionPillCard(
                icon = Icons.Default.FileDownload,
                label = strings.loadFromJsonButton,
                onClick = onImportJsonClick,
                palette = palette,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_import_json_button")
            )
        }

        // Dedicated Clearly Bordered Notebooks Window with Three Top Segmented Tabs:
        // 1. Primary Notebooks (Primary)
        // 2. System-Backup / Shield (Read-only, no in-app deletion)
        // 3. External Backups (Configured external backup folders)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .testTag("bordered_notebooks_container"),
            shape = ControlMetrics.panel,
            color = palette.sectionSurface,
            border = BorderStroke(1.25.dp, palette.sectionBorder)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Three Icon-Only Segmented Pill Tabs at Top of Bordered Container
                UnifiedSegmentedPillBar(
                    items = listOf(
                        SegmentedPillItem(
                            id = NotebookStorageTab.PRIMARY.name,
                            label = strings.primaryNotebooksTab,
                            count = null,
                            selectedIcon = DekloBookFilledIcon,
                            unselectedIcon = DekloBookOutlinedIcon,
                            testTag = "notebooks_tab_primary"
                        ),
                        SegmentedPillItem(
                            id = NotebookStorageTab.RESERVE.name,
                            label = strings.reserveNotebooksTab,
                            count = null,
                            selectedIcon = Icons.Filled.Shield,
                            unselectedIcon = Icons.Outlined.Shield,
                            testTag = "notebooks_tab_reserve"
                        ),
                        SegmentedPillItem(
                            id = NotebookStorageTab.BACKUP.name,
                            label = strings.backupNotebooksTab,
                            count = null,
                            selectedIcon = Icons.Filled.FolderZip,
                            unselectedIcon = Icons.Outlined.FolderZip,
                            testTag = "notebooks_tab_backup"
                        )
                    ),
                    selectedId = selectedStorageTab.name,
                    onSelect = { id ->
                        onSelectStorageTab(NotebookStorageTab.valueOf(id))
                    },
                    palette = palette,
                    modifier = Modifier.padding(10.dp)
                )

                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = palette.divider
                )

                when (selectedStorageTab) {
                    NotebookStorageTab.PRIMARY -> {
                        if (notebooks.isEmpty()) {
                            when (primaryLoadState) {
                                PrimaryNotebooksLoadState.LOADING -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 28.dp)
                                            .testTag("primary_notebooks_loading_state"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = palette.primary
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = strings.loadingNotebooksLabel,
                                            fontSize = 13.sp,
                                            color = palette.onSurfaceVariant
                                        )
                                    }
                                }
                                PrimaryNotebooksLoadState.UNAVAILABLE -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 18.dp, vertical = 22.dp)
                                            .testTag("primary_notebooks_unavailable_state"),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ErrorOutline,
                                            contentDescription = strings.primaryStorageUnavailableTitle,
                                            tint = palette.error,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Text(
                                            text = strings.primaryStorageUnavailableTitle,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.error
                                        )
                                        Text(
                                            text = strings.primaryStorageUnavailableMessage,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = palette.onSurfaceVariant
                                        )
                                        OutlinedButton(
                                            onClick = onRetryLoadPrimary,
                                            shape = ControlMetrics.shape,
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("retry_primary_notebooks_button")
                                        ) {
                                            Text(text = strings.retryLoadButton)
                                        }
                                    }
                                }
                                PrimaryNotebooksLoadState.LOADED -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp)
                                    ) {
                                        DekloEmptyPlaceholderCard(
                                            palette = palette,
                                            strings = strings
                                        )
                                    }
                                }
                            }
                        } else {
                            if (selectedPrimaryIds.isNotEmpty()) {
                                BulkSelectionActionBar(
                                    selectedCount = selectedPrimaryIds.size,
                                    totalCount = notebooks.size,
                                    onSelectAll = { selectedPrimaryIds = notebooks.map { it.id }.toSet() },
                                    onDeselectAll = { selectedPrimaryIds = emptySet() },
                                    onDeleteSelected = { pendingBulkDeletePrimaryIds = selectedPrimaryIds.toList() },
                                    onDeleteAll = { pendingBulkDeletePrimaryIds = notebooks.map { it.id } },
                                    palette = palette,
                                    strings = strings
                                )
                            }

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false),
                                contentPadding = PaddingValues(
                                    start = 10.dp,
                                    end = 10.dp,
                                    top = if (selectedPrimaryIds.isNotEmpty()) 8.dp else 10.dp,
                                    bottom = 10.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(notebooks, key = { it.id }) { notebook ->
                                    val isSelectionActive = selectedPrimaryIds.isNotEmpty()
                                    val isSelected = selectedPrimaryIds.contains(notebook.id)
                                    PrimaryNotebookItemCard(
                                        notebook = notebook,
                                        isActive = notebook.id == activeNotebookId,
                                        canDelete = true,
                                        isSelectionMode = isSelectionActive,
                                        isSelected = isSelected,
                                        onToggleSelection = {
                                            selectedPrimaryIds = if (isSelected) {
                                                selectedPrimaryIds - notebook.id
                                            } else {
                                                selectedPrimaryIds + notebook.id
                                            }
                                        },
                                        onLongPress = {
                                            selectedPrimaryIds = selectedPrimaryIds + notebook.id
                                        },
                                        onSelect = { onSelectNotebook(notebook.id) },
                                        onRename = { onRenameRequest(notebook) },
                                        onExportJson = { onExportJson(notebook.id) },
                                        onDelete = { onDeleteRequest(notebook) },
                                        palette = palette,
                                        strings = strings
                                    )
                                }
                            }
                        }
                    }

                    NotebookStorageTab.RESERVE -> {
                        val activeList = reserveNotebooks
                        if (isLoadingBackupNotebooks && activeList.isEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 28.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = strings.backupNotebooksLoading,
                                    fontSize = 13.sp,
                                    color = palette.onSurfaceVariant
                                )
                            }
                        } else if (activeList.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 26.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = null,
                                    tint = palette.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = strings.reserveNotebooksEmpty,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp,
                                    color = palette.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false),
                                contentPadding = PaddingValues(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(activeList, key = { it.uniqueKey }) { entry ->
                                    BackupNotebookItemCard(
                                        entry = entry,
                                        onActivate = { onPromoteBackupRequest(entry) },
                                        onExportJson = { onExportBackupNotebookJson(entry) },
                                        onDelete = null,
                                        showDeleteAction = false,
                                        showShieldBadge = true,
                                        isSelectionMode = false,
                                        isSelected = false,
                                        onToggleSelection = {},
                                        onLongPress = null,
                                        palette = palette,
                                        strings = strings
                                    )
                                }
                            }
                        }
                    }

                    NotebookStorageTab.BACKUP -> {
                        if (isLoadingBackupNotebooks && allExternalEntries.isEmpty() && externalFolderScans.isEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 28.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = strings.backupNotebooksLoading,
                                    fontSize = 13.sp,
                                    color = palette.onSurfaceVariant
                                )
                            }
                        } else if (externalFolderScans.isEmpty() && allExternalEntries.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 26.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FolderOpen,
                                    contentDescription = null,
                                    tint = palette.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = strings.backupNotebooksEmpty,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp,
                                    color = palette.onSurfaceVariant
                                )
                            }
                        } else {
                            if (selectedExternalKeys.isNotEmpty()) {
                                BulkSelectionActionBar(
                                    selectedCount = selectedExternalKeys.size,
                                    totalCount = allExternalEntries.size,
                                    onSelectAll = { selectedExternalKeys = allExternalEntries.map { it.uniqueKey }.toSet() },
                                    onDeselectAll = { selectedExternalKeys = emptySet() },
                                    onDeleteSelected = {
                                        pendingBulkDeleteExternalEntries = allExternalEntries.filter {
                                            selectedExternalKeys.contains(it.uniqueKey)
                                        }
                                    },
                                    onDeleteAll = {
                                        pendingBulkDeleteExternalEntries = allExternalEntries
                                    },
                                    palette = palette,
                                    strings = strings
                                )
                            }

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false),
                                contentPadding = PaddingValues(
                                    start = 10.dp,
                                    end = 10.dp,
                                    top = if (selectedExternalKeys.isNotEmpty()) 8.dp else 10.dp,
                                    bottom = 10.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (externalFolderScans.isNotEmpty()) {
                                    externalFolderScans.forEach { scan ->
                                        item(key = "external_folder_scan_${scan.folder.uriString}") {
                                            ExternalBackupFolderScanHeader(
                                                scan = scan,
                                                palette = palette,
                                                strings = strings
                                            )
                                        }

                                        items(scan.entries, key = { it.uniqueKey }) { entry ->
                                            val isSelectionActive = selectedExternalKeys.isNotEmpty()
                                            val isSelected = selectedExternalKeys.contains(entry.uniqueKey)
                                            BackupNotebookItemCard(
                                                entry = entry,
                                                onActivate = { onPromoteBackupRequest(entry) },
                                                onExportJson = { onExportBackupNotebookJson(entry) },
                                                onDelete = { onDeleteBackupRequest(entry) },
                                                showDeleteAction = true,
                                                showShieldBadge = false,
                                                isSelectionMode = isSelectionActive,
                                                isSelected = isSelected,
                                                onToggleSelection = {
                                                    selectedExternalKeys = if (isSelected) {
                                                        selectedExternalKeys - entry.uniqueKey
                                                    } else {
                                                        selectedExternalKeys + entry.uniqueKey
                                                    }
                                                },
                                                onLongPress = {
                                                    selectedExternalKeys = selectedExternalKeys + entry.uniqueKey
                                                },
                                                palette = palette,
                                                strings = strings
                                            )
                                        }
                                    }
                                } else {
                                    items(allExternalEntries, key = { it.uniqueKey }) { entry ->
                                        val isSelectionActive = selectedExternalKeys.isNotEmpty()
                                        val isSelected = selectedExternalKeys.contains(entry.uniqueKey)
                                        BackupNotebookItemCard(
                                            entry = entry,
                                            onActivate = { onPromoteBackupRequest(entry) },
                                            onExportJson = { onExportBackupNotebookJson(entry) },
                                            onDelete = { onDeleteBackupRequest(entry) },
                                            showDeleteAction = true,
                                            showShieldBadge = false,
                                            isSelectionMode = isSelectionActive,
                                            isSelected = isSelected,
                                            onToggleSelection = {
                                                selectedExternalKeys = if (isSelected) {
                                                    selectedExternalKeys - entry.uniqueKey
                                                } else {
                                                    selectedExternalKeys + entry.uniqueKey
                                                }
                                            },
                                            onLongPress = {
                                                selectedExternalKeys = selectedExternalKeys + entry.uniqueKey
                                            },
                                            palette = palette,
                                            strings = strings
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

    // Bulk Delete Primary Notebooks Confirmation Dialog
    pendingBulkDeletePrimaryIds?.let { targetIds ->
        CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
            AlertDialog(
                onDismissRequest = { pendingBulkDeletePrimaryIds = null },
                shape = ControlMetrics.dialog,
                containerColor = palette.dialogSurface,
                title = {
                    Text(
                        text = strings.bulkDeletePrimaryConfirmTitle,
                        fontWeight = FontWeight.Bold,
                        color = palette.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                text = {
                    Text(
                        text = strings.bulkDeletePrimaryConfirmMessage(targetIds.size),
                        fontSize = 13.sp,
                        color = palette.onSurfaceVariant
                    )
                },
                confirmButton = {
                    UnifiedTwoButtonBar(
                        cancelLabel = strings.cancel,
                        confirmLabel = strings.confirm,
                        onCancel = { pendingBulkDeletePrimaryIds = null },
                        onConfirm = {
                            onDeleteSelectedPrimaryNotebooks(targetIds)
                            selectedPrimaryIds = emptySet()
                            pendingBulkDeletePrimaryIds = null
                        },
                        palette = palette,
                        confirmIsDestructive = true
                    )
                }
            )
        }
    }

    // Bulk Delete External Backups Confirmation Dialog
    pendingBulkDeleteExternalEntries?.let { targetEntries ->
        CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
            AlertDialog(
                onDismissRequest = { pendingBulkDeleteExternalEntries = null },
                shape = ControlMetrics.dialog,
                containerColor = palette.dialogSurface,
                title = {
                    Text(
                        text = strings.bulkDeleteExternalConfirmTitle,
                        fontWeight = FontWeight.Bold,
                        color = palette.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                text = {
                    Text(
                        text = strings.bulkDeleteExternalConfirmMessage(targetEntries.size),
                        fontSize = 13.sp,
                        color = palette.onSurfaceVariant
                    )
                },
                confirmButton = {
                    UnifiedTwoButtonBar(
                        cancelLabel = strings.cancel,
                        confirmLabel = strings.confirm,
                        onCancel = { pendingBulkDeleteExternalEntries = null },
                        onConfirm = {
                            onDeleteSelectedExternalBackups(targetEntries)
                            selectedExternalKeys = emptySet()
                            pendingBulkDeleteExternalEntries = null
                        },
                        palette = palette,
                        confirmIsDestructive = true
                    )
                }
            )
        }
    }
}

@Composable
private fun DekloEmptyPlaceholderCard(
    palette: NotebookDialogPalette,
    strings: SettingsStrings
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .testTag("deklo_empty_placeholder_card"),
        shape = ControlMetrics.panel,
        colors = CardDefaults.cardColors(containerColor = palette.cardSurface),
        border = BorderStroke(1.5.dp, palette.primary.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(palette.primaryContainer)
                    .border(1.5.dp, palette.primary.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = NotebookRepository.PLACEHOLDER_NOTEBOOK_NAME,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.primary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = strings.dekloEmptyPlaceholderSubtitle,
                    fontSize = 11.5.sp,
                    color = palette.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BulkSelectionActionBar(
    selectedCount: Int,
    totalCount: Int,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onDeleteSelected: () -> Unit,
    onDeleteAll: () -> Unit = {},
    palette: NotebookDialogPalette,
    strings: SettingsStrings
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 10.dp, top = 8.dp)
            .testTag("bulk_selection_action_bar"),
        shape = ControlMetrics.panel,
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.primaryContainer.copy(alpha = 0.28f))
                .padding(start = 12.dp, end = 6.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.selectionCountLabel(selectedCount),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = palette.onPrimaryContainer
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // 1. Select All (Icon only, same color as Deselect)
                IconButton(
                    onClick = onSelectAll,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("bulk_select_all_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SelectAll,
                        contentDescription = strings.selectAllButton,
                        tint = palette.primary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                // 2. Delete (Red trash bin icon matching Deklo hierarchical error color)
                IconButton(
                    onClick = onDeleteSelected,
                    enabled = selectedCount > 0,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("bulk_delete_selected_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = strings.deleteSelectedButton,
                        tint = if (selectedCount > 0) palette.error else palette.error.copy(alpha = 0.4f),
                        modifier = Modifier.size(21.dp)
                    )
                }

                // 3. Deselect (Icon only, same color as Select All)
                IconButton(
                    onClick = onDeselectAll,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("bulk_cancel_selection_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = strings.cancel,
                        tint = palette.primary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExternalBackupFolderScanHeader(
    scan: ExternalBackupFolderScan,
    palette: NotebookDialogPalette,
    strings: SettingsStrings
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (scan.isReachable) Icons.Default.Folder else Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = if (scan.isReachable) palette.primary else palette.error,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = NotebookBackupManager.shortenPathMiddle(scan.folder.displayName, 28),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (scan.isReachable) palette.onSurfaceVariant else palette.error,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!scan.isReachable) {
            Surface(
                shape = ControlMetrics.smallShape,
                color = palette.errorContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, palette.error.copy(alpha = 0.45f))
            ) {
                Text(
                    text = strings.externalFolderUnavailableBadge,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.error,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickActionPillCard(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    palette: NotebookDialogPalette,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = ControlMetrics.shape,
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(palette.secondaryContainer)
                    .border(1.dp, palette.primary.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = palette.primary,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.onSurface,
                maxLines = 2,
                softWrap = true,
                overflow = TextOverflow.Visible,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun NotebookActivationCapsule(
    isActive: Boolean,
    isDark: Boolean,
    notebookAccent: Color,
    palette: NotebookDialogPalette,
    strings: SettingsStrings,
    onActivate: () -> Unit,
    testTag: String
) {
    val activeGreen = if (isDark) Color(0xFF66BB6A) else Color(0xFF2E7D32)
    val checkTint = if (isActive) activeGreen else palette.onSurfaceVariant
    val labelText = if (isActive) strings.activeNotebookBadge else strings.activateNotebookAction
    val labelColor = if (isActive) notebookAccent else palette.primary
    val borderColor = if (isActive) notebookAccent else palette.cardBorder
    val borderWidth = if (isActive) 1.5.dp else 1.dp
    val bgColor = if (isActive) activeGreen.copy(alpha = 0.08f) else Color.Transparent

    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .then(
                if (isActive) {
                    Modifier
                } else {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onActivate
                    )
                }
            )
            .testTag(testTag)
    ) {
        Surface(
            shape = ControlMetrics.shape,
            color = bgColor,
            border = BorderStroke(borderWidth, borderColor),
            modifier = Modifier
                .heightIn(min = 24.dp)
                .clip(ControlMetrics.shape)
                .then(
                    if (isActive) {
                        Modifier
                    } else {
                        Modifier.indication(interactionSource, ripple())
                    }
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = checkTint,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = labelText,
                    color = labelColor,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Compact, responsive Notebook Item Card with unified theme resolution
 * and long-press multi-selection support.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PrimaryNotebookItemCard(
    notebook: Notebook,
    isActive: Boolean,
    canDelete: Boolean,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelection: () -> Unit = {},
    onLongPress: () -> Unit = {},
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onExportJson: () -> Unit,
    onDelete: () -> Unit,
    palette: NotebookDialogPalette,
    strings: SettingsStrings
) {
    val isDark = LocalIsDarkTheme.current
    val theme = remember(notebook.settings.themeColorId) {
        AppThemePackage.fromId(notebook.settings.themeColorId)
    }
    var showMenu by remember { mutableStateOf(false) }

    val boldGradColors = remember(theme) {
        listOf(Color(theme.bannerGradientStartLightHex), Color(theme.bannerGradientEndLightHex))
    }
    val notebookAccent = remember(theme, isDark, palette.primary) {
        if (theme.isBoldTheme) Color(theme.cardAccentRibbonLightHex)
        else theme.tier1Primary(isDark)
    }
    val badgeContainer = remember(theme, isDark) {
        theme.tier2Container(isDark)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = {
                    if (isSelectionMode) {
                        onToggleSelection()
                    } else if (!isActive) {
                        onSelect()
                    }
                },
                onLongClick = { onLongPress() }
            )
            .testTag("primary_notebook_card_${notebook.id}"),
        shape = ControlMetrics.panel,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) palette.primaryContainer.copy(alpha = 0.45f) else palette.cardSurface
        ),
        border = BorderStroke(
            width = if (isSelected || isActive) 2.dp else 1.dp,
            color = when {
                isSelected -> palette.primary
                isActive -> notebookAccent
                else -> palette.cardBorder
            }
        )
    ) {
        if (theme.isBoldTheme) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Brush.horizontalGradient(boldGradColors))
            )
        }

        val countLabel = "📚 ${strings.wordsCount(notebook.wordCount)}"

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = if (isSelectionMode) 12.dp else 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(badgeContainer)
                    .border(
                        width = if (isActive) 1.5.dp else 1.dp,
                        color = notebookAccent.copy(alpha = if (isActive) 0.9f else 0.55f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = notebookAccent,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = notebook.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) palette.primary else palette.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = countLabel,
                    fontSize = 12.sp,
                    color = palette.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelection() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = palette.primary,
                        uncheckedColor = palette.onSurfaceVariant,
                        checkmarkColor = palette.onPrimary
                    ),
                    modifier = Modifier.testTag("primary_notebook_checkbox_${notebook.id}")
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NotebookActivationCapsule(
                        isActive = isActive,
                        isDark = isDark,
                        notebookAccent = notebookAccent,
                        palette = palette,
                        strings = strings,
                        onActivate = onSelect,
                        testTag = "primary_notebook_activate_${notebook.id}"
                    )

                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .clickable { showMenu = true }
                                .testTag("primary_notebook_menu_${notebook.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = strings.manageAllNotebooks,
                                tint = palette.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            shape = ControlMetrics.panel,
                            containerColor = palette.dialogSurface,
                            border = BorderStroke(1.dp, palette.cardBorder)
                        ) {
                            DropdownMenuItem(
                                text = { Text(strings.renameNotebookAction, fontSize = 13.sp, color = palette.onSurface) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onRename()
                                }
                            )

                            DropdownMenuItem(
                                text = { Text(strings.exportNotebookJsonAction, fontSize = 13.sp, color = palette.onSurface) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.UploadFile,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onExportJson()
                                }
                            )

                            if (canDelete) {
                                DropdownMenuItem(
                                    modifier = Modifier.testTag("primary_notebook_delete_action_${notebook.id}"),
                                    text = { Text(strings.delete, fontSize = 13.sp, color = palette.error) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = null,
                                            tint = palette.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        onDelete()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Backup Tab Item Card sharing the exact clean single-row card layout with Primary Notebooks
 * (name + books-icon word count line + trailing activation capsule & options menu).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BackupNotebookItemCard(
    entry: BackupNotebookEntry,
    onActivate: () -> Unit,
    onExportJson: () -> Unit,
    onDelete: (() -> Unit)? = null,
    showDeleteAction: Boolean = true,
    showShieldBadge: Boolean = false,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelection: () -> Unit = {},
    onLongPress: (() -> Unit)? = null,
    palette: NotebookDialogPalette,
    strings: SettingsStrings
) {
    val isDark = LocalIsDarkTheme.current
    val theme = remember(entry.themeColorId) {
        AppThemePackage.fromId(entry.themeColorId)
    }
    var showMenu by remember { mutableStateOf(false) }

    val boldGradColors = remember(theme) {
        listOf(Color(theme.bannerGradientStartLightHex), Color(theme.bannerGradientEndLightHex))
    }
    val notebookAccent = remember(theme, isDark) {
        if (theme.isBoldTheme) Color(theme.cardAccentRibbonLightHex)
        else theme.tier1Primary(isDark)
    }
    val badgeContainer = remember(theme, isDark) {
        theme.tier2Container(isDark)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = {
                    if (isSelectionMode) {
                        onToggleSelection()
                    } else {
                        onActivate()
                    }
                },
                onLongClick = onLongPress
            )
            .testTag("backup_notebook_card_${entry.uniqueKey.hashCode()}"),
        shape = ControlMetrics.panel,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) palette.primaryContainer.copy(alpha = 0.45f) else palette.cardSurface
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) palette.primary else palette.cardBorder
        )
    ) {
        if (theme.isBoldTheme) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Brush.horizontalGradient(boldGradColors))
            )
        }

        val countLabel = "📚 ${strings.wordsCount(entry.wordCount)}"

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = if (isSelectionMode) 12.dp else 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(badgeContainer)
                    .border(1.dp, notebookAccent.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = notebookAccent,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = entry.displayName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = countLabel,
                    fontSize = 12.sp,
                    color = palette.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelection() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = palette.primary,
                        uncheckedColor = palette.onSurfaceVariant,
                        checkmarkColor = palette.onPrimary
                    ),
                    modifier = Modifier.testTag("backup_notebook_checkbox_${entry.uniqueKey.hashCode()}")
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NotebookActivationCapsule(
                        isActive = false,
                        isDark = isDark,
                        notebookAccent = notebookAccent,
                        palette = palette,
                        strings = strings,
                        onActivate = onActivate,
                        testTag = "backup_notebook_activate_${entry.uniqueKey.hashCode()}"
                    )

                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .clickable { showMenu = true }
                                .testTag("backup_notebook_menu_${entry.uniqueKey.hashCode()}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = strings.manageAllNotebooks,
                                tint = palette.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            shape = ControlMetrics.panel,
                            containerColor = palette.dialogSurface,
                            border = BorderStroke(1.dp, palette.cardBorder)
                        ) {
                            DropdownMenuItem(
                                text = { Text(strings.activateNotebookAction, fontSize = 13.sp, color = palette.onSurface) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Restore,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onActivate()
                                }
                            )

                            DropdownMenuItem(
                                text = { Text(strings.exportNotebookJsonAction, fontSize = 13.sp, color = palette.onSurface) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.UploadFile,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onExportJson()
                                }
                            )

                            if (showDeleteAction && onDelete != null) {
                                DropdownMenuItem(
                                    modifier = Modifier.testTag("backup_notebook_delete_action_${entry.uniqueKey.hashCode()}"),
                                    text = { Text(strings.delete, fontSize = 13.sp, color = palette.error) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = null,
                                            tint = palette.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        onDelete()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupsWorkspaceSection(
    backupFolders: List<BackupFolder>,
    isBackingUp: Boolean,
    onAddFolderClick: () -> Unit,
    onSetPrimaryRequest: (BackupFolder) -> Unit,
    onRemoveBackupFolder: (String) -> Unit,
    onBackupNow: () -> Unit,
    palette: NotebookDialogPalette,
    strings: SettingsStrings,
    appLanguage: String
) {
    Surface(
        shape = ControlMetrics.panel,
        color = palette.sectionSurface,
        border = BorderStroke(1.25.dp, palette.sectionBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Section Title + Live Sync Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderZip,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.backupFoldersTitle,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onSurface
                    )
                }

                if (isBackingUp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = palette.primary
                        )
                        Text(
                            text = strings.backingUpStatus,
                            fontSize = 11.5.sp,
                            color = palette.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.8.dp, color = palette.divider)

            if (backupFolders.isEmpty()) {
                Surface(
                    shape = ControlMetrics.shape,
                    color = palette.cardSurface,
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = palette.onSurfaceVariant.copy(alpha = 0.75f),
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = strings.backupEmptyNotice,
                            fontSize = 12.sp,
                            color = palette.onSurfaceVariant,
                            lineHeight = 17.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(backupFolders, key = { it.uriString }) { folder ->
                        Card(
                            shape = ControlMetrics.panel,
                            colors = CardDefaults.cardColors(containerColor = palette.cardSurface),
                            border = BorderStroke(
                                if (folder.isPrimary) 1.5.dp else 1.dp,
                                when {
                                    folder.isPrimary -> palette.primary
                                    folder.isReachable -> palette.cardBorder
                                    else -> palette.error.copy(alpha = 0.6f)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (folder.isPrimary) {
                                            Surface(
                                                shape = ControlMetrics.shape,
                                                color = Color.Transparent,
                                                contentColor = palette.primary,
                                                border = BorderStroke(1.5.dp, palette.primary),
                                                modifier = Modifier.testTag("primary_storage_badge_${folder.uriString.hashCode()}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Star,
                                                        contentDescription = null,
                                                        tint = palette.primary,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Text(
                                                        text = strings.primaryStorageBadge,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = palette.primary,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }

                                        Icon(
                                            imageVector = Icons.Default.Folder,
                                            contentDescription = null,
                                            tint = if (folder.isPrimary) palette.primary else palette.onSurfaceVariant,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        AutoSizingText(
                                            text = NotebookBackupManager.shortenPathMiddle(folder.displayName, 28),
                                            maxFontSize = 13.5.sp,
                                            minFontSize = 11.sp,
                                            fontWeight = if (folder.isPrimary) FontWeight.Bold else FontWeight.SemiBold,
                                            color = palette.onSurface,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (!folder.isPrimary) {
                                            Surface(
                                                onClick = { onSetPrimaryRequest(folder) },
                                                shape = ControlMetrics.shape,
                                                color = palette.surface,
                                                border = BorderStroke(1.dp, palette.cardBorder),
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .testTag("set_primary_button_${folder.uriString.hashCode()}")
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(3.dp)
                                                ) {
                                                    Image(
                                                        painter = painterResource(id = R.drawable.ic_primary_storage_log),
                                                        contentDescription = strings.setAsPrimaryAction,
                                                        modifier = Modifier.size(28.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Surface(
                                            onClick = { onRemoveBackupFolder(folder.uriString) },
                                            shape = ControlMetrics.shape,
                                            color = palette.surface,
                                            border = BorderStroke(1.dp, palette.error.copy(alpha = 0.4f)),
                                            modifier = Modifier
                                                .size(38.dp)
                                                .testTag("delete_folder_button_${folder.uriString.hashCode()}")
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(palette.errorContainer.copy(alpha = 0.25f))
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = strings.removeFolderDesc,
                                                    tint = palette.error,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (folder.isReachable) strings.backupStatusActive else strings.backupStatusUnreachable,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (folder.isReachable) palette.activeStatus else palette.error,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = "·",
                                        fontSize = 11.sp,
                                        color = palette.onSurfaceVariant
                                    )
                                    AutoSizingText(
                                        text = NotebookBackupManager.formatBackupTimestamp(folder.lastBackupTimestamp, appLanguage),
                                        maxFontSize = 11.sp,
                                        minFontSize = 9.5.sp,
                                        color = palette.onSurfaceVariant,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Actions Row (+ Add Folder & Backup Now)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onAddFolderClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(ControlMetrics.primary),
                    shape = ControlMetrics.shape,
                    border = BorderStroke(1.dp, palette.cardBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.onSurface),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        AutoSizingText(
                            text = strings.addFolderButton,
                            maxFontSize = 12.5.sp,
                            minFontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onSurface
                        )
                    }
                }

                OutlinedButton(
                    onClick = onBackupNow,
                    enabled = !isBackingUp,
                    modifier = Modifier
                        .weight(1f)
                        .height(ControlMetrics.primary),
                    shape = ControlMetrics.shape,
                    border = BorderStroke(
                        1.dp,
                        if (!isBackingUp) palette.cardBorder
                        else palette.cardBorder.copy(alpha = 0.5f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = palette.onSurface,
                        disabledContentColor = palette.onSurfaceVariant.copy(alpha = 0.5f)
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    if (isBackingUp) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = palette.onSurface
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        AutoSizingText(
                            text = strings.backingUpStatus,
                            maxFontSize = 12.sp,
                            minFontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onSurface
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            AutoSizingText(
                                text = strings.backupNowButton,
                                maxFontSize = 12.5.sp,
                                minFontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportWorkspaceSection(
    hasSavedNotebooks: Boolean,
    onExportAllCombined: () -> Unit,
    onExportAllSeparate: () -> Unit,
    onExportSelectedClick: () -> Unit,
    palette: NotebookDialogPalette,
    strings: SettingsStrings
) {
    Surface(
        shape = ControlMetrics.panel,
        color = palette.sectionSurface,
        border = BorderStroke(1.25.dp, palette.sectionBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Lock, null, Modifier.size(17.dp), tint = palette.primary)
                Text(
                    text = strings.exportOptionsSectionTitle,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onSurface
                )
            }

            HorizontalDivider(thickness = 0.8.dp, color = palette.divider)

            ExportOptionCard(
                icon = Icons.Default.Description,
                title = strings.exportAllCombinedTitle,
                subtitle = strings.exportAllCombinedSubtitle,
                enabled = hasSavedNotebooks,
                onClick = onExportAllCombined,
                palette = palette
            )

            ExportOptionCard(
                icon = Icons.Default.Folder,
                title = strings.exportAllSeparateTitle,
                subtitle = strings.exportAllSeparateSubtitle,
                enabled = hasSavedNotebooks,
                onClick = onExportAllSeparate,
                palette = palette
            )

            ExportOptionCard(
                icon = Icons.Default.Checklist,
                title = strings.exportSelectedTitle,
                subtitle = strings.exportSelectedSubtitle,
                enabled = hasSavedNotebooks,
                onClick = onExportSelectedClick,
                palette = palette
            )
        }
    }
}

@Composable
private fun ExportOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    palette: NotebookDialogPalette
) {
    Card(
        onClick = onClick,
        enabled = enabled,
        shape = ControlMetrics.panel,
        colors = CardDefaults.cardColors(
            containerColor = palette.cardSurface,
            disabledContainerColor = palette.cardSurface.copy(alpha = 0.5f)
        ),
        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = if (enabled) 1f else 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(palette.secondaryContainer.copy(alpha = if (enabled) 1f else 0.5f))
                    .border(1.dp, palette.primary.copy(alpha = if (enabled) 0.4f else 0.2f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.primary.copy(alpha = if (enabled) 1f else 0.45f),
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = palette.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun UnifiedTwoButtonBar(
    cancelLabel: String,
    confirmLabel: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    palette: NotebookDialogPalette,
    confirmEnabled: Boolean = true,
    confirmIsDestructive: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier
                .weight(1f)
                .height(ControlMetrics.primary),
            shape = ControlMetrics.shape,
            border = BorderStroke(1.dp, palette.cardBorder),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.onSurface),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
        ) {
            AutoSizingText(
                text = cancelLabel,
                maxFontSize = 12.sp,
                minFontSize = 10.sp,
                color = palette.onSurface,
                fontWeight = FontWeight.SemiBold
            )
        }

        val confirmContainerColor = when {
            confirmIsDestructive -> palette.error
            else -> palette.primary
        }
        val confirmTextColor = when {
            !confirmEnabled -> palette.onSurfaceVariant.copy(alpha = 0.5f)
            confirmIsDestructive -> palette.onError
            else -> palette.onPrimary
        }

        Button(
            onClick = onConfirm,
            enabled = confirmEnabled,
            modifier = Modifier
                .weight(1f)
                .height(ControlMetrics.primary),
            shape = ControlMetrics.shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = confirmContainerColor,
                contentColor = confirmTextColor,
                disabledContainerColor = palette.cardSurface,
                disabledContentColor = palette.onSurfaceVariant.copy(alpha = 0.5f)
            ),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
        ) {
            AutoSizingText(
                text = confirmLabel,
                maxFontSize = 12.sp,
                minFontSize = 10.sp,
                color = confirmTextColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun SyncDiscoveryConfirmationDialog(
    discoveryResult: SyncDiscoveryResult,
    onConfirm: (List<SyncDiscoveryCandidate>) -> Unit,
    onDismiss: () -> Unit,
    appLanguage: String = "de"
) {
    val strings = remember(appLanguage) { AppStrings.get(appLanguage) }
    val palette = rememberNotebookDialogPalette()
    val allCandidates = remember(discoveryResult) {
        discoveryResult.groups.flatMap { it.candidates }
    }
    var selectedKeys by remember(discoveryResult) {
        mutableStateOf(allCandidates.map { it.uniqueKey }.toSet())
    }

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        val configuration = LocalConfiguration.current
        val maxDialogHeight = remember(configuration.screenHeightDp) { (configuration.screenHeightDp * 0.84f).dp }

        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            com.example.ui.theme.FrostedWindowBackdrop()
            CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .heightIn(max = maxDialogHeight)
                        .testTag("sync_discovery_confirmation_dialog"),
                    shape = ControlMetrics.dialog,
                    colors = CardDefaults.cardColors(containerColor = palette.dialogSurface),
                    border = BorderStroke(palette.dialogBorderWidth, palette.dialogBorder)
                ) {
                    if (palette.isBoldTheme) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.5.dp)
                                .background(Brush.horizontalGradient(palette.bannerGradient))
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(palette.primaryContainer)
                                    .border(1.dp, palette.primary.copy(alpha = 0.35f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.syncDiscoveryDialogTitle,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = strings.syncDiscoveryDialogSubtitle,
                                    fontSize = 12.sp,
                                    color = palette.onSurfaceVariant
                                )
                            }
                        }

                        if (discoveryResult.inaccessibleFolderLabels.isNotEmpty()) {
                            Surface(
                                shape = ControlMetrics.shape,
                                color = palette.errorContainer.copy(alpha = 0.28f),
                                border = BorderStroke(1.dp, palette.error.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = palette.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = strings.syncUnavailableFoldersNote(
                                            discoveryResult.inaccessibleFolderLabels.joinToString(", ")
                                        ),
                                        fontSize = 11.5.sp,
                                        color = palette.error
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = palette.divider)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            discoveryResult.groups
                                .filter { it.candidates.isNotEmpty() }
                                .forEach { group ->
                                    val groupTitle = when (group.source) {
                                        SyncDiscoverySource.PRIMARY_NOTEBOOKS -> strings.syncGroupPrimaryTitle
                                        SyncDiscoverySource.EXTERNAL_BACKUP_FOLDER -> {
                                            if (group.sourceLabel.isNotBlank()) {
                                                "${strings.syncGroupExternalBackupsTitle} • ${group.sourceLabel}"
                                            } else {
                                                strings.syncGroupExternalBackupsTitle
                                            }
                                        }
                                        SyncDiscoverySource.SYSTEM_BACKUP -> strings.syncGroupSystemBackupTitle
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = groupTitle,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.primary
                                        )

                                        group.candidates.forEach { candidate ->
                                            val isChecked = selectedKeys.contains(candidate.uniqueKey)
                                            Surface(
                                                onClick = {
                                                    selectedKeys = if (isChecked) {
                                                        selectedKeys - candidate.uniqueKey
                                                    } else {
                                                        selectedKeys + candidate.uniqueKey
                                                    }
                                                },
                                                shape = ControlMetrics.shape,
                                                color = palette.cardSurface,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isChecked) palette.primary.copy(alpha = 0.5f) else palette.cardBorder
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("sync_discovery_candidate_${candidate.uniqueKey.hashCode()}")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Checkbox(
                                                        checked = isChecked,
                                                        onCheckedChange = { checked ->
                                                            selectedKeys = if (checked) {
                                                                selectedKeys + candidate.uniqueKey
                                                            } else {
                                                                selectedKeys - candidate.uniqueKey
                                                            }
                                                        },
                                                        colors = CheckboxDefaults.colors(
                                                            checkedColor = palette.primary,
                                                            uncheckedColor = palette.onSurfaceVariant,
                                                            checkmarkColor = palette.onPrimary
                                                        )
                                                    )

                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Text(
                                                            text = candidate.displayName,
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = palette.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "${candidate.sourceLabel} • ${strings.wordsCount(candidate.wordCount)}",
                                                            fontSize = 11.sp,
                                                            color = palette.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                        }

                        UnifiedTwoButtonBar(
                            cancelLabel = strings.cancel,
                            confirmLabel = strings.confirm,
                            onCancel = onDismiss,
                            onConfirm = {
                                onConfirm(allCandidates.filter { selectedKeys.contains(it.uniqueKey) })
                            },
                            palette = palette,
                            confirmEnabled = selectedKeys.isNotEmpty()
                        )
                    }
                }
            }
        }
    }
}
