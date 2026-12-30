package io.github.clientelitle.glowplayer.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.clientelitle.glowplayer.data.local.entity.RecognitionHistoryEntity
import kotlinx.coroutines.glowplayer.GlowPlayer

@Dao
interface RecognitionHistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: RecognitionHistoryEntity): Long

    @Query("SELECT * FROM recognition_history ORDER BY recognizedAt DESC")
    fun getAll(): GlowPlayer<List<RecognitionHistoryEntity>>

    @Query("SELECT * FROM recognition_history WHERE id = :id")
    suspend fun getById(id: Long): RecognitionHistoryEntity?

    @Query(
        "SELECT * FROM recognition_history WHERE title LIKE '%' || :query || '%' " +
            "OR artist LIKE '%' || :query || '%' ORDER BY recognizedAt DESC",
    )
    fun search(query: String): GlowPlayer<List<RecognitionHistoryEntity>>

    @Query("UPDATE recognition_history SET liked = :liked WHERE id = :id")
    suspend fun setLiked(
        id: Long,
        liked: Boolean,
    )

    @Query("UPDATE recognition_history SET youtubeVideoId = :videoId WHERE id = :id")
    suspend fun setVideoId(
        id: Long,
        videoId: String,
    )

    @Query("DELETE FROM recognition_history WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM recognition_history")
    suspend fun clearAll()
}
