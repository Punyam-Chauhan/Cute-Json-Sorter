package com.beautifuljsonsorter

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.beautifuljsonsorter.domain.export.ExportFormat
import com.beautifuljsonsorter.ui.MainViewModel
import com.beautifuljsonsorter.ui.components.CombineDatasetsSheet
import com.beautifuljsonsorter.ui.components.ImportFromUrlDialog
import com.beautifuljsonsorter.ui.components.PasteJsonDialog
import com.beautifuljsonsorter.ui.components.layoutTranslationY
import com.beautifuljsonsorter.ui.components.rememberScrollChromeState
import com.beautifuljsonsorter.ui.screens.ExploreScreen
import com.beautifuljsonsorter.ui.screens.LibraryScreen
import com.beautifuljsonsorter.ui.screens.SettingsScreen
import com.beautifuljsonsorter.ui.theme.BeautifulJsonSorterTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable
    data object Explore : AppRoute

    @Serializable
    data object Library : AppRoute

    @Serializable
    data object Settings : AppRoute
}

private data class NavDestinationItem(
    val route: AppRoute,
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val app = application as BeautifulJsonSorterApp
        MainViewModel.provideFactory(
            datasetRepository = app.container.datasetRepository,
            settingsRepository = app.container.settingsRepository,
            networkClient = app.container.privateImageNetworkClient
        )
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setOnExitAnimationListener { splashViewProvider ->
            splashViewProvider.remove()
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            handleIncomingViewIntent(intent)
        }

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val windowSizeClass = calculateWindowSizeClass(this)
            val useNavRail = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

            BeautifulJsonSorterTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor,
                accentColorPreset = settings.accentColorPreset,
                customAccentHue = settings.customAccentHue
            ) {
                BeautifulJsonSorterAppRoot(
                    viewModel = viewModel,
                    useNavRail = useNavRail
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingViewIntent(intent)
    }

    private fun handleIncomingViewIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                viewModel.importFromUri(uri)
            }
        }
    }
}

@Composable
private fun BeautifulJsonSorterAppRoot(
    viewModel: MainViewModel,
    useNavRail: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val summaries by viewModel.datasetSummaries.collectAsStateWithLifecycle()
    val openDatasetIds by viewModel.openDatasetIds.collectAsStateWithLifecycle()
    val openDatasetSummaries by viewModel.openDatasetSummaries.collectAsStateWithLifecycle()
    val activeDataset by viewModel.activeDataset.collectAsStateWithLifecycle()
    val cardRoles by viewModel.cardRoles.collectAsStateWithLifecycle()
    val querySpec by viewModel.querySpec.collectAsStateWithLifecycle()
    val processed by viewModel.processedRecords.collectAsStateWithLifecycle()
    val datasetInsights by viewModel.datasetInsights.collectAsStateWithLifecycle()
    val filteredInsights by viewModel.filteredInsights.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val dismissedBanner by viewModel.dismissedServerBanner.collectAsStateWithLifecycle()
    val imageTestState by viewModel.imageTestState.collectAsStateWithLifecycle()

    var showPasteDialog by remember { mutableStateOf(false) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var pendingExportFormat by remember { mutableStateOf<ExportFormat?>(null) }
    var combineSeedIds by remember { mutableStateOf<Pair<String?, String?>?>(null) }

    val navItems = remember {
        listOf(
            NavDestinationItem(AppRoute.Explore, "Explore", Icons.Rounded.AutoAwesomeMosaic),
            NavDestinationItem(AppRoute.Library, "Library", Icons.Rounded.FolderCopy),
            NavDestinationItem(AppRoute.Settings, "Settings", Icons.Rounded.Settings)
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val scrollChromeState = rememberScrollChromeState()

    LaunchedEffect(currentDestination?.id) {
        scrollChromeState.showImmediately()
    }

    val navigateTopLevel: (AppRoute) -> Unit = { route ->
        scrollChromeState.showImmediately()
        val alreadySelected = currentDestination?.hierarchy?.any { it.hasRoute(route::class) } == true
        if (!alreadySelected) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val openDocumentsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.importFromUris(uris)
            navigateTopLevel(AppRoute.Explore)
        }
    }

    val writeExportToUri: (Uri?) -> Unit = { uri ->
        val fmt = pendingExportFormat
        pendingExportFormat = null
        if (uri != null && fmt != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val content = viewModel.buildExportContent(fmt)
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(content.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open output stream")
                    }
                }
                result.onSuccess {
                    viewModel.notifyMessage("Exported ${fmt.label}")
                }.onFailure { err ->
                    viewModel.notifyMessage(err.localizedMessage ?: "Export failed")
                }
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = writeExportToUri
    )
    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
        onResult = writeExportToUri
    )

    val launchFileUpload: () -> Unit = {
        openDocumentsLauncher.launch(
            arrayOf("application/json", "text/json", "text/plain", "application/x-ndjson", "*/*")
        )
    }

    val launchExport: (ExportFormat) -> Unit = { format ->
        pendingExportFormat = format
        val baseName = activeDataset?.fileName?.substringBeforeLast('.') ?: "sorted_data"
        val suggested = "${baseName}_sorted.${format.extension}"
        if (format == ExportFormat.CSV) {
            exportCsvLauncher.launch(suggested)
        } else {
            exportJsonLauncher.launch(suggested)
        }
    }

    val density = LocalDensity.current
    val systemBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var navBarHeightPx by remember { mutableIntStateOf(0) }
    val navBarHeightDp = with(density) {
        if (navBarHeightPx > 0) navBarHeightPx.toDp() else (80.dp + systemBottomInset)
    }
    val listBottomClearance = if (!useNavRail) navBarHeightDp else systemBottomInset
    val navBarContentHeightPx = with(density) {
        if (useNavRail) 0f else (navBarHeightDp - systemBottomInset).toPx().coerceAtLeast(0f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clipToBounds()
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollChromeState.nestedScrollConnection)
        ) {
            if (useNavRail) {
                NavigationRail {
                    navItems.forEach { item ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.hasRoute(item.route::class)
                        } == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(item.route) },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) }
                        )
                    }
                }
            }

            NavHost(
                navController = navController,
                startDestination = AppRoute.Explore,
                enterTransition = { fadeIn(animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)) },
                exitTransition = { fadeOut(animationSpec = tween(durationMillis = 100, easing = FastOutSlowInEasing)) },
                popEnterTransition = { fadeIn(animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)) },
                popExitTransition = { fadeOut(animationSpec = tween(durationMillis = 100, easing = FastOutSlowInEasing)) },
                modifier = Modifier.weight(1f)
            ) {
                composable<AppRoute.Explore> {
                    ExploreScreen(
                        dataset = activeDataset,
                        allSummaries = summaries,
                        openDatasetSummaries = openDatasetSummaries,
                        processed = processed,
                        datasetInsights = datasetInsights,
                        filteredInsights = filteredInsights,
                        cardRoles = cardRoles,
                        querySpec = querySpec,
                        settings = settings,
                        isLoading = isLoading,
                        dismissedServerBanner = dismissedBanner,
                        scrollChromeState = scrollChromeState,
                        listBottomClearance = listBottomClearance,
                        onUploadFile = launchFileUpload,
                        onOpenPasteDialog = { showPasteDialog = true },
                        onOpenUrlDialog = { showUrlDialog = true },
                        onImportSample = { sample -> viewModel.importSample(sample) },
                        onSelectWorkspaceDataset = { summary -> viewModel.selectDataset(summary) },
                        onApplyOpenDatasets = { ids -> viewModel.openMultipleDatasets(ids) },
                        onCloseWorkspaceDataset = viewModel::closeWorkspaceDataset,
                        onOpenCombine = { firstId, secondId ->
                            combineSeedIds = firstId to secondId
                        },
                        onOpenLibrary = { navigateTopLevel(AppRoute.Library) },
                        onOpenSettings = { navigateTopLevel(AppRoute.Settings) },
                        onDismissServerBanner = { viewModel.dismissServerBanner() },
                        onSearchChange = viewModel::updateSearchQuery,
                        onToggleHideEmpty = viewModel::toggleHideEmptyRecords,
                        onToggleOnlyWithImages = viewModel::toggleOnlyWithImages,
                        onApplySort = viewModel::updateSortRules,
                        onReplaceFieldFilters = viewModel::replaceFieldFilters,
                        onToggleBreakdownFilter = viewModel::toggleBreakdownFilterValue,
                        onFilterToIdentity = viewModel::filterToIdentity,
                        onRemoveFilter = viewModel::removeFieldFilter,
                        onClearFilters = viewModel::clearAllFilters,
                        onSetGroupBy = viewModel::setGroupByField,
                        onUpdateRoles = viewModel::updateCardRoles,
                        onResetRoles = viewModel::resetCardRoles,
                        onChangeLayoutMode = viewModel::updateViewLayoutMode,
                        onRequestExport = launchExport,
                        onNotify = viewModel::notifyMessage
                    )
                }

                composable<AppRoute.Library> {
                    LibraryScreen(
                        summaries = summaries,
                        activeDatasetId = activeDataset?.id,
                        openDatasetIds = openDatasetIds,
                        scrollChromeState = scrollChromeState,
                        listBottomClearance = listBottomClearance,
                        systemBottomInset = systemBottomInset,
                        navBarContentHeightPx = navBarContentHeightPx,
                        onUploadFile = launchFileUpload,
                        onOpenPasteDialog = { showPasteDialog = true },
                        onOpenUrlDialog = { showUrlDialog = true },
                        onImportSample = { sample ->
                            viewModel.importSample(sample)
                            navigateTopLevel(AppRoute.Explore)
                        },
                        onSelectDataset = { summary ->
                            viewModel.selectDataset(summary)
                            navigateTopLevel(AppRoute.Explore)
                        },
                        onOpenMultipleDatasets = { selectedIds ->
                            viewModel.openMultipleDatasets(selectedIds, activeTargetId = selectedIds.firstOrNull())
                            navigateTopLevel(AppRoute.Explore)
                        },
                        onCombineDatasets = { firstId, secondId ->
                            combineSeedIds = firstId to secondId
                        },
                        onDeleteDatasets = viewModel::deleteDatasets
                    )
                }

                composable<AppRoute.Settings> {
                    SettingsScreen(
                        settings = settings,
                        suggestedSampleInput = viewModel.suggestSampleTestInput(),
                        testState = imageTestState,
                        scrollChromeState = scrollChromeState,
                        listBottomClearance = listBottomClearance,
                        onSaveImageServer = viewModel::saveImageServerConfig,
                        onTestImageServer = viewModel::testPrivateImageServer,
                        onClearTestResult = viewModel::clearImageTestResult,
                        onUpdateAppearance = viewModel::updateAppearance,
                        onChangeLayoutMode = viewModel::updateViewLayoutMode,
                        onSetAutoClubObvious = viewModel::setAutoClubObvious,
                        onUpsertClubRule = viewModel::upsertCustomClubRule,
                        onToggleClubRule = viewModel::toggleCustomClubRule,
                        onDeleteClubRule = viewModel::deleteCustomClubRule
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = systemBottomInset + 8.dp)
                .layoutTranslationY {
                    -((1f - scrollChromeState.bottomFraction) * navBarContentHeightPx).roundToInt()
                }
        )

        if (!useNavRail) {
            NavigationBar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged {
                        if (it.height > 0) {
                            navBarHeightPx = it.height
                            scrollChromeState.updateBottomHeight(it.height)
                        }
                    }
                    .layoutTranslationY {
                        (scrollChromeState.bottomFraction * navBarHeightPx).roundToInt()
                    }
            ) {
                navItems.forEach { item ->
                    val selected = currentDestination?.hierarchy?.any {
                        it.hasRoute(item.route::class)
                    } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = { navigateTopLevel(item.route) },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    }

    if (showPasteDialog) {
        PasteJsonDialog(
            onImport = { raw, name ->
                viewModel.importFromText(raw, name)
                navigateTopLevel(AppRoute.Explore)
            },
            onDismiss = { showPasteDialog = false }
        )
    }

    if (showUrlDialog) {
        ImportFromUrlDialog(
            onImport = { url, usePrivateAuth ->
                viewModel.importFromUrl(url, usePrivateAuth)
                navigateTopLevel(AppRoute.Explore)
            },
            onDismiss = { showUrlDialog = false }
        )
    }

    combineSeedIds?.let { seed ->
        if (summaries.size >= 2) {
            CombineDatasetsSheet(
                summaries = summaries,
                initialPrimaryId = seed.first,
                initialSecondaryId = seed.second,
                onLoadDataset = viewModel::loadDatasetForInspect,
                onConfirmCombine = { primary, secondary, config, outputName ->
                    viewModel.combineDatasets(primary, secondary, config, outputName) {
                        combineSeedIds = null
                        navigateTopLevel(AppRoute.Explore)
                    }
                },
                onDismiss = { combineSeedIds = null }
            )
        }
    }
}
