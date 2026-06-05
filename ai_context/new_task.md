# Новое задание (Лабораторная работа 4)

Источник: `task.txt`

## Требования

1. **Mockoon вместо хардкода** — поднять собственный Mock API сервер через Mockoon; убрать захардкоженные in-memory данные из `ChatRepository`
2. **Офлайн-кэш** — при отсутствии сети показывать ранее загруженную информацию (хотя бы текст)
3. **Авто-восстановление** — при появлении сети продолжать загружать данные автоматически
4. **Нет дублирований** — повторные загрузки не должны порождать дубликаты сообщений
5. **Офлайн-отправка** — при отсутствии сети **блокировать кнопку отправки** (показывать баннер)
6. **Реальный сервер** — `https://faerytea.name/` снова работает; приложение должно подключаться к нему в production-режиме

Принятые решения:
- Mockoon на Mac, эмулятор → `http://10.0.2.2:3000`
- Хранилище кэша: **Room (SQLite)**
- Офлайн-отправка: **блокировать кнопку**, не очередь
- Авто-восстановление: **ConnectivityManager.NetworkCallback**
- Переключение mock/prod: **Product Flavors** в Gradle

> **Принципиальный инвариант:** Mockoon — инструмент разработки, не запасной сервер.
> Офлайн-режим = **всегда Room-кэш**. Никакого переключения на другой URL при отсутствии сети.
> Это важно: Mockoon доступен даже когда "интернет выключен" (он на 10.0.2.2), поэтому
> если бы мы переключались на него — задание по офлайн-кэшу теряло бы смысл.

---

# План реализации

## Шаг 1 — Mockoon: настройка сервера (вне кода)

**Что делать:**
1. Скачать и установить Mockoon: https://mockoon.com/
2. Создать новое окружение на порту `3000`
3. Добавить маршруты (см. ниже)
4. Запустить окружение

**Маршруты, соответствующие `ChatApi`:**

| Метод | Путь | Ответ |
|---|---|---|
| POST | `/login` | `200`, plain-text body: `mock-token` |
| GET | `/channels` | `200`, JSON: `["general","kotlin","android","random","itmo"]` |
| GET | `/channel/:channelName` | `200`, JSON-массив сообщений (см. формат ниже) |
| POST | `/messages` | `200`, plain-text: `ok` |
| POST | `/logout` | `200` |

**Формат одного сообщения в `/channel/:channelName`:**
```json
[
  {
    "id": "1",
    "from": "alice",
    "to": "general",
    "data": { "Text": { "text": "Привет всем!" } },
    "time": "2025-01-01T10:00:00Z"
  }
]
```

**Для канала с картинкой:**
```json
{ "data": { "Image": { "link": "example.jpg" } } }
```

Маршрут `/channel/:channelName` можно сделать один с динамическим ответом через Mockoon-шаблоны или сделать несколько отдельных маршрутов по одному на канал.

---

## Шаг 2 — Build Variants: разделить mock и prod окружения

Цель: один и тот же код, два варианта сборки с разными BASE_URL.
`mock` → Mockoon (10.0.2.2:3000), `prod` → реальный сервер (faerytea.name).
Офлайн-режим в обоих вариантах = Room-кэш, без переключения между URL.

**Файл:** `app/build.gradle.kts`

```kotlin
android {
    ...
    flavorDimensions += "server"
    productFlavors {
        create("mock") {
            dimension = "server"
            buildConfigField("String", "BASE_URL", "\"http://10.0.2.2:3000/\"")
        }
        create("prod") {
            dimension = "server"
            buildConfigField("String", "BASE_URL", "\"https://faerytea.name/\"")
        }
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true   // включить генерацию BuildConfig
    }
}
```

**Файл:** `network/RetrofitClient.kt`

```kotlin
const val BASE_URL = BuildConfig.BASE_URL   // значение приходит из активного flavor
```

**Cleartext трафик только для mock-флейвора.**
Создать файл `app/src/mock/AndroidManifest.xml`:
```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest>
    <application android:usesCleartextTraffic="true" />
</manifest>
```
Это переопределит только атрибут `usesCleartextTraffic` для mock-сборки.
В prod-сборке HTTPS, cleartext не нужен.

Активный вариант в Android Studio меняется через `Build Variants` (вкладка снизу слева):
- `mockDebug` — разработка с Mockoon
- `prodDebug` — реальный сервер faerytea.name

---

## Шаг 3 — ChatRepository: удалить in-memory mock

**Файл:** `repository/ChatRepository.kt`

- Удалить `companion object` с `USE_MOCK`, `mockMessages`, `mockIdCounter`
- Убрать все `if (USE_MOCK) { ... }` ветки
- `api` всегда инициализируется (убрать `?: null`)
- Сигнатуры методов и обработка ошибок не меняются — `ChatApi` вызывается напрямую

---

## Шаг 4 — Room: добавить зависимости

**Файл:** `app/build.gradle.kts`

```kotlin
implementation("androidx.room:room-runtime:2.6.1")
implementation("androidx.room:room-ktx:2.6.1")
annotationProcessor("androidx.room:room-compiler:2.6.1")   // или kapt если нет KSP
```

Если используется Kotlin — добавить kapt plugin:
```kotlin
// build.gradle.kts (app)
plugins {
    ...
    id("kotlin-kapt")
}
```
И заменить `annotationProcessor` на:
```kotlin
kapt("androidx.room:room-compiler:2.6.1")
```

---

## Шаг 5 — Room: сущности и DAOs

**Новые файлы в** `db/`:

### `CachedChannelEntity.kt`
```kotlin
@Entity(tableName = "channels")
data class CachedChannelEntity(
    @PrimaryKey val name: String
)
```

### `CachedMessageEntity.kt`
```kotlin
@Entity(tableName = "messages")
data class CachedMessageEntity(
    @PrimaryKey val id: String,
    val channelName: String,
    val fromUser: String,
    val textContent: String?,   // null если картинка
    val imageLink: String?,     // null если текст
    val time: String
)
```

### `ChannelDao.kt`
```kotlin
@Dao
interface ChannelDao {
    @Query("SELECT * FROM channels")
    suspend fun getAll(): List<CachedChannelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(channels: List<CachedChannelEntity>)
}
```

### `MessageDao.kt`
```kotlin
@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE channelName = :channel ORDER BY id ASC")
    suspend fun getByChannel(channel: String): List<CachedMessageEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)   // IGNORE = деудпликация по PK
    suspend fun insertAll(messages: List<CachedMessageEntity>)
}
```

### `AppDatabase.kt`
```kotlin
@Database(entities = [CachedChannelEntity::class, CachedMessageEntity::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
    abstract fun channelDao(): ChannelDao
    abstract fun messageDao(): MessageDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(context, AppDatabase::class.java, "chat_cache.db")
                    .build().also { INSTANCE = it }
            }
    }
}
```

---

## Шаг 6 — NetworkMonitor

**Новый файл:** `network/NetworkMonitor.kt`

```kotlin
class NetworkMonitor(context: Context) {
    private val cm = context.getSystemService(ConnectivityManager::class.java)

    private val _isAvailable = MutableStateFlow(isCurrentlyAvailable())
    val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { _isAvailable.value = true }
        override fun onLost(network: Network)      { _isAvailable.value = false }
    }

    init {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        cm.registerNetworkCallback(request, callback)
    }

    private fun isCurrentlyAvailable(): Boolean {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun unregister() { cm.unregisterNetworkCallback(callback) }
}
```

---

## Шаг 7 — ChatApplication (Application-класс)

**Новый файл:** `ChatApplication.kt`

```kotlin
class ChatApplication : Application() {
    lateinit var networkMonitor: NetworkMonitor
        private set
    lateinit var database: AppDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        networkMonitor = NetworkMonitor(this)
        database = AppDatabase.getInstance(this)
    }
}
```

**В `AndroidManifest.xml`** добавить в тег `<application>`:
```xml
android:name=".ChatApplication"
```

---

## Шаг 8 — ChatRepository: добавить стратегию кэша

**Файл:** `repository/ChatRepository.kt`

Конструктор принимает `AppDatabase`:
```kotlin
class ChatRepository(private val db: AppDatabase) { ... }
```

Стратегия для `getChannels`:
```kotlin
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
    }
}
```

Аналогично для `getMessages`:
- При успехе: `db.messageDao().insertAll(messages.map { it.toCachedEntity() })`
- При `IOException`: читать из Room по channelName, конвертировать обратно в `Message`

Метод-расширение `Message.toCachedEntity()` и `CachedMessageEntity.toMessage()`:
```kotlin
fun Message.toCachedEntity() = CachedMessageEntity(
    id = id, channelName = to, fromUser = from,
    textContent = data.text?.text, imageLink = data.image?.link, time = time
)

fun CachedMessageEntity.toMessage() = Message(
    id = id, from = fromUser, to = channelName, time = time,
    data = MessageData(
        text = textContent?.let { TextContent(it) },
        image = imageLink?.let { ImageContent(it) }
    )
)
```

---

## Шаг 9 — ViewModels: обновить инициализацию Repository

Все три ViewModel создают `ChatRepository()`. Нужно передать `AppDatabase`.

**Вариант А (простой):** достать из Application в ViewModel:
```kotlin
private val db = AppDatabase.getInstance(application)
private val repository = ChatRepository(db)
```

**Вариант Б:** через ViewModelFactory — сложнее, но правильнее. Для учебного проекта Вариант А достаточен.

---

## Шаг 10 — ViewModels: авто-восстановление при появлении сети

**Файл:** `ui/channels/ChannelsViewModel.kt`

```kotlin
private val networkMonitor = (application as ChatApplication).networkMonitor

init {
    loadChannels()
    viewModelScope.launch {
        networkMonitor.isAvailable
            .drop(1)                   // пропустить начальное значение
            .filter { it }             // только переход false→true
            .collect { loadChannels() }
    }
}
```

**Файл:** `ui/messages/MessagesViewModel.kt`

```kotlin
private val networkMonitor = (application as ChatApplication).networkMonitor

val isOnline: LiveData<Boolean> = networkMonitor.isAvailable
    .asLiveData(viewModelScope.coroutineContext)

init {
    viewModelScope.launch {
        networkMonitor.isAvailable
            .drop(1)
            .filter { it }
            .collect {
                if (currentChannel.isNotEmpty()) loadMessages()
            }
    }
}
```

---

## Шаг 11 — MessagesFragment: блокировать кнопку при офлайне

**Файл:** `ui/messages/MessagesFragment.kt`

```kotlin
viewModel.isOnline.observe(viewLifecycleOwner) { online ->
    binding.sendButton.isEnabled = online
    binding.offlineBanner.visibility = if (online) View.GONE else View.VISIBLE
}
```

**Файл:** `layout/fragment_messages.xml`

Добавить баннер над полем ввода:
```xml
<TextView
    android:id="@+id/offlineBanner"
    android:visibility="gone"
    android:text="@string/offline_banner"
    android:background="@android:color/holo_orange_light"
    ... />
```

В `strings.xml`:
```xml
<string name="offline_banner">Нет подключения к сети</string>
```

---

## Шаг 12 — Проверка совместимости с реальным сервером faerytea.name

Сервер снова работает. Переключиться в `prodDebug` и проверить каждый endpoint.

**Известные особенности реального сервера (из README):**

| Особенность | Как обработано |
|---|---|
| `/login` возвращает plain-text токен, не JSON | `ScalarsConverterFactory` первым — уже есть |
| `sendMessage` требует `{from, to, data: {Text: {text: "..."}}}` | `SendMessageRequest` + `MessageData` — уже правильная структура |
| `getMessages` принимает `lastKnownId` как строку | передаём `Int.MAX_VALUE.toString()` — корректно |
| Авторизация через `X-Auth-Token` header | `@Header` в `ChatApi` — уже есть |
| 401 при протухшем токене | `UnauthorizedException` → очистка prefs + экран входа — уже есть |

**Что нужно проверить вручную при переключении на prod:**
1. `POST /login` с реальными логином/паролем → получаем токен
2. `GET /channels` → список каналов не пустой
3. `GET /channel/{name}?limit=20&lastKnownId=2147483647&reverse=true` → сообщения приходят
4. `POST /messages` с правильным телом → 200, сообщение появляется
5. Картинки: `GET /thumb/{link}` и `GET /img/{link}` → Glide загружает

Если что-то из п.1–5 не работает — смотреть в Logcat (OkHttp logging на уровне BODY), сравнить реальный запрос/ответ с тем, что ожидает `ChatApi`.

---

## Шаг 13 — Деудпликация сообщений

### На уровне Room
`@Insert(onConflict = OnConflictStrategy.IGNORE)` в `MessageDao` — одинаковый `id` не вставляется дважды.

### На уровне ViewModel
В `loadMoreMessages()` при prepend-е к списку:
```kotlin
val existingIds = (_messages.value ?: emptyList()).map { it.id }.toSet()
val unique = olderMessages.reversed().filter { it.id !in existingIds }
_messages.value = unique + current
```

В `loadMessages()` (при авто-обновлении) — полностью заменяем список свежими данными, дубликатов не возникает.

---

## Порядок выполнения

| # | Что | Сложность |
|---|---|---|
| 1 | Настроить Mockoon, убедиться что `/channels` отвечает | Низкая |
| 2 | Добавить Product Flavors (mock/prod) в build.gradle, `BuildConfig.BASE_URL` в RetrofitClient | Низкая |
| 3 | Создать `app/src/mock/AndroidManifest.xml` с `usesCleartextTraffic="true"` | Низкая |
| 4 | Убрать in-memory mock из ChatRepository (все `if (USE_MOCK)` блоки) | Низкая |
| 5 | Добавить Room зависимости + kapt/ksp | Низкая |
| 6 | Создать entities, DAOs, AppDatabase | Средняя |
| 7 | Создать ChatApplication, добавить в манифест | Низкая |
| 8 | Обновить ChatRepository: cache strategy в getChannels + getMessages | Средняя |
| 9 | Обновить ViewModel-ы: передать AppDatabase, инициализировать Repository | Низкая |
| 10 | NetworkMonitor + авто-reload в ChannelsViewModel + MessagesViewModel | Средняя |
| 11 | Блокировать кнопку отправки + баннер в MessagesFragment + layout | Низкая |
| 12 | Деудпликация в loadMoreMessages | Низкая |
| 13 | Переключиться на `prodDebug`, проверить каждый endpoint faerytea.name вручную | — |
| 14 | Тест офлайна (mock): остановить Mockoon → кэш показывается; запустить Mockoon → данные обновились | — |
| 15 | Тест офлайна (prod): отключить WiFi/мобильный → кэш показывается; включить → данные обновились | — |

---

## Файлы-итог

### Новые файлы
```
app/src/main/java/ru/snubmaze/chatapp/
├── ChatApplication.kt
├── db/
│   ├── AppDatabase.kt
│   ├── CachedChannelEntity.kt
│   ├── CachedMessageEntity.kt
│   ├── ChannelDao.kt
│   └── MessageDao.kt
└── network/
    └── NetworkMonitor.kt

app/src/mock/AndroidManifest.xml           # usesCleartextTraffic только для mock-флейвора
```

### Изменённые файлы
```
app/src/main/java/ru/snubmaze/chatapp/
├── network/RetrofitClient.kt              # BASE_URL → BuildConfig.BASE_URL
├── repository/ChatRepository.kt           # убрать весь mock-код, добавить Room-кэш
├── ui/channels/ChannelsViewModel.kt       # AppDatabase, авто-reload при сети
├── ui/messages/MessagesViewModel.kt       # AppDatabase, авто-reload, isOnline LiveData
└── ui/messages/MessagesFragment.kt        # баннер + блокировка кнопки по isOnline

app/src/main/res/
├── layout/fragment_messages.xml           # добавить offlineBanner TextView
└── values/strings.xml                     # строка offline_banner

app/src/main/AndroidManifest.xml           # добавить android:name=".ChatApplication"
                                           # НЕ добавлять usesCleartextTraffic сюда —
                                           # только в src/mock/AndroidManifest.xml
app/build.gradle.kts                       # productFlavors + buildConfig = true + kapt/ksp + Room
```

### Архитектурная схема после изменений
```
UI (Fragment)
    ↕ LiveData (messages, isOnline, error)
ViewModel
    ↕ suspend fun / Result<T>
ChatRepository
    ├── сеть доступна  → Retrofit → API (Mockoon или faerytea.name)
    │                             ↓ сохранить в Room
    └── IOException    → Room cache → показать закэшированные данные

NetworkMonitor (StateFlow<Boolean>)
    ├── false→true: ViewModel перезапрашивает данные
    └── false:      кнопка отправки заблокирована
```
