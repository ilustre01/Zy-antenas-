package com.example.presentation

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.LocalAppCopy
import com.example.core.LocalizationStrings
import com.example.export_engine.ExportArtifact
import com.example.presentation.components.OfflineStatusPill
import com.example.presentation.components.ZyLogoMark
import com.example.presentation.screens.AiEngineerScreen
import com.example.presentation.screens.AlignmentScreen
import com.example.presentation.screens.AnalyzerScreen
import com.example.presentation.screens.AppActivationScreen
import com.example.presentation.screens.BuildLabScreen
import com.example.presentation.screens.CellTowerMapScreen
import com.example.presentation.screens.CoaxialCalculatorScreen
import com.example.presentation.screens.DashboardScreen
import com.example.presentation.screens.DesignerScreen
import com.example.presentation.screens.DiagnosticsScreen
import com.example.presentation.screens.FrequencyCalculatorScreen
import com.example.presentation.screens.HardwareCompatibilityScreen
import com.example.presentation.screens.InternetDataSourcesScreen
import com.example.presentation.screens.Model3DScreen
import com.example.presentation.screens.ProjectsScreen
import com.example.presentation.screens.RfLabScreen
import com.example.presentation.screens.SettingsScreen
import com.example.presentation.screens.SystemDiagnosticsScreen
import com.example.presentation.screens.ToolsHubScreen
import com.example.ui.theme.GraphiteDeep
import com.example.ui.theme.TechCyan
import com.example.ui.theme.ZyAntennaLabTheme
import kotlinx.coroutines.delay

object Routes {
    const val DASHBOARD = "dashboard"
    const val DESIGNER = "designer"
    const val ANALYZER = "analyzer"
    const val BUILDER = "builder"
    const val MODEL_3D = "model_3d"
    const val RF_LAB = "rf_lab"
    const val AI_ENGINEER = "ai_engineer"
    const val PROJECTS = "projects"
    const val TOOLS = "tools"
    const val SETTINGS = "settings"
    const val COAX_CALC = "coax_calc"
    const val ALIGNMENT = "alignment"
    const val DIAGNOSTICS = "diagnostics"
    const val FREQ_CALC = "freq_calc"
    const val CELL_TOWER_MAP = "cell_tower_map"
    const val INTERNET_SOURCES = "internet_sources"
    const val HARDWARE_COMPATIBILITY = "hardware_compatibility"
    const val SYSTEM_DIAGNOSTICS = "system_diagnostics"
}

@Composable
fun ZyAntennaLabRoot(vm: ZyLabViewModel = viewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val activationStatus by vm.activationStatus.collectAsStateWithLifecycle()
    val activationError by vm.activationError.collectAsStateWithLifecycle()
    val copy = remember(settings.language) { LocalizationStrings.forLanguage(settings.language) }
    var showSplash by remember { mutableStateOf(true) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshActivationState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        delay(950L)
        vm.refreshActivationState()
        showSplash = false
    }

    ZyAntennaLabTheme(darkTheme = settings.darkTheme) {
        CompositionLocalProvider(LocalAppCopy provides copy) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (activationStatus.isAccessGranted) {
                    MainShell(vm = vm)
                } else {
                    AppActivationScreen(
                        activationStatus = activationStatus,
                        errorMessage = activationError,
                        onAttemptUnlock = { pin -> vm.submitActivationPin(pin) }
                    )
                }

                AnimatedVisibility(
                    visible = showSplash,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    SplashOverlay(onDismiss = { showSplash = false })
                }
            }
        }
    }
}

@Composable
private fun SplashOverlay(onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(GraphiteDeep, Color(0xFF0A1E36), GraphiteDeep)
                )
            )
            .clickable { onDismiss() }
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ZyLogoMark(size = 110.dp)
            Text("ZY ANTENNA LAB", style = MaterialTheme.typography.displaySmall, color = Color.White)
            Text("Engineering Beyond Signal", style = MaterialTheme.typography.bodyLarge, color = TechCyan)
            OfflineStatusPill()
            Spacer(Modifier.height(16.dp))
            LinearProgressIndicator(color = TechCyan, trackColor = Color(0xFF152942), modifier = Modifier.fillMaxWidth(0.55f))
            Text("Cargando laboratorio offline...", style = MaterialTheme.typography.labelSmall, color = Color(0xFF8CA4BE))
        }
    }
}

@Composable
private fun MainShell(vm: ZyLabViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: Routes.DASHBOARD
    val copy = LocalAppCopy.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by vm.settings.collectAsStateWithLifecycle()
    val connectivitySnapshot by vm.connectivitySnapshot.collectAsStateWithLifecycle()
    val isAppOnline by vm.isAppOnline.collectAsStateWithLifecycle()
    val projects by vm.projects.collectAsStateWithLifecycle()
    val measurements by vm.measurements.collectAsStateWithLifecycle()
    val lteBands by vm.lteBands.collectAsStateWithLifecycle()
    val nrBands by vm.nrBands.collectAsStateWithLifecycle()
    val cables by vm.cables.collectAsStateWithLifecycle()
    val rfInstruments by vm.rfInstruments.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()

    val designInput by vm.designInput.collectAsStateWithLifecycle()
    val activeSpec by vm.activeSpec.collectAsStateWithLifecycle()
    val compareSpec by vm.compareSpec.collectAsStateWithLifecycle()
    val buildPlan by vm.activeBuildPlan.collectAsStateWithLifecycle()
    val simulation by vm.simulationResult.collectAsStateWithLifecycle()
    val designError by vm.designError.collectAsStateWithLifecycle()

    val liveCell by vm.liveCellReading.collectAsStateWithLifecycle()
    val signalSeries by vm.liveSignalSeries.collectAsStateWithLifecycle()
    val compass by vm.compassOrientation.collectAsStateWithLifecycle()
    val alignmentSamples by vm.alignmentSamples.collectAsStateWithLifecycle()
    val alignmentTargetAz by vm.alignmentTargetAzimuth.collectAsStateWithLifecycle()
    val alignmentTargetLabel by vm.alignmentTargetLabel.collectAsStateWithLifecycle()

    val userLocation by vm.userLocation.collectAsStateWithLifecycle()
    val mapCenter by vm.mapCenter.collectAsStateWithLifecycle()
    val allTowers by vm.allTowers.collectAsStateWithLifecycle()
    val favoriteTowers by vm.favoriteTowers.collectAsStateWithLifecycle()
    val towerHistory by vm.towerHistory.collectAsStateWithLifecycle()
    val towerMeasurements by vm.towerMeasurements.collectAsStateWithLifecycle()
    val towerQueryResult by vm.towerQueryResult.collectAsStateWithLifecycle()
    val isSearchingTowers by vm.isSearchingTowers.collectAsStateWithLifecycle()
    val selectedTower by vm.selectedTower.collectAsStateWithLifecycle()
    val networkErrors by vm.networkErrors.collectAsStateWithLifecycle()

    val coaxResult by vm.coaxResult.collectAsStateWithLifecycle()
    val aiMessages by vm.aiMessages.collectAsStateWithLifecycle()
    val optimization by vm.optimizationResult.collectAsStateWithLifecycle()
    val diagnosticReport by vm.diagnosticReport.collectAsStateWithLifecycle()
    val discoveredHardware by vm.discoveredHardware.collectAsStateWithLifecycle()
    val hwConsole by vm.hardwareConsoleOutput.collectAsStateWithLifecycle()
    val lastExport by vm.lastExport.collectAsStateWithLifecycle()
    val banner by vm.statusBanner.collectAsStateWithLifecycle()
    val activationStatus by vm.activationStatus.collectAsStateWithLifecycle()
    val systemAudit by vm.systemAudit.collectAsStateWithLifecycle()
    val isAuditingSystem by vm.isAuditingSystem.collectAsStateWithLifecycle()

    LaunchedEffect(banner) {
        banner?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearBanner()
        }
    }

    fun shareArtifact(artifact: ExportArtifact) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", artifact.file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = artifact.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, artifact.formatName))
    }

    val topLevelNavItems = listOf(
        Triple(Routes.DASHBOARD, copy.navHome, Icons.Filled.Home),
        Triple(Routes.PROJECTS, copy.navProjects, Icons.Filled.Folder),
        Triple(Routes.TOOLS, copy.navTools, Icons.Filled.Build),
        Triple(Routes.SETTINGS, copy.navSettings, Icons.Filled.Settings)
    )
    val showMainNav = currentRoute in topLevelNavItems.map { it.first }

    fun navigateSingleTop(route: String) {
        navController.navigate(route) {
            launchSingleTop = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 720.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showMainNav && !isWideScreen) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        topLevelNavItems.forEach { (route, label, icon) ->
                            val selected = currentRoute == route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateSingleTop(route) },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = TechCyan,
                                    selectedTextColor = TechCyan,
                                    indicatorColor = TechCyan.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag("nav_$route")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        topLevelNavItems.forEach { (route, label, icon) ->
                            NavigationRailItem(
                                selected = currentRoute == route,
                                onClick = { navigateSingleTop(route) },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.DASHBOARD
                    ) {
                        composable(Routes.DASHBOARD) {
                            DashboardScreen(
                                activeSpec = activeSpec,
                                projectCount = projects.size,
                                isAppOnline = isAppOnline,
                                onNavigate = { navigateSingleTop(it) }
                            )
                        }
                        composable(Routes.DESIGNER) {
                            DesignerScreen(
                                designInput = designInput,
                                activeSpec = activeSpec,
                                designError = designError,
                                onUpdateInput = { vm.updateDesignInput(it) },
                                onCalculate = { vm.recalculateDesign() },
                                onSaveProject = { vm.saveCurrentDesignAsProject() },
                                onNavigate = { navigateSingleTop(it) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.ANALYZER) {
                            AnalyzerScreen(
                                liveReading = liveCell,
                                signalSeries = signalSeries,
                                history = measurements,
                                onRefreshSignal = { save -> vm.refreshCellularSignal(save) },
                                onExportCsv = { vm.exportArtifact("CSV") },
                                onNavigate = { navigateSingleTop(it) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.BUILDER) {
                            BuildLabScreen(
                                spec = activeSpec,
                                buildPlan = buildPlan,
                                lastExport = lastExport,
                                onApplyStockNotes = { vm.recalculateDesign(stockNotes = it) },
                                onSaveVersion = { tag -> vm.saveCurrentDesignAsProject(versionTag = tag) },
                                onExport = { fmt -> vm.exportArtifact(fmt) },
                                onShareArtifact = { shareArtifact(it) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.MODEL_3D) {
                            Model3DScreen(
                                spec = activeSpec,
                                compareSpec = compareSpec,
                                simulation = simulation,
                                onSetCompare = { vm.setComparisonToCurrent() },
                                onClearCompare = { vm.clearComparison() },
                                onUpdateInput = { vm.updateDesignInput(it) },
                                onDispatchToWindows = { vm.dispatchSimulationToDesktop() },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.RF_LAB) {
                            RfLabScreen(
                                discoveredDevices = discoveredHardware,
                                instrumentProfiles = rfInstruments,
                                consoleOutput = hwConsole,
                                onScanHardware = { vm.scanAllHardware() },
                                onRequestUsbPermission = { vm.requestUsbAccess(it) },
                                onSendUsbCommand = { id, cmd -> vm.sendUsbCommand(id, cmd) },
                                onPingDesktop = { vm.pingDesktopAgent() },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.AI_ENGINEER) {
                            AiEngineerScreen(
                                messages = aiMessages,
                                optimization = optimization,
                                onAsk = { vm.askAiEngineer(it) },
                                onOptimize = { vm.runParameterOptimization() },
                                onApplyDesign = {
                                    vm.applyOptimizedDesign(it)
                                    navigateSingleTop(Routes.DESIGNER)
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.PROJECTS) {
                            ProjectsScreen(
                                projects = projects,
                                onSelectProject = {
                                    vm.loadProjectIntoDesigner(it)
                                    navigateSingleTop(Routes.DESIGNER)
                                },
                                onDeleteProject = { vm.deleteProject(it) },
                                onCreateNewProject = { navigateSingleTop(Routes.DESIGNER) },
                                onBackup = { vm.createEncryptedBackup() },
                                onRestore = { vm.restoreEncryptedBackup() },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.TOOLS) {
                            ToolsHubScreen(onNavigate = { navigateSingleTop(it) })
                        }
                        composable(Routes.DIAGNOSTICS) {
                            DiagnosticsScreen(
                                report = diagnosticReport,
                                onRunDiagnostics = { mimo, dl, ul -> vm.refreshDiagnostics(mimo, dl, ul) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.COAX_CALC) {
                            CoaxialCalculatorScreen(
                                cables = cables,
                                result = coaxResult,
                                onCalculate = { c, f, l, con, ad -> vm.calculateCoaxLoss(c, f, l, con, ad) },
                                onAddCustomCable = { n, m, i, a -> vm.addCustomCable(n, m, i, a) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.ALIGNMENT) {
                            AlignmentScreen(
                                orientation = compass,
                                samples = alignmentSamples,
                                targetAzimuthDeg = alignmentTargetAz,
                                targetLabel = alignmentTargetLabel,
                                onClearTarget = { vm.setAlignmentTarget(null, null) },
                                onRecordPosition = { az -> vm.recordAlignmentPosition(az) },
                                onClearSamples = { vm.clearAlignmentSamples() },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.FREQ_CALC) {
                            FrequencyCalculatorScreen(
                                lteBands = lteBands,
                                nrBands = nrBands,
                                onEvaluateMultiband = { vm.evaluateMultiband(it) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.CELL_TOWER_MAP) {
                            CellTowerMapScreen(
                                settings = settings,
                                isAppOnline = isAppOnline,
                                userLocation = userLocation,
                                mapCenter = mapCenter,
                                allCachedTowers = allTowers,
                                favoriteTowers = favoriteTowers,
                                queryResult = towerQueryResult,
                                isSearching = isSearchingTowers,
                                selectedTower = selectedTower,
                                searchHistory = towerHistory,
                                towerMeasurements = towerMeasurements,
                                liveCellReading = liveCell,
                                onRefreshUserLocation = { radius -> vm.refreshUserLocation(radius) },
                                onSearchNearby = { r, force -> vm.searchTowersNearby(r, force) },
                                onSearchAtPoint = { lat, lon, r, lbl, force -> vm.searchTowersAtPoint(lat, lon, r, lbl, force) },
                                onSearchByQuery = { q, r -> vm.searchTowersByQuery(q, r) },
                                onSelectTower = { vm.selectTower(it) },
                                onToggleFavorite = { vm.toggleTowerFavorite(it) },
                                onRefreshCellReading = { vm.refreshCellularSignal(false) },
                                onSaveMeasurementForTower = { vm.saveMeasurementForTower(it) },
                                onAlignToTower = { bearing, lbl ->
                                    vm.setAlignmentTarget(bearing, lbl)
                                    navigateSingleTop(Routes.ALIGNMENT)
                                },
                                onClearHistory = { vm.clearTowerHistory() },
                                onNavigate = { navigateSingleTop(it) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.INTERNET_SOURCES) {
                            InternetDataSourcesScreen(
                                settings = settings,
                                connectivity = connectivitySnapshot,
                                isAppOnline = isAppOnline,
                                cachedTowerCount = allTowers.size,
                                favoriteTowerCount = favoriteTowers.size,
                                networkErrors = networkErrors,
                                onToggleInternet = { vm.setInternetEnabled(it) },
                                onRefreshConnectivity = { vm.refreshConnectivity() },
                                onSelectMapProvider = { vm.setMapTileProvider(it) },
                                onSelectTowerSource = { vm.setTowerDataSource(it) },
                                onSaveOpenCellIdKey = { vm.saveOpenCellIdApiKey(it) },
                                onImportCsv = { vm.importOpenCellIdCsv(it) },
                                onClearTowerCache = { vm.clearTowerCache() },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.HARDWARE_COMPATIBILITY) {
                            HardwareCompatibilityScreen(
                                audit = systemAudit,
                                isAuditing = isAuditingSystem,
                                onRunAudit = { vm.runSystemAudit() },
                                onNavigate = { navigateSingleTop(it) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.SYSTEM_DIAGNOSTICS) {
                            SystemDiagnosticsScreen(
                                audit = systemAudit,
                                isAuditing = isAuditingSystem,
                                onRunAudit = { vm.runSystemAudit() },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                settings = settings,
                                logs = logs,
                                activationStatus = activationStatus,
                                isAppOnline = isAppOnline,
                                transportLabel = connectivitySnapshot.transport.labelEs,
                                onOpenInternetSources = { navigateSingleTop(Routes.INTERNET_SOURCES) },
                                onOpenHardwareCompat = { navigateSingleTop(Routes.HARDWARE_COMPATIBILITY) },
                                onOpenSystemDiagnostics = { navigateSingleTop(Routes.SYSTEM_DIAGNOSTICS) },
                                onLanguageChange = { vm.setLanguage(it) },
                                onDarkThemeChange = { vm.setDarkTheme(it) },
                                onUpdateDesktop = { h, p, k -> vm.updateDesktopConfig(h, p, k) },
                                onPingDesktop = { vm.pingDesktopAgent() },
                                onBackup = { vm.createEncryptedBackup() },
                                onRestore = { vm.restoreEncryptedBackup() }
                            )
                        }
                    }
                }
            }
        }
    }
}
