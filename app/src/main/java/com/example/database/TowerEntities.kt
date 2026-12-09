package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cell_towers")
data class CellTowerEntity(
    @PrimaryKey val towerKey: String, // e.g. "ocid_214_7_12345_67890" or "osm_node_998877"
    val cellId: String,
    val mcc: Int?,
    val mnc: Int?,
    val lacOrTac: Int?,
    val pci: Int?,
    val technology: String, // "2G", "3G", "4G LTE", "5G NR", "Infraestructura OSM"
    val band: String,
    val frequencyMHz: Double?,
    val operatorName: String,
    val latitude: Double,
    val longitude: Double,
    val rangeMeters: Int?,
    val samples: Int?,
    val sourceName: String,
    val updatedAtText: String,
    val confidenceLabel: String,
    val isFavorite: Boolean = false,
    val cachedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "tower_search_history")
data class TowerSearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val queryLabel: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int,
    val sourceUsed: String,
    val resultCount: Int,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "tower_measurements")
data class TowerMeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val towerKey: String,
    val towerLabel: String,
    val rsrpDbm: Int?,
    val rsrqDb: Int?,
    val sinrDb: Int?,
    val bandDetected: String,
    val technologyDetected: String,
    val cellIdDetected: String,
    val pciDetected: Int?,
    val azimuthToTowerDeg: Float?,
    val distanceMeters: Double?,
    val isExactIdMatch: Boolean,
    val notes: String,
    val timestamp: Long = System.currentTimeMillis()
)
