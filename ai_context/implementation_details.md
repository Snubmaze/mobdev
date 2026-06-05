# Детали реализации

## Режим работы

Сейчас активен **Mock-режим** (`USE_MOCK = true` в `ChatRepository`).
Реальный сервер `https://faerytea.name/` не используется.
Чтобы переключиться: `const val USE_MOCK = false` в `ChatRepository.companion`.

---

## MainActivity — управление двумя режимами отображения

Ориентация определяется через:
```kotlin
val isLandscape: Boolean
    get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
```

### Портрет
`activity_main.xml` — один `FragmentContainerView` (`nav_host_fragment`).
Навигация через Navigation Component.

### Ландшафт
`layout-land/activity_main.xml` — два контейнера: `channels_pane` + `messages_pane`.
Навигация через `supportFragmentManager` вручную.

`setupLandscape()` логика:
- Нет токена → `showLoginForLandscape()`: скрывает two-pane, показывает NavHostFragment
- Есть токен → `setupTwoPaneLandscape()`: показывает two-pane, ChannelsFragment слева, восстанавливает чат справа

### Переход landscape → portrait
В `onCreate` при `!isLandscape && savedInstanceState != null` удаляются фрагменты из `channels_pane` и `messages_pane` до `setContentView`, чтобы портретный NavHostFragment стартовал без конфликтов.

---

## Особенность пагинации

Первая загрузка: `lastKnownId = Int.MAX_VALUE.toString(), reverse = true`
→ сервер возвращает 20 новейших в убывающем порядке
→ ViewModel делает `.reversed()` для хронологического отображения

Подгрузка старых: `lastKnownId = oldestKnownId, reverse = true`
→ вставка в начало списка
→ позиция прокрутки НЕ сбрасывается (`_scrollToBottom` не вызывается)

---

## Адаптеры

### ChannelsAdapter
- `setSelectedChannel(name)` — подсвечивает выбранный канал синим (`selector_channel_item.xml`)
- `clearSelection()` — вызывается из `MainActivity.closeMessagesPane()`

### MessagesAdapter
- `TYPE_TEXT = 0`, `TYPE_IMAGE = 1`
- Тип определяется: `if (items[position].data.image != null) TYPE_IMAGE else TYPE_TEXT`
- Glide грузит превью: `BASE_URL + "thumb/" + link`
- По тапу на картинку — колбэк `onImageClick(link)`

---

## Навигация на картинку

### Портрет
```kotlin
findNavController().navigate(R.id.action_messages_to_image, Bundle().apply { putString("imagePath", imagePath) })
```

### Ландшафт
```kotlin
parentFragmentManager.beginTransaction()
    .replace(R.id.messages_pane, ImageFragment())
    .addToBackStack(null)
    .commit()
```
Закрытие: `parentFragmentManager.popBackStack()` (не NavController)

---

## Обработка 401

`ChannelsViewModel` и `MessagesViewModel` при `UnauthorizedException`:
1. Очищают SharedPreferences: `remove("token"); remove("name"); remove("pwd")`
2. Эмитят `_unauthorized = true`
3. Fragment наблюдает и вызывает `navigateToLogin()`

---

## Автологин

`LoginViewModel.init` читает prefs при создании.
Если `name != null && pwd != null` → `doLogin(name, pwd)`.
Вызывается при каждом создании ViewModel, но ViewModel выживает при повороте — поэтому при повороте `init` не перезапускается.

---

## Инварианты и нетривиальные моменты

- `ScalarsConverterFactory` обязан быть **первым** в Retrofit, иначе Gson пытается парсить plain-text токен как JSON и падает
- `CancellationException` в Repository всегда пробрасывается (`throw e`), иначе корутина не может быть отменена
- `MessagesViewModel.setChannel()` проверяет `currentChannel == channelName` — без этого каждый поворот делал бы лишний запрос
- `messagesRecyclerView.layoutManager.stackFromEnd = true` — список прокручивается снизу вверх (новые внизу)
- `MessagesFragment.channelName` — `lazy { requireArguments().getString(...) }` — нужно передавать через `arguments`, не конструктор
- `WindowCompat.setDecorFitsSystemWindows(window, false)` в MainActivity + ручное `updatePadding` в фрагментах — edge-to-edge режим

---

## Что НЕ реализовано

- Отправка картинок (только текст)
- Личные сообщения (`/inbox`)
- Pull-to-refresh (только скролл вверх для подгрузки)

---

## Gradle / сборка

- `plugins { alias(libs.plugins.android.application) }` — Version Catalog
- `buildFeatures { viewBinding = true }` — ViewBinding включён
- `compileSdk { version = release(36) { minorApiLevel = 1 } }` — API 36.1 (нестандартный синтаксис Gradle Kotlin DSL)
- Kotlin не указан явно в зависимостях — поставляется через plugin
