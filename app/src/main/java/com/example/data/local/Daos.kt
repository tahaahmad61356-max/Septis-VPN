package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ServerDao {
    @Query("SELECT * FROM servers ORDER BY isPreferred DESC, priority ASC, createdAt DESC")
    fun observeAll(): Flow<List<ServerEntity>>

    @Query("SELECT * FROM servers ORDER BY isPreferred DESC, priority ASC")
    suspend fun getAllOnce(): List<ServerEntity>

    @Query("SELECT * FROM servers WHERE id = :id")
    suspend fun getById(id: Long): ServerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(server: ServerEntity): Long

    @Update
    suspend fun update(server: ServerEntity)

    @Query("DELETE FROM servers WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface DeviceProfileDao {
    @Query("SELECT * FROM device_profiles ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DeviceProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(device: DeviceProfileEntity): Long

    @Query("DELETE FROM device_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ConnectionLogDao {
    @Query("SELECT * FROM connection_logs ORDER BY connectedAt DESC LIMIT 100")
    fun observeRecent(): Flow<List<ConnectionLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ConnectionLogEntity): Long

    @Update
    suspend fun update(log: ConnectionLogEntity)

    @Query("DELETE FROM connection_logs")
    suspend fun clearAll()
}

@Dao
interface SpeedTestDao {
    @Query("SELECT * FROM speed_tests ORDER BY timestamp DESC LIMIT 50")
    fun observeHistory(): Flow<List<SpeedTestEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(result: SpeedTestEntity): Long

    @Query("DELETE FROM speed_tests")
    suspend fun clearHistory()
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_albums ORDER BY id ASC")
    fun observeAlbums(): Flow<List<VaultAlbumEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlbum(album: VaultAlbumEntity): Long

    @Query("UPDATE vault_albums SET name = :name WHERE id = :albumId")
    suspend fun renameAlbum(albumId: Long, name: String)

    @Query("DELETE FROM vault_albums WHERE id = :albumId")
    suspend fun deleteAlbum(albumId: Long)

    @Query("SELECT * FROM vault_items ORDER BY createdAt DESC")
    fun observeAllItems(): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items ORDER BY createdAt DESC")
    suspend fun getAllItemsOnce(): List<VaultItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: VaultItemEntity): Long

    @Update
    suspend fun updateItem(item: VaultItemEntity)

    @Delete
    suspend fun deleteItem(item: VaultItemEntity)

    @Query("DELETE FROM vault_items WHERE id IN (:ids)")
    suspend fun deleteItemsByIds(ids: List<Long>)
}

@Dao
interface MusicDao {
    @Query("SELECT * FROM local_tracks WHERE isBundled = 0 ORDER BY title ASC")
    fun observeTracks(): Flow<List<LocalTrackEntity>>

    @Query("SELECT * FROM local_tracks WHERE isBundled = 0 ORDER BY title ASC")
    suspend fun getTracksOnce(): List<LocalTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrack(track: LocalTrackEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTracks(tracks: List<LocalTrackEntity>)

    @Update
    suspend fun updateTrack(track: LocalTrackEntity)

    @Query("DELETE FROM local_tracks WHERE id = :id")
    suspend fun deleteTrack(id: Long)

    @Query("DELETE FROM local_tracks WHERE isBundled = 1")
    suspend fun deleteBundledTracks()

    @Query("DELETE FROM local_tracks WHERE category != 'Imported' AND uriString NOT IN (:activeUris)")
    suspend fun deleteRemovedMediaStoreTracks(activeUris: List<String>)

    @Query("DELETE FROM local_tracks WHERE category != 'Imported'")
    suspend fun deleteAllMediaStoreTracks()

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists")
    suspend fun getPlaylistsOnce(): List<PlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Update
    suspend fun updatePlaylist(playlist: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)
}

@Dao
interface DiagnosticLogDao {
    @Query("SELECT * FROM diagnostic_logs ORDER BY timestamp DESC LIMIT 150")
    fun observeLogs(): Flow<List<DiagnosticLogEntity>>

    @Insert
    suspend fun insert(log: DiagnosticLogEntity)

    @Query("DELETE FROM diagnostic_logs WHERE id NOT IN (SELECT id FROM diagnostic_logs ORDER BY timestamp DESC LIMIT 150)")
    suspend fun trimOldLogs()

    @Query("DELETE FROM diagnostic_logs")
    suspend fun clearAll()
}
