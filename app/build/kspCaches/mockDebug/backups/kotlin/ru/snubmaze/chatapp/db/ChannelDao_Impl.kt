package ru.snubmaze.chatapp.db

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import javax.`annotation`.processing.Generated
import kotlin.Int
import kotlin.String
import kotlin.Suppress
import kotlin.Unit
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class ChannelDao_Impl(
  __db: RoomDatabase,
) : ChannelDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfCachedChannelEntity: EntityInsertAdapter<CachedChannelEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfCachedChannelEntity = object : EntityInsertAdapter<CachedChannelEntity>()
        {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `channels` (`name`) VALUES (?)"

      protected override fun bind(statement: SQLiteStatement, entity: CachedChannelEntity) {
        statement.bindText(1, entity.name)
      }
    }
  }

  public override suspend fun insertAll(channels: List<CachedChannelEntity>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfCachedChannelEntity.insert(_connection, channels)
  }

  public override suspend fun getAll(): List<CachedChannelEntity> {
    val _sql: String = "SELECT * FROM channels"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _result: MutableList<CachedChannelEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: CachedChannelEntity
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          _item = CachedChannelEntity(_tmpName)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
