package com.example.draevx.core.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface InstanceDao {
    @Query("SELECT * FROM minecraft_instances ORDER BY lastPlayedAt DESC, createdAt DESC")
    fun observeAll(): Flow<List<MinecraftInstanceEntity>>

    @Query("SELECT * FROM minecraft_instances WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MinecraftInstanceEntity?

    @Query("SELECT COUNT(*) FROM minecraft_instances")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(instance: MinecraftInstanceEntity)

    @Update
    suspend fun update(instance: MinecraftInstanceEntity)

    @Query("DELETE FROM minecraft_instances WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface InstalledVersionDao {
    @Query("SELECT * FROM installed_versions ORDER BY installedAt DESC")
    fun observeAll(): Flow<List<InstalledVersionEntity>>

    @Query("SELECT * FROM installed_versions WHERE versionId = :versionId LIMIT 1")
    suspend fun getById(versionId: String): InstalledVersionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(version: InstalledVersionEntity)

    @Query("DELETE FROM installed_versions WHERE versionId = :versionId")
    suspend fun deleteById(versionId: String)
}

@Dao
interface InstalledModDao {
    @Query("SELECT * FROM installed_mods WHERE instanceId = :instanceId ORDER BY isOptimizationMod DESC, name ASC")
    fun observeForInstance(instanceId: String): Flow<List<InstalledModEntity>>

    @Query("SELECT * FROM installed_mods ORDER BY installedAt DESC")
    fun observeAll(): Flow<List<InstalledModEntity>>

    @Query("SELECT * FROM installed_mods WHERE instanceId = :instanceId")
    suspend fun getForInstance(instanceId: String): List<InstalledModEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(mod: InstalledModEntity)

    @Query("UPDATE installed_mods SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("DELETE FROM installed_mods WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM installed_mods WHERE instanceId = :instanceId")
    suspend fun deleteForInstance(instanceId: String)
}

@Dao
interface GuiProfileDao {
    @Query("SELECT * FROM gui_profiles ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<GuiProfileEntity>>

    @Query("SELECT * FROM gui_profiles WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<GuiProfileEntity?>

    @Query("SELECT COUNT(*) FROM gui_profiles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: GuiProfileEntity)

    @Query("UPDATE gui_profiles SET isActive = 0")
    suspend fun clearActive()

    @Query("UPDATE gui_profiles SET isActive = 1 WHERE id = :id")
    suspend fun markActive(id: String)

    @Query("DELETE FROM gui_profiles WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ArtworkDao {
    @Query("SELECT * FROM downloaded_artworks ORDER BY downloadedAt DESC")
    fun observeAll(): Flow<List<DownloadedArtworkEntity>>

    @Query("SELECT * FROM downloaded_artworks WHERE isFavorite = 1 ORDER BY downloadedAt DESC")
    fun observeFavorites(): Flow<List<DownloadedArtworkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(artwork: DownloadedArtworkEntity)

    @Query("UPDATE downloaded_artworks SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("DELETE FROM downloaded_artworks WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface DownloadTaskDao {
    @Query("SELECT * FROM download_tasks ORDER BY priority DESC, createdAt DESC")
    fun observeAll(): Flow<List<DownloadTaskEntity>>

    @Query("SELECT * FROM download_tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadTaskEntity?

    @Query("SELECT * FROM download_tasks WHERE status = :status")
    suspend fun getByStatus(status: String): List<DownloadTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: DownloadTaskEntity)

    @Query("UPDATE download_tasks SET status = :status, downloadedBytes = :downloaded, totalBytes = :total, speedBytesPerSec = :speed, errorMessage = :error, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateProgress(
        id: String,
        status: String,
        downloaded: Long,
        total: Long,
        speed: Long,
        error: String?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM download_tasks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM download_tasks WHERE status IN ('COMPLETED', 'VERIFIED', 'CANCELLED', 'FAILED')")
    suspend fun clearFinished()
}

@Dao
interface JavaRuntimeDao {
    @Query("SELECT * FROM java_runtimes ORDER BY majorVersion DESC")
    fun observeAll(): Flow<List<JavaRuntimeEntity>>

    @Query("SELECT * FROM java_runtimes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): JavaRuntimeEntity?

    @Query("SELECT COUNT(*) FROM java_runtimes")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(runtime: JavaRuntimeEntity)

    @Query("UPDATE java_runtimes SET isDefault = 0")
    suspend fun clearDefault()

    @Query("UPDATE java_runtimes SET isDefault = 1 WHERE id = :id")
    suspend fun markDefault(id: String)

    @Query("DELETE FROM java_runtimes WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface TouchControlDao {
    @Query("SELECT * FROM touch_control_layouts ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<TouchControlLayoutEntity>>

    @Query("SELECT * FROM touch_control_layouts WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<TouchControlLayoutEntity?>

    @Query("SELECT COUNT(*) FROM touch_control_layouts")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(layout: TouchControlLayoutEntity)

    @Query("UPDATE touch_control_layouts SET isActive = 0")
    suspend fun clearActive()

    @Query("UPDATE touch_control_layouts SET isActive = 1 WHERE id = :id")
    suspend fun markActive(id: String)

    @Query("DELETE FROM touch_control_layouts WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CharacterModelDao {
    @Query("SELECT * FROM character_models ORDER BY downloadedAt DESC")
    fun observeAll(): Flow<List<CharacterModelEntity>>

    @Query("SELECT * FROM character_models WHERE isApplied = 1 LIMIT 1")
    fun observeApplied(): Flow<CharacterModelEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(model: CharacterModelEntity)

    @Query("UPDATE character_models SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE character_models SET isApplied = 0")
    suspend fun clearApplied()

    @Query("UPDATE character_models SET isApplied = 1 WHERE id = :id")
    suspend fun markApplied(id: String)

    @Query("DELETE FROM character_models WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface MicrosoftAccountDao {
    @Query("SELECT * FROM microsoft_accounts ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<MicrosoftAccountEntity>>

    @Query("SELECT * FROM microsoft_accounts WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<MicrosoftAccountEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: MicrosoftAccountEntity)

    @Query("UPDATE microsoft_accounts SET isActive = 0")
    suspend fun clearActive()

    @Query("UPDATE microsoft_accounts SET isActive = 1 WHERE id = :id")
    suspend fun markActive(id: String)

    @Query("DELETE FROM microsoft_accounts WHERE id = :id")
    suspend fun deleteById(id: String)
}
