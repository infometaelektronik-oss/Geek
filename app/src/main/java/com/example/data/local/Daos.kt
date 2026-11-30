package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GameProfileDao {
    @Query("SELECT * FROM game_profiles ORDER BY isDefault DESC, id ASC")
    fun observeAllProfiles(): Flow<List<GameProfileEntity>>

    @Query("SELECT * FROM game_profiles ORDER BY isDefault DESC, id ASC")
    suspend fun getAllProfilesSnapshot(): List<GameProfileEntity>

    @Query("SELECT * FROM game_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileById(id: Long): GameProfileEntity?

    @Query("SELECT COUNT(*) FROM game_profiles")
    suspend fun countProfiles(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: GameProfileEntity): Long

    @Update
    suspend fun updateProfile(profile: GameProfileEntity)

    @Query("DELETE FROM game_profiles WHERE id = :id")
    suspend fun deleteProfileById(id: Long)
}

@Dao
interface KeyMappingDao {
    @Query("SELECT * FROM key_mappings WHERE profileId = :profileId ORDER BY id ASC")
    fun observeMappingsForProfile(profileId: Long): Flow<List<KeyMappingEntity>>

    @Query("SELECT * FROM key_mappings WHERE profileId = :profileId ORDER BY id ASC")
    suspend fun getMappingsSnapshot(profileId: Long): List<KeyMappingEntity>

    @Query("SELECT * FROM key_mappings ORDER BY profileId ASC, id ASC")
    suspend fun getAllMappingsSnapshot(): List<KeyMappingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMapping(mapping: KeyMappingEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMappings(mappings: List<KeyMappingEntity>)

    @Update
    suspend fun updateMapping(mapping: KeyMappingEntity)

    @Query("DELETE FROM key_mappings WHERE id = :id")
    suspend fun deleteMappingById(id: Long)

    @Query("DELETE FROM key_mappings WHERE profileId = :profileId")
    suspend fun deleteMappingsForProfile(profileId: Long)
}

@Dao
interface RecoilProfileDao {
    @Query("SELECT * FROM recoil_profiles WHERE profileId = :profileId ORDER BY id ASC")
    fun observeRecoilForProfile(profileId: Long): Flow<List<RecoilProfileEntity>>

    @Query("SELECT * FROM recoil_profiles ORDER BY profileId ASC, id ASC")
    suspend fun getAllRecoilSnapshot(): List<RecoilProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecoil(recoil: RecoilProfileEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecoils(recoils: List<RecoilProfileEntity>)

    @Update
    suspend fun updateRecoil(recoil: RecoilProfileEntity)

    @Query("DELETE FROM recoil_profiles WHERE id = :id")
    suspend fun deleteRecoilById(id: Long)
}

@Dao
interface FirmwarePackageDao {
    @Query("SELECT * FROM firmware_packages ORDER BY importedAt DESC")
    fun observeAllPackages(): Flow<List<FirmwarePackageEntity>>

    @Query("SELECT * FROM firmware_packages ORDER BY importedAt DESC")
    suspend fun getAllPackagesSnapshot(): List<FirmwarePackageEntity>

    @Query("SELECT COUNT(*) FROM firmware_packages")
    suspend fun countPackages(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPackage(pkg: FirmwarePackageEntity): Long

    @Update
    suspend fun updatePackage(pkg: FirmwarePackageEntity)

    @Query("DELETE FROM firmware_packages WHERE id = :id")
    suspend fun deletePackageById(id: Long)
}

@Dao
interface DiagnosticLogDao {
    @Query("SELECT * FROM diagnostic_logs ORDER BY timestamp DESC LIMIT 120")
    fun observeRecentLogs(): Flow<List<DiagnosticLogEntity>>

    @Query("SELECT * FROM diagnostic_logs ORDER BY timestamp DESC LIMIT 120")
    suspend fun getRecentLogsSnapshot(): List<DiagnosticLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: DiagnosticLogEntity): Long

    @Query("DELETE FROM diagnostic_logs")
    suspend fun clearLogs()
}
