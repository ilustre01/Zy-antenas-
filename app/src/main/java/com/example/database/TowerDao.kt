package com.example.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TowerDao {
    @Query("SELECT * FROM cell_towers ORDER BY isFavorite DESC, cachedAtMs DESC")
    fun observeAllTowers(): Flow<List<CellTowerEntity>>

    @Query("SELECT * FROM cell_towers WHERE isFavorite = 1 ORDER BY cachedAtMs DESC")
    fun observeFavoriteTowers(): Flow<List<CellTowerEntity>>

    @Query(
        """
        SELECT * FROM cell_towers
        WHERE latitude BETWEEN :minLat AND :maxLat
          AND longitude BETWEEN :minLon AND :maxLon
        ORDER BY isFavorite DESC, cachedAtMs DESC
        """
    )
    suspend fun getCachedTowersInBounds(
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double
    ): List<CellTowerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTowers(towers: List<CellTowerEntity>)

    @Query("UPDATE cell_towers SET isFavorite = :favorite WHERE towerKey = :towerKey")
    suspend fun setFavorite(towerKey: String, favorite: Boolean)

    @Query("DELETE FROM cell_towers WHERE isFavorite = 0")
    suspend fun clearNonFavoriteCache()

    @Query("SELECT * FROM tower_search_history ORDER BY timestamp DESC LIMIT 50")
    fun observeSearchHistory(): Flow<List<TowerSearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSearchHistory(item: TowerSearchHistoryEntity): Long

    @Query("DELETE FROM tower_search_history")
    suspend fun clearSearchHistory()

    @Query("SELECT * FROM tower_measurements ORDER BY timestamp DESC LIMIT 100")
    fun observeTowerMeasurements(): Flow<List<TowerMeasurementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTowerMeasurement(item: TowerMeasurementEntity): Long
}
