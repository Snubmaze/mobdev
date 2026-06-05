package ru.snubmaze.chatapp.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "channels")
data class CachedChannelEntity(
    @PrimaryKey val name: String
)
