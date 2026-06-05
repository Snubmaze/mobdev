# Архитектура проекта ChatApp

## Общее

Паттерн: **MVVM** (Model–View–ViewModel)
Язык: **Kotlin**
UI: **ViewBinding**, классические View (без Compose)
Package: `ru.snubmaze.chatapp`
applicationId: `ru.snubmaze.chatapp`
minSdk: 26, targetSdk: 36

```
UI (Activity + Fragments)
        ↕ LiveData
ViewModel (бизнес-логика, переживает поворот)
        ↕ suspend fun / Result<T>
Repository (источник данных: сеть или mock)
        ↕ Retrofit / in-memory
Сервер https://faerytea.name/
```

---

## Структура файлов

```
app/src/main/java/ru/snubmaze/chatapp/
├── MainActivity.kt                          # единственная Activity
├── MainSharedViewModel.kt                   # activity-scoped ViewModel (хранит currentChannel)
│
├── data/
│   ├── api/ChatApi.kt                       # Retrofit-интерфейс
│   └── model/
│       ├── LoginRequest.kt                  # {name, pwd}
│       ├── Message.kt                       # Message / MessageData / TextContent / ImageContent
│       └── SendMessageRequest.kt            # {from, to, data: MessageData}
│
├── network/RetrofitClient.kt                # OkHttp + Retrofit, BASE_URL
│
├── repository/ChatRepository.kt             # единственная точка входа к данным
│
└── ui/
    ├── SelectChatFragment.kt                # заглушка "выберите чат" для ландшафта
    ├── channels/
    │   ├── ChannelsFragment.kt
    │   ├── ChannelsViewModel.kt
    │   └── ChannelsAdapter.kt
    ├── login/
    │   ├── LoginFragment.kt
    │   └── LoginViewModel.kt
    ├── messages/
    │   ├── MessagesFragment.kt
    │   ├── MessagesViewModel.kt
    │   └── MessagesAdapter.kt               # TYPE_TEXT / TYPE_IMAGE, Glide для картинок
    └── image/
        └── ImageFragment.kt
```

---

## Ресурсы

```
res/
├── layout/                                  # портретные лейауты
│   ├── activity_main.xml                    # один FragmentContainerView (NavHostFragment)
│   ├── fragment_channels.xml
│   ├── fragment_login.xml
│   ├── fragment_messages.xml
│   ├── fragment_image.xml
│   ├── item_channel.xml
│   ├── item_message_text.xml
│   └── item_message_image.xml
├── layout-land/
│   ├── activity_main.xml                    # два контейнера: channels_pane + messages_pane
│   └── fragment_login.xml
├── navigation/nav_graph.xml                 # портретный граф навигации
└── drawable/
    └── selector_channel_item.xml            # подсветка выбранного канала
```

---

## Навигация

### Портрет — Navigation Component (nav_graph.xml)
```
loginFragment
    → action_login_to_channels (popUpTo loginFragment inclusive)
channelsFragment
    → action_channels_to_messages (передаёт channelName)
    → action_channels_to_login (popUpTo nav_graph inclusive)
messagesFragment
    → action_messages_to_image (передаёт imagePath)
imageFragment
```

### Ландшафт — ручное управление через FragmentManager
- `channels_pane` (левая панель): всегда `ChannelsFragment`
- `messages_pane` (правая панель): `SelectChatFragment` или `MessagesFragment`
- `ImageFragment` добавляется в `messages_pane` через `addToBackStack`

---

## Слой данных

### ChatApi (Retrofit-интерфейс)
```kotlin
@POST("login")          fun login(@Body): Response<String>      // токен plain-text
@GET("channels")        fun getChannels(@Header token): Response<List<String>>
@GET("channel/{name}")  fun getMessages(@Header token, @Path, @Query limit/lastKnownId/reverse): Response<List<Message>>
@POST("messages")       fun sendMessage(@Header token, @Body): Response<String>
@POST("logout")         fun logout(@Header token): Response<Unit>
```

### RetrofitClient
- `BASE_URL = "https://faerytea.name/"`
- Конвертеры в порядке: `ScalarsConverterFactory` (plain-text токен) → `GsonConverterFactory` (JSON)
- OkHttp с `HttpLoggingInterceptor`

### ChatRepository
- Флаг `USE_MOCK = true/false` переключает режимы
- Mock: данные в `companion object`, `delay()` имитирует сеть
- Реальный: HTTP через Retrofit, ошибки: `InvalidCredentialsException`, `UnauthorizedException`, `NetworkException`, `ServerException(code)`
- `CancellationException` всегда пробрасывается наверх

### Модели
```kotlin
data class Message(id, from, to, data: MessageData, time)
data class MessageData(@SerializedName("Text") text: TextContent?, @SerializedName("Image") image: ImageContent?)
data class TextContent(text: String)
data class ImageContent(link: String?)
data class SendMessageRequest(from, to, data: MessageData)
data class LoginRequest(name, pwd)
```

---

## ViewModels

### LoginViewModel (AndroidViewModel)
- `init`: читает SharedPreferences("auth") → автологин если есть name+pwd
- `doLogin()`: Loading → login() → Success(token, name) / Error(message)
- При успехе сохраняет token/name/pwd в prefs

### ChannelsViewModel (AndroidViewModel)
- `init`: `loadChannels()`
- `logout()`: очищает prefs, POST /logout в фоне
- 401 → очищает prefs, `_unauthorized = true`

### MessagesViewModel (AndroidViewModel)
- `setChannel(name)`: если тот же канал — возврат (защита от повторного запроса при повороте)
- `loadMessages()`: reverse=true, lastKnownId=MAX_VALUE → 20 новейших, reversed → хронологический порядок
- `loadMoreMessages()`: lastKnownId=oldestKnownId → вставка в начало списка, позиция прокрутки сохраняется
- `sendMessage()`: после успеха вызывает loadMessages()
- 401 → очищает prefs, `_unauthorized = true`

### MainSharedViewModel (ViewModel, activity-scoped)
- `var currentChannel: String?` — сохраняет открытый канал при повороте

---

## Хранение состояния при повороте

1. **ViewModel переживает поворот** — `ViewModelStore` привязан к Activity, не к её экземпляру
2. **setChannel() защита** — `if (currentChannel == channelName) return` — нет лишних запросов
3. **viewModelScope** — корутины не отменяются при уничтожении Fragment
4. **MainSharedViewModel** — хранит currentChannel, восстанавливает чат при portrait→landscape
5. **Очистка фрагментов в onCreate** — перед `setContentView` удаляются старые фрагменты из панелей

---

## Загрузка изображений

- Превью: `BASE_URL + "thumb/" + link` — в ячейке RecyclerView через Glide
- Оригинал: `BASE_URL + "img/" + link` — в ImageFragment через Glide
- `link` берётся из `message.data.image?.link`

---

## SharedPreferences("auth")

Хранит: `token`, `name`, `pwd`
- LoginViewModel: читает при init, пишет при успехе
- ChannelsViewModel / MessagesViewModel: читают token; удаляют все три поля при 401

---

## Используемые библиотеки

| Библиотека | Версия | Назначение |
|---|---|---|
| Retrofit 2 | 2.9.0 | HTTP-клиент |
| OkHttp | 4.12.0 | HTTP-движок |
| okhttp3 logging-interceptor | 4.12.0 | Логирование запросов |
| converter-scalars | 2.9.0 | plain-text токен от /login |
| converter-gson | 2.9.0 | JSON-десериализация |
| Gson | 2.10.1 | JSON |
| Glide | 4.16.0 | Загрузка изображений |
| Navigation Component | 2.7.7 | Навигация в портрете |
| lifecycle-viewmodel-ktx | 2.7.0 | ViewModel + viewModelScope |
| lifecycle-livedata-ktx | 2.7.0 | LiveData |
| core-ktx | — | SharedPreferences.edit {} |
| RecyclerView | 1.3.2 | Списки |
