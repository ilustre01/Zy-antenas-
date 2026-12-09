package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.antenna_engine.AntennaPhysicsEngine
import com.example.core.ModuleOperationalState
import com.example.core.SystemDiagnosticsEngine
import com.example.data.AppSettingsState
import com.example.database.AntennaProjectEntity
import com.example.database.CellTowerEntity
import com.example.database.TowerMeasurementEntity
import com.example.database.TowerSearchHistoryEntity
import com.example.database.ZyAntennaDatabase
import com.example.domain.AntennaDesignInput
import com.example.export_engine.TechnicalExportEngine
import com.example.network.CellTowerDataSources
import com.example.network.ConnectivitySnapshot
import com.example.network.NetworkConnectivityManager
import com.example.network.NetworkTransportKind
import com.example.security.ActivationClock
import com.example.security.TrialActivationManager
import com.example.security.UnlockAttemptResult
import com.example.simulation_engine.ElectromagneticSolver
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ZY Antenna Lab", appName)
    }

    @Test
    fun `export engine generates valid PDF DXF STL and JSON files`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val spec = AntennaPhysicsEngine.calculateDesign(AntennaDesignInput())
        val sim = ElectromagneticSolver.runLocalSimulation(spec)

        val pdf = TechnicalExportEngine.exportTechnicalPdf(context, spec, sim)
        val dxf = TechnicalExportEngine.exportDxf2D(context, spec)
        val stl = TechnicalExportEngine.exportStl3D(context, spec)
        val json = TechnicalExportEngine.exportProjectJson(context, spec, sim)

        assertTrue(pdf.file.exists() && pdf.file.length() > 500)
        assertTrue(dxf.file.exists() && dxf.file.readText().contains("ENTITIES"))
        assertTrue(stl.file.exists() && stl.file.readText().contains("endsolid"))
        assertTrue(json.file.exists() && json.file.readText().contains("ZY ANTENNA LAB"))
    }

    @Test
    fun `room tower dao caches bounds toggles favorites and keeps measurements`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ZyAntennaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.towerDao()
            val t1 = CellTowerEntity(
                towerKey = "ocid_214_7_10_1001",
                cellId = "1001",
                mcc = 214,
                mnc = 7,
                lacOrTac = 10,
                pci = 278,
                technology = "4G LTE",
                band = "B3",
                frequencyMHz = 1800.0,
                operatorName = "Movistar ES",
                latitude = 40.4168,
                longitude = -3.7038,
                rangeMeters = 1000,
                samples = 15,
                sourceName = "OpenCelliD",
                updatedAtText = "2026-01-01",
                confidenceLabel = "Media",
                isFavorite = false
            )
            dao.upsertTowers(listOf(t1))
            val inBounds = dao.getCachedTowersInBounds(40.40, 40.43, -3.72, -3.69)
            assertEquals(1, inBounds.size)

            dao.setFavorite(t1.towerKey, true)
            val favs = dao.observeFavoriteTowers().first()
            assertEquals(1, favs.size)

            dao.clearNonFavoriteCache()
            assertEquals(1, dao.observeAllTowers().first().size)

            dao.insertSearchHistory(
                TowerSearchHistoryEntity(
                    queryLabel = "Madrid",
                    latitude = 40.4168,
                    longitude = -3.7038,
                    radiusMeters = 2000,
                    sourceUsed = "OpenCelliD",
                    resultCount = 1
                )
            )
            assertEquals(1, dao.observeSearchHistory().first().size)

            dao.insertTowerMeasurement(
                TowerMeasurementEntity(
                    towerKey = t1.towerKey,
                    towerLabel = "Movistar ES (1001)",
                    rsrpDbm = -87,
                    rsrqDb = -8,
                    sinrDb = 12,
                    bandDetected = "B3",
                    technologyDetected = "4G LTE",
                    cellIdDetected = "1001",
                    pciDetected = 278,
                    azimuthToTowerDeg = 45f,
                    distanceMeters = 520.0,
                    isExactIdMatch = true,
                    notes = "Exact match"
                )
            )
            assertEquals(1, dao.observeTowerMeasurements().first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `network connectivity manager initializes cleanly under robolectric`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val ncm = NetworkConnectivityManager(context)
        assertNotNull(ncm.refresh())
    }

    @Test
    fun `opencellid and osm overpass json parsers extract tower metadata`() {
        val sampleJson = """
            {
              "count": 1,
              "cells": [
                {
                  "radio": "LTE",
                  "mcc": 214,
                  "mnc": 7,
                  "lac": 3012,
                  "cellid": 56213,
                  "lat": 40.4168,
                  "lon": -3.7038,
                  "range": 1200,
                  "samples": 28,
                  "updated": 1730000000
                }
              ]
            }
        """.trimIndent()
        val parsed = CellTowerDataSources.parseOpenCellIdJson(sampleJson)
        assertEquals(1, parsed.size)
        val tower = parsed.first()
        assertEquals("4G LTE", tower.technology)
        assertEquals("56213", tower.cellId)
        assertEquals(214, tower.mcc)
        assertEquals(7, tower.mnc)
        assertEquals(3012, tower.lacOrTac)
        assertEquals("Movistar ES", tower.operatorName)
        assertEquals("OpenCelliD", tower.sourceName)

        val overpassJson = """
            {
              "elements": [
                {
                  "type": "node",
                  "id": 998877,
                  "lat": 19.4326,
                  "lon": -99.1332,
                  "tags": {
                    "man_made": "mast",
                    "tower:type": "communication",
                    "communication:mobile_phone": "yes",
                    "operator": "Telcel"
                  }
                }
              ]
            }
        """.trimIndent()
        val osmList = CellTowerDataSources.parseOverpassJson(overpassJson)
        assertEquals(1, osmList.size)
        assertEquals("Telcel", osmList.first().operatorName)
        assertEquals("OpenStreetMap Overpass", osmList.first().sourceName)
    }

    private class FakeActivationClock(
        var wallMs: Long = 1_750_000_000_000L,
        var elapsedMs: Long = 50_000L
    ) : ActivationClock {
        override fun currentTimeMillis(): Long = wallMs
        override fun elapsedRealtime(): Long = elapsedMs

        fun advance(ms: Long) {
            wallMs += ms
            elapsedMs += ms
        }
    }

    private fun clearActivationVault(context: Context) {
        File(context.filesDir, "zy_act_vault.dat").delete()
        context.getSharedPreferences("zy_act_vault_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `first install starts 24h trial grants access and protects against rollback`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        clearActivationVault(context)
        val clock = FakeActivationClock()
        val mgr = TrialActivationManager(context, clock)

        val initial = mgr.evaluateStatus()
        assertTrue(initial.isTrialActive)
        assertTrue(initial.isAccessGranted)
        assertFalse(initial.isPermanentlyUnlocked)
        assertFalse(initial.isTrialExpired)
        assertEquals(TrialActivationManager.TRIAL_DURATION_MS, initial.remainingTrialMs)

        // Reopen 12 hours later: trial resumes rather than resetting to 24h
        clock.advance(12L * 3600L * 1000L)
        val midTrial = TrialActivationManager(context, clock).evaluateStatus()
        assertTrue(midTrial.isTrialActive)
        assertTrue(midTrial.isAccessGranted)
        assertTrue(midTrial.remainingTrialMs <= 12L * 3600L * 1000L)

        // User rolls back system wall clock -48 hours within session: monotonic elapsedRealtime prevents extension
        clock.wallMs -= 48L * 3600L * 1000L
        clock.elapsedMs += 60_000L
        val afterRollback = TrialActivationManager(context, clock).evaluateStatus()
        assertTrue(afterRollback.clockRollbackDetected)
        assertTrue(afterRollback.remainingTrialMs < 12L * 3600L * 1000L)
    }

    @Test
    fun `after 24 hours trial expires locks access without deleting room data and unlocks permanently with pin`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        clearActivationVault(context)
        val clock = FakeActivationClock()
        val mgr = TrialActivationManager(context, clock)
        assertTrue(mgr.evaluateStatus().isAccessGranted)

        // Save user project in Room during trial
        val db = Room.inMemoryDatabaseBuilder(context, ZyAntennaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            db.projectDao().upsertProject(
                AntennaProjectEntity(
                    name = "Yagi Rural B28",
                    antennaTypeName = "YAGI_UDA",
                    targetFreqMHz = 700.0,
                    bandLabel = "B28 700 MHz",
                    estimatedGainDbi = 11.4,
                    totalLengthMm = 920.0,
                    materialName = "ALUMINUM_6063",
                    conductorDiameterMm = 8.0,
                    elementCount = 7,
                    polarizationName = "VERTICAL"
                )
            )

            // Expire 24h trial (+24h 5s)
            clock.advance(TrialActivationManager.TRIAL_DURATION_MS + 5_000L)
            val expired = TrialActivationManager(context, clock).evaluateStatus()
            assertTrue(expired.isTrialExpired)
            assertFalse(expired.isTrialActive)
            assertFalse(expired.isAccessGranted)
            assertFalse(expired.isPermanentlyUnlocked)
            assertEquals(0L, expired.remainingTrialMs)

            // Room project data stays intact while locked
            assertEquals(1, db.projectDao().getAllProjectsOnce().size)

            // Wrong PINs fail & trigger progressive cooldown at 3rd failure
            val r1 = mgr.attemptUnlock("0000")
            assertTrue(r1 is UnlockAttemptResult.InvalidPin)
            val r2 = mgr.attemptUnlock("1234")
            assertTrue(r2 is UnlockAttemptResult.InvalidPin)
            val r3 = mgr.attemptUnlock("9999")
            assertTrue(r3 is UnlockAttemptResult.InvalidPin && r3.lockoutSeconds > 0L)

            // During active cooldown, even valid PIN must wait
            val lockedTry = mgr.attemptUnlock("1940")
            assertTrue(lockedTry is UnlockAttemptResult.LockedOut)

            // Wait out cooldown and enter correct PIN -> permanent unlock
            clock.advance(15_000L)
            val unlockOk = mgr.attemptUnlock("1940")
            assertEquals(UnlockAttemptResult.Success, unlockOk)

            val unlockedStatus = mgr.evaluateStatus()
            assertTrue(unlockedStatus.isPermanentlyUnlocked)
            assertTrue(unlockedStatus.isAccessGranted)
            assertFalse(unlockedStatus.isTrialExpired)

            // Close and reopen app: stays permanently unlocked offline
            val reopened = TrialActivationManager(context, clock).evaluateStatus()
            assertTrue(reopened.isPermanentlyUnlocked)
            assertTrue(reopened.isAccessGranted)

            // Simulated phone reboot (elapsedRealtime resets to 1s, wall time jumps +30 days offline)
            clock.elapsedMs = 1_000L
            clock.wallMs += 30L * 86_400_000L
            val afterReboot = TrialActivationManager(context, clock).evaluateStatus()
            assertTrue(afterReboot.isPermanentlyUnlocked)
            assertTrue(afterReboot.isAccessGranted)
            assertEquals("Yagi Rural B28", db.projectDao().getAllProjectsOnce().first().name)
        } finally {
            db.close()
        }
    }

    @Test
    fun `tampering with encrypted vault denies permanent unlock`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        clearActivationVault(context)
        val clock = FakeActivationClock()
        val mgr = TrialActivationManager(context, clock)
        mgr.evaluateStatus()
        clock.advance(TrialActivationManager.TRIAL_DURATION_MS + 1000L)
        assertEquals(UnlockAttemptResult.Success, mgr.attemptUnlock("1940"))
        assertTrue(mgr.evaluateStatus().isPermanentlyUnlocked)

        // Corrupt both stored vault copies
        File(context.filesDir, "zy_act_vault.dat").writeText("{\"ks\":false,\"ct\":\"corrupted\"}", Charsets.UTF_8)
        context.getSharedPreferences("zy_act_vault_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("vault_blob_v1", "{\"ks\":false,\"ct\":\"tampered\"}")
            .commit()

        val afterTamper = TrialActivationManager(context, clock).evaluateStatus()
        assertFalse(afterTamper.integrityVerified)
        assertFalse(afterTamper.isPermanentlyUnlocked)
        assertFalse(afterTamper.isAccessGranted)
    }

    @Test
    fun `system diagnostics engine audits hardware capabilities and module states`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clock = FakeActivationClock()
        val status = TrialActivationManager(context, clock).evaluateStatus()

        val report = SystemDiagnosticsEngine.runFullAudit(
            context = context,
            settings = AppSettingsState(internetEnabled = false),
            connectivity = ConnectivitySnapshot(
                hasSystemInternet = false,
                transport = NetworkTransportKind.NONE,
                isMetered = false
            ),
            activationStatus = status
        )

        assertTrue(report.hardwareCapabilities.any { it.id == "hw_cellular" })
        assertTrue(report.hardwareCapabilities.any { it.id == "hw_usb_otg" && it.requiresExternalHardware })
        assertEquals(8, report.moduleDiagnostics.size)
        val designer = report.moduleDiagnostics.first { it.moduleId == "mod_designer" }
        assertEquals(ModuleOperationalState.OPERATIVE_ANDROID, designer.state)
        val mapMod = report.moduleDiagnostics.first { it.moduleId == "mod_tower_map" }
        assertEquals(ModuleOperationalState.EXTERNAL_DISCONNECTED, mapMod.state)
    }
}
