package com.example

import com.example.ai_engineer.LocalAiEngineer
import com.example.antenna_engine.AntennaPhysicsEngine
import com.example.antenna_engine.BuildLabGenerator
import com.example.antenna_engine.FrequencyBandCatalog
import com.example.core.PhysicsConstants
import com.example.domain.AntennaDesignInput
import com.example.domain.AntennaType
import com.example.domain.ConductorMaterial
import com.example.network.CellTowerDataSources
import com.example.network.MapTileProvider
import com.example.rf_engine.CellularSignalReader
import com.example.rf_engine.CoaxialLossCalculator
import com.example.rf_engine.DeviceLocationProvider
import com.example.security.InputValidator
import com.example.security.LocalCryptoManager
import com.example.security.ValidationResult
import com.example.simulation_engine.ElectromagneticSolver
import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AntennaPhysicsAndEnginesTest {

    @Test
    fun `wavelength calculation at 1800 MHz is physically accurate`() {
        val lambdaMm = PhysicsConstants.wavelengthMm(1800.0)
        assertEquals(166.55, lambdaMm, 0.2)
    }

    @Test
    fun `all 11 antenna geometries compute valid dimensions and 3D segments`() {
        AntennaType.entries.forEach { type ->
            val freq = 1800.0.coerceIn(type.minFreqMhz, type.maxFreqMhz)
            val spec = AntennaPhysicsEngine.calculateDesign(
                AntennaDesignInput(
                    modelName = "Test ${type.shortLabel}",
                    antennaType = type,
                    targetFreqMHz = freq,
                    upperFreqMHz = 2600.0,
                    conductorDiameterMm = 6.0,
                    material = ConductorMaterial.ALUMINUM_6063,
                    elementCount = 7
                )
            )
            assertTrue("Segments empty for $type", spec.segments3D.isNotEmpty())
            assertTrue("Driven dimension <= 0 for $type", spec.drivenDimensionMm > 0.0)
            assertTrue("Bandwidth <= 0 for $type", spec.estimatedBandwidthMHz > 0.0)
            val plan = BuildLabGenerator.generateBuildPlan(spec)
            assertTrue(plan.materials.isNotEmpty())
            assertTrue(plan.assemblyStepsEs.isNotEmpty())
        }
    }

    @Test
    fun `multiband verifier flags uncovered distant bands instead of assuming universal coverage`() {
        val report = FrequencyBandCatalog.evaluateMultibandCoverage(
            centerFreqMHz = 1800.0,
            estimatedBandwidthMHz = 150.0,
            targetBands = FrequencyBandCatalog.defaultBands.filter { it.id in listOf("LTE_B28", "LTE_B3", "NR_n78") }
        )
        assertTrue(report.uncoveredBands.any { it.id == "LTE_B28" })
        assertTrue(report.uncoveredBands.any { it.id == "NR_n78" })
    }

    @Test
    fun `coaxial calculator shows higher loss at higher frequencies and longer runs`() {
        val rg58 = CoaxialLossCalculator.defaultCables.first { it.name.contains("RG-58") }
        val lmr400 = CoaxialLossCalculator.defaultCables.first { it.name.contains("LMR-400") }
        val lossRg58 = CoaxialLossCalculator.calculateLoss(rg58, 2600.0, 10.0, 2, 0)
        val lossLmr400 = CoaxialLossCalculator.calculateLoss(lmr400, 2600.0, 10.0, 2, 0)
        assertTrue(lossRg58.totalLossDb > lossLmr400.totalLossDb * 2.0)
    }

    @Test
    fun `electromagnetic solver produces valid VSWR sweep and 360 degree radiation patterns`() {
        val spec = AntennaPhysicsEngine.calculateDesign(AntennaDesignInput())
        val sim = ElectromagneticSolver.runLocalSimulation(spec)
        assertEquals(360, sim.ePlanePatternDbi.size)
        assertEquals(360, sim.hPlanePatternDbi.size)
        assertTrue(sim.minVswr >= 1.0)
        assertTrue(sim.isLocalSimplified)
        val necDeck = ElectromagneticSolver.generateNec2Deck(spec)
        assertTrue(necDeck.contains("GW ") && necDeck.contains("FR "))
    }

    @Test
    fun `local AI engineer provides structured verification and never claims unbacked improvement`() {
        val spec = AntennaPhysicsEngine.calculateDesign(AntennaDesignInput())
        val resp = LocalAiEngineer.answerEngineeringQuery("¿Cómo mejorar señal rural?", spec, null, null, null)
        assertTrue(resp.datosUtilizados.isNotEmpty())
        assertTrue(resp.calculos.isNotEmpty())
        assertTrue(resp.suposiciones.isNotEmpty())
        assertTrue(resp.resultadoEsperado.contains("Sin medición", ignoreCase = true) || resp.nivelConfianzaPct > 0)

        val opt = LocalAiEngineer.optimizeDesign(spec.input)
        assertTrue((opt.optimizedSpec.estimatedGainDbi ?: 0.0) >= (opt.baselineSpec.estimatedGainDbi ?: 0.0))
    }

    @Test
    fun `security validator and AES-GCM encryption round-trip properly`() {
        assertTrue(InputValidator.validateFrequency(1800.0) is ValidationResult.Valid)
        assertTrue(InputValidator.validateFrequency(10.0) is ValidationResult.Invalid)
        assertFalse(InputValidator.validateLanHost("bad host name!"))
        assertTrue(InputValidator.validateLanHost("192.168.1.50"))

        val secret = "zy-test-key"
        val plain = "{\"project\":\"Yagi B3\"}".toByteArray()
        val enc = LocalCryptoManager.encrypt(plain, secret)
        val dec = LocalCryptoManager.decrypt(enc, secret)
        assertEquals(String(plain), String(dec))
    }

    @Test
    fun `earfcn mapping resolves LTE B3 correctly`() {
        val (band, freq) = CellularSignalReader.earfcnToLteBandFreq(1500)
        assertEquals("B3", band)
        assertNotNull(freq)
        assertEquals(1835.0, freq!!, 0.2)
    }

    @Test
    fun `opencellid csv parser works offline`() {
        val csv = """
            radio,mcc,net,area,cell,unit,lon,lat,range,samples,changeable,created,updated,averageSignal
            NR,334,20,1100,900123,0,-99.1332,19.4326,800,15,1,1700000000,1730000000,-85
        """.trimIndent()
        val csvList = CellTowerDataSources.parseOpenCellIdCsvStream(ByteArrayInputStream(csv.toByteArray()))
        assertEquals(1, csvList.size)
        assertEquals("5G NR", csvList.first().technology)
        assertEquals("Telcel", csvList.first().operatorName)
        assertEquals("CSV OpenCelliD Local", csvList.first().sourceName)
    }

    @Test
    fun `maplibre style json and geo distance bearing calculations are accurate`() {
        val style = MapTileProvider.OSM_DARK.buildMapLibreStyleJson()
        assertTrue(style.contains("basemaps.cartocdn.com"))
        assertTrue(style.contains("\"type\": \"raster\""))

        val dist = DeviceLocationProvider.distanceMeters(40.0, -3.0, 40.0, -3.0)
        assertEquals(0.0, dist, 0.1)

        val bearingNorth = DeviceLocationProvider.bearingDegrees(40.0, -3.0, 41.0, -3.0)
        assertEquals(0f, bearingNorth, 0.5f)

        val bearingEast = DeviceLocationProvider.bearingDegrees(0.0, 0.0, 0.0, 1.0)
        assertEquals(90f, bearingEast, 0.5f)

        val pt = DeviceLocationProvider.parseDirectCoordinates("19.4326, -99.1332")
        assertNotNull(pt)
        assertEquals(19.4326, pt!!.latitude, 0.0001)
        assertNull(DeviceLocationProvider.parseDirectCoordinates("Ciudad de México"))
    }
}
