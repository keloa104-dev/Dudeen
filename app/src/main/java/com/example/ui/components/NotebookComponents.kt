package com.example.ui.components

import com.example.ui.theme.ControlMetrics
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.MaterialTheme
import com.example.ui.theme.GeoBorder
import com.example.data.notebook.BackupNotebookEntry
import com.example.data.notebook.BackupNotebookSourceType
import com.example.data.notebook.Notebook
import com.example.data.notebook.PrimaryNotebooksLoadState
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.AppThemePackage

private enum class DropdownNotebookTab {
    PRIMARY,
    BACKUP_FOLDER
}

/**
 * Top bar notebook switcher dropdown button.
 * Replaces the static title on the main screen.
 */
@Composable
fun NotebookSwitcher(
    activeNotebook: Notebook?,
    allNotebooks: List<Notebook>,
    onSelectNotebook: (String) -> Unit,
    onCreateNotebookClick: () -> Unit,
    onManageNotebooksClick: () -> Unit,
    modifier: Modifier = Modifier,
    appLanguage: String = "de",
    backupNotebooks: List<BackupNotebookEntry> = emptyList(),
    onPromoteBackupNotebook: (BackupNotebookEntry) -> Unit = {},
    onOpenDropdown: () -> Unit = {},
    primaryNotebooksLoadState: PrimaryNotebooksLoadState = PrimaryNotebooksLoadState.LOADED,
    onRetryLoadPrimary: () -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(DropdownNotebookTab.PRIMARY) }
    val strings = remember(appLanguage) { AppStrings.get(appLanguage) }
    val palette = rememberNotebookDialogPalette()

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Box(modifier = modifier) {
            val surface = MaterialTheme.colorScheme.surfaceContainerHigh
            val shape = RoundedCornerShape(22.dp)
            val resolvedButtonLabel = when {
                activeNotebook?.name?.isNotBlank() == true -> activeNotebook.name
                primaryNotebooksLoadState == PrimaryNotebooksLoadState.LOADING -> strings.loadingNotebooksLabel
                primaryNotebooksLoadState == PrimaryNotebooksLoadState.UNAVAILABLE -> strings.primaryStorageUnavailableTitle
                else -> com.example.data.notebook.NotebookRepository.PLACEHOLDER_NOTEBOOK_NAME
            }
            Surface(
                onClick = {
                    onOpenDropdown()
                    expanded = true
                },
                shape = shape,
                color = surface,
                border = BorderStroke(1.dp, GeoBorder),
                modifier = Modifier
                    .height(42.dp)
                    .testTag("notebook_switcher_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when {
                        activeNotebook == null && primaryNotebooksLoadState == PrimaryNotebooksLoadState.LOADING -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = palette.primary
                            )
                        }
                        activeNotebook == null && primaryNotebooksLoadState == PrimaryNotebooksLoadState.UNAVAILABLE -> {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = strings.primaryStorageUnavailableTitle,
                                tint = palette.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Default.MenuBook,
                                contentDescription = strings.notebookLabelPrefix,
                                tint = palette.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Text(
                        text = resolvedButtonLabel,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (activeNotebook == null && primaryNotebooksLoadState == PrimaryNotebooksLoadState.UNAVAILABLE) {
                            palette.error
                        } else {
                            palette.onSurface
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val orderedPrimaryNotebooks = remember(allNotebooks, activeNotebook?.id) {
                val activeId = activeNotebook?.id
                allNotebooks
                    .map { nb ->
                        val cleanName = com.example.util.ExportSharingManager.stripNotebookPrefix(nb.name).trim()
                            .ifBlank { nb.name }
                        if (cleanName != nb.name) nb.copy(name = cleanName) else nb
                    }
                    .sortedWith(
                        compareByDescending<Notebook> { it.id == activeId }
                            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name.trim() }
                    )
            }

            // Strictly only notebooks from user-selected external backup folders (excluding SYSTEM_BACKUP and Shield bundle)
            val externalFolderBackups = remember(backupNotebooks, activeNotebook?.id) {
                val activeId = activeNotebook?.id ?: ""
                backupNotebooks
                    .filter { entry ->
                        entry.sourceType == BackupNotebookSourceType.EXTERNAL_FOLDER &&
                            !entry.uniqueKey.startsWith("shield::", ignoreCase = true) &&
                            !com.example.data.notebook.NotebookRepository.isCombinedShieldBackupFileName(entry.fileName) &&
                            entry.displayName.isNotBlank()
                    }
                    .distinctBy { it.uniqueKey }
                    .map { entry ->
                        val cleanName = com.example.util.ExportSharingManager.stripNotebookPrefix(entry.displayName).trim()
                            .ifBlank { entry.displayName }
                        if (cleanName != entry.displayName) entry.copy(displayName = cleanName) else entry
                    }
                    .sortedWith(
                        compareByDescending<BackupNotebookEntry> {
                            it.notebookId.equals(activeId, ignoreCase = true) ||
                                it.displayName.equals(activeId, ignoreCase = true)
                        }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayName.trim() }
                    )
            }

            val unifiedVisibleSlots = remember(orderedPrimaryNotebooks.size, externalFolderBackups.size) {
                maxOf(orderedPrimaryNotebooks.size, externalFolderBackups.size, 1).coerceAtMost(4)
            }
            val itemRowHeight = 40.dp
            val listSectionHeight = itemRowHeight * unifiedVisibleSlots

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                shape = ControlMetrics.shape,
                containerColor = palette.dialogSurface,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier
                    .width(220.dp)
                    .testTag("notebook_switcher_dropdown_menu")
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
                    Text(
                        text = strings.myNotebooksTitle,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )

                    // Compact Segmented Capsule Tabs exclusively for the Main Screen Dropdown
                    val dropdownTabs = remember(strings) {
                        listOf(
                            SegmentedPillItem(
                                id = DropdownNotebookTab.PRIMARY.name,
                                label = strings.primaryNotebooksTab,
                                count = null,
                                selectedIcon = DekloBookFilledIcon,
                                unselectedIcon = DekloBookOutlinedIcon,
                                testTag = "dropdown_tab_primary"
                            ),
                            SegmentedPillItem(
                                id = DropdownNotebookTab.BACKUP_FOLDER.name,
                                label = strings.backupNotebooksTab,
                                count = null,
                                selectedIcon = Icons.Filled.FolderZip,
                                unselectedIcon = Icons.Outlined.FolderZip,
                                testTag = "dropdown_tab_backup"
                            )
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        shape = CircleShape,
                        color = palette.pillTrackSurface,
                        border = BorderStroke(1.dp, palette.pillTrackBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            dropdownTabs.forEach { item ->
                                val isSelected = item.id == selectedTab.name
                                val bgColor = if (isSelected) palette.primaryContainer else Color.Transparent
                                val borderStroke = BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) palette.primary.copy(alpha = 0.28f) else Color.Transparent
                                )
                                val iconTint = if (isSelected) palette.primary else palette.onSurfaceVariant

                                Surface(
                                    onClick = { selectedTab = DropdownNotebookTab.valueOf(item.id) },
                                    shape = CircleShape,
                                    color = bgColor,
                                    border = borderStroke,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(32.dp)
                                        .testTag(item.testTag)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label,
                                            tint = iconTint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.8.dp, color = palette.divider)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(listSectionHeight)
                            .testTag("notebook_dropdown_list_container")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            when (selectedTab) {
                                DropdownNotebookTab.PRIMARY -> {
                                    if (orderedPrimaryNotebooks.isEmpty()) {
                                        when (primaryNotebooksLoadState) {
                                            PrimaryNotebooksLoadState.LOADING -> {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(itemRowHeight)
                                                        .padding(horizontal = 12.dp)
                                                        .testTag("dropdown_notebook_loading"),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(14.dp),
                                                        strokeWidth = 2.dp,
                                                        color = palette.primary
                                                    )
                                                    Text(
                                                        text = strings.loadingNotebooksLabel,
                                                        fontSize = 12.sp,
                                                        color = palette.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            PrimaryNotebooksLoadState.UNAVAILABLE -> {
                                                DropdownMenuItem(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = itemRowHeight)
                                                        .testTag("dropdown_notebook_unavailable"),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                    text = {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.ErrorOutline,
                                                                contentDescription = strings.primaryStorageUnavailableTitle,
                                                                tint = palette.error,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = strings.primaryStorageUnavailableTitle,
                                                                    fontSize = 12.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = palette.error,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                Text(
                                                                    text = strings.retryLoadButton,
                                                                    fontSize = 10.sp,
                                                                    color = palette.primary,
                                                                    maxLines = 1
                                                                )
                                                            }
                                                        }
                                                    },
                                                    onClick = {
                                                        expanded = false
                                                        onRetryLoadPrimary()
                                                    }
                                                )
                                            }
                                            PrimaryNotebooksLoadState.LOADED -> {
                                                DropdownMenuItem(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = itemRowHeight)
                                                        .testTag("dropdown_notebook_placeholder_deklo"),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                    text = {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(8.dp)
                                                                    .clip(CircleShape)
                                                                    .background(palette.primary)
                                                            )

                                                            Column(
                                                                modifier = Modifier.weight(1f),
                                                                verticalArrangement = Arrangement.Center
                                                            ) {
                                                                Text(
                                                                    text = com.example.data.notebook.NotebookRepository.PLACEHOLDER_NOTEBOOK_NAME,
                                                                    fontSize = 12.5.sp,
                                                                    lineHeight = 14.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = palette.primary,
                                                                    maxLines = 1,
                                                                    softWrap = false,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                Text(
                                                                    text = strings.dekloEmptyPlaceholderSubtitle,
                                                                    fontSize = 10.sp,
                                                                    lineHeight = 12.sp,
                                                                    color = palette.onSurfaceVariant,
                                                                    maxLines = 1,
                                                                    softWrap = false,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }

                                                            Icon(
                                                                imageVector = Icons.Default.Check,
                                                                contentDescription = strings.activeNotebookBadge,
                                                                tint = palette.primary,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                        }
                                                    },
                                                    onClick = {
                                                        expanded = false
                                                    }
                                                )
                                            }
                                        }
                                    } else {
                                        orderedPrimaryNotebooks.forEach { notebook ->
                                            val isActive = notebook.id == activeNotebook?.id
                                            val themeColor = remember(notebook.settings.themeColorId) {
                                                AppThemePackage.fromId(notebook.settings.themeColorId).primary
                                            }

                                            DropdownMenuItem(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(itemRowHeight)
                                                    .testTag("dropdown_notebook_item_${notebook.id}"),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                                text = {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(8.dp)
                                                                .clip(CircleShape)
                                                                .background(themeColor)
                                                        )

                                                        Column(
                                                            modifier = Modifier.weight(1f),
                                                            verticalArrangement = Arrangement.Center
                                                        ) {
                                                            Text(
                                                                text = notebook.name,
                                                                fontSize = 12.5.sp,
                                                                lineHeight = 14.sp,
                                                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                                                color = if (isActive) palette.primary else palette.onSurface,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = strings.wordsCount(notebook.wordCount),
                                                                fontSize = 10.sp,
                                                                lineHeight = 12.sp,
                                                                color = palette.onSurfaceVariant,
                                                                maxLines = 1,
                                                                softWrap = false
                                                            )
                                                        }

                                                        if (isActive) {
                                                            Icon(
                                                                imageVector = Icons.Default.Check,
                                                                contentDescription = strings.activeNotebookBadge,
                                                                tint = palette.primary,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                        }
                                                    }
                                                },
                                                onClick = {
                                                    expanded = false
                                                    onSelectNotebook(notebook.id)
                                                }
                                            )
                                        }
                                    }
                                }

                                DropdownNotebookTab.BACKUP_FOLDER -> {
                                    if (externalFolderBackups.isEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(listSectionHeight)
                                                .padding(horizontal = 12.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Text(
                                                text = strings.backupNotebooksEmpty,
                                                fontSize = 11.sp,
                                                lineHeight = 14.sp,
                                                color = palette.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    } else {
                                        externalFolderBackups.forEach { entry ->
                                            val themeColor = remember(entry.themeColorId) {
                                                AppThemePackage.fromId(entry.themeColorId).primary
                                            }

                                            DropdownMenuItem(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(itemRowHeight)
                                                    .testTag("dropdown_backup_notebook_item_${entry.displayName}"),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                                text = {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(8.dp)
                                                                .clip(CircleShape)
                                                                .background(themeColor)
                                                        )

                                                        Column(
                                                            modifier = Modifier.weight(1f),
                                                            verticalArrangement = Arrangement.Center
                                                        ) {
                                                            Text(
                                                                text = entry.displayName,
                                                                fontSize = 12.5.sp,
                                                                lineHeight = 14.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = palette.onSurface,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = strings.wordsCount(entry.wordCount),
                                                                fontSize = 10.sp,
                                                                lineHeight = 12.sp,
                                                                color = palette.onSurfaceVariant,
                                                                maxLines = 1,
                                                                softWrap = false
                                                            )
                                                        }
                                                    }
                                                },
                                                onClick = {
                                                    expanded = false
                                                    onPromoteBackupNotebook(entry)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.8.dp, color = palette.divider)

                    DropdownMenuItem(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ControlMetrics.compact),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = strings.newNotebookButton,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        onClick = {
                            expanded = false
                            onCreateNotebookClick()
                        }
                    )

                    DropdownMenuItem(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ControlMetrics.compact),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = null,
                                    tint = palette.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = strings.manageNotebooksButton,
                                    fontSize = 12.5.sp,
                                    color = palette.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        onClick = {
                            expanded = false
                            onManageNotebooksClick()
                        }
                    )
                }
            }
        }
    }
}

/**
 * Dialog to create a new notebook.
 */
@Composable
fun CreateNotebookDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, themeColorId: String, themeMode: String) -> Unit,
    appLanguage: String = "de",
    initialThemeColorId: String = AppThemePackage.NAT_FERN.id,
    initialThemeMode: String = "auto",
    errorMessage: String? = null
) {
    var notebookName by remember { mutableStateOf("") }
    var selectedThemeId by remember(initialThemeColorId) { mutableStateOf(initialThemeColorId.ifBlank { AppThemePackage.NAT_FERN.id }) }
    var selectedThemeMode by remember(initialThemeMode) { mutableStateOf(initialThemeMode.ifBlank { "auto" }) }
    val strings = remember(appLanguage) { AppStrings.get(appLanguage) }
    val palette = rememberNotebookDialogPalette()

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        AlertDialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MenuBook,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = strings.createNotebookTitle,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = strings.createNotebookPrompt,
                        fontSize = 13.sp,
                        color = palette.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )

                    OutlinedTextField(
                        shape = ControlMetrics.shape,
                        value = notebookName,
                        onValueChange = { notebookName = it },
                        label = {
                            Text(
                                text = strings.notebookNameFieldLabel,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        isError = errorMessage != null,
                        singleLine = true,
                        maxLines = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_notebook_name_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primary,
                            unfocusedBorderColor = palette.cardBorder,
                            focusedLabelColor = palette.primary,
                            cursorColor = palette.primary
                        )
                    )
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                            fontSize = 12.sp
                        )
                    }

                    // Theme Color Options
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.notebookColorLabel,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppThemePackage.M3_THEMES.forEach { theme ->
                                val isSelected = theme.id.equals(selectedThemeId, ignoreCase = true)
                                val checkTint = if (theme.swatch.luminance() > 0.48f) {
                                    palette.onSurface
                                } else {
                                    palette.onPrimary
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(theme.swatch)
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) palette.primary else palette.cardBorder,
                                            shape = CircleShape
                                        )
                                        .clickable { selectedThemeId = theme.id },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = checkTint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Theme Mode Selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.themeModeTitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                Triple("auto", strings.themeModeAuto, "System"),
                                Triple("light", strings.themeModeLight, "Hell"),
                                Triple("dark", strings.themeModeDark, "Dunkel")
                            ).forEach { (modeKey, modeTitle, _) ->
                                val isSelected = when (modeKey) {
                                    "light" -> selectedThemeMode.equals("light", ignoreCase = true) || selectedThemeMode.equals("hell", ignoreCase = true)
                                    "dark" -> selectedThemeMode.equals("dark", ignoreCase = true) || selectedThemeMode.equals("dunkel", ignoreCase = true)
                                    else -> selectedThemeMode.equals("auto", ignoreCase = true) || selectedThemeMode.equals("system", ignoreCase = true) || selectedThemeMode.isBlank()
                                }
                                Surface(
                                    onClick = { selectedThemeMode = modeKey },
                                    shape = ControlMetrics.shape,
                                    color = if (isSelected) palette.primaryContainer else palette.cardSurface,
                                    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) palette.primary else palette.cardBorder),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                                    ) {
                                        Text(
                                            text = modeTitle,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) palette.onPrimaryContainer else palette.onSurface,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                UnifiedTwoButtonBar(
                    cancelLabel = strings.cancel,
                    confirmLabel = strings.confirm,
                    onCancel = onDismiss,
                    onConfirm = {
                        val name = notebookName.trim()
                        if (name.isNotBlank()) {
                            onCreate(name, selectedThemeId, selectedThemeMode)
                        }
                    },
                    palette = palette,
                    confirmEnabled = notebookName.trim().isNotBlank()
                )
            },
            containerColor = palette.dialogSurface,
            shape = ControlMetrics.panel
        )
    }
}

/**
 * Single-line text that automatically decreases its font size down to [minFontSize]
 * if the text would otherwise overflow its container width, preventing line wrapping or abrupt truncation.
 */
@Composable
fun AutoSizingText(
    text: String,
    modifier: Modifier = Modifier,
    maxFontSize: TextUnit = 12.sp,
    minFontSize: TextUnit = 10.sp,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    step: Float = 0.5f
) {
    var scaledFontSize by remember(text, maxFontSize) { mutableStateOf(maxFontSize) }
    var shrinkSteps by remember(text, maxFontSize) { mutableStateOf(0) }
    var readyToDraw by remember(text, maxFontSize) { mutableStateOf(false) }

    Text(
        text = text,
        modifier = modifier.drawWithContent {
            if (readyToDraw) drawContent()
        },
        fontSize = scaledFontSize,
        color = color,
        fontWeight = fontWeight,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { textLayoutResult ->
            if (!readyToDraw && textLayoutResult.didOverflowWidth && scaledFontSize.value > minFontSize.value && shrinkSteps < 8) {
                val nextVal = (scaledFontSize.value - step).coerceAtLeast(minFontSize.value)
                if (nextVal < scaledFontSize.value) {
                    shrinkSteps += 1
                    scaledFontSize = nextVal.sp
                } else {
                    readyToDraw = true
                }
            } else if (!readyToDraw) {
                readyToDraw = true
            }
        }
    )
}

val DIALOG_BUTTON_FONT_SIZE: TextUnit = 11.sp

private data class DialogActionLayoutTier(
    val horizontalPadding: Dp,
    val horizontalGap: Dp,
    val iconGap: Dp,
    val iconSize: Dp
)

enum class DialogActionStyle {
    PRIMARY,
    OUTLINED,
    DESTRUCTIVE
}

data class DialogActionItem(
    val label: String,
    val onClick: () -> Unit,
    val style: DialogActionStyle = DialogActionStyle.OUTLINED,
    val enabled: Boolean = true,
    val icon: ImageVector? = null,
    val isLoading: Boolean = false,
    val testTag: String? = null,
    val containerColor: Color? = null,
    val contentColor: Color? = null,
    val borderColor: Color? = null,
    val iconTint: Color? = null
)

@Composable
fun DialogSingleLineButtonText(
    text: String,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight = FontWeight.SemiBold,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        modifier = modifier,
        fontSize = DIALOG_BUTTON_FONT_SIZE,
        letterSpacing = 0.sp,
        fontWeight = fontWeight,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Visible
    )
}

@Composable
private fun DialogActionButton(
    item: DialogActionItem,
    buttonHeight: Dp,
    horizontalPadding: Dp = 8.dp,
    iconGap: Dp = 5.dp,
    iconSize: Dp = 15.dp,
    modifier: Modifier = Modifier
) {
    val resolvedModifier = modifier
        .defaultMinSize(minWidth = 48.dp, minHeight = buttonHeight)
        .heightIn(min = buttonHeight)
        .let { base -> if (item.testTag != null) base.testTag(item.testTag) else base }

    when (item.style) {
        DialogActionStyle.OUTLINED -> {
            val resolvedContentColor = item.contentColor ?: MaterialTheme.colorScheme.onSurface
            val resolvedBorderColor = (item.borderColor ?: MaterialTheme.colorScheme.outlineVariant)
                .let { if (item.enabled) it else it.copy(alpha = 0.5f) }
            val resolvedContainerColor = item.containerColor ?: Color.Transparent
            OutlinedButton(
                onClick = item.onClick,
                enabled = item.enabled,
                shape = ControlMetrics.shape,
                border = BorderStroke(1.dp, resolvedBorderColor),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = resolvedContainerColor,
                    contentColor = resolvedContentColor,
                    disabledContentColor = resolvedContentColor.copy(alpha = 0.5f)
                ),
                contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 0.dp),
                modifier = resolvedModifier
            ) {
                DialogActionButtonContent(
                    item = item,
                    resolvedTextColor = if (item.enabled) resolvedContentColor else resolvedContentColor.copy(alpha = 0.5f),
                    fontWeight = FontWeight.SemiBold,
                    iconGap = iconGap,
                    iconSize = iconSize
                )
            }
        }
        DialogActionStyle.PRIMARY, DialogActionStyle.DESTRUCTIVE -> {
            val defaultContainer = if (item.style == DialogActionStyle.DESTRUCTIVE) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.primary
            }
            val defaultContent = if (item.style == DialogActionStyle.DESTRUCTIVE) {
                MaterialTheme.colorScheme.onError
            } else {
                MaterialTheme.colorScheme.onPrimary
            }
            val resolvedContainerColor = item.containerColor ?: defaultContainer
            val resolvedContentColor = item.contentColor ?: defaultContent
            Button(
                onClick = item.onClick,
                enabled = item.enabled,
                shape = ControlMetrics.shape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = resolvedContainerColor,
                    contentColor = resolvedContentColor,
                    disabledContainerColor = resolvedContainerColor.copy(alpha = 0.42f),
                    disabledContentColor = resolvedContentColor.copy(alpha = 0.6f)
                ),
                contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 0.dp),
                modifier = resolvedModifier
            ) {
                DialogActionButtonContent(
                    item = item,
                    resolvedTextColor = if (item.enabled) resolvedContentColor else resolvedContentColor.copy(alpha = 0.6f),
                    fontWeight = FontWeight.SemiBold,
                    iconGap = iconGap,
                    iconSize = iconSize
                )
            }
        }
    }
}

@Composable
private fun DialogActionButtonContent(
    item: DialogActionItem,
    resolvedTextColor: Color,
    fontWeight: FontWeight,
    iconGap: Dp = 5.dp,
    iconSize: Dp = 15.dp
) {
    if (item.isLoading) {
        CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 2.dp,
            color = resolvedTextColor
        )
        Spacer(modifier = Modifier.width(iconGap))
    } else if (item.icon != null) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = item.iconTint ?: resolvedTextColor,
            modifier = Modifier.size(iconSize)
        )
        Spacer(modifier = Modifier.width(iconGap))
    }
    DialogSingleLineButtonText(
        text = item.label,
        color = resolvedTextColor,
        fontWeight = fontWeight
    )
}

/**
 * Uniform dialog action bar:
 * - Renders every button label at one consistent readable font size ([DIALOG_BUTTON_FONT_SIZE]) on one line.
 * - Evaluates comfortable, compact, and tight horizontal padding/gap tiers using intrinsic single-line widths
 *   (accounting for icons, gaps, and padding) so localized rows such as [Abbrechen | Teilen | Bestätigen]
 *   fit cleanly in one row without wrapping, ellipses, or clipping.
 * - Falls back to full-width vertical stacking only when a single row cannot physically fit all labels.
 */
@Composable
fun AdaptiveDialogActionBar(
    actions: List<DialogActionItem>,
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = 8.dp,
    verticalSpacing: Dp = 8.dp,
    buttonHeight: Dp = 48.dp
) {
    if (actions.isEmpty()) return

    SubcomposeLayout(modifier = modifier.fillMaxWidth()) { constraints ->
        val vGapPx = verticalSpacing.roundToPx()
        val minButtonHeightPx = buttonHeight.roundToPx()
        val hasBoundedWidth = constraints.hasBoundedWidth && constraints.maxWidth > 0 && constraints.maxWidth < Constraints.Infinity

        val tiers = if (actions.size <= 1) {
            listOf(
                DialogActionLayoutTier(
                    horizontalPadding = 8.dp,
                    horizontalGap = 0.dp,
                    iconGap = 5.dp,
                    iconSize = 15.dp
                ),
                DialogActionLayoutTier(
                    horizontalPadding = 4.dp,
                    horizontalGap = 0.dp,
                    iconGap = 3.dp,
                    iconSize = 13.5.dp
                )
            )
        } else {
            listOf(
                DialogActionLayoutTier(
                    horizontalPadding = 8.dp,
                    horizontalGap = horizontalSpacing,
                    iconGap = 5.dp,
                    iconSize = 15.dp
                ),
                DialogActionLayoutTier(
                    horizontalPadding = 6.dp,
                    horizontalGap = minOf(horizontalSpacing, 6.dp),
                    iconGap = 4.dp,
                    iconSize = 14.dp
                ),
                DialogActionLayoutTier(
                    horizontalPadding = 4.dp,
                    horizontalGap = minOf(horizontalSpacing, 4.dp),
                    iconGap = 3.dp,
                    iconSize = 13.5.dp
                )
            )
        }

        var winningTier: DialogActionLayoutTier? = null
        var winningGapPx = 0
        var winningIntrinsicPlaceables: List<androidx.compose.ui.layout.Placeable> = emptyList()

        for ((tierIndex, tier) in tiers.withIndex()) {
            val intrinsicPlaceables = subcompose("intrinsic_$tierIndex") {
                actions.forEach { item ->
                    DialogActionButton(
                        item = item,
                        buttonHeight = buttonHeight,
                        horizontalPadding = tier.horizontalPadding,
                        iconGap = tier.iconGap,
                        iconSize = tier.iconSize
                    )
                }
            }.map { measurable ->
                measurable.measure(
                    Constraints(
                        minWidth = 0,
                        maxWidth = Constraints.Infinity,
                        minHeight = minButtonHeightPx,
                        maxHeight = Constraints.Infinity
                    )
                )
            }

            val gapPx = tier.horizontalGap.roundToPx()
            val totalGapPx = gapPx * (actions.size - 1)
            val totalIntrinsicPx = intrinsicPlaceables.sumOf { it.width }

            if (!hasBoundedWidth || totalIntrinsicPx + totalGapPx <= constraints.maxWidth) {
                winningTier = tier
                winningGapPx = gapPx
                winningIntrinsicPlaceables = intrinsicPlaceables
                break
            }
        }

        if (winningTier != null) {
            val totalGapPx = winningGapPx * (actions.size - 1)
            val totalIntrinsicPx = winningIntrinsicPlaceables.sumOf { it.width }
            val maxAvailableWidth = if (hasBoundedWidth) constraints.maxWidth else totalIntrinsicPx + totalGapPx
            val usableWidth = (maxAvailableWidth - totalGapPx).coerceAtLeast(0)
            val equalWidth = usableWidth / actions.size
            val allFitEqual = winningIntrinsicPlaceables.all { it.width <= equalWidth }

            val widths = IntArray(actions.size)
            if (actions.size == 1) {
                widths[0] = maxAvailableWidth
            } else if (allFitEqual) {
                val remainder = usableWidth - (equalWidth * actions.size)
                for (i in actions.indices) {
                    widths[i] = equalWidth + if (i == actions.lastIndex) remainder else 0
                }
            } else {
                val extra = (usableWidth - totalIntrinsicPx).coerceAtLeast(0)
                var assigned = 0
                for (i in actions.indices) {
                    if (i == actions.lastIndex) {
                        widths[i] = (usableWidth - assigned).coerceAtLeast(winningIntrinsicPlaceables[i].width)
                    } else {
                        val share = if (totalIntrinsicPx > 0) {
                            (extra.toLong() * winningIntrinsicPlaceables[i].width / totalIntrinsicPx).toInt()
                        } else {
                            0
                        }
                        widths[i] = winningIntrinsicPlaceables[i].width + share
                        assigned += widths[i]
                    }
                }
            }

            val rowPlaceables = subcompose("row") {
                actions.forEach { item ->
                    DialogActionButton(
                        item = item,
                        buttonHeight = buttonHeight,
                        horizontalPadding = winningTier.horizontalPadding,
                        iconGap = winningTier.iconGap,
                        iconSize = winningTier.iconSize
                    )
                }
            }.mapIndexed { index, measurable ->
                val targetW = widths[index].coerceAtLeast(0)
                measurable.measure(
                    Constraints(
                        minWidth = targetW,
                        maxWidth = targetW,
                        minHeight = minButtonHeightPx,
                        maxHeight = Constraints.Infinity
                    )
                )
            }

            val rowHeight = rowPlaceables.maxOfOrNull { it.height } ?: minButtonHeightPx
            val totalWidth = if (hasBoundedWidth) maxAvailableWidth else (widths.sum() + totalGapPx)
            layout(totalWidth, rowHeight) {
                var x = 0
                rowPlaceables.forEachIndexed { index, placeable ->
                    val y = (rowHeight - placeable.height) / 2
                    placeable.placeRelative(x, y)
                    x += placeable.width
                    if (index < rowPlaceables.lastIndex) {
                        x += winningGapPx
                    }
                }
            }
        } else {
            val stackTier = tiers.last()
            val maxAvailableWidth = constraints.maxWidth
            val columnPlaceables = subcompose("column") {
                actions.forEach { item ->
                    DialogActionButton(
                        item = item,
                        buttonHeight = buttonHeight,
                        horizontalPadding = stackTier.horizontalPadding,
                        iconGap = stackTier.iconGap,
                        iconSize = stackTier.iconSize
                    )
                }
            }.map { measurable ->
                measurable.measure(
                    Constraints(
                        minWidth = maxAvailableWidth,
                        maxWidth = maxAvailableWidth,
                        minHeight = minButtonHeightPx,
                        maxHeight = Constraints.Infinity
                    )
                )
            }

            val totalHeight = columnPlaceables.sumOf { it.height } + vGapPx * (columnPlaceables.size - 1)
            layout(maxAvailableWidth, totalHeight) {
                var y = 0
                columnPlaceables.forEachIndexed { index, placeable ->
                    placeable.placeRelative(0, y)
                    y += placeable.height
                    if (index < columnPlaceables.lastIndex) {
                        y += vGapPx
                    }
                }
            }
        }
    }
}



/**
 * Dialog offering Save or Share choice for exported JSON.
 */
/**
 * Dialog offering Save or Share choice for exported JSON.
 * Redesigned for high visual elegance, balanced layout, and full trilingual localization.
 */
@Composable
fun JsonExportActionDialog(
    fileName: String,
    title: String,
    onSaveToFile: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
    appLanguage: String = "de"
) {
    val strings = remember(appLanguage) { AppStrings.get(appLanguage) }
    val palette = rememberNotebookDialogPalette()

    // Dynamic clean localized title
    val displayTitle = when {
        title.contains("Alle", ignoreCase = true) || title.contains("All", ignoreCase = true) || title.contains("جميع", ignoreCase = true) ->
            strings.exportAllCombinedTitle
        title.contains("Ausgewählte", ignoreCase = true) || title.contains("Selected", ignoreCase = true) || title.contains("المحددة", ignoreCase = true) ->
            strings.exportSelectedTitle
        title.contains("Notizbuch exportieren", ignoreCase = true) || title.contains("Export Notebook", ignoreCase = true) || title.contains("تصدير دفتر", ignoreCase = true) -> {
            val nbName = title.substringAfter(":", "").trim().ifBlank { fileName.removeSuffix(".json") }
            "${strings.exportNotebookJsonAction}: $nbName"
        }
        else -> title.ifBlank { strings.jsonExportDialogTitle }
    }

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        AlertDialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .testTag("json_export_action_dialog"),
            shape = ControlMetrics.panel,
            containerColor = palette.dialogSurface,
            title = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(ControlMetrics.panel)
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = displayTitle,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // File summary card
                    Surface(
                        shape = ControlMetrics.panel,
                        color = palette.cardSurface,
                        border = BorderStroke(1.dp, palette.cardBorder),
                        modifier = Modifier.fillMaxWidth()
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
                                    .size(38.dp)
                                    .clip(ControlMetrics.shape)
                                    .background(palette.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = fileName,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "JSON • UTF-8",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.primary
                                )
                            }
                        }
                    }

                    // Guidance text
                    Text(
                        text = strings.exportActionDialogMessage,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = palette.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdaptiveDialogActionBar(
                        actions = listOf(
                            DialogActionItem(
                                label = strings.share,
                                onClick = onShare,
                                style = DialogActionStyle.OUTLINED,
                                icon = Icons.Default.Share,
                                contentColor = palette.onSurface,
                                borderColor = palette.cardBorder,
                                iconTint = palette.onSurface
                            ),
                            DialogActionItem(
                                label = strings.confirm,
                                onClick = onSaveToFile,
                                style = DialogActionStyle.PRIMARY,
                                icon = Icons.Default.Save,
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary,
                                iconTint = palette.onPrimary
                            )
                        )
                    )

                    AdaptiveDialogActionBar(
                        actions = listOf(
                            DialogActionItem(
                                label = strings.cancel,
                                onClick = onDismiss,
                                style = DialogActionStyle.OUTLINED,
                                contentColor = palette.onSurface,
                                borderColor = palette.cardBorder
                            )
                        )
                    )
                }
            },
            dismissButton = null
        )
    }
}

/**
 * Dialog for selecting specific saved notebooks to export separately (Mode 2: one standalone JSON file per selected notebook).
 */
@Composable
fun SelectNotebooksExportDialog(
    notebooks: List<Notebook>,
    onDismiss: () -> Unit,
    onExportSeparate: (selectedIds: List<String>) -> Unit,
    appLanguage: String = "de"
) {
    var selectedIds by remember { mutableStateOf(notebooks.map { it.id }.toSet()) }
    val strings = remember(appLanguage) { AppStrings.get(appLanguage) }
    val palette = rememberNotebookDialogPalette()

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        AlertDialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Checklist,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = strings.selectedNotebooksDialogTitle,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val areAllSelected = selectedIds.size == notebooks.size && notebooks.isNotEmpty()
                        OutlinedButton(
                            onClick = {
                                selectedIds = if (areAllSelected) emptySet() else notebooks.map { it.id }.toSet()
                            },
                            shape = ControlMetrics.shape,
                            border = BorderStroke(1.dp, palette.cardBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.onSurface),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            DialogSingleLineButtonText(
                                text = strings.selectAll,
                                color = palette.onSurface
                            )
                        }
                    }

                    // List of notebooks with checkboxes inside bordered container
                    Surface(
                        shape = ControlMetrics.shape,
                        color = palette.sectionSurface,
                        border = BorderStroke(1.dp, palette.sectionBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(notebooks, key = { it.id }) { nb ->
                                val isChecked = selectedIds.contains(nb.id)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ControlMetrics.shape)
                                        .background(if (isChecked) palette.primaryContainer.copy(alpha = 0.35f) else Color.Transparent)
                                        .border(
                                            width = if (isChecked) 1.5.dp else 1.dp,
                                            color = if (isChecked) palette.primary else Color.Transparent,
                                            shape = ControlMetrics.shape
                                        )
                                        .clickable {
                                            selectedIds = if (isChecked) {
                                                selectedIds - nb.id
                                            } else {
                                                selectedIds + nb.id
                                            }
                                        }
                                        .padding(vertical = 6.dp, horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            selectedIds = if (checked) {
                                                selectedIds + nb.id
                                            } else {
                                                selectedIds - nb.id
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = palette.primary),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = nb.name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = palette.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = strings.wordsCount(nb.wordCount),
                                            fontSize = 10.5.sp,
                                            color = palette.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Mode 2 exports strictly one standalone JSON file per selected notebook
                    Surface(
                        shape = ControlMetrics.shape,
                        color = palette.primaryContainer.copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = strings.exportFormatSeparate,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.onSurface
                            )
                            Text(
                                text = strings.exportFormatSeparateSubtitle,
                                fontSize = 10.sp,
                                color = palette.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                UnifiedTwoButtonBar(
                    cancelLabel = strings.cancel,
                    confirmLabel = strings.confirm,
                    onCancel = onDismiss,
                    onConfirm = {
                        onExportSeparate(selectedIds.toList())
                    },
                    palette = palette,
                    confirmEnabled = selectedIds.isNotEmpty()
                )
            },
            containerColor = palette.dialogSurface,
            shape = ControlMetrics.panel
        )
    }
}

/**
 * Dialog when importing a single notebook from JSON.
 */
@Composable
fun ImportSingleChoiceDialog(
    detectedName: String,
    wordCount: Int,
    onMergeIntoActive: () -> Unit,
    onCreateAsNew: (name: String) -> Unit,
    onDismiss: () -> Unit,
    appLanguage: String = "de"
) {
    var notebookName by remember { mutableStateOf(detectedName) }
    val strings = remember(appLanguage) { AppStrings.get(appLanguage) }
    val palette = rememberNotebookDialogPalette()

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        AlertDialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .testTag("import_single_choice_dialog"),
            icon = {
                Icon(
                    imageVector = Icons.Default.FileDownload,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = strings.importSingleTitle,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.importSingleMessage(wordCount),
                        fontSize = 14.sp,
                        color = palette.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )

                    OutlinedTextField(
                        value = notebookName,
                        onValueChange = { notebookName = it },
                        label = {
                            Text(
                                text = strings.nameForNewNotebookLabel,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        textStyle = LocalTextStyle.current.copy(
                            fontSize = 16.sp,
                            letterSpacing = 0.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        singleLine = true,
                        maxLines = 1,
                        shape = ControlMetrics.shape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primary,
                            unfocusedBorderColor = palette.cardBorder,
                            focusedTextColor = palette.onSurface,
                            unfocusedTextColor = palette.onSurface,
                            focusedLabelColor = palette.primary,
                            cursorColor = palette.primary,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        )
                    )
                }
            },
            confirmButton = {
                AdaptiveDialogActionBar(
                    actions = listOf(
                        DialogActionItem(
                            label = strings.importAsNewNotebookButton,
                            onClick = { onCreateAsNew(notebookName.trim().ifBlank { detectedName }) },
                            style = DialogActionStyle.OUTLINED,
                            contentColor = palette.onSurface,
                            borderColor = palette.cardBorder
                        ),
                        DialogActionItem(
                            label = strings.mergeIntoActiveNotebookButton,
                            onClick = onMergeIntoActive,
                            style = DialogActionStyle.OUTLINED,
                            contentColor = palette.onSurface,
                            borderColor = palette.cardBorder
                        ),
                        DialogActionItem(
                            label = strings.cancel,
                            onClick = onDismiss,
                            style = DialogActionStyle.OUTLINED,
                            contentColor = palette.onSurface,
                            borderColor = palette.cardBorder
                        )
                    )
                )
            },
            containerColor = palette.dialogSurface,
            shape = ControlMetrics.panel
        )
    }
}

/**
 * Dialog when importing multiple notebooks from a combined JSON.
 */
@Composable
fun ImportMultiChoiceDialog(
    notebookNames: List<String>,
    totalWordCount: Int,
    fallbackName: String,
    onImportAllSeparate: () -> Unit,
    onImportAsSingle: (name: String) -> Unit,
    onDismiss: () -> Unit,
    appLanguage: String = "de"
) {
    var singleNotebookName by remember { mutableStateOf(fallbackName) }
    val strings = remember(appLanguage) { AppStrings.get(appLanguage) }
    val palette = rememberNotebookDialogPalette()

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        AlertDialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .testTag("import_multi_choice_dialog"),
            icon = {
                Icon(
                    imageVector = Icons.Default.FolderZip,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = strings.importMultiTitle,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AutoSizingText(
                        text = strings.importMultiMessage(notebookNames.size, totalWordCount, notebookNames.take(4)),
                        maxFontSize = 13.sp,
                        minFontSize = 10.5.sp,
                        color = palette.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = singleNotebookName,
                        onValueChange = { singleNotebookName = it },
                        label = {
                            Text(
                                text = strings.nameIfSingleCombinedLabel,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        textStyle = LocalTextStyle.current.copy(
                            fontSize = 16.sp,
                            letterSpacing = 0.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        singleLine = true,
                        maxLines = 1,
                        shape = ControlMetrics.shape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primary,
                            unfocusedBorderColor = palette.cardBorder,
                            focusedTextColor = palette.onSurface,
                            unfocusedTextColor = palette.onSurface,
                            focusedLabelColor = palette.primary,
                            cursorColor = palette.primary,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        )
                    )
                }
            },
            confirmButton = {
                AdaptiveDialogActionBar(
                    actions = listOf(
                        DialogActionItem(
                            label = strings.importAllSeparateButton(notebookNames.size),
                            onClick = onImportAllSeparate,
                            style = DialogActionStyle.OUTLINED,
                            contentColor = palette.onSurface,
                            borderColor = palette.cardBorder
                        ),
                        DialogActionItem(
                            label = strings.importAsOneCombinedButton,
                            onClick = { onImportAsSingle(singleNotebookName.trim().ifBlank { fallbackName }) },
                            style = DialogActionStyle.OUTLINED,
                            contentColor = palette.onSurface,
                            borderColor = palette.cardBorder
                        ),
                        DialogActionItem(
                            label = strings.cancel,
                            onClick = onDismiss,
                            style = DialogActionStyle.OUTLINED,
                            contentColor = palette.onSurface,
                            borderColor = palette.cardBorder
                        )
                    )
                )
            },
            containerColor = palette.dialogSurface,
            shape = ControlMetrics.panel
        )
    }
}

/**
 * Prompts user to name their first notebook when a search result is obtained
 * while in the empty Deklo UI placeholder state.
 */
@Composable
fun FirstSearchNameNotebookDialog(
    onDismiss: () -> Unit,
    onSave: (name: String) -> Unit,
    appLanguage: String = "de",
    errorMessage: String? = null,
    isSaving: Boolean = false
) {
    var notebookName by remember { mutableStateOf("") }
    val strings = remember(appLanguage) { AppStrings.get(appLanguage) }
    val palette = rememberNotebookDialogPalette()

    val titleText = when (strings.language) {
        com.example.ui.i18n.AppLanguage.DE -> "Notizbuch benennen"
        com.example.ui.i18n.AppLanguage.EN -> "Name Notebook"
        com.example.ui.i18n.AppLanguage.AR -> "تسمية دفتر الملاحظات"
    }
    val promptText = when (strings.language) {
        com.example.ui.i18n.AppLanguage.DE -> "Geben Sie einen Namen für Ihr erstes Notizbuch ein, um diesen Suchbegriff zu speichern:"
        com.example.ui.i18n.AppLanguage.EN -> "Enter a name for your first notebook to save this search result:"
        com.example.ui.i18n.AppLanguage.AR -> "أدخل اسماً لدفتر ملاحظاتك الأول لحفظ نتيجة البحث هذه:"
    }

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        AlertDialog(
            onDismissRequest = { if (!isSaving) onDismiss() },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MenuBook,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = titleText,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = promptText,
                        fontSize = 13.sp,
                        color = palette.onSurfaceVariant
                    )
                    OutlinedTextField(
                        shape = ControlMetrics.shape,
                        value = notebookName,
                        onValueChange = { notebookName = it },
                        enabled = !isSaving,
                        label = { Text(strings.notebookNameFieldLabel) },
                        isError = errorMessage != null,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("first_search_notebook_name_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primary,
                            unfocusedBorderColor = palette.cardBorder,
                            focusedLabelColor = palette.primary,
                            cursorColor = palette.primary
                        )
                    )
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                UnifiedTwoButtonBar(
                    cancelLabel = strings.cancel,
                    confirmLabel = strings.save,
                    onCancel = { if (!isSaving) onDismiss() },
                    onConfirm = {
                        val trimmed = notebookName.trim()
                        if (trimmed.isNotBlank() && !isSaving) {
                            onSave(trimmed)
                        }
                    },
                    palette = palette,
                    confirmEnabled = notebookName.trim().isNotBlank() && !isSaving
                )
            },
            containerColor = palette.dialogSurface,
            shape = ControlMetrics.panel
        )
    }
}

/**
 * Explains and requests storage deletion permission when attempting to delete a notebook.
 */
@Composable
fun DeletionPermissionDialog(
    notebookName: String,
    permissionState: com.example.data.notebook.DeletionPermissionState,
    onConfirmAppOwned: () -> Unit,
    onRequestExternalSaf: () -> Unit,
    onDismiss: () -> Unit,
    appLanguage: String = "de"
) {
    val strings = remember(appLanguage) { AppStrings.get(appLanguage) }
    val palette = rememberNotebookDialogPalette()

    val isAppOwned = permissionState.storageType == com.example.data.notebook.PrimaryStorageType.APP_OWNED
    val titleText = when (strings.language) {
        com.example.ui.i18n.AppLanguage.DE -> "Speicher-Löschberechtigung erforderlich"
        com.example.ui.i18n.AppLanguage.EN -> "Storage Deletion Permission Required"
        com.example.ui.i18n.AppLanguage.AR -> "إذن حذف التخزين مطلوب"
    }
    val messageText = when (strings.language) {
        com.example.ui.i18n.AppLanguage.DE -> if (isAppOwned) {
            "Das Löschen des Notizbuchs '$notebookName' erfordert Ihre ausdrückliche Bestätigung für den primären App-Speicherort (${permissionState.primaryDisplayPath})."
        } else {
            "Der aktive Primärordner liegt in einem externen Speicherverzeichnis (${permissionState.primaryDisplayPath}). Bitte wählen Sie diesen Ordner aus, um die Löschberechtigung zu bestätigen."
        }
        com.example.ui.i18n.AppLanguage.EN -> if (isAppOwned) {
            "Deleting notebook '$notebookName' requires your explicit confirmation for the app primary storage (${permissionState.primaryDisplayPath})."
        } else {
            "The active primary folder is in an external storage location (${permissionState.primaryDisplayPath}). Please select this folder to confirm deletion permission."
        }
        com.example.ui.i18n.AppLanguage.AR -> if (isAppOwned) {
            "يتطلب حذف دفتر الملاحظات '$notebookName' تأكيدك الصريح لموقع التخزين الأساسي (${permissionState.primaryDisplayPath})."
        } else {
            "يقع المجلد الأساسي النشط في موقع تخزين خارجي (${permissionState.primaryDisplayPath}). يرجى تحديد هذا المجلد لتأكيد إذن الحذف."
        }
    }
    val actionButtonText = when (strings.language) {
        com.example.ui.i18n.AppLanguage.DE -> if (isAppOwned) "Berechtigung erteilen" else "Ordner auswählen"
        com.example.ui.i18n.AppLanguage.EN -> if (isAppOwned) "Grant Permission" else "Select Folder"
        com.example.ui.i18n.AppLanguage.AR -> if (isAppOwned) "منح الإذن" else "تحديد المجلد"
    }

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        AlertDialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderSpecial,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = titleText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = messageText,
                        fontSize = 13.sp,
                        color = palette.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                UnifiedTwoButtonBar(
                    cancelLabel = strings.cancel,
                    confirmLabel = actionButtonText,
                    onCancel = onDismiss,
                    onConfirm = {
                        if (isAppOwned) {
                            onConfirmAppOwned()
                        } else {
                            onRequestExternalSaf()
                        }
                    },
                    palette = palette
                )
            },
            containerColor = palette.dialogSurface,
            shape = ControlMetrics.panel
        )
    }
}

