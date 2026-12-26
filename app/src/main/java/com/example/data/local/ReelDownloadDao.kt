package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReelDownloadDao {
    @Query("SELECT * FROM reel_downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ReelDownloadEntity>>

    @Query("SELECT * FROM reel_downloads WHERE status IN ('QUEUED', 'DOWNLOADING') ORDER BY createdAt ASC")
    fun observeActive(): Flow<List<ReelDownloadEntity>>

    @Query("SELECT * FROM reel_downloads WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<ReelDownloadEntity?>

    @Query("SELECT * FROM reel_downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ReelDownloadEntity?

    @Query("SELECT * FROM reel_downloads WHERE shortcode = :shortcode AND mediaType = :mediaType AND status = 'COMPLETED' LIMIT 1")
    suspend fun findCompletedByShortcode(shortcode: String, mediaType: String): ReelDownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ReelDownloadEntity): Long

    @Update
    suspend fun update(entity: ReelDownloadEntity)

    @Query("UPDATE reel_downloads SET status = :status, errorMessage = :errorMessage WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, errorMessage: String? = null)

    @Query("UPDATE reel_downloads SET downloadedBytes = :downloaded, fileSizeBytes = :total, status = :status WHERE id = :id")
    suspend fun updateProgress(id: Long, downloaded: Long, total: Long, status: String)

    @Query("UPDATE reel_downloads SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: Long, isFavorite: Boolean)

    @Query("DELETE FROM reel_downloads WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM reel_downloads WHERE status IN ('FAILED', 'CANCELLED')")
    suspend fun clearInactiveFailures()
}
