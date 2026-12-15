package com.beautifuljsonsorter.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.beautifuljsonsorter.data.model.AppSettings
import com.beautifuljsonsorter.data.model.CardRoleConfig
import com.beautifuljsonsorter.data.model.DatasetSummary
import com.beautifuljsonsorter.data.model.FieldFilter
import com.beautifuljsonsorter.data.model.JsonRecord
import com.beautifuljsonsorter.data.model.ParsedDataset
import com.beautifuljsonsorter.data.model.PrivateImageServerConfig
import com.beautifuljsonsorter.data.model.QuerySpec
import com.beautifuljsonsorter.data.model.RecordGroup
import com.beautifuljsonsorter.data.model.SortDirection
import com.beautifuljsonsorter.data.model.ViewLayoutMode
import com.beautifuljsonsorter.domain.export.ExportFormat
import com.beautifuljsonsorter.domain.image.ImageUrlResolver
import com.beautifuljsonsorter.domain.json.JsonValueUtils
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asDisplayString
import com.beautifuljsonsorter.domain.sort.DatasetAnalytics
import com.beautifuljsonsorter.domain.sort.DatasetInsights
import com.beautifuljsonsorter.domain.sort.IdentityHistory
import com.beautifuljsonsorter.domain.sort.ProcessedRecords
import com.beautifuljsonsorter.ui.SampleDatasetType
import com.beautifuljsonsorter.ui.components.DatasetSwitcherSheet
import com.beautifuljsonsorter.ui.components.ExportBottomSheet
import com.beautifuljsonsorter.ui.components.FieldMapperSheet
import com.beautifuljsonsorter.ui.components.FilterBottomSheet
import com.beautifuljsonsorter.ui.components.GroupBottomSheet
import com.beautifuljsonsorter.ui.components.IdentityHistorySheet
import com.beautifuljsonsorter.ui.components.InsightsBottomSheet
import com.beautifuljsonsorter.ui.components.RecordAvatar
import com.beautifuljsonsorter.ui.components.RecordDetailSheet
import com.beautifuljsonsorter.ui.components.ScrollChromeState
import com.beautifuljsonsorter.ui.components.SortBottomSheet
import com.beautifuljsonsorter.ui.components.ZoomableImageDialog
import com.beautifuljsonsorter.ui.components.formatDatasetTitle
import com.beautifuljsonsorter.ui.components.layoutTranslationY
import com.beautifuljsonsorter.ui.theme.TabularNumberStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

private data class ZoomImageState(
    val url: String,
    val cacheKey: String?,
    val title: String,
    val subtitle: String?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    dataset: ParsedDataset?,
    allSummaries: List<DatasetSummary>,
    openDatasetSummaries: List<DatasetSummary>,
    processed: ProcessedRecords,
    datasetInsights: DatasetInsights?,
    filteredInsights: DatasetInsights?,
    cardRoles: CardRoleConfig,
    querySpec: QuerySpec,
    settings: AppSettings,
    isLoading: Boolean,
    dismissedServerBanner: Boolean,
    scrollChromeState: ScrollChromeState,
    listBottomClearance: Dp,
    onUploadFile: () -> Unit,
    onOpenPasteDialog: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onImportSample: (SampleDatasetType) -> Unit,
    onSelectWorkspaceDataset: (DatasetSummary) -> Unit,
    onApplyOpenDatasets: (List<String>) -> Unit,
    onCloseWorkspaceDataset: (String) -> Unit,
    onOpenCombine: (firstId: String?, secondId: String?) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissServerBanner: () -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleHideEmpty: () -> Unit,
    onToggleOnlyWithImages: () -> Unit,
    onApplySort: (List<com.beautifuljsonsorter.data.model.SortRule>, Boolean) -> Unit,
    onReplaceFieldFilters: (List<FieldFilter>) -> Unit,
    onToggleBreakdownFilter: (fieldPath: String, value: String) -> Unit,
    onFilterToIdentity: (fieldPath: String, value: String) -> Unit,
    onRemoveFilter: (String) -> Unit,
    onClearFilters: () -> Unit,
    onSetGroupBy: (String?) -> Unit,
    onUpdateRoles: (CardRoleConfig) -> Unit,
    onResetRoles: () -> Unit,
    onChangeLayoutMode: (ViewLayoutMode) -> Unit,
    onRequestExport: (ExportFormat) -> Unit,
    onNotify: (String) -> Unit
) {
    var showSortSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showGroupSheet by remember { mutableStateOf(false) }
    var showInsightsSheet by remember { mutableStateOf(false) }
    var showFieldMapperSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showDatasetSwitcherSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var isSearchFocused by remember { mutableStateOf(false) }
    var selectedRecord by remember { mutableStateOf<JsonRecord?>(null) }
    var activeIdentityHistory by remember { mutableStateOf<IdentityHistory?>(null) }
    var zoomState by remember { mutableStateOf<ZoomImageState?>(null) }

    val collapsedGroups = remember(dataset?.id, querySpec.groupByField) {
        mutableStateMapOf<String, Boolean>()
    }
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val density = LocalDensity.current

    val isGalleryMode = settings.viewLayoutMode == ViewLayoutMode.GALLERY
    val isModalOrMenuOpen = showOverflowMenu ||
        showSortSheet ||
        showFilterSheet ||
        showGroupSheet ||
        showFieldMapperSheet ||
        showExportSheet ||
        showInsightsSheet ||
        showDatasetSwitcherSheet ||
        selectedRecord != null ||
        activeIdentityHistory != null

    LaunchedEffect(dataset?.id, isGalleryMode) {
        scrollChromeState.canScrollBackwardProvider = {
            if (dataset == null) false
            else if (isGalleryMode) gridState.canScrollBackward
            else listState.canScrollBackward
        }
        if (dataset == null) {
            scrollChromeState.showImmediately()
            return@LaunchedEffect
        }
        scrollChromeState.animateToOpen()
        snapshotFlow {
            if (isGalleryMode) gridState.canScrollBackward else listState.canScrollBackward
        }
            .distinctUntilChanged()
            .collect { canGoBack ->
                if (!canGoBack) {
                    scrollChromeState.animateToOpen()
                }
            }
    }

    LaunchedEffect(isSearchFocused, isModalOrMenuOpen) {
        if (isSearchFocused || isModalOrMenuOpen) {
            scrollChromeState.animateToOpen()
        }
    }

    LaunchedEffect(
        dataset?.id,
        querySpec.searchQuery,
        querySpec.fieldFilters,
        querySpec.sortRules,
        querySpec.groupByField,
        querySpec.hideEmptyRecords,
        querySpec.onlyWithImages
    ) {
        scrollChromeState.animateToOpen()
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            listState.scrollToItem(0)
        }
        if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) {
            gridState.scrollToItem(0)
        }
    }

    if (dataset == null) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("JSON Sorter", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "Import, filter, sort & visualize JSON",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isLoading) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                    )
                }
                EmptyExploreOnboarding(
                    bottomClearance = listBottomClearance,
                    onUploadFile = onUploadFile,
                    onOpenPasteDialog = onOpenPasteDialog,
                    onOpenUrlDialog = onOpenUrlDialog,
                    onImportSample = onImportSample,
                    onOpenSettings = onOpenSettings
                )
            }
        }
    } else {
        var headerHeightPx by remember { mutableIntStateOf(0) }
        val headerHeightDp = with(density) { headerHeightPx.toDp() }
        val showPrivateServerCta = !settings.imageServer.imagesEnabled &&
            !dismissedServerBanner &&
            (cardRoles.imageField != null || dataset.records.any { it.recordKey != null })
        val activeInsights = if (querySpec.searchQuery.isNotBlank() || querySpec.fieldFilters.isNotEmpty()) {
            filteredInsights ?: datasetInsights
        } else {
            datasetInsights
        }
        val fabHideOffsetPx = with(density) { (listBottomClearance + 96.dp).toPx() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .clipToBounds()
        ) {
            // Scrollable record content fills the full viewport; top/bottom padding stay stable while chrome slides!
            if (processed.visibleRecords.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = headerHeightDp, bottom = listBottomClearance)
                ) {
                    EmptyFilterState(
                        hasActiveFilters = querySpec.searchQuery.isNotBlank() ||
                            querySpec.fieldFilters.isNotEmpty() ||
                            querySpec.onlyWithImages ||
                            querySpec.hideEmptyRecords,
                        onClearFilters = onClearFilters,
                        onShowEmpty = onToggleHideEmpty
                    )
                }
            } else if (settings.viewLayoutMode == ViewLayoutMode.GALLERY && processed.groups.isEmpty()) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = headerHeightDp + 6.dp,
                        bottom = listBottomClearance + 88.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (showPrivateServerCta) {
                        item(
                            key = "private_server_banner",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            PrivateServerPromptBanner(
                                onConfigure = onOpenSettings,
                                onDismiss = onDismissServerBanner
                            )
                        }
                    }
                    items(
                        items = processed.visibleRecords,
                        key = { it.internalId }
                    ) { record ->
                        GalleryRecordCard(
                            record = record,
                            roles = cardRoles,
                            imageConfig = settings.imageServer,
                            onClick = { selectedRecord = record },
                            onImageClick = { url, cacheKey, title, sub ->
                                zoomState = ZoomImageState(url, cacheKey, title, sub)
                            },
                            onBlockedClick = onOpenSettings
                        )
                    }
                }
            } else if (settings.viewLayoutMode == ViewLayoutMode.GALLERY && processed.groups.isNotEmpty()) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = headerHeightDp + 6.dp,
                        bottom = listBottomClearance + 88.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (showPrivateServerCta) {
                        item(
                            key = "private_server_banner",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            PrivateServerPromptBanner(
                                onConfigure = onOpenSettings,
                                onDismiss = onDismissServerBanner
                            )
                        }
                    }
                    processed.groups.forEach { group ->
                        val isCollapsed = collapsedGroups[group.groupKey] == true
                        item(
                            key = "grp_${group.groupKey}",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            GroupHeaderCard(
                                group = group,
                                isCollapsed = isCollapsed,
                                onToggle = { collapsedGroups[group.groupKey] = !isCollapsed }
                            )
                        }
                        if (!isCollapsed) {
                            items(
                                items = group.records,
                                key = { "${group.groupKey}_${it.internalId}" }
                            ) { record ->
                                GalleryRecordCard(
                                    record = record,
                                    roles = cardRoles,
                                    imageConfig = settings.imageServer,
                                    onClick = { selectedRecord = record },
                                    onImageClick = { url, cacheKey, title, sub ->
                                        zoomState = ZoomImageState(url, cacheKey, title, sub)
                                    },
                                    onBlockedClick = onOpenSettings
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = headerHeightDp + 6.dp,
                        bottom = listBottomClearance + 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(
                        if (settings.viewLayoutMode == ViewLayoutMode.COMPACT) 6.dp else 10.dp
                    ),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (showPrivateServerCta) {
                        item(key = "private_server_banner") {
                            PrivateServerPromptBanner(
                                onConfigure = onOpenSettings,
                                onDismiss = onDismissServerBanner
                            )
                        }
                    }
                    if (processed.groups.isEmpty()) {
                        items(
                            items = processed.visibleRecords,
                            key = { it.internalId }
                        ) { record ->
                            RecordItemCard(
                                record = record,
                                roles = cardRoles,
                                imageConfig = settings.imageServer,
                                compact = settings.viewLayoutMode == ViewLayoutMode.COMPACT,
                                onClick = { selectedRecord = record },
                                onImageClick = { url, cacheKey, title, sub ->
                                    zoomState = ZoomImageState(url, cacheKey, title, sub)
                                },
                                onBlockedClick = onOpenSettings
                            )
                        }
                    } else {
                        processed.groups.forEach { group ->
                            val isCollapsed = collapsedGroups[group.groupKey] == true
                            item(key = "grp_${group.groupKey}") {
                                GroupHeaderCard(
                                    group = group,
                                    isCollapsed = isCollapsed,
                                    onToggle = { collapsedGroups[group.groupKey] = !isCollapsed }
                                )
                            }
                            if (!isCollapsed) {
                                items(
                                    items = group.records,
                                    key = { "${group.groupKey}_${it.internalId}" }
                                ) { record ->
                                    RecordItemCard(
                                        record = record,
                                        roles = cardRoles,
                                        imageConfig = settings.imageServer,
                                        compact = settings.viewLayoutMode == ViewLayoutMode.COMPACT,
                                        onClick = { selectedRecord = record },
                                        onImageClick = { url, cacheKey, title, sub ->
                                            zoomState = ZoomImageState(url, cacheKey, title, sub)
                                        },
                                        onBlockedClick = onOpenSettings
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Dynamic collapsible TopBar + Dataset tabs + Search + Breadcrumbs header overlay
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .zIndex(2f)
                    .onSizeChanged {
                        if (it.height > 0) {
                            headerHeightPx = it.height
                            scrollChromeState.updateTopHeight(it.height)
                        }
                    }
                    .layoutTranslationY { scrollChromeState.topOffsetPx.roundToInt() }
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TopAppBar(
                        windowInsets = WindowInsets.statusBars,
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = Color.Transparent
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { showDatasetSwitcherSheet = true }
                            ) {
                                Column(modifier = Modifier.weight(1f, fill = false)) {
                                    Text(
                                        text = formatDatasetTitle(dataset.fileName),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (openDatasetSummaries.size > 1) {
                                            "${processed.visibleRecords.size}/${processed.totalCount} active · ${openDatasetSummaries.size} tabs"
                                        } else {
                                            "${dataset.fileName} · ${processed.visibleRecords.size}/${processed.totalCount} active"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (allSummaries.isNotEmpty()) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = "Choose datasets",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(onClick = { showInsightsSheet = true }) {
                                Icon(Icons.Rounded.Analytics, contentDescription = "Insights")
                            }
                            IconButton(onClick = {
                                val next = when (settings.viewLayoutMode) {
                                    ViewLayoutMode.CARDS -> ViewLayoutMode.COMPACT
                                    ViewLayoutMode.COMPACT -> ViewLayoutMode.GALLERY
                                    ViewLayoutMode.GALLERY -> ViewLayoutMode.CARDS
                                }
                                onChangeLayoutMode(next)
                            }) {
                                Icon(
                                    imageVector = when (settings.viewLayoutMode) {
                                        ViewLayoutMode.CARDS -> Icons.Rounded.ViewAgenda
                                        ViewLayoutMode.COMPACT -> Icons.Rounded.ViewHeadline
                                        ViewLayoutMode.GALLERY -> Icons.Rounded.GridView
                                    },
                                    contentDescription = "Switch layout"
                                )
                            }
                            Box {
                                IconButton(onClick = { showOverflowMenu = true }) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Choose Datasets") },
                                        leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showDatasetSwitcherSheet = true
                                        }
                                    )
                                    if (allSummaries.size >= 2) {
                                        val secondId = openDatasetSummaries.firstOrNull { it.id != dataset.id }?.id
                                            ?: allSummaries.firstOrNull { it.id != dataset.id }?.id
                                        DropdownMenuItem(
                                            text = { Text("Combine Datasets by Key") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MergeType, contentDescription = null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                onOpenCombine(dataset.id, secondId)
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Customize Card Fields") },
                                        leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showFieldMapperSheet = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Export Sorted Data") },
                                        leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showExportSheet = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Manage Library") },
                                        leadingIcon = { Icon(Icons.Rounded.Layers, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onOpenLibrary()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Theme Colors & Images") },
                                        leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onOpenSettings()
                                        }
                                    )
                                }
                            }
                        }
                    )

                    if (openDatasetSummaries.size > 1) {
                        WorkspaceDatasetTabsRow(
                            openDatasetSummaries = openDatasetSummaries,
                            activeDatasetId = dataset.id,
                            onSelectDataset = onSelectWorkspaceDataset,
                            onCloseTab = onCloseWorkspaceDataset,
                            onChooseMore = { showDatasetSwitcherSheet = true }
                        )
                    }

                    DockedSearchField(
                        query = querySpec.searchQuery,
                        onQueryChange = onSearchChange,
                        onFocusChanged = { isSearchFocused = it },
                        placeholder = "Search ${dataset.records.size} records across all fields...",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )

                    ControlChipRow(
                        querySpec = querySpec,
                        emptyCount = processed.emptySkeletonCount,
                        hasImageField = cardRoles.imageField != null || settings.imageServer.imagesEnabled,
                        onSortClick = { showSortSheet = true },
                        onFilterClick = { showFilterSheet = true },
                        onGroupClick = { showGroupSheet = true },
                        onToggleHideEmpty = onToggleHideEmpty,
                        onToggleOnlyWithImages = onToggleOnlyWithImages
                    )

                    if (querySpec.fieldFilters.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = querySpec.fieldFilters,
                                key = { it.fieldPath }
                            ) { filter ->
                                InputChip(
                                    selected = true,
                                    onClick = { showFilterSheet = true },
                                    label = { Text(filter.shortDescription()) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove filter",
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable { onRemoveFilter(filter.fieldPath) }
                                        )
                                    }
                                )
                            }
                        }
                    }

                    activeInsights?.let { summary ->
                        ConsolidatedSummaryStrip(
                            insights = summary,
                            onClick = { showInsightsSheet = true },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }

                    if (isLoading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        Spacer(Modifier.height(2.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    }
                }
            }

            // Status bar legibility scrim while top header slides away (draw-phase alpha only)
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .align(Alignment.TopCenter)
                    .zIndex(1f)
                    .graphicsLayer {
                        alpha = (scrollChromeState.topCollapseFraction * 1.6f).coerceIn(0f, 0.92f)
                    }
                    .background(MaterialTheme.colorScheme.surface)
            )

            ExtendedFloatingActionButton(
                onClick = onUploadFile,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Upload JSON") },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .zIndex(2f)
                    .padding(end = 16.dp, bottom = listBottomClearance + 16.dp)
                    .layoutTranslationY { (scrollChromeState.bottomFraction * fabHideOffsetPx).roundToInt() }
            )
        }
    }

    if (showDatasetSwitcherSheet && dataset != null) {
        DatasetSwitcherSheet(
            allSummaries = allSummaries,
            openDatasetIds = openDatasetSummaries.map { it.id },
            activeDatasetId = dataset.id,
            onSwitchActive = onSelectWorkspaceDataset,
            onApplyOpenSelection = onApplyOpenDatasets,
            onUploadMoreFiles = onUploadFile,
            onOpenCombine = {
                val secondId = openDatasetSummaries.firstOrNull { it.id != dataset.id }?.id
                    ?: allSummaries.firstOrNull { it.id != dataset.id }?.id
                onOpenCombine(dataset.id, secondId)
            },
            onManageInLibrary = onOpenLibrary,
            onDismiss = { showDatasetSwitcherSheet = false }
        )
    }

    if (dataset != null && showSortSheet) {
        SortBottomSheet(
            fields = dataset.fields,
            currentRules = querySpec.sortRules,
            currentNullsFirst = querySpec.nullsFirst,
            onApply = onApplySort,
            onDismiss = { showSortSheet = false }
        )
    }

    if (dataset != null && showFilterSheet) {
        FilterBottomSheet(
            fields = dataset.fields,
            records = dataset.records,
            currentQuery = querySpec,
            imageField = cardRoles.imageField,
            highlightField = cardRoles.highlightField,
            titleField = cardRoles.titleField,
            autoClubObvious = settings.autoClubObvious,
            customClubRules = settings.customClubRules,
            onApplyFilters = onReplaceFieldFilters,
            onDismiss = { showFilterSheet = false }
        )
    }

    if (dataset != null && showGroupSheet) {
        GroupBottomSheet(
            fields = dataset.fields,
            currentGroupField = querySpec.groupByField,
            onSelectGroupField = onSetGroupBy,
            onDismiss = { showGroupSheet = false }
        )
    }

    if (dataset != null && showFieldMapperSheet) {
        FieldMapperSheet(
            fields = dataset.fields,
            currentRoles = cardRoles,
            onApply = onUpdateRoles,
            onResetToAuto = onResetRoles,
            onDismiss = { showFieldMapperSheet = false }
        )
    }

    if (dataset != null && showExportSheet) {
        ExportBottomSheet(
            visibleRecordCount = processed.visibleRecords.size,
            onSelectFormat = onRequestExport,
            onDismiss = { showExportSheet = false }
        )
    }

    if (dataset != null && showInsightsSheet && datasetInsights != null) {
        InsightsBottomSheet(
            fullInsights = datasetInsights,
            filteredInsights = filteredInsights,
            activeFilters = querySpec.fieldFilters,
            hasActiveFilterOrSearch = querySpec.searchQuery.isNotBlank() || querySpec.fieldFilters.isNotEmpty(),
            onToggleBreakdownValue = onToggleBreakdownFilter,
            onRemoveFilter = onRemoveFilter,
            onClearAllFilters = onClearFilters,
            onLookupIdentity = { fieldPath, value ->
                val history = DatasetAnalytics.buildIdentityHistory(
                    allRecords = dataset.records,
                    fields = dataset.fields,
                    roles = cardRoles,
                    identityValue = value,
                    explicitIdentityField = fieldPath
                )
                if (history != null) {
                    activeIdentityHistory = history
                    showInsightsSheet = false
                    true
                } else {
                    false
                }
            },
            onDismiss = { showInsightsSheet = false }
        )
    }

    activeIdentityHistory?.let { history ->
        IdentityHistorySheet(
            history = history,
            roles = cardRoles,
            imageConfig = settings.imageServer,
            onSelectRecord = { rec ->
                activeIdentityHistory = null
                selectedRecord = rec
            },
            onFilterExploreToIdentity = onFilterToIdentity,
            onOpenImageServerSettings = {
                activeIdentityHistory = null
                onOpenSettings()
            },
            onOpenZoomableImage = { url, cacheKey, title, sub ->
                zoomState = ZoomImageState(url, cacheKey, title, sub)
            },
            onCopyMessage = onNotify,
            onDismiss = { activeIdentityHistory = null }
        )
    }

    selectedRecord?.let { rec ->
        val identityHistory = remember(rec, dataset, cardRoles) {
            dataset?.let { ds ->
                val idField = datasetInsights?.identityFieldPath
                    ?: DatasetAnalytics.detectIdentityField(ds.fields, ds.records)
                val idVal = idField?.let { rec.flatValues[it].asDisplayString() }
                if (idField != null && !idVal.isNullOrBlank()) {
                    DatasetAnalytics.buildIdentityHistory(
                        allRecords = ds.records,
                        fields = ds.fields,
                        roles = cardRoles,
                        identityValue = idVal,
                        explicitIdentityField = idField
                    )
                } else {
                    null
                }
            }
        }
        val roommateMatch = remember(rec, dataset, cardRoles) {
            dataset?.let { ds ->
                DatasetAnalytics.findRoommates(
                    targetRecord = rec,
                    targetRoles = cardRoles,
                    activeRecords = ds.records,
                    activeFields = ds.fields
                )
            }
        }
        RecordDetailSheet(
            record = rec,
            roles = cardRoles,
            imageConfig = settings.imageServer,
            identityHistory = identityHistory,
            roommateMatch = roommateMatch,
            onSelectRoommate = { roomie -> selectedRecord = roomie.record },
            onOpenIdentityHistory = { hist ->
                selectedRecord = null
                activeIdentityHistory = hist
            },
            onFilterToIdentity = onFilterToIdentity,
            onOpenImageServerSettings = {
                selectedRecord = null
                onOpenSettings()
            },
            onOpenZoomableImage = { url, cacheKey, title, sub ->
                zoomState = ZoomImageState(url, cacheKey, title, sub)
            },
            onCopyMessage = onNotify,
            onDismiss = { selectedRecord = null }
        )
    }

    zoomState?.let { z ->
        ZoomableImageDialog(
            imageUrl = z.url,
            cacheKey = z.cacheKey,
            title = z.title,
            subtitle = z.subtitle,
            onDismiss = { zoomState = null }
        )
    }
}

@Composable
private fun WorkspaceDatasetTabsRow(
    openDatasetSummaries: List<DatasetSummary>,
    activeDatasetId: String,
    onSelectDataset: (DatasetSummary) -> Unit,
    onCloseTab: (String) -> Unit,
    onChooseMore: () -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(openDatasetSummaries, key = { it.id }) { summary ->
            val selected = summary.id == activeDatasetId
            InputChip(
                selected = selected,
                onClick = { onSelectDataset(summary) },
                label = {
                    Text(
                        text = "${formatDatasetTitle(summary.fileName)} (${summary.recordCount})",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                trailingIcon = {
                    if (openDatasetSummaries.size > 1) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove tab",
                            modifier = Modifier
                                .size(15.dp)
                                .clickable { onCloseTab(summary.id) }
                        )
                    }
                }
            )
        }
        item(key = "choose_more_tabs") {
            AssistChip(
                onClick = onChooseMore,
                leadingIcon = {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text("Datasets") }
            )
        }
    }
}

@Composable
private fun DockedSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .height(48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                focusRequester.requestFocus()
                keyboardController?.show()
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { onFocusChanged(it.isFocused) }
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ControlChipRow(
    querySpec: QuerySpec,
    emptyCount: Int,
    hasImageField: Boolean,
    onSortClick: () -> Unit,
    onFilterClick: () -> Unit,
    onGroupClick: () -> Unit,
    onToggleHideEmpty: () -> Unit,
    onToggleOnlyWithImages: () -> Unit
) {
    val primarySort = querySpec.sortRules.firstOrNull()
    val sortLabel = if (primarySort == null) {
        "Sort"
    } else {
        val arrow = if (primarySort.direction == SortDirection.ASCENDING) "↑" else "↓"
        val extra = if (querySpec.sortRules.size > 1) " +${querySpec.sortRules.size - 1}" else ""
        "${primarySort.fieldPath.substringAfterLast('.')} $arrow$extra"
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FilterChip(
                selected = querySpec.sortRules.isNotEmpty(),
                onClick = onSortClick,
                leadingIcon = {
                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                label = { Text(sortLabel) }
            )
        }
        item {
            val count = querySpec.fieldFilters.size
            FilterChip(
                selected = count > 0,
                onClick = onFilterClick,
                leadingIcon = {
                    Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                label = { Text(if (count > 0) "Filter ($count)" else "Filter") }
            )
        }
        item {
            val grp = querySpec.groupByField
            FilterChip(
                selected = grp != null,
                onClick = onGroupClick,
                leadingIcon = {
                    Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                label = { Text(grp?.let { "Group: ${it.substringAfterLast('.')}" } ?: "Group") }
            )
        }
        if (emptyCount > 0) {
            item {
                FilterChip(
                    selected = querySpec.hideEmptyRecords,
                    onClick = onToggleHideEmpty,
                    label = { Text("Hide Empty ($emptyCount)") }
                )
            }
        }
        if (hasImageField) {
            item {
                FilterChip(
                    selected = querySpec.onlyWithImages,
                    onClick = onToggleOnlyWithImages,
                    leadingIcon = {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    label = { Text("With Image") }
                )
            }
        }
    }
}

@Composable
private fun PrivateServerPromptBanner(
    onConfigure: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Image,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Private image loading is off",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = "Configure your server URL & auth in Settings to allow showing images.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                )
            }
            TextButton(onClick = onDismiss) {
                Text("Later")
            }
            FilledTonalButton(onClick = onConfigure) {
                Text("Setup")
            }
        }
    }
}

@Composable
private fun GroupHeaderCard(
    group: RecordGroup,
    isCollapsed: Boolean,
    onToggle: () -> Unit
) {
    val numberFmt = remember { NumberFormat.getNumberInstance(Locale.getDefault()) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = group.groupKey,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            group.numericSum?.let { sum ->
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = "${group.numericFieldLabel ?: "Total"}: ${numberFmt.format(sum)}",
                        style = TabularNumberStyle,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
            Badge(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Text(
                    text = group.records.size.toString(),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ConsolidatedSummaryStrip(
    insights: DatasetInsights,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val numberFmt = remember {
        NumberFormat.getNumberInstance(Locale.getDefault()).apply { maximumFractionDigits = 2 }
    }
    val summaryText = buildString {
        append("${numberFmt.format(insights.nonEmptyRecordCount)} rows")
        if (insights.uniqueIdentityCount != null && insights.identityFieldLabel != null) {
            append(" · ${numberFmt.format(insights.uniqueIdentityCount)} ${insights.identityFieldLabel}")
        }
        insights.numericTotal?.let { total ->
            append(" · Sum ${numberFmt.format(total)}")
        }
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Analytics,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = summaryText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Insights",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordItemCard(
    record: JsonRecord,
    roles: CardRoleConfig,
    imageConfig: PrivateImageServerConfig,
    compact: Boolean,
    onClick: () -> Unit,
    onImageClick: (url: String, cacheKey: String?, title: String, subtitle: String?) -> Unit,
    onBlockedClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val title = remember(record.internalId, roles.titleField) {
        roles.titleField?.let { record.flatValues[it].asDisplayString() }
            ?: record.recordKey
            ?: "Record #${record.originalIndex + 1}"
    }
    val subtitle = remember(record.internalId, roles.subtitleField) {
        roles.subtitleField?.let { record.flatValues[it].asDisplayString() }
    }
    val badge = remember(record.internalId, roles.badgeField) {
        roles.badgeField?.let { record.flatValues[it].asDisplayString() } ?: record.recordKey
    }
    val highlight = remember(record.internalId, roles.highlightField) {
        roles.highlightField?.let { record.flatValues[it].asDisplayString() }
    }
    val resolvedImage = remember(record.internalId, roles, imageConfig) {
        ImageUrlResolver.resolve(record, roles, imageConfig)
    }
    val previewValues = remember(record.internalId, roles.previewFields, compact, record.isEmptySkeleton) {
        if (!compact && roles.previewFields.isNotEmpty() && !record.isEmptySkeleton) {
            roles.previewFields.mapNotNull { path ->
                val v = record.flatValues[path].asDisplayString()
                if (v.isNullOrBlank()) null else JsonValueUtils.prettifyFieldName(path) to v
            }
        } else {
            emptyList()
        }
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(if (compact) 14.dp else 20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
        colors = CardDefaults.cardColors(
            containerColor = if (record.isEmptySkeleton) {
                MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 12.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RecordAvatar(
                    displayName = title,
                    resolvedTarget = resolvedImage,
                    size = if (compact) 44.dp else 58.dp,
                    shape = RoundedCornerShape(if (compact) 12.dp else 16.dp),
                    onImageClick = { url -> onImageClick(url, resolvedImage.cacheKey, title, subtitle) },
                    onBlockedClick = onBlockedClick
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        if (!highlight.isNullOrBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = highlight,
                                    style = TabularNumberStyle,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!badge.isNullOrBlank()) {
                            Text(
                                text = "#$badge",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (record.isEmptySkeleton) {
                            Text(
                                text = "· Empty / Null entry",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            }

            if (previewValues.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    previewValues.forEach { (label, value) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = "$label: $value",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryRecordCard(
    record: JsonRecord,
    roles: CardRoleConfig,
    imageConfig: PrivateImageServerConfig,
    onClick: () -> Unit,
    onImageClick: (url: String, cacheKey: String?, title: String, subtitle: String?) -> Unit,
    onBlockedClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val title = remember(record.internalId, roles.titleField) {
        roles.titleField?.let { record.flatValues[it].asDisplayString() }
            ?: record.recordKey
            ?: "Record #${record.originalIndex + 1}"
    }
    val subtitle = remember(record.internalId, roles.subtitleField) {
        roles.subtitleField?.let { record.flatValues[it].asDisplayString() }
    }
    val badge = remember(record.internalId, roles.badgeField) {
        roles.badgeField?.let { record.flatValues[it].asDisplayString() } ?: record.recordKey
    }
    val resolvedImage = remember(record.internalId, roles, imageConfig) {
        ImageUrlResolver.resolve(record, roles, imageConfig)
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RecordAvatar(
                displayName = title,
                resolvedTarget = resolvedImage,
                size = null,
                shape = RoundedCornerShape(14.dp),
                onImageClick = { url -> onImageClick(url, resolvedImage.cacheKey, title, subtitle) },
                onBlockedClick = onBlockedClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!badge.isNullOrBlank() || !subtitle.isNullOrBlank()) {
                Text(
                    text = listOfNotNull(badge?.let { "#$it" }, subtitle).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EmptyExploreOnboarding(
    bottomClearance: Dp,
    onUploadFile: () -> Unit,
    onOpenPasteDialog: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onImportSample: (SampleDatasetType) -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = bottomClearance + 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = "Import & Organize Any JSON",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "Open keyed maps, arrays, nested receipts, or JSON Lines — with smart multi-filtering, consolidated insights, and private image viewing.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f)
                )
                Button(
                    onClick = onUploadFile,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Upload JSON / JSONL File(s)")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onOpenPasteDialog,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Paste JSON")
                    }
                    FilledTonalButton(
                        onClick = onOpenUrlDialog,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("From URL")
                    }
                }
            }
        }

        ElevatedCard(
            onClick = onOpenSettings,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Theme Colors & Private Server", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Pick your Material You accent color, or configure server URL & auth for images.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Text(
            text = "Sample Templates",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SampleDatasetType.entries.forEach { sample ->
            ElevatedCard(
                onClick = { onImportSample(sample) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(sample.title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        sample.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyFilterState(
    hasActiveFilters: Boolean,
    onClearFilters: () -> Unit,
    onShowEmpty: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "No matching records",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Try adjusting your search query, filters, or empty-record toggle.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (hasActiveFilters) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(onClick = onClearFilters) {
                    Text("Clear Filters")
                }
                AssistChip(onClick = onShowEmpty, label = { Text("Toggle Empty Rows") })
            }
        }
    }
}
