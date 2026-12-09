package com.example.network

import com.example.core.AppLogger
import com.example.database.CellTowerEntity
import com.example.rf_engine.GeoPoint
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.cos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

enum class MapTileProvider(
    val id: String,
    val displayName: String,
    val tileUrlTemplate: String,
    val attribution: String
) {
    OSM_DARK(
        "osm_dark",
        "Carto Dark (Basado en OpenStreetMap)",
        "https://basemaps.cartocdn.com/dark_all/{z}/{x}/{y}.png",
        "© OpenStreetMap contributors · © CARTO"
    ),
    OSM_STANDARD(
        "osm_standard",
        "OpenStreetMap Estándar",
        "https://tile.openstreetmap.org/{z}/{x}/{y}.png",
        "© OpenStreetMap contributors"
    ),
    OPEN_TOPO(
        "osm_topo",
        "OpenTopoMap (Relieve RF / OSM)",
        "https://tile.opentopomap.org/{z}/{x}/{y}.png",
        "© OpenStreetMap contributors · © OpenTopoMap"
    );

    fun buildMapLibreStyleJson(): String = """
        {
          "version": 8,
          "name": "$displayName",
          "sources": {
            "osm_raster": {
              "type": "raster",
              "tiles": ["$tileUrlTemplate"],
              "tileSize": 256,
              "attribution": "$attribution"
            }
          },
          "layers": [
            {
              "id": "osm_raster_layer",
              "type": "raster",
              "source": "osm_raster",
              "minzoom": 0,
              "maxzoom": 19
            }
          ]
        }
    """.trimIndent()

    companion object {
        fun fromId(id: String): MapTileProvider = entries.firstOrNull { it.id == id } ?: OSM_DARK
    }
}

enum class TowerDataSourceMode(
    val id: String,
    val displayNameEs: String,
    val quotaDescriptionEs: String
) {
    OPENCELLID_AND_OSM(
        "opencellid_osm",
        "OpenCelliD + OpenStreetMap Overpass",
        "OpenCelliD: plan gratuito limitado (~1,000 req/día y área máx. ~4 km²/consulta, requiere token gratuito). OSM Overpass: gratuito sin clave."
    ),
    OSM_OVERPASS_ONLY(
        "osm_overpass_only",
        "Solo OpenStreetMap Overpass (Sin clave API)",
        "Gratuito y abierto sin clave API (respetar uso razonable; muestra mástiles/torres físicas registradas en OSM)."
    ),
    OPENCELLID_ONLY(
        "opencellid_only",
        "Solo OpenCelliD (Celdas MCC/MNC/CID)",
        "Plan gratuito de OpenCelliD (~1,000 consultas/día, caja de búsqueda máx. ~4 km²; requiere token gratuito)."
    );

    companion object {
        fun fromId(id: String): TowerDataSourceMode = entries.firstOrNull { it.id == id } ?: OPENCELLID_AND_OSM
    }
}

data class TowerQueryResult(
    val towers: List<CellTowerEntity>,
    val sourceSummary: String,
    val fromCache: Boolean,
    val openCellIdCallMade: Boolean,
    val warnings: List<String> = emptyList(),
    val error: String? = null
)

object CellTowerDataSources {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .build()

    private const val USER_AGENT = "ZYAntennaLab-Android/1.0 (RF Engineering Offline-First)"

    /** Free OpenStreetMap Nominatim Geocoder (no API key required) */
    suspend fun geocodeAddressOrCity(query: String): Result<Pair<GeoPoint, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "https://nominatim.openstreetmap.org/search?format=json&limit=1&q=$encoded"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept-Language", "es,en")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Nominatim HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                val arr = org.json.JSONArray(body)
                if (arr.length() == 0) error("Ubicación no encontrada en OpenStreetMap")
                val obj = arr.getJSONObject(0)
                val lat = obj.getDouble("lat")
                val lon = obj.getDouble("lon")
                val name = obj.optString("display_name", query)
                GeoPoint(lat, lon, providerName = "OSM Nominatim", isRealFix = false) to name
            }
        }.onFailure {
            AppLogger.warn("CellTowerSources", "Geocoding error: ${it.message}")
        }
    }

    /**
     * Queries OpenCelliD free getInArea API.
     * Note: OpenCelliD free tier enforces ~4 sq km max area per request (~0.018 deg span).
     */
    suspend fun fetchFromOpenCellId(
        apiKey: String,
        centerLat: Double,
        centerLon: Double,
        requestedRadiusMeters: Int
    ): Result<List<CellTowerEntity>> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "Falta clave API gratuita de OpenCelliD" }
            // Clamp BBOX to <= ~1.9 km x 1.9 km (~3.6 km²) to stay within OpenCelliD free 4 km² area limit
            val clampedHalfKm = (requestedRadiusMeters / 1000.0).coerceIn(0.3, 0.95)
            val latDelta = clampedHalfKm / 111.32
            val lonDelta = clampedHalfKm / (111.32 * cos(Math.toRadians(centerLat)).coerceAtLeast(0.2))
            val minLat = centerLat - latDelta
            val maxLat = centerLat + latDelta
            val minLon = centerLon - lonDelta
            val maxLon = centerLon + lonDelta

            val bbox = String.format(Locale.US, "%.6f,%.6f,%.6f,%.6f", minLat, minLon, maxLat, maxLon)
            val url = "https://opencellid.org/cell/getInArea?key=${URLEncoder.encode(apiKey.trim(), "UTF-8")}&BBOX=$bbox&format=json&limit=50"
            val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("OpenCelliD HTTP ${resp.code}: ${raw.take(120)}")
                }
                parseOpenCellIdJson(raw)
            }
        }.onFailure {
            AppLogger.warn("OpenCelliD", "Error OpenCelliD: ${it.message}")
        }
    }

    fun parseOpenCellIdJson(jsonText: String): List<CellTowerEntity> {
        val root = JSONObject(jsonText)
        if (root.has("error")) {
            throw IllegalStateException("OpenCelliD: ${root.optString("error")}")
        }
        val cells = root.optJSONArray("cells") ?: return emptyList()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val result = mutableListOf<CellTowerEntity>()
        for (i in 0 until cells.length()) {
            val c = cells.getJSONObject(i)
            val radioRaw = c.optString("radio", "").uppercase(Locale.US)
            val tech = when (radioRaw) {
                "NR", "5G" -> "5G NR"
                "LTE" -> "4G LTE"
                "UMTS", "WCDMA", "HSPA" -> "3G"
                "GSM" -> "2G"
                else -> radioRaw.ifBlank { "Desconocida" }
            }
            val mcc = c.optInt("mcc", -1).takeIf { it > 0 }
            val mnc = c.optInt("mnc", -1).takeIf { it >= 0 }
            val lac = c.optInt("lac", -1).takeIf { it >= 0 }
            val cellId = c.optLong("cellid", -1L).takeIf { it > 0 }?.toString()
                ?: c.optString("cellId", "N/D")
            val lat = c.optDouble("lat", Double.NaN)
            val lon = c.optDouble("lon", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) continue
            val samples = c.optInt("samples", 0).takeIf { it > 0 }
            val range = c.optInt("range", 0).takeIf { it > 0 }
            val updatedEpoch = c.optLong("updated", 0L)
            val updatedText = if (updatedEpoch > 0L) sdf.format(Date(updatedEpoch * 1000L)) else "N/D"
            val confidence = when {
                (samples ?: 0) >= 20 -> "Alta ($samples muestras)"
                (samples ?: 0) >= 5 -> "Media ($samples muestras)"
                samples != null -> "Baja ($samples muestras)"
                else -> "Estimada (OpenCelliD)"
            }
            val operator = lookupOperatorName(mcc, mnc)
            result += CellTowerEntity(
                towerKey = "ocid_${mcc ?: 0}_${mnc ?: 0}_${lac ?: 0}_$cellId",
                cellId = cellId,
                mcc = mcc,
                mnc = mnc,
                lacOrTac = lac,
                pci = null, // OpenCelliD getInArea usually does not include PCI
                technology = tech,
                band = "N/D (OpenCelliD)",
                frequencyMHz = null,
                operatorName = operator,
                latitude = lat,
                longitude = lon,
                rangeMeters = range,
                samples = samples,
                sourceName = "OpenCelliD",
                updatedAtText = updatedText,
                confidenceLabel = confidence
            )
        }
        return result
    }

    /**
     * Queries free OpenStreetMap Overpass API (no API key required) for mapped telecom masts/towers.
     */
    suspend fun fetchFromOsmOverpass(
        centerLat: Double,
        centerLon: Double,
        radiusMeters: Int
    ): Result<List<CellTowerEntity>> = withContext(Dispatchers.IO) {
        runCatching {
            val safeRadius = radiusMeters.coerceIn(500, 25_000)
            val overpassQuery = """
                [out:json][timeout:18];
                (
                  node["man_made"="mast"]["tower:type"="communication"](around:$safeRadius,$centerLat,$centerLon);
                  node["man_made"="tower"]["tower:type"="communication"](around:$safeRadius,$centerLat,$centerLon);
                  node["communication:mobile_phone"="yes"](around:$safeRadius,$centerLat,$centerLon);
                  way["man_made"="mast"]["tower:type"="communication"](around:$safeRadius,$centerLat,$centerLon);
                  way["man_made"="tower"]["tower:type"="communication"](around:$safeRadius,$centerLat,$centerLon);
                );
                out center 60;
            """.trimIndent()
            val body = ("data=" + URLEncoder.encode(overpassQuery, "UTF-8"))
                .toRequestBody("application/x-www-form-urlencoded".toMediaType())
            val req = Request.Builder()
                .url("https://overpass-api.de/api/interpreter")
                .header("User-Agent", USER_AGENT)
                .post(body)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Overpass HTTP ${resp.code}")
                val jsonText = resp.body?.string().orEmpty()
                parseOverpassJson(jsonText)
            }
        }.onFailure {
            AppLogger.warn("OSMOverpass", "Error Overpass API: ${it.message}")
        }
    }

    fun parseOverpassJson(jsonText: String): List<CellTowerEntity> {
        val root = JSONObject(jsonText)
        val elements = root.optJSONArray("elements") ?: return emptyList()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val out = mutableListOf<CellTowerEntity>()
        for (i in 0 until elements.length()) {
            val el = elements.getJSONObject(i)
            val id = el.optLong("id", 0L)
            val type = el.optString("type", "node")
            val center = el.optJSONObject("center")
            val lat = center?.optDouble("lat", Double.NaN) ?: el.optDouble("lat", Double.NaN)
            val lon = center?.optDouble("lon", Double.NaN) ?: el.optDouble("lon", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) continue
            val tags = el.optJSONObject("tags")
            val operator = tags?.optString("operator")?.takeIf { it.isNotBlank() }
                ?: tags?.optString("name")?.takeIf { it.isNotBlank() }
                ?: "Mástil Telecom OSM"
            val refId = tags?.optString("ref")?.takeIf { it.isNotBlank() } ?: "OSM-$id"
            val isMobile = tags?.optString("communication:mobile_phone") == "yes"
            val tech = when {
                tags?.optString("communication:5g") == "yes" -> "5G NR"
                tags?.optString("communication:lte") == "yes" -> "4G LTE"
                isMobile -> "Infraestructura Móvil OSM"
                else -> "Torre Telecom OSM"
            }
            out += CellTowerEntity(
                towerKey = "osm_${type}_$id",
                cellId = refId,
                mcc = null,
                mnc = null,
                lacOrTac = null,
                pci = null,
                technology = tech,
                band = "N/D (solo mapa físico)",
                frequencyMHz = null,
                operatorName = operator,
                latitude = lat,
                longitude = lon,
                rangeMeters = null,
                samples = null,
                sourceName = "OpenStreetMap Overpass",
                updatedAtText = today,
                confidenceLabel = "Ubicación física mapeada (OSM)"
            )
        }
        return out
    }

    /** Parses standard OpenCelliD CSV lines for 100% offline local cell database imports */
    fun parseOpenCellIdCsvStream(input: InputStream, maxRows: Int = 5000): List<CellTowerEntity> {
        val reader = BufferedReader(InputStreamReader(input))
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val out = mutableListOf<CellTowerEntity>()
        var line: String?
        while (reader.readLine().also { line = it } != null && out.size < maxRows) {
            val raw = line?.trim() ?: continue
            if (raw.isEmpty() || raw.startsWith("radio", ignoreCase = true)) continue
            val cols = raw.split(',')
            if (cols.size < 8) continue
            val radio = cols[0].uppercase(Locale.US)
            val mcc = cols[1].toIntOrNull()
            val mnc = cols[2].toIntOrNull()
            val lac = cols[3].toIntOrNull()
            val cellId = cols[4]
            val lon = cols[6].toDoubleOrNull() ?: continue
            val lat = cols[7].toDoubleOrNull() ?: continue
            val range = cols.getOrNull(8)?.toIntOrNull()
            val samples = cols.getOrNull(9)?.toIntOrNull()
            val updated = cols.getOrNull(12)?.toLongOrNull()?.let { sdf.format(Date(it * 1000L)) } ?: "CSV Local"
            val tech = when (radio) {
                "NR", "5G" -> "5G NR"
                "LTE" -> "4G LTE"
                "UMTS" -> "3G"
                "GSM" -> "2G"
                else -> radio
            }
            out += CellTowerEntity(
                towerKey = "csv_${mcc ?: 0}_${mnc ?: 0}_${lac ?: 0}_$cellId",
                cellId = cellId,
                mcc = mcc,
                mnc = mnc,
                lacOrTac = lac,
                pci = null,
                technology = tech,
                band = "N/D (CSV OpenCelliD)",
                frequencyMHz = null,
                operatorName = lookupOperatorName(mcc, mnc),
                latitude = lat,
                longitude = lon,
                rangeMeters = range,
                samples = samples,
                sourceName = "CSV OpenCelliD Local",
                updatedAtText = updated,
                confidenceLabel = samples?.let { "CSV ($it muestras)" } ?: "CSV Local"
            )
        }
        return out
    }

    fun lookupOperatorName(mcc: Int?, mnc: Int?): String {
        if (mcc == null || mnc == null) return "Operador N/D"
        return when (mcc to mnc) {
            // Spain (214)
            214 to 1 -> "Vodafone ES"
            214 to 3 -> "Orange ES"
            214 to 4 -> "Yoigo"
            214 to 7 -> "Movistar ES"
            // Mexico (334)
            334 to 20 -> "Telcel"
            334 to 50 -> "AT&T MX"
            334 to 30, 334 to 3 -> "Movistar MX"
            // Colombia (732)
            732 to 101 -> "Claro CO"
            732 to 123 -> "Movistar CO"
            732 to 103 -> "Tigo CO"
            // Argentina (722)
            722 to 310 -> "Claro AR"
            722 to 70 -> "Movistar AR"
            722 to 34 -> "Personal AR"
            // Chile (730)
            730 to 1 -> "Entel CL"
            730 to 2 -> "Movistar CL"
            730 to 3 -> "Claro CL"
            // Peru (716)
            716 to 6 -> "Movistar PE"
            716 to 10 -> "Claro PE"
            716 to 17 -> "Entel PE"
            // USA (310/311)
            310 to 260 -> "T-Mobile US"
            310 to 410 -> "AT&T US"
            311 to 480 -> "Verizon"
            else -> "MCC $mcc · MNC $mnc"
        }
    }
}
