package ru.snubmaze.chatapp.repository

import kotlinx.coroutines.CancellationException
import ru.snubmaze.chatapp.data.model.*
import ru.snubmaze.chatapp.db.AppDatabase
import ru.snubmaze.chatapp.db.CachedChannelEntity
import ru.snubmaze.chatapp.db.CachedMessageEntity
import ru.snubmaze.chatapp.network.RetrofitClient
import java.io.IOException

class UnauthorizedException : Exception()
class NetworkException : Exception()
class InvalidCredentialsException : Exception()
class ServerException(val code: Int) : Exception()

class ChatRepository(private val db: AppDatabase) {

    private val api = RetrofitClient.api

    suspend fun login(name: String, password: String): Result<String> {
        return try {
            val response = api.login(LoginRequest(name, password))
            if (response.isSuccessful) {
                val token = response.body()
                if (token != null) Result.success(token)
                else Result.failure(ServerException(-1))
            } else {
                when (response.code()) {
                    401 -> Result.failure(InvalidCredentialsException())
                    else -> Result.failure(ServerException(response.code()))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Result.failure(NetworkException())
        } catch (e: Exception) {
            Result.failure(ServerException(-1))
        }
    }

    suspend fun getChannels(token: String): Result<List<String>> {
        return try {
            val response = api.getChannels(token)
            when {
                response.isSuccessful -> {
                    val channels = response.body() ?: emptyList()
                    db.channelDao().insertAll(channels.map { CachedChannelEntity(it) })
                    Result.success(channels)
                }
                response.code() == 401 -> Result.failure(UnauthorizedException())
                else -> Result.failure(ServerException(response.code()))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            val cached = db.channelDao().getAll()
            if (cached.isNotEmpty()) Result.success(cached.map { it.name })
            else Result.failure(NetworkException())
        } catch (e: Exception) {
            Result.failure(ServerException(-1))
        }
    }

    suspend fun getMessages(
        token: String,
        channelName: String,
        lastKnownId: String = "0",
        reverse: Boolean = false
    ): Result<List<Message>> {
        return try {
            val response = api.getMessages(
                token, channelName, limit = 20,
                lastKnownId = lastKnownId, reverse = reverse
            )
            when {
                response.isSuccessful -> {
                    val messages = response.body() ?: emptyList()
                    db.messageDao().insertAll(messages.map { it.toCachedEntity() })
                    Result.success(messages)
                }
                response.code() == 401 -> Result.failure(UnauthorizedException())
                else -> Result.failure(ServerException(response.code()))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            val cached = db.messageDao().getByChannel(channelName)
            if (cached.isNotEmpty()) Result.success(cached.map { it.toMessage() })
            else Result.failure(NetworkException())
        } catch (e: Exception) {
            Result.failure(ServerException(-1))
        }
    }

    suspend fun sendMessage(
        token: String,
        from: String,
        to: String,
        text: String
    ): Result<Unit> {
        return try {
            val request = SendMessageRequest(
                from = from,
                to = to,
                data = MessageData(text = TextContent(text), image = null)
            )
            val response = api.sendMessage(token, request)
            when {
                response.isSuccessful -> Result.success(Unit)
                response.code() == 401 -> Result.failure(UnauthorizedException())
                else -> Result.failure(ServerException(response.code()))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Result.failure(NetworkException())
        } catch (e: Exception) {
            Result.failure(ServerException(-1))
        }
    }

    suspend fun logout(token: String) {
        try { api.logout(token) } catch (e: Exception) { }
    }
}

private fun Message.toCachedEntity() = CachedMessageEntity(
    id = id,
    channelName = to,
    fromUser = from,
    textContent = data.text?.text,
    imageLink = data.image?.link,
    time = time
)

private fun CachedMessageEntity.toMessage() = Message(
    id = id,
    from = fromUser,
    to = channelName,
    time = time,
    data = MessageData(
        text = textContent?.let { TextContent(it) },
        image = imageLink?.let { ImageContent(it) }
    )
)
