package com.example.presentation.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.LocalAppCopy
import com.example.data.AppSettingsState
import com.example.database.CellTowerEntity
import com.example.database.TowerMeasurementEntity
import com.example.database.TowerSearchHistoryEntity
import com.example.domain.CellMeasurement
import com.example.network.MapTileProvider
import com.example.network.TowerQueryResult
import com.example.presentation.Routes
import com.example.rf_engine.CellularSignalReader
import com.example.rf_engine.DeviceLocationProvider
import com.example.rf_engine.GeoPoint
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralCritical
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GraphiteCard
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.TechCyan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

private const val SRC_TOWERS = "zy_towers_source"
private const val SRC_USER = "zy_user_source"
private const val LAYER_TOWERS_CIRCLE = "zy_towers_circle_layer"
private const val LAYER_TOWERS_LABEL = "zy_towers_label_layer"
private const val LAYER_USER_DOT = "zy_user_dot_layer"

@Composable
fun CellTowerMapScreen(
    settings: AppSettingsState,
    isAppOnline: Boolean,
    userLocation: GeoPoint?,
    mapCenter: GeoPoint,
    allCachedTowers: List<CellTowerEntity>,
    favoriteTowers: List<CellTowerEntity>,
    queryResult: TowerQueryResult?,
    isSearching: Boolean,
    selectedTower: CellTowerEntity?,
    searchHistory: List<TowerSearchHistoryEntity>,
    towerMeasurements: List<TowerMeasurementEntity>,
    liveCellReading: CellMeasurement?,
    onRefreshUserLocation: (autoRadiusMeters: Int?) -> Unit,
    onSearchNearby: (radiusMeters: Int, forceRefresh: Boolean) -> Unit,
    onSearchAtPoint: (lat: Double, lon: Double, radiusMeters: Int, label: String, forceRefresh: Boolean) -> Unit,
    onSearchByQuery: (query: String, radiusMeters: Int) -> Unit,
    onSelectTower: (CellTowerEntity?) -> Unit,
    onToggleFavorite: (CellTowerEntity) -> Unit,
    onRefreshCellReading: () -> Unit,
    onSaveMeasurementForTower: (CellTowerEntity) -> Unit,
    onAlignToTower: (bearingDeg: Float, label: String) -> Unit,
    onClearHistory: () -> Unit,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val copy = LocalAppCopy.current
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var radiusMeters by remember { mutableIntStateOf(2000) }
    var techFilter by remember { mutableStateOf("Todas") }
    var operatorFilter by remember { mutableStateOf("Todos") }
    var operatorMenuOpen by remember { mutableStateOf(false) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var showLegend by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showMeasurementsDialog by remember { mutableStateOf(false) }
    var mapExpanded by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onRefreshUserLocation(radiusMeters)
        }
        onRefreshCellReading()
    }

    LaunchedEffect(Unit) {
        if (DeviceLocationProvider.hasLocationPermission(context)) {
            onRefreshUserLocation(radiusMeters)
        }
    }

    val baseTowers = remember(favoritesOnly, queryResult, allCachedTowers, favoriteTowers) {
        when {
            favoritesOnly -> favoriteTowers
            queryResult != null && queryResult.towers.isNotEmpty() -> queryResult.towers
            else -> allCachedTowers
        }
    }

    val availableOperators = remember(baseTowers) {
        listOf("Todos") + baseTowers.map { it.operatorName }.distinct().sorted()
    }

    val filteredTowers = remember(baseTowers, techFilter, operatorFilter, mapCenter, userLocation) {
        val refPoint = userLocation ?: mapCenter
        baseTowers.filter { t ->
            val techOk = when (techFilter) {
                "Todas" -> true
                "5G NR" -> t.technology.contains("5G", ignoreCase = true) || t.technology.contains("NR", ignoreCase = true)
                "4G LTE" -> t.technology.contains("4G", ignoreCase = true) || t.technology.contains("LTE", ignoreCase = true)
                "3G" -> t.technology.contains("3G", ignoreCase = true) || t.technology.contains("UMTS", ignoreCase = true)
                "2G" -> t.technology.contains("2G", ignoreCase = true) || t.technology.contains("GSM", ignoreCase = true)
                "OSM" -> t.sourceName.contains("OpenStreetMap", ignoreCase = true)
                else -> true
            }
            val opOk = operatorFilter == "Todos" || t.operatorName == operatorFilter
            techOk && opOk
        }.sortedBy {
            DeviceLocationProvider.distanceMeters(refPoint.latitude, refPoint.longitude, it.latitude, it.longitude)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Header + Online/Offline Pill + Shortcuts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                }
                Column {
                    Text(copy.moduleCellTowerMap, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = if (isAppOnline) "Online · OpenCelliD / OSM" else "Offline · Caché local",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAppOnline) SignalGreen else AmberWarn
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { showHistoryDialog = true },
                    modifier = Modifier.testTag("tower_history_button")
                ) {
                    Icon(Icons.Filled.History, contentDescription = "Historial", tint = TechCyan)
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = (if (isAppOnline) SignalGreen else AmberWarn).copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, (if (isAppOnline) SignalGreen else AmberWarn).copy(alpha = 0.6f)),
                    modifier = Modifier
                        .clickable { onNavigate(Routes.INTERNET_SOURCES) }
                        .testTag("map_connectivity_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isAppOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                            contentDescription = null,
                            tint = if (isAppOnline) SignalGreen else AmberWarn,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isAppOnline) "ONLINE" else "OFFLINE",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isAppOnline) SignalGreen else AmberWarn,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Ciudad, dirección o lat, lon", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("tower_search_input")
            )
            Button(
                onClick = {
                    if (searchQuery.isNotBlank()) {
                        onSearchByQuery(searchQuery, radiusMeters)
                    } else {
                        onSearchNearby(radiusMeters, true)
                    }
                },
                modifier = Modifier
                    .height(52.dp)
                    .testTag("tower_search_button"),
                colors = ButtonDefaults.buttonColors(containerColor = TechCyan, contentColor = MaterialTheme.colorScheme.onPrimary)
            ) {
                Text("Buscar", fontWeight = FontWeight.Bold)
            }
        }

        // Radius + Filter Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(1000 to "1 km", 2000 to "2 km", 5000 to "5 km", 10000 to "10 km").forEach { (r, lbl) ->
                FilterChip(
                    selected = radiusMeters == r,
                    onClick = {
                        radiusMeters = r
                        onSearchNearby(r, false)
                    },
                    label = { Text(lbl) }
                )
            }
            listOf("Todas", "5G NR", "4G LTE", "3G", "2G", "OSM").forEach { tech ->
                FilterChip(
                    selected = techFilter == tech,
                    onClick = { techFilter = tech },
                    label = { Text(tech) }
                )
            }
            Box {
                FilterChip(
                    selected = operatorFilter != "Todos",
                    onClick = { operatorMenuOpen = true },
                    label = { Text(if (operatorFilter == "Todos") "Operador" else operatorFilter) }
                )
                DropdownMenu(expanded = operatorMenuOpen, onDismissRequest = { operatorMenuOpen = false }) {
                    availableOperators.forEach { op ->
                        DropdownMenuItem(
                            text = { Text(op) },
                            onClick = {
                                operatorFilter = op
                                operatorMenuOpen = false
                            }
                        )
                    }
                }
            }
            FilterChip(
                selected = favoritesOnly,
                onClick = { favoritesOnly = !favoritesOnly },
                leadingIcon = {
                    Icon(
                        if (favoritesOnly) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("Favoritas (${favoriteTowers.size})") }
            )
        }

        // Interactive MapLibre Native Map Area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (mapExpanded) 1f else 0.56f)
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                color = GraphiteCard
            ) {
                MapLibreTowerCanvas(
                    tileProvider = MapTileProvider.fromId(settings.mapProviderId),
                    center = mapCenter,
                    userLocation = userLocation,
                    towers = filteredTowers,
                    selectedTowerKey = selectedTower?.towerKey,
                    onTowerClicked = { onSelectTower(it) },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Loading Indicator
            if (isSearching) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = GraphiteCard.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, TechCyan),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = TechCyan)
                        Text("Consultando torres...", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
            }

            // Legend Overlay
            if (showLegend) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GraphiteCard.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Leyenda Mapa RF", style = MaterialTheme.typography.labelMedium, color = TechCyan)
                        LegendRow(TechCyan, "5G NR")
                        LegendRow(ElectricBlue, "4G LTE")
                        LegendRow(AmberWarn, "3G UMTS")
                        LegendRow(MetallicSilver, "2G GSM")
                        LegendRow(Color(0xFFB388FF), "Torre / Mástil OSM")
                        LegendRow(SignalGreen, "Tu posición GPS")
                    }
                }
            }

            // Floating Map Action Controls (Right Side)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.End
            ) {
                SmallFloatingActionButton(
                    onClick = { showLegend = !showLegend },
                    containerColor = GraphiteCard,
                    contentColor = TechCyan
                ) {
                    Icon(Icons.Filled.Layers, contentDescription = "Leyenda")
                }
                SmallFloatingActionButton(
                    onClick = { mapExpanded = !mapExpanded },
                    containerColor = GraphiteCard,
                    contentColor = TechCyan
                ) {
                    Icon(
                        if (mapExpanded) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = "Ampliar mapa"
                    )
                }
                SmallFloatingActionButton(
                    onClick = { onSearchNearby(radiusMeters, true) },
                    containerColor = GraphiteCard,
                    contentColor = TechCyan,
                    modifier = Modifier.testTag("map_refresh_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Actualizar búsqueda")
                }
                FloatingActionButton(
                    onClick = {
                        if (DeviceLocationProvider.hasLocationPermission(context)) {
                            onRefreshUserLocation(radiusMeters)
                        } else {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                    Manifest.permission.READ_PHONE_STATE
                                )
                            )
                        }
                    },
                    containerColor = TechCyan,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("map_center_location_button")
                ) {
                    Icon(Icons.Filled.MyLocation, contentDescription = "Mi ubicación")
                }
            }
        }

        // Bottom Summary + Results List (when map is not fullscreen)
        if (!mapExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.44f)
                    .padding(horizontal = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = queryResult?.sourceSummary ?: "Mostrando ${filteredTowers.size} estaciones locales/cacheadas",
                        style = MaterialTheme.typography.labelSmall,
                        color = TechCyan,
                        modifier = Modifier.weight(1f),
                        maxLines = 2
                    )
                    TextButton(onClick = { showMeasurementsDialog = true }) {
                        Text("Mediciones (${towerMeasurements.size})")
                    }
                }

                if (settings.openCellIdApiKey.isBlank() && settings.towerSourceId != "osm_overpass_only") {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AmberWarn.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .clickable { onNavigate(Routes.INTERNET_SOURCES) }
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = AmberWarn, modifier = Modifier.size(18.dp))
                            Text(
                                "Configure su clave gratuita OpenCelliD en Internet y Fuentes para obtener Cell ID/MCC/MNC/LAC reales.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (filteredTowers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.CellTower, contentDescription = null, tint = MetallicSilver, modifier = Modifier.size(32.dp))
                            Text(
                                "Sin torres cargadas en esta área todavía.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Pulse el botón de ubicación, busque una ciudad o importe un CSV OpenCelliD.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    val refPoint = userLocation ?: mapCenter
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredTowers, key = { it.towerKey }) { tower ->
                            val dist = DeviceLocationProvider.distanceMeters(
                                refPoint.latitude, refPoint.longitude, tower.latitude, tower.longitude
                            )
                            val bearing = DeviceLocationProvider.bearingDegrees(
                                refPoint.latitude, refPoint.longitude, tower.latitude, tower.longitude
                            )
                            val techColor = towerColorForTech(tower.technology, tower.sourceName)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (selectedTower?.towerKey == tower.towerKey) TechCyan else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectTower(tower) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .background(techColor, CircleShape)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${tower.operatorName} · ${tower.technology}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "CID ${tower.cellId} · ${DeviceLocationProvider.formatDistance(dist)} (${bearing.toInt()}°) · ${tower.sourceName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onToggleFavorite(tower) }) {
                                        Icon(
                                            imageVector = if (tower.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                            contentDescription = "Favorita",
                                            tint = if (tower.isFavorite) AmberWarn else MaterialTheme.colorScheme.onSurfaceVariant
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

    // Selected Tower Technical Detail & Phone Cell Comparison Dialog
    if (selectedTower != null) {
        val refPoint = userLocation ?: mapCenter
        val distMeters = DeviceLocationProvider.distanceMeters(
            refPoint.latitude, refPoint.longitude, selectedTower.latitude, selectedTower.longitude
        )
        val bearingDeg = DeviceLocationProvider.bearingDegrees(
            refPoint.latitude, refPoint.longitude, selectedTower.latitude, selectedTower.longitude
        )
        TowerDetailDialog(
            tower = selectedTower,
            distanceMeters = distMeters,
            bearingDeg = bearingDeg,
            liveCell = liveCellReading,
            hasCellPermissions = CellularSignalReader.hasRequiredPermissions(context),
            onDismiss = { onSelectTower(null) },
            onToggleFavorite = { onToggleFavorite(selectedTower) },
            onReadPhoneCell = {
                if (CellularSignalReader.hasRequiredPermissions(context)) {
                    onRefreshCellReading()
                } else {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                            Manifest.permission.READ_PHONE_STATE
                        )
                    )
                }
            },
            onSaveMeasurement = { onSaveMeasurementForTower(selectedTower) },
            onAlignAntenna = {
                onSelectTower(null)
                onAlignToTower(bearingDeg, "${selectedTower.operatorName} (${selectedTower.cellId})")
            },
            onNavigateExternal = {
                val uri = Uri.parse(
                    "geo:${selectedTower.latitude},${selectedTower.longitude}?q=${selectedTower.latitude},${selectedTower.longitude}(${Uri.encode(selectedTower.operatorName)})"
                )
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            }
        )
    }

    // Search History Dialog
    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = { Text("Historial de Búsquedas") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (searchHistory.isEmpty()) {
                        Text("No hay búsquedas registradas todavía.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        searchHistory.forEach { item ->
                            val dt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(item.timestamp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showHistoryDialog = false
                                        onSearchAtPoint(
                                            item.latitude,
                                            item.longitude,
                                            item.radiusMeters,
                                            item.queryLabel,
                                            false
                                        )
                                    }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(item.queryLabel, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "$dt · ${item.resultCount} torres · Radio ${item.radiusMeters / 1000.0} km",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TechCyan
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryDialog = false }) { Text("Cerrar") }
            },
            dismissButton = {
                if (searchHistory.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) { Text("Limpiar") }
                }
            }
        )
    }

    // Tower Measurements Comparison Dialog
    if (showMeasurementsDialog) {
        AlertDialog(
            onDismissRequest = { showMeasurementsDialog = false },
            title = { Text("Mediciones por Ubicación y Torre") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (towerMeasurements.isEmpty()) {
                        Text(
                            "Aún no ha vinculado mediciones a torres. Seleccione una torre en el mapa y pulse 'Guardar Medición'.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        towerMeasurements.forEach { m ->
                            val dt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(m.timestamp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, if (m.isExactIdMatch) SignalGreen else MaterialTheme.colorScheme.outline)
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(m.towerLabel, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "RSRP: ${m.rsrpDbm ?: "N/D"} dBm · SINR: ${m.sinrDb ?: "N/D"} dB · ${m.bandDetected} · PCI ${m.pciDetected ?: "N/D"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TechCyan
                                    )
                                    Text(
                                        "$dt · ${DeviceLocationProvider.formatDistance(m.distanceMeters)} · Az ${m.azimuthToTowerDeg?.toInt() ?: "N/D"}°",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMeasurementsDialog = false }) { Text("Cerrar") }
            }
        )
    }
}

@Composable
private fun MapLibreTowerCanvas(
    tileProvider: MapTileProvider,
    center: GeoPoint,
    userLocation: GeoPoint?,
    towers: List<CellTowerEntity>,
    selectedTowerKey: String?,
    onTowerClicked: (CellTowerEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var initFailed by remember { mutableStateOf<String?>(null) }
    var mapLibreRef by remember { mutableStateOf<MapLibreMap?>(null) }

    val mapView = remember {
        runCatching {
            MapLibre.getInstance(context)
            MapView(context).apply { onCreate(null) }
        }.onFailure {
            initFailed = it.message ?: "Motor gráfico MapLibre no disponible"
        }.getOrNull()
    }

    if (mapView == null || initFailed != null) {
        Box(
            modifier = modifier
                .background(GraphiteCard)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.CellTower, contentDescription = null, tint = TechCyan, modifier = Modifier.size(36.dp))
                Text("Vista de Mapa (${tileProvider.displayName})", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(
                    "Centro: ${String.format(Locale.US, "%.4f, %.4f", center.latitude, center.longitude)} · ${towers.size} estaciones",
                    style = MaterialTheme.typography.labelSmall,
                    color = TechCyan
                )
                initFailed?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = AmberWarn)
                }
            }
        }
        return
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { mapView.onDestroy() }
        }
    }

    // Update map style + sources when tileProvider, towers, or userLocation changes
    LaunchedEffect(mapLibreRef, tileProvider, towers, userLocation, selectedTowerKey) {
        val map = mapLibreRef ?: return@LaunchedEffect
        map.getStyle { style ->
            updateMapSources(style, towers, userLocation, selectedTowerKey)
        }
    }

    LaunchedEffect(mapLibreRef, tileProvider) {
        val map = mapLibreRef ?: return@LaunchedEffect
        map.setStyle(Style.Builder().fromJson(tileProvider.buildMapLibreStyleJson())) { style ->
            ensureTowerLayers(style)
            updateMapSources(style, towers, userLocation, selectedTowerKey)
        }
    }

    LaunchedEffect(mapLibreRef, center) {
        val map = mapLibreRef ?: return@LaunchedEffect
        val cam = CameraPosition.Builder()
            .target(LatLng(center.latitude, center.longitude))
            .zoom(13.5)
            .build()
        map.animateCamera(CameraUpdateFactory.newCameraPosition(cam), 600)
    }

    AndroidView(
        modifier = modifier,
        factory = {
            mapView.apply {
                getMapAsync { map ->
                    mapLibreRef = map
                    map.uiSettings.isAttributionEnabled = true
                    map.uiSettings.isLogoEnabled = false
                    map.cameraPosition = CameraPosition.Builder()
                        .target(LatLng(center.latitude, center.longitude))
                        .zoom(13.5)
                        .build()
                    map.setStyle(Style.Builder().fromJson(tileProvider.buildMapLibreStyleJson())) { style ->
                        ensureTowerLayers(style)
                        updateMapSources(style, towers, userLocation, selectedTowerKey)
                    }
                    map.addOnMapClickListener { latLng ->
                        val screenPt = map.projection.toScreenLocation(latLng)
                        val hit = map.queryRenderedFeatures(screenPt, LAYER_TOWERS_CIRCLE)
                        val key = hit.firstOrNull()?.getStringProperty("towerKey")
                        val found = towers.firstOrNull { it.towerKey == key }
                        if (found != null) {
                            onTowerClicked(found)
                            true
                        } else {
                            false
                        }
                    }
                }
            }
        }
    )
}

private fun ensureTowerLayers(style: Style) {
    if (style.getSource(SRC_TOWERS) == null) {
        style.addSource(GeoJsonSource(SRC_TOWERS))
    }
    if (style.getSource(SRC_USER) == null) {
        style.addSource(GeoJsonSource(SRC_USER))
    }
    if (style.getLayer(LAYER_TOWERS_CIRCLE) == null) {
        val circle = CircleLayer(LAYER_TOWERS_CIRCLE, SRC_TOWERS).withProperties(
            PropertyFactory.circleRadius(
                Expression.match(
                    Expression.get("selected"),
                    Expression.literal(true), Expression.literal(12f),
                    Expression.literal(8.5f)
                )
            ),
            PropertyFactory.circleColor(Expression.get("color")),
            PropertyFactory.circleStrokeWidth(2.2f),
            PropertyFactory.circleStrokeColor(Expression.get("strokeColor"))
        )
        style.addLayer(circle)
    }
    if (style.getLayer(LAYER_TOWERS_LABEL) == null) {
        val symbol = SymbolLayer(LAYER_TOWERS_LABEL, SRC_TOWERS).withProperties(
            PropertyFactory.textField(Expression.get("label")),
            PropertyFactory.textSize(10.5f),
            PropertyFactory.textColor("#FFFFFF"),
            PropertyFactory.textHaloColor("#060D17"),
            PropertyFactory.textHaloWidth(1.5f),
            PropertyFactory.textOffset(arrayOf(0f, 1.4f))
        )
        style.addLayer(symbol)
    }
    if (style.getLayer(LAYER_USER_DOT) == null) {
        val userDot = CircleLayer(LAYER_USER_DOT, SRC_USER).withProperties(
            PropertyFactory.circleRadius(9f),
            PropertyFactory.circleColor("#00E676"),
            PropertyFactory.circleStrokeWidth(3f),
            PropertyFactory.circleStrokeColor("#FFFFFF")
        )
        style.addLayer(userDot)
    }
}

private fun updateMapSources(
    style: Style,
    towers: List<CellTowerEntity>,
    userLocation: GeoPoint?,
    selectedTowerKey: String?
) {
    val towerFeatures = towers.map { t ->
        val hexColor = when {
            t.technology.contains("5G", true) || t.technology.contains("NR", true) -> "#00E5D1"
            t.technology.contains("4G", true) || t.technology.contains("LTE", true) -> "#2979FF"
            t.technology.contains("3G", true) -> "#FFB300"
            t.technology.contains("2G", true) -> "#90A4AE"
            else -> "#B388FF"
        }
        val strokeHex = when {
            t.towerKey == selectedTowerKey -> "#FFFFFF"
            t.isFavorite -> "#FFD54F"
            else -> "#060D17"
        }
        Feature.fromGeometry(Point.fromLngLat(t.longitude, t.latitude)).apply {
            addStringProperty("towerKey", t.towerKey)
            addStringProperty("color", hexColor)
            addStringProperty("strokeColor", strokeHex)
            addStringProperty("label", "${t.technology.take(6)} · ${t.cellId}")
            addBooleanProperty("selected", t.towerKey == selectedTowerKey)
        }
    }
    style.getSourceAs<GeoJsonSource>(SRC_TOWERS)?.setGeoJson(FeatureCollection.fromFeatures(towerFeatures))

    val userFeatures = if (userLocation != null) {
        listOf(Feature.fromGeometry(Point.fromLngLat(userLocation.longitude, userLocation.latitude)))
    } else {
        emptyList()
    }
    style.getSourceAs<GeoJsonSource>(SRC_USER)?.setGeoJson(FeatureCollection.fromFeatures(userFeatures))
}

@Composable
private fun TowerDetailDialog(
    tower: CellTowerEntity,
    distanceMeters: Double,
    bearingDeg: Float,
    liveCell: CellMeasurement?,
    hasCellPermissions: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onReadPhoneCell: () -> Unit,
    onSaveMeasurement: () -> Unit,
    onAlignAntenna: () -> Unit,
    onNavigateExternal: () -> Unit
) {
    val cellMatches = liveCell != null && liveCell.cellId != "N/D" && tower.cellId != "N/D" && liveCell.cellId == tower.cellId
    val pciMatches = liveCell?.pci != null && tower.pci != null && liveCell.pci == tower.pci
    val mccMncMatches = liveCell?.mcc != null && tower.mcc != null && liveCell.mcc == tower.mcc && liveCell.mnc == tower.mnc
    val anyExactIdMatch = cellMatches || pciMatches

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("${tower.operatorName} · ${tower.technology}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (tower.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = "Favorita",
                        tint = if (tower.isFavorite) AmberWarn else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Honest DB vs active cell disclaimer
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AmberWarn.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "Registro de base de datos (${tower.sourceName}). Aparecer en el mapa no garantiza que la estación esté activa o que el teléfono esté conectado a ella.",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(8.dp)
                    )
                }

                MetricPairRow("Cell ID", tower.cellId)
                MetricPairRow("MCC / MNC", "${tower.mcc ?: "N/D"} / ${tower.mnc ?: "N/D"}")
                MetricPairRow("LAC / TAC", tower.lacOrTac?.toString() ?: "N/D")
                MetricPairRow("PCI", tower.pci?.toString() ?: "N/D")
                MetricPairRow("Tecnología", tower.technology)
                MetricPairRow("Banda", tower.band)
                MetricPairRow("Frecuencia", tower.frequencyMHz?.let { "${it.toInt()} MHz" } ?: "N/D")
                MetricPairRow("Operador", tower.operatorName)
                MetricPairRow("Coordenadas", String.format(Locale.US, "%.5f, %.5f", tower.latitude, tower.longitude))
                MetricPairRow("Distancia aprox.", "${DeviceLocationProvider.formatDistance(distanceMeters)} (${bearingDeg.toInt()}°)")
                MetricPairRow("Radio / Muestras", "${tower.rangeMeters?.let { "$it m" } ?: "N/D"} / ${tower.samples?.toString() ?: "N/D"}")
                MetricPairRow("Fuente", tower.sourceName)
                MetricPairRow("Actualización", tower.updatedAtText)
                MetricPairRow("Confianza ubicación", tower.confidenceLabel)

                // Live Phone Cellular Analyzer Comparison
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, if (anyExactIdMatch) SignalGreen else TechCyan.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Celda Real Detectada (Teléfono)", style = MaterialTheme.typography.labelMedium, color = TechCyan)
                            TextButton(onClick = onReadPhoneCell) {
                                Text(if (hasCellPermissions) "Leer" else "Permiso")
                            }
                        }
                        if (liveCell == null || !liveCell.isRealDeviceReading) {
                            Text(
                                liveCell?.statusNote ?: "Pulse Leer para comparar con TelephonyManager real.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            MetricPairRow("Teléfono Cell ID / PCI", "${liveCell.cellId} / ${liveCell.pci ?: "N/D"}")
                            MetricPairRow("Teléfono MCC / MNC / TAC", "${liveCell.mcc ?: "N/D"} / ${liveCell.mnc ?: "N/D"} / ${liveCell.lacOrTac ?: "N/D"}")
                            MetricPairRow("Señal Medida", "RSRP ${liveCell.rsrpDbm ?: "N/D"} dBm · SINR ${liveCell.sinrDb ?: "N/D"} dB (${liveCell.band})")
                            Text(
                                text = when {
                                    anyExactIdMatch -> "Coincidencia exacta de Cell ID o PCI con la celda del mapa."
                                    mccMncMatches -> "Mismo operador (MCC/MNC), pero Cell ID/PCI no coincide con esta ficha."
                                    else -> "Sin coincidencia confirmada con la celda servidora actual."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (anyExactIdMatch) SignalGreen else AmberWarn
                            )
                        }
                    }
                }

                // Action Buttons
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onSaveMeasurement, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Medición", maxLines = 1)
                    }
                    OutlinedButton(onClick = onAlignAntenna, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Orientar", maxLines = 1)
                    }
                }
                Button(
                    onClick = onNavigateExternal,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = TechCyan, contentColor = MaterialTheme.colorScheme.onPrimary)
                ) {
                    Icon(Icons.Filled.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Abrir Navegación Externa (${bearingDeg.toInt()}°)", fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
private fun LegendRow(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

private fun towerColorForTech(tech: String, sourceName: String): Color = when {
    tech.contains("5G", true) || tech.contains("NR", true) -> TechCyan
    tech.contains("4G", true) || tech.contains("LTE", true) -> ElectricBlue
    tech.contains("3G", true) -> AmberWarn
    tech.contains("2G", true) -> MetallicSilver
    sourceName.contains("OpenStreetMap", true) -> Color(0xFFB388FF)
    else -> TechCyan
}
