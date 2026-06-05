package ru.snubmaze.chatapp.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "messages")
data class CachedMessageEntity(
    @PrimaryKey val id: String,
    val channelName: String,
    val fromUser: String,
    val textContent: String?,
    val imageLink: String?,
    val time: String
)
