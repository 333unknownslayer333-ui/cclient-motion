![cclient Motion — Telegram для Android](docs/motion.svg)

<div align="center">

**[Скачать APK · 70,5 МБ](https://github.com/333unknownslayer333-ui/cclient-motion/releases/latest/download/cclient-motion-look.apk)**　 · 　[Что нового](https://github.com/333unknownslayer333-ui/cclient-motion/releases/latest)　 · 　[Собрать из исходников](BUILD.md)

Android 7.0+　 /　 ARM64 и ARMv7　 /　 Сборка 742109

</div>

## cclient Motion

Неофициальный клиент Telegram на базе [Forkgram 13.4.7.0](https://github.com/forkgram/TelegramAndroid/tree/e8c7c4ae77e416a228eeebb79f77b83b786fbffe). В Motion можно настроить оформление чатов, собрать сводку входящих и перейти из неё к нужному сообщению.

| Возможность | Как работает |
| --- | --- |
| **Clo** | Нажмите «Сформировать отчёт». Помощник соберёт сводку с учётом исправлений и отмен. В режиме Cloudflare доступно 30 ответов в сутки без личного ключа. |
| **Жидкое стекло** | Полупрозрачные панели, анимация списка при запуске и переливающийся контур сообщений. Контур можно отключить. |
| **Профиль** | Баннер, восемь рамок для аватарки, восемь цветов фона и семь цветов имени и цитат. Локальное оформление видите только вы. Подписку Telegram Premium оно не меняет. |
| **Производительность** | Часть расчётов прокрутки, свайпов, сортировки диалогов и размеров изображений выполняется на Rust. |

### Установка

1. Скачайте **cclient-motion-look.apk** из [последнего релиза](https://github.com/333unknownslayer333-ui/cclient-motion/releases/latest). ZIP с исходниками для установки не нужен.
2. Откройте APK на Android. Motion устанавливается отдельно от официального Telegram.
3. Откройте **Настройки → Настройки cclient** и выберите оформление.

### Данные и проверка

Clo формирует сводку по запросу. До 12 входящих передаются в Cloudflare Workers AI через сервер cclient или в Google при использовании своего ключа Gemini. Дополнительный контекст из личных чатов, включая ваши реплики, подключается отдельно. При включённом сохранении удалённых сообщений на устройстве могут оставаться их копии.

[Передача данных и сборка](BUILD.md) · [SHA-256 и сертификат](release.json) · [Лицензия GPL](LICENSE)

### Исходники

Здесь опубликованы изменения Motion поверх конкретной версии Forkgram. Скрипт [prepare.py](prepare.py) восстанавливает проект из чистой копии базы и проверяет зависимости. Порядок действий описан в [BUILD.md](BUILD.md).

[Код Android](android/TMessagesProj/src/main/java/lagoon) · [Rust](android/rust-core/lib.rs) · [Сервер Clo](clo-worker) · [Патчи Forkgram](patches) · [Тесты](tests)
