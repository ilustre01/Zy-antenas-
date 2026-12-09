package com.example.export_engine

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.antenna_engine.BuildLabGenerator
import com.example.domain.AntennaDesignSpec
import com.example.domain.CellMeasurement
import com.example.domain.SimulationResultModel
import com.example.security.LocalCryptoManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

data class ExportArtifact(
    val file: File,
    val formatName: String,
    val mimeType: String,
    val sha256: String
)

object TechnicalExportEngine {

    private fun ensureExportDir(context: Context): File {
        return File(context.filesDir, "exports").apply { mkdirs() }
    }

    private fun safeSlug(name: String): String =
        name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "antenna" }

    fun exportTechnicalPdf(
        context: Context,
        spec: AntennaDesignSpec,
        sim: SimulationResultModel?
    ): ExportArtifact {
        val buildPlan = BuildLabGenerator.generateBuildPlan(spec)
        val outFile = File(ensureExportDir(context), "${safeSlug(spec.input.modelName)}_plano.pdf")
        try {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 portrait
            val page = doc.startPage(pageInfo)
            val c: Canvas = page.canvas

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(6, 28, 48)
                textSize = 18f
                isFakeBoldText = true
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(0, 128, 128)
                textSize = 11f
                isFakeBoldText = true
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 40, 50)
                textSize = 10f
            }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(18, 86, 136)
                strokeWidth = 2f
                style = Paint.Style.STROKE
            }
            val gridPaint = Paint().apply {
                color = Color.rgb(225, 236, 245)
                strokeWidth = 0.8f
            }

            // Header
            val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
            c.drawText("ZY ANTENNA LAB — PLANO TÉCNICO DE INGENIERÍA", 36f, 42f, titlePaint)
            c.drawText("Proyecto: ${spec.input.modelName}   |   Fecha: $dateStr   |   100% Offline", 36f, 60f, subPaint)
            c.drawLine(36f, 70f, 559f, 70f, linePaint)

            // Key RF Specs (Calculated vs Simulated)
            var y = 92f
            val specsLines = listOf(
                "Tipo: ${spec.input.antennaType.displayNameEs}   |   Frecuencia: ${spec.input.targetFreqMHz} MHz (λ = ${spec.wavelengthMm} mm)",
                "Material: ${spec.input.material.displayNameEs} (Ø ${spec.input.conductorDiameterMm} mm)   |   Polarización: ${spec.polarization.labelEs}",
                "[CALCULADO] Ganancia est.: ${spec.estimatedGainDbi ?: "N/D"} dBi   |   Longitud total: ${spec.totalLengthMm} mm   |   Ancho: ${spec.totalWidthMm} mm",
                "[CALCULADO] Reflector: ${spec.reflectorDimensionMm} mm   |   Excitado: ${spec.drivenDimensionMm} mm   |   Impedancia: ${spec.feedImpedanceOhm} Ω",
                if (sim != null) "[SIMULADO] Resonancia: ${sim.resonantFreqMHz} MHz   |   Min ROE: ${sim.minVswr}:1   |   Min S11: ${sim.minS11Db} dB   |   F/B: ${sim.frontToBackDb} dB"
                else "[SIMULADO] Sin simulación ejecutada."
            )
            specsLines.forEach { line ->
                c.drawText(line, 36f, y, bodyPaint)
                y += 16f
            }

            // Technical 2D Blueprint Box
            val boxTop = y + 10f
            val boxBottom = boxTop + 210f
            val boxLeft = 36f
            val boxRight = 559f
            c.drawRect(boxLeft, boxTop, boxRight, boxBottom, linePaint)
            var gx = boxLeft + 20f
            while (gx < boxRight) {
                c.drawLine(gx, boxTop, gx, boxBottom, gridPaint)
                gx += 20f
            }
            var gy = boxTop + 20f
            while (gy < boxBottom) {
                c.drawLine(boxLeft, gy, boxRight, gy, gridPaint)
                gy += 20f
            }

            // Project 3D segments onto top-down X-Z blueprint inside the box
            val minZ = spec.segments3D.minOfOrNull { minOf(it.start.z, it.end.z) } ?: -100f
            val maxZ = spec.segments3D.maxOfOrNull { maxOf(it.start.z, it.end.z) } ?: 100f
            val minX = spec.segments3D.minOfOrNull { minOf(it.start.x, it.end.x, it.start.y, it.end.y) } ?: -100f
            val maxX = spec.segments3D.maxOfOrNull { maxOf(it.start.x, it.end.x, it.start.y, it.end.y) } ?: 100f
            val spanZ = (maxZ - minZ).coerceAtLeast(40f)
            val spanX = (maxX - minX).coerceAtLeast(40f)
            val scale = minOf((boxRight - boxLeft - 60f) / spanZ, (boxBottom - boxTop - 50f) / spanX)
            val cx = (boxLeft + boxRight) / 2f
            val cy = (boxTop + boxBottom) / 2f
            val midZ = (minZ + maxZ) / 2f

            val segPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(10, 45, 90)
                strokeWidth = 3f
            }
            spec.segments3D.forEach { seg ->
                val x1 = cx + (seg.start.z - midZ) * scale
                val x2 = cx + (seg.end.z - midZ) * scale
                val p1 = if (kotlin.math.abs(seg.start.y - seg.end.y) > kotlin.math.abs(seg.start.x - seg.end.x)) seg.start.y else seg.start.x
                val p2 = if (kotlin.math.abs(seg.start.y - seg.end.y) > kotlin.math.abs(seg.start.x - seg.end.x)) seg.end.y else seg.end.x
                val y1 = cy + p1 * scale
                val y2 = cy + p2 * scale
                c.drawLine(x1, y1, x2, y2, segPaint)
            }
            c.drawText("Cota Largo: ${buildPlan.totalLengthCm} cm   |   Cota Ancho: ${buildPlan.totalWidthCm} cm", boxLeft + 10f, boxBottom - 10f, subPaint)

            // BOM Table
            y = boxBottom + 24f
            c.drawText("LISTA DE MATERIALES Y CORTES (BOM)", 36f, y, subPaint)
            y += 16f
            buildPlan.materials.take(12).forEach { m ->
                val cut = if (m.cutDimensionMm > 0) "${m.cutDimensionMm} mm" else "-"
                c.drawText("• ${m.itemNameEs}  |  Corte: $cut  |  Cant: ${m.quantity} ${m.unit}  (${m.specification})", 36f, y, bodyPaint)
                y += 14f
            }

            // Assembly & Safety
            y += 10f
            c.drawText("NOTAS DE MONTAJE Y SEGURIDAD", 36f, y, subPaint)
            y += 16f
            buildPlan.assemblyStepsEs.take(5).forEach { step ->
                if (y < 810f) {
                    c.drawText(step.take(96), 36f, y, bodyPaint)
                    y += 13f
                }
            }

            doc.finishPage(page)
            outFile.outputStream().use { doc.writeTo(it) }
            doc.close()
        } catch (_: Throwable) {
            // Pure-Kotlin PDF 1.4 fallback when native PdfDocument is unavailable in headless environments
            val safeLines = listOf(
                "ZY ANTENNA LAB - PLANO TECNICO",
                "Modelo: ${spec.input.modelName} | Freq: ${spec.input.targetFreqMHz} MHz",
                "Longitud: ${buildPlan.totalLengthCm} cm | Ancho: ${buildPlan.totalWidthCm} cm",
                "Reflector: ${spec.reflectorDimensionMm} mm | Excitado: ${spec.drivenDimensionMm} mm"
            ) + buildPlan.materials.take(8).map { "${it.itemNameEs}: ${it.cutDimensionMm} mm x${it.quantity}" }
            val streamText = buildString {
                appendLine("BT /F1 11 Tf 40 780 Td 16 TL")
                safeLines.forEach { ln ->
                    val esc = ln.replace("(", "[").replace(")", "]").replace("\\", "/")
                    appendLine("($esc) Tj T*")
                }
                appendLine("ET")
            }
            val pdfContent = buildString {
                appendLine("%PDF-1.4")
                appendLine("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj")
                appendLine("2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj")
                appendLine("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >> endobj")
                appendLine("4 0 obj << /Length ${streamText.length} >> stream")
                append(streamText)
                appendLine("endstream endobj")
                appendLine("5 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj")
                appendLine("xref\n0 6\n0000000000 65535 f \ntrailer << /Size 6 /Root 1 0 R >>\nstartxref\n0\n%%EOF")
            }
            outFile.writeText(pdfContent)
        }
        return ExportArtifact(outFile, "PDF Técnico", "application/pdf", LocalCryptoManager.sha256Hex(outFile.readBytes()))
    }

    fun exportDxf2D(context: Context, spec: AntennaDesignSpec): ExportArtifact {
        val sb = StringBuilder()
        sb.appendLine("0\nSECTION\n2\nHEADER\n0\nENDSEC")
        sb.appendLine("0\nSECTION\n2\nENTITIES")
        spec.segments3D.forEach { seg ->
            val y1 = if (kotlin.math.abs(seg.start.y - seg.end.y) > kotlin.math.abs(seg.start.x - seg.end.x)) seg.start.y else seg.start.x
            val y2 = if (kotlin.math.abs(seg.start.y - seg.end.y) > kotlin.math.abs(seg.start.x - seg.end.x)) seg.end.y else seg.end.x
            sb.appendLine("0\nLINE\n8\n${seg.role.name}\n10\n${seg.start.z}\n20\n$y1\n30\n0.0\n11\n${seg.end.z}\n21\n$y2\n31\n0.0")
        }
        sb.appendLine("0\nENDSEC\n0\nEOF")
        val file = File(ensureExportDir(context), "${safeSlug(spec.input.modelName)}.dxf")
        file.writeText(sb.toString())
        return ExportArtifact(file, "DXF CAD 2D", "application/dxf", LocalCryptoManager.sha256Hex(file.readBytes()))
    }

    fun exportStl3D(context: Context, spec: AntennaDesignSpec): ExportArtifact {
        // ASCII STL converting each cylindrical segment into an approximated square-prism mesh (12 triangles per segment)
        val sb = StringBuilder()
        sb.appendLine("solid ${safeSlug(spec.input.modelName)}")
        spec.segments3D.forEach { seg ->
            val r = (seg.diameterMm / 2f).coerceAtLeast(1.0f)
            val dx = seg.end.x - seg.start.x
            val dy = seg.end.y - seg.start.y
            val dz = seg.end.z - seg.start.z
            val len = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
            // Build orthogonal basis
            val ux = dx / len; val uy = dy / len; val uz = dz / len
            val px = if (kotlin.math.abs(ux) < 0.8f) 1f else 0f
            val py = if (kotlin.math.abs(ux) < 0.8f) 0f else 1f
            val pz = 0f
            // v1 = u x p
            var v1x = uy * pz - uz * py
            var v1y = uz * px - ux * pz
            var v1z = ux * py - uy * px
            val v1l = kotlin.math.sqrt(v1x * v1x + v1y * v1y + v1z * v1z).coerceAtLeast(0.001f)
            v1x = (v1x / v1l) * r; v1y = (v1y / v1l) * r; v1z = (v1z / v1l) * r
            val v2x = (uy * v1z - uz * v1y)
            val v2y = (uz * v1x - ux * v1z)
            val v2z = (ux * v1y - uy * v1x)

            val s = seg.start; val e = seg.end
            val cStart = listOf(
                floatArrayOf(s.x + v1x, s.y + v1y, s.z + v1z),
                floatArrayOf(s.x + v2x, s.y + v2y, s.z + v2z),
                floatArrayOf(s.x - v1x, s.y - v1y, s.z - v1z),
                floatArrayOf(s.x - v2x, s.y - v2y, s.z - v2z)
            )
            val cEnd = listOf(
                floatArrayOf(e.x + v1x, e.y + v1y, e.z + v1z),
                floatArrayOf(e.x + v2x, e.y + v2y, e.z + v2z),
                floatArrayOf(e.x - v1x, e.y - v1y, e.z - v1z),
                floatArrayOf(e.x - v2x, e.y - v2y, e.z - v2z)
            )
            fun facet(a: FloatArray, b: FloatArray, c: FloatArray) {
                sb.appendLine("  facet normal 0 0 1")
                sb.appendLine("    outer loop")
                sb.appendLine("      vertex ${a[0]} ${a[1]} ${a[2]}")
                sb.appendLine("      vertex ${b[0]} ${b[1]} ${b[2]}")
                sb.appendLine("      vertex ${c[0]} ${c[1]} ${c[2]}")
                sb.appendLine("    endloop")
                sb.appendLine("  endfacet")
            }
            for (i in 0..3) {
                val j = (i + 1) % 4
                facet(cStart[i], cStart[j], cEnd[j])
                facet(cStart[i], cEnd[j], cEnd[i])
            }
            facet(cStart[0], cStart[2], cStart[1])
            facet(cStart[0], cStart[3], cStart[2])
            facet(cEnd[0], cEnd[1], cEnd[2])
            facet(cEnd[0], cEnd[2], cEnd[3])
        }
        sb.appendLine("endsolid ${safeSlug(spec.input.modelName)}")
        val file = File(ensureExportDir(context), "${safeSlug(spec.input.modelName)}.stl")
        file.writeText(sb.toString())
        return ExportArtifact(file, "STL 3D", "model/stl", LocalCryptoManager.sha256Hex(file.readBytes()))
    }

    fun exportMeasurementsCsv(context: Context, measurements: List<CellMeasurement>): ExportArtifact {
        val sb = StringBuilder()
        sb.appendLine("timestamp,technology,band,freq_mhz,rsrp_dbm,rsrq_db,rssi_dbm,sinr_db,pci,cell_id,operator,azimuth_deg,real_hw,note")
        measurements.forEach { m ->
            sb.appendLine("${m.timestamp},${m.technology},\"${m.band}\",${m.frequencyMHz ?: ""},${m.rsrpDbm ?: ""},${m.rsrqDb ?: ""},${m.rssiDbm ?: ""},${m.sinrDb ?: ""},${m.pci ?: ""},\"${m.cellId}\",\"${m.operatorName}\",${m.azimuthDeg ?: ""},${m.isRealDeviceReading},\"${m.statusNote.replace("\"", "'")}\"")
        }
        val file = File(ensureExportDir(context), "zy_measurements_${System.currentTimeMillis()}.csv")
        file.writeText(sb.toString())
        return ExportArtifact(file, "CSV Mediciones", "text/csv", LocalCryptoManager.sha256Hex(file.readBytes()))
    }

    fun exportProjectJson(
        context: Context,
        spec: AntennaDesignSpec,
        sim: SimulationResultModel?
    ): ExportArtifact {
        val root = JSONObject().apply {
            put("app", "ZY ANTENNA LAB")
            put("exportedAt", System.currentTimeMillis())
            put("modelName", spec.input.modelName)
            put("antennaType", spec.input.antennaType.name)
            put("targetFreqMHz", spec.input.targetFreqMHz)
            put("wavelengthMm", spec.wavelengthMm)
            put("material", spec.input.material.name)
            put("conductorDiameterMm", spec.input.conductorDiameterMm)
            put("reflectorMm", spec.reflectorDimensionMm)
            put("drivenMm", spec.drivenDimensionMm)
            put("directorsMm", JSONArray(spec.directorDimensionsMm))
            put("spacingsMm", JSONArray(spec.elementSpacingsMm))
            put("estimatedGainDbi", spec.estimatedGainDbi)
            put("origin", spec.origin.name)
            if (sim != null) {
                put("simulation", JSONObject().apply {
                    put("origin", "SIMULATED")
                    put("solver", sim.solverName)
                    put("resonantFreqMHz", sim.resonantFreqMHz)
                    put("minVswr", sim.minVswr)
                    put("minS11Db", sim.minS11Db)
                    put("maxGainDbi", sim.maxGainDbi)
                })
            }
        }
        val file = File(ensureExportDir(context), "${safeSlug(spec.input.modelName)}.json")
        file.writeText(root.toString(2))
        return ExportArtifact(file, "JSON Proyecto", "application/json", LocalCryptoManager.sha256Hex(file.readBytes()))
    }
}
