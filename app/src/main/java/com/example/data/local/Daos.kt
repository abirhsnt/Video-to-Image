package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentVideoDao {
    @Query("SELECT * FROM recent_videos ORDER BY lastOpenedAt DESC LIMIT 20")
    fun observeRecentVideos(): Flow<List<RecentVideoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentVideo(video: RecentVideoEntity)

    @Query("DELETE FROM recent_videos WHERE uriString = :uriString")
    suspend fun deleteByUri(uriString: String)

    @Query("DELETE FROM recent_videos")
    suspend fun clearAll()
}

@Dao
interface SavedFrameDao {
    @Query("SELECT * FROM saved_frames ORDER BY createdAt DESC")
    fun observeSavedFrames(): Flow<List<SavedFrameEntity>>

    @Query("SELECT * FROM saved_frames ORDER BY createdAt DESC")
    suspend fun getAllSavedFramesSnapshot(): List<SavedFrameEntity>

    @Query("SELECT * FROM saved_frames WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<SavedFrameEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedFrame(frame: SavedFrameEntity): Long

    @Query("DELETE FROM saved_frames WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_frames WHERE mediaStoreUri = :uri")
    suspend fun deleteByMediaStoreUri(uri: String)
}
