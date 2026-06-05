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
public class MessageDao_Impl(
  __db: RoomDatabase,
) : MessageDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfCachedMessageEntity: EntityInsertAdapter<CachedMessageEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfCachedMessageEntity = object : EntityInsertAdapter<CachedMessageEntity>()
        {
      protected override fun createQuery(): String =
          "INSERT OR IGNORE INTO `messages` (`id`,`channelName`,`fromUser`,`textContent`,`imageLink`,`time`) VALUES (?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: CachedMessageEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.channelName)
        statement.bindText(3, entity.fromUser)
        val _tmpTextContent: String? = entity.textContent
        if (_tmpTextContent == null) {
          statement.bindNull(4)
        } else {
          statement.bindText(4, _tmpTextContent)
        }
        val _tmpImageLink: String? = entity.imageLink
        if (_tmpImageLink == null) {
          statement.bindNull(5)
        } else {
          statement.bindText(5, _tmpImageLink)
        }
        statement.bindText(6, entity.time)
      }
    }
  }

  public override suspend fun insertAll(messages: List<CachedMessageEntity>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfCachedMessageEntity.insert(_connection, messages)
  }

  public override suspend fun getByChannel(channel: String): List<CachedMessageEntity> {
    val _sql: String = "SELECT * FROM messages WHERE channelName = ? ORDER BY id ASC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, channel)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfChannelName: Int = getColumnIndexOrThrow(_stmt, "channelName")
        val _columnIndexOfFromUser: Int = getColumnIndexOrThrow(_stmt, "fromUser")
        val _columnIndexOfTextContent: Int = getColumnIndexOrThrow(_stmt, "textContent")
        val _columnIndexOfImageLink: Int = getColumnIndexOrThrow(_stmt, "imageLink")
        val _columnIndexOfTime: Int = getColumnIndexOrThrow(_stmt, "time")
        val _result: MutableList<CachedMessageEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: CachedMessageEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpChannelName: String
          _tmpChannelName = _stmt.getText(_columnIndexOfChannelName)
          val _tmpFromUser: String
          _tmpFromUser = _stmt.getText(_columnIndexOfFromUser)
          val _tmpTextContent: String?
          if (_stmt.isNull(_columnIndexOfTextContent)) {
            _tmpTextContent = null
          } else {
            _tmpTextContent = _stmt.getText(_columnIndexOfTextContent)
          }
          val _tmpImageLink: String?
          if (_stmt.isNull(_columnIndexOfImageLink)) {
            _tmpImageLink = null
          } else {
            _tmpImageLink = _stmt.getText(_columnIndexOfImageLink)
          }
          val _tmpTime: String
          _tmpTime = _stmt.getText(_columnIndexOfTime)
          _item =
              CachedMessageEntity(_tmpId,_tmpChannelName,_tmpFromUser,_tmpTextContent,_tmpImageLink,_tmpTime)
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
