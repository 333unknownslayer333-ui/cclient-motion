# cclient Motion · Android · 742179

Неофициальный клиент на базе [Forkgram 13.4.7.0](https://github.com/forkgram/TelegramAndroid/tree/e8c7c4ae77e416a228eeebb79f77b83b786fbffe). Пакет `org.cclient.fork.motion`. Лицензия базового проекта и изменений Android — GPL, см. LICENSE и заголовки файлов.

Это исходники изменений поверх фиксированного коммита Forkgram. Неизменённые файлы и подмодули берутся из публичных репозиториев. Для чтения кода и сверки APK ничего запускать из архива не нужно.

## Как проверить полученный APK

Для файла cclient-motion-742179.apk получены следующие значения.

- SHA-256 APK — 03d1b64c98a650e089dc629662aac8aebe8dfc50ec6cabea1a4547c8c6d75381
- SHA-256 сертификата подписи — 6e7abf2df4c41ddf9d6bd43d4bbae9c8135e614ab2141305ecc4e0d8c04fd9f8

В PowerShell выполните команды ниже. apksigner входит в Android SDK Build Tools.

    Get-FileHash .\cclient-motion-742179.apk -Algorithm SHA256
    apksigner verify --verbose --print-certs .\cclient-motion-742179.apk

Хеш идентифицирует конкретный файл. Сравните сертификат с ранее полученной доверенной версией Motion. Совпадение хеша или подписи не доказывает безопасность кода. Перед публикацией проверены применение изменений и сборка двух libccore.so из Rust. Остальные четыре файла .so сверены с базовым APK. Полная побайтовая воспроизводимость подписанного APK не проверялась. Код Worker в архиве — снимок, сервер может обновляться отдельно.

## Что смотреть

- patches/forkgram.patch — изменения существующих файлов Android, в том числе удаление ресурсов. patches/gradle.patch и patches/media.patch — отдельные правки настроек и подмодуля. Новые файлы перечислены в new-files.txt, содержимое доступно в android/.
- android/TMessagesProj/src/main/java/lagoon/ — код cclient. Clo.java содержит тексты согласия, выбор входящих, запросы и историю. History.java и изменения в MessagesStorage.java относятся к хранению сообщений. ClientSettings.java и ProfileLook.java — локальные настройки. RustCore.java — граница JNI.
- android/rust-core/lib.rs — исходник Rust. rebuild-rust.ps1 — переносимый вариант сборки, rust-core/build.ps1 — первоначальный скрипт с относительным путём к локальному комплекту инструментов.
- clo-worker/index.mjs и wrangler.jsonc — сервер Clo, выбор модели и квоты. Разворачивать его для проверки Android не требуется.
- tests/ — проверки группировки, отбора и фильтрации, а также тест рамок для Robolectric. Тесты Python запускаются из корня подготовленного Android-проекта.
- release.json — хеши APK, сертификата и шести нативных библиотек. SHA256SUMS.txt — контрольные суммы файлов архива.

## Данные

Сводка Clo формируется по запросу. В режиме Cloudflare до 12 выбранных входящих передаются через сервер cclient в Cloudflare Workers AI. По отдельному выбору могут добавляться до двух предыдущих реплик из каждой выбранной личной переписки, включая ваши. Для лимита используется хеш идентификатора аккаунта. В диалоге Clo передаются запрос, история и добавленный контекст. С личным ключом Gemini запросы идут в Google. ИИ обрабатывает данные вне устройства. Функция сохранения удалённых сообщений может оставлять локальные копии сообщений даже после удаления в Telegram.

## Восстановление исходников

Нужны Git, Python 3.10+, Windows с поддержкой длинных путей и доступ к репозиториям. Используйте короткий путь. Распакуйте пакет и откройте PowerShell в каталоге с prepare.py. Не используйте основной рабочий проект.

    git clone -c core.longpaths=true -c core.autocrlf=false --branch 13.4.7.0 --depth 1 https://github.com/forkgram/TelegramAndroid.git source
    git -C source -c core.longpaths=true submodule update --init TMessagesProj_Modules/media TMessagesProj_Modules/jlatexmath

Для точного совпадения нативных зависимостей нужен APK Forkgram из [релиза 13.4.7.0](https://github.com/forkgram/TelegramAndroid/releases/tag/13.4.7.0) с SHA-256 4a6d10f09360570e5f712e45d005d59f95a4dec0226ce65b7527bd42cfc1f4da. Сохраните его как fork.apk рядом с prepare.py. Устанавливать этот файл не нужно.

    python prepare.py source fork.apk

Скрипт проверит версии, применит патчи и добавит файлы. Из базового APK извлекаются только проверенные libtmessages.49.so и libtwidget.so для двух ARM ABI. Их исходный код и ссылки на зависимости находятся в TMessagesProj/jni базового проекта. Проверить отличия можно через git -C source diff и git -C source status --short. Для самостоятельного просмотра изменений без APK достаточно открыть патчи и папку android.

## Сборка

Использовались JDK 17, Android SDK 36, Build Tools 36.0.0 и rustc 1.100.1 (20ddd0171), x86_64-pc-windows-gnu. Скрипт проверит результат по хешам обеих библиотек из APK. Выполните в PowerShell.

    cd source
    rustup toolchain install 1.100.1-x86_64-pc-windows-gnu
    rustup override set 1.100.1-x86_64-pc-windows-gnu
    rustup target add aarch64-linux-android armv7-linux-androideabi
    ..\rebuild-rust.ps1

Создайте local.properties в source, подставив путь к своему SDK и собственные данные приложения с my.telegram.org. Не публикуйте этот файл.

    sdk.dir=C:/Android/Sdk
    cclient.id=YOUR_NUMERIC_APP_ID
    cclient.hash=YOUR_APP_HASH

Команда для получения неподписанной сборки с настройками Motion

    .\gradlew.bat :TMessagesProj_App:assembleAfatRelease -PmotionPreview=true -PunsignedCiRelease=true --no-daemon --max-workers=3

Результат ищите в TMessagesProj_App/build/outputs/apk/afat/release/. Для установки подпишите собственным ключом. У сборки с другим ключом не получится обновить установленный релиз поверх. Для проверки используйте отдельное тестовое устройство. Личные ключи релизной подписи, личные данные Telegram API, файлы сеансов и APK в этот архив не включены.

