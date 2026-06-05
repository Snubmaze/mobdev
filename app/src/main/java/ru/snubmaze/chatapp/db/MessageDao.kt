package ru.snubmaze.chatapp.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface MessageDao {

    @Query("SELECT * FROM messages WHERE channelName = :channel ORDER BY id ASC")
    suspend fun getByChannel(channel: String): List<CachedMessageEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(messages: List<CachedMessageEntity>)
}
