package com.example.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppCopy
import com.example.domain.AntennaDesignSpec
import com.example.domain.BuildPlan
import com.example.export_engine.ExportArtifact
import com.example.presentation.components.TechnicalBlueprint2DCanvas
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.TechCyan

@Composable
fun BuildLabScreen(
    spec: AntennaDesignSpec,
    buildPlan: BuildPlan,
    lastExport: ExportArtifact?,
    onApplyStockNotes: (String) -> Unit,
    onSaveVersion: (String) -> Unit,
    onExport: (String) -> Unit,
    onShareArtifact: (ExportArtifact) -> Unit,
    onBack: () -> Unit
) {
    val copy = LocalAppCopy.current
    var stockNotes by remember { mutableStateOf("") }
    var versionTag by remember { mutableStateOf("v1.1-taller") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                }
                Text("Planos de Construcción", style = MaterialTheme.typography.titleLarge)
            }
            IconButton(onClick = { onSaveVersion(versionTag) }) {
                Icon(Icons.Filled.Save, contentDescription = "Guardar versión", tint = TechCyan)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 2D Blueprint Card matching reference image
            TechnicalBlueprint2DCanvas(
                spec = spec,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            )

            // Available materials input
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Materiales Disponibles & Versión", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = stockNotes,
                        onValueChange = { stockNotes = it },
                        label = { Text("Ej. Tubo aluminio 8 mm 2m, lámina 40x40 cm, LMR-240") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = versionTag,
                            onValueChange = { versionTag = it },
                            label = { Text("Etiqueta versión") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = { onApplyStockNotes(stockNotes) }) {
                            Text("Actualizar Plan")
                        }
                    }
                }
            }

            // BOM Table matching reference UI
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Lista de Materiales y Cortes", style = MaterialTheme.typography.titleMedium)
                    buildPlan.materials.forEachIndexed { idx, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.4f)) {
                                Text(item.itemNameEs, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(item.specification, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = if (item.cutDimensionMm > 0) "${item.cutDimensionMm} mm" else "-",
                                style = MaterialTheme.typography.labelMedium,
                                color = TechCyan,
                                modifier = Modifier.weight(0.6f)
                            )
                            Text(
                                text = "${item.quantity} ${item.unit}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (idx < buildPlan.materials.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        }
                    }
                }
            }

            // Tools & Assembly Steps
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Herramientas Necesarias", style = MaterialTheme.typography.titleMedium)
                    buildPlan.toolsRequiredEs.forEach { t ->
                        Text("• $t", style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Orden de Ensamblaje", style = MaterialTheme.typography.titleMedium)
                    buildPlan.assemblyStepsEs.forEach { s ->
                        Text(s, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // Technical & Safety Warnings
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = AmberWarn.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = AmberWarn)
                        Text(copy.safetyWarningTitle, style = MaterialTheme.typography.titleMedium, color = AmberWarn)
                    }
                    buildPlan.warningsEs.forEach { w ->
                        Text("• $w", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // Export Actions (PDF, DXF, STL, JSON)
            Button(
                onClick = { onExport("PDF") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("export_pdf_button"),
                colors = ButtonDefaults.buttonColors(containerColor = TechCyan, contentColor = MaterialTheme.colorScheme.onPrimary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Exportar PDF Técnico", fontWeight = FontWeight.Bold)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onExport("DXF") }, modifier = Modifier.weight(1f)) { Text("DXF 2D") }
                OutlinedButton(onClick = { onExport("STL") }, modifier = Modifier.weight(1f)) { Text("STL 3D") }
                OutlinedButton(onClick = { onExport("JSON") }, modifier = Modifier.weight(1f)) { Text("JSON") }
            }

            if (lastExport != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, TechCyan.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${lastExport.formatName}: ${lastExport.file.name}", style = MaterialTheme.typography.labelMedium)
                            Text("SHA-256: ${lastExport.sha256.take(18)}...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onShareArtifact(lastExport) }) {
                            Icon(Icons.Filled.Share, contentDescription = "Compartir archivo", tint = TechCyan)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
