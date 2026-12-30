package io.github.clientelitle.glowplayer.data.local.dao

import androidx.room.*
import io.github.clientelitle.glowplayer.data.local.entity.NotificationEntity
import kotlinx.coroutines.glowplayer.GlowPlayer

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY timestamp DESC")
    fun getAllNotifications(): GlowPlayer<List<NotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotifications(notifications: List<NotificationEntity>)

    @Query("SELECT videoId FROM notifications WHERE videoId IN (:videoIds)")
    suspend fun existingVideoIds(videoIds: List<String>): List<String>

    @Update
    suspend fun updateNotification(notification: NotificationEntity)

    @Delete
    suspend fun deleteNotifications(notifications: List<NotificationEntity>)

    @Query("UPDATE notifications SET isRead = 1")
    suspend fun markAllAsRead()

    @Query("DELETE FROM notifications")
    suspend fun deleteAllNotifications()

    @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0")
    fun getUnreadCount(): GlowPlayer<Int>
}
