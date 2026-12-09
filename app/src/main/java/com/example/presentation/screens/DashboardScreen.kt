package com.example.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppCopy
import com.example.domain.AntennaDesignSpec
import com.example.presentation.Routes
import com.example.presentation.components.OfflineStatusPill
import com.example.presentation.components.ZyLogoMark
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.TechCyan

private data class DashboardModuleTile(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val tag: String
)

@Composable
fun DashboardScreen(
    activeSpec: AntennaDesignSpec,
    projectCount: Int,
    isAppOnline: Boolean = false,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val copy = LocalAppCopy.current
    val modules = listOf(
        DashboardModuleTile(Routes.DESIGNER, copy.moduleDesigner, "11 geometrías RF", Icons.Filled.SettingsInputAntenna, TechCyan, "tile_designer"),
        DashboardModuleTile(Routes.ANALYZER, copy.moduleAnalyzer, "RSRP · SINR · Banda", Icons.Filled.CellTower, ElectricBlue, "tile_analyzer"),
        DashboardModuleTile(Routes.CELL_TOWER_MAP, copy.moduleCellTowerMap, "OpenCelliD · Mapa OSM", Icons.Filled.Map, SignalGreen, "tile_cell_tower_map"),
        DashboardModuleTile(Routes.MODEL_3D, copy.module3d, "Visor + Patrón RF", Icons.Filled.ViewInAr, TechCyan, "tile_3d"),
        DashboardModuleTile(Routes.RF_LAB, copy.moduleRfLab, "USB · BT · VNA/SCPI", Icons.Filled.Science, ElectricBlue, "tile_rf_lab"),
        DashboardModuleTile(Routes.BUILDER, copy.moduleBuilder, "Planos · BOM · PDF", Icons.Filled.Build, TechCyan, "tile_builder"),
        DashboardModuleTile(Routes.AI_ENGINEER, copy.moduleAi, "Optimización local", Icons.Filled.Psychology, Color(0xFF9C7BFF), "tile_ai")
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        // Brand Header matching reference image
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ZyLogoMark(size = 42.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)) {
                                append("ZY ANTENNA ")
                            }
                            withStyle(SpanStyle(color = TechCyan, fontWeight = FontWeight.Bold)) {
                                append("LAB")
                            }
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = copy.tagline,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = { onNavigate(Routes.SETTINGS) },
                modifier = Modifier.testTag("dashboard_settings_button")
            ) {
                Icon(Icons.Filled.Settings, contentDescription = copy.navSettings, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Diseño activo: ${activeSpec.input.modelName}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            OfflineStatusPill(
                isOnline = isAppOnline,
                onClick = { onNavigate(Routes.INTERNET_SOURCES) },
                modifier = Modifier.testTag("dashboard_connectivity_pill")
            )
        }

        Spacer(Modifier.height(14.dp))

        // 2x3 Main Module Grid
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 152.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(modules) { tile ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .testTag(tile.tag)
                        .clickable { onNavigate(tile.route) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(tile.accent.copy(alpha = 0.08f), Color.Transparent)
                                )
                            )
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = tile.icon,
                                contentDescription = tile.title,
                                tint = tile.accent,
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = tile.title,
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = tile.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Quick Utility Strip (Alignment + Smart Diagnostics)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_diagnostics_card")
                    .clickable { onNavigate(Routes.DIAGNOSTICS) },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, SignalGreen.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.HealthAndSafety, contentDescription = copy.moduleDiagnostics, tint = SignalGreen)
                    Column {
                        Text(copy.moduleDiagnostics, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text("Auditoría 5 puntos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_alignment_card")
                    .clickable { onNavigate(Routes.ALIGNMENT) },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, TechCyan.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Explore, contentDescription = copy.moduleAlignment, tint = TechCyan)
                    Column {
                        Text(copy.moduleAlignment, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text("$projectCount proyectos locales", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
