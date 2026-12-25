# MyGram

Личный клиент Telegram для Android: форк [DrKLO/Telegram](https://github.com/DrKLO/Telegram) без новых функций.
Пакет `com.mygram.client`, ставится рядом с официальным приложением. Владелец работает с телефона, поэтому APK
собирается только в GitHub Actions.

## Правила

- Не менять протокол MTProto, шифрование и логику входа (`jni/tgnet`, `jni/mtproto-engine`, `tgnet/`, `LoginActivity`).
- Не убирать спонсорские сообщения и не добавлять функции, о которых не просили.
- Никогда не хардкодить, не коммитить и не логировать `api_id` / `api_hash`. Не просить их прислать.
- Правки держать маленькими, чтобы было проще подтягивать новые версии Telegram. Свой код складывать в
  `org.telegram.mygram`, свои ресурсы в `TMessagesProj_App/src/main/res`, правки в чужих файлах помечать `MyGram:`.

## Структура

| Путь | Что там |
| --- | --- |
| `TMessagesProj/` | Библиотека со всем клиентом: Java, ресурсы, манифест, нативный код |
| `TMessagesProj/src/main/java/org/telegram/messenger` | Логика: `ApplicationLoader`, `MessagesController`, `NotificationsController`, `BuildVars` |
| `TMessagesProj/src/main/java/org/telegram/tgnet` | Схема TL и `ConnectionsManager` (мост к нативной сети) |
| `TMessagesProj/src/main/java/org/telegram/ui` | Экраны. `LaunchActivity` — главный, `SettingsActivity` — настройки |
| `TMessagesProj/src/main/java/org/telegram/mygram` | Код MyGram: ключи API, `theme/` — студия тем |
| `TMessagesProj/jni` | Нативный код. Сторонние исходники — сабмодули, готовые библиотеки лежат в `jni/prebuild/lib` |
| `TMessagesProj/config` | Манифесты вариантов сборки и тестовый `release.keystore` |
| `TMessagesProj_App/` | **Собираемое приложение MyGram**, вариант `afatRelease` |
| `TMessagesProj_App/src/main/res` | Название и иконка MyGram поверх ресурсов библиотеки |
| `TMessagesProj_AppStandalone`, `_AppHuawei`, `_AppHockeyApp`, `_AppTests` | Варианты из оригинала. Для MyGram не настроены и не собираются |
| `TMessagesProj_Modules/` | media3 (included build), jlatexmath, webrtc |
| `buildSrc/` | Плагины Gradle: номера версий, упаковка строк |

## Что отличается от оригинала

- **Пакет.** `APP_PACKAGE` и `APP_ABI_FILTERS` заданы в `gradle.properties`. Java берёт тип аккаунта и MIME-типы
  контактов из `getPackageName()`, манифест — из `${applicationId}`. В `res/xml/{auth,auth_menu,sync_contacts,contacts}.xml`
  подстановки не работают: при смене пакета их нужно править руками. `namespace` и Java-пакеты остались прежними.
- **Название.** `AppName` переопределён в `TMessagesProj_App`. `LocaleController` не берёт его из облачных переводов,
  иначе вернулось бы «Telegram».
- **Ключи API.** `ApiKeys.load()` в `ApplicationLoader.onCreate` читает их из настроек приложения в `BuildVars`.
  Если ключей нет, `postInitApplication`, `startPushService` и `ConnectionsManager.init` ничего не делают, а
  `LaunchActivity`, `ShareActivity` и `ExternalActionActivity` открывают `ApiKeysActivity`. После сохранения процесс
  перезапускается. Сменить ключи: Настройки → Ключи API.
- **Уведомления.** Firebase не настроен. `pushService` и `pushConnection` включены по умолчанию, конфиг сервера их не
  отключает. `NotificationsService` — foreground-сервис типа `specialUse` с тихим уведомлением.
- **Обновления.** `BuildVars.CHECK_UPDATES = false`. Кнопки «Обновить» ведут в Releases этого репозитория.
- **Завязанное на официальное приложение** выключено флагами `BuildVars`: `SAFETYNET_KEY`, `SUPPORTS_PASSKEYS`, `SUPPORTS_FPNV`.

## Студия тем

Настройки → Студия тем. Весь код в `org.telegram.mygram.theme`, штатные редакторы тем не тронуты.

| Класс | Что делает |
| --- | --- |
| `ThemeDraft` | Редактируемая тема. Цвет ключа берётся из первого слоя, где он есть: сам ключ → `ThemeRole` → основа с акцентом. Пишет обычный `.attheme` |
| `ThemeRole` | Понятный цвет («текст моих сообщений») и все ключи `Theme.key_*`, которые от него зависят |
| `ThemePalette` | Готовые стили, случайная тема, палитра по фото |
| `ThemeWallpaper` | Фон чата: до 4 цветов с узором или фото. С узором или фото попадает в файл темы картинкой |
| `ThemePreviewView` | Превью, нарисованное вручную. При рисовании запоминает, какая роль где, поэтому нажатие открывает нужный цвет |
| `ThemeStorage` | Проекты в `files/mygram_themes/*.json`, фото в `images/`. Сохраняются сами |
| `ThemeStudioActivity`, `ThemeColorPicker`, `ThemeViews` | Экран, выбор цвета, мелкие view |

Новый ключ из свежей версии Telegram добавлять в `ThemeRole`: без этого он виден только на вкладке «Все цвета».

## Строки

Новые строки добавлять в `TMessagesProj/src/main/res/values/strings.xml` и `values-ru/strings.xml`, в коде брать через
`LocaleController.getString(R.string.X)`. `Context.getString` роняет приложение (`Resources$NotFoundException`): строк нет
в ресурсах APK, их пакует в assets `TelegramStringsTask`. В классах `Activity` и `Service` не использовать статический
импорт `getString`: вызов без имени класса уйдёт в унаследованный `Context.getString`.

## Сборка

`.github/workflows/build.yml` запускается при push в любую ветку (кроме правок только в `*.md`) и вручную. Собирает
arm64-v8a и публикует APK в Releases: из `master` — обычный релиз, из других веток — pre-release.

Перед публикацией `.github/scripts/launch_test.py` запускает APK на эмуляторе: экран ключей, перезапуск с тестовыми
ключами, фоновая служба, повторный запуск. Если приложение падает, релиз не выходит. Скриншоты лежат в артефактах запуска.

```bash
git submodule update --init --depth 1
./gradlew :TMessagesProj_App:compileAfatReleaseJavaWithJavac   # быстрая проверка Java
./gradlew :TMessagesProj_App:assembleAfatRelease               # APK: TMessagesProj_App/build/outputs/apk/afat/release/app.apk
```

Нужны JDK 17, Android SDK 36, NDK 27.2.12479018, CMake 3.22.1. Если сборка упала, ошибки видны в Summary запуска.

APK подписан тестовым `TMessagesProj/config/release.keystore`: пароль в `gradle.properties`, оба файла публичные. При
смене ключа обновление поверх старой версии не установится.

## Как подключить свой Firebase

1. Создать в Firebase приложение с пакетом `com.mygram.client`.
2. Положить `google-services.json` в `TMessagesProj_App/`: плагин Google Services включится сам.
3. Указать ключ FCM в настройках приложения на my.telegram.org, иначе Telegram не сможет слать push.
