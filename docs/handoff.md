# Хендофф для новой сессии

Проект: **AgentTerm** — открытая агентная оболочка для Android.
Репозиторий: https://github.com/romanmankovic333-wq/agentterm (публичный, GPL-3).
Дата: 2026-12-02.

## Что хотим получить

Пользователь ставит APK с GitHub, нажимает иконку — открывается **наш** мобильный
чат, внутри которого на телефоне работает OpenCode: сессии, модели, MCP, скиллы,
плагины, редактор конфига JSON, ключи. Плюс управление самим устройством
(Accessibility/MCP) — этап M3. Всё офлайн-способное, без ПК и облака.

## Архитектура (как задумано)

```
APK (форк termux-app, package io.github.r.agentterm)
 ├─ нативный слой (Java, без Kotlin-плагина):
 │   AgentActivity — WebView-хост
 │   AgentService — foreground: автозапуск OpenCode + UI-сервер
 │   UiServer (NanoHTTPD, 127.0.0.1:8787): статика из assets + прокси /api/* в OpenCode
 │   OpenCodeServer: `opencode service status/start`, порт выбираем свободный
 │   AgentPaths/ServiceConfig: пути префикса, порт+пароль
 ├─ окружение (bootstrap Termux под наш prefix, собран в CI):
 │   bash, node, npm, git, curl, openssh, ripgrep, jq
 ├─ наш веб-UI (SolidJS+Vite, пакуется в assets/ui)
 └─ движок OpenCode (локальный сервер, basic-auth; пароль не уходит в JS)
```

Пароль OpenCode не попадает в JS: WebView общается только с UI-сервером, тот
проксирует запросы с `Authorization`.

## Что уже работает (проверено)

- Сборка **bootstrap** под наш prefix в GitHub Actions: run `46269761579`
  (bash, node, **npm**, git, curl, openssh, ripgrep, jq), проверка префикса и npm.
- Сборка **APK** в CI: run `46311243193`, ставится через `adb install -r`.
- Приложение запускается, foreground-сервис поднимается, **UI-сервер слушает
  8787**, WebView открывает наш интерфейс (экран AgentTerm, список сессий).
- **Свой OpenCode-сервер стартует** на свободном порту (конфликт с Termux
  устранён через `opencode service set port`).
- Unit-тесты Java (`ServiceConfig`, `OpenCodeServer`, `UiServer`) и тесты UI
  (`ui/src/api.test.ts`) зелёные в CI.

## Что не работает / не проверено

- **OpenCode внутри нового приложения не установлен** (после укорочения package
  name старая установка удалена). Код починки уже есть: `AgentService.ensureOpenCode()`
  выполняет `npm install -g @opencode/cli@2.0.31` при первом запуске, но на
  устройстве это **не проверено** (adb-соединение к телефону отвалилось).
  Пока UI показывает `503 «opencode not running»`.
- **Чат end-to-end не проверен**: отправка сообщения, стриминг ответа (SSE),
  карточки инструментов, диффы.
- Устройство сейчас не подключено: `adb connect 127.0.0.1:5555` (беспроводная
  отладка на телефоне) — нужно для смоук-тестов.

## Жёсткие ограничения (дорого выучены)

1. **Длина пути сокета ≤ 108 байт.** Package name должен быть коротким
   (`io.github.r.agentterm` = 21 символ → путь ~83). Длинное имя ломало TermuxAm.
2. **targetSdk = 28** обязателен: иначе Android запрещает исполнять бинарники из
   приватной папки приложения (весь рантайм Termux — такой). Ставим только sideload.
3. **Bootstrap надо пересобирать** под наш package name: в бинарники Termux
   зашит префикс. Готовый чужой архив не запустится.
4. AppArmor сборщика Termux разрешает запись только в `output/` (zip кладём туда).
5. Апстрим переименовал пакеты: `bzip2`→`libbz2`, `curl`→`libcurl` — патчим в CI.
6. Зеркало `dialog` отдаёт битый файл — tarball хостим ассетом своего релиза.
7. `raw.githubusercontent.com` из сети телефона недоступен (404) — раздаём скрипты
   через ассеты Releases.
8. Системный установщик блокирует APK (Play Protect,
   `INSTALL_FAILED_VERIFICATION_FAILURE`) — ставим `adb install -r`.
9. Сборка bootstrap идёт ~2,5 ч (node из исходников). Кэша между прогонами нет.

## Что хочу от ревью

1. Разумна ли архитектура «форк Termux + свой UI-сервер + WebView»? Есть ли
   принципиально более простой путь (proot-дистрибутив, запуск официального
   bootstrap через proot и т.п.) с меньшей ценой поддержки?
2. Как лучше доставлять OpenCode в окружение: npm при первом запуске, бинарь в
   APK (full flavor), или оба? Что надёжнее на Android/bionic?
3. Нужно ли поддерживать `npm` в bootstrap ради MCP через `npx`, или лучше
   ставить MCP-серверы как бинарники/через bun?
4. Как тестировать такое приложение без ручных шагов: автоматический смоук через
   adb (уже используем), unit-тесты на нативный слой, e2e для UI?
5. Безопасность: локальный сервер, прокси, хранение ключей, будущий MCP для
   управления устройством (Accessibility) — что заложить сейчас.
6. Что упростить/удалить: например, отказ от собственного UI в пользу веб-UI
   OpenCode, или наоборот.

## Файлы для чтения

- `STATUS.md` — краткое состояние.
- `docs/superpowers/specs/2026-11-28-agentterm-design.md` — дизайн.
- `docs/superpowers/plans/2026-11-29-m1-ui.md` — план M1 (свой UI + автозапуск).
- `docs/status.md` — журнал проблем и решений.
- `docs/smoke-test.md` — что проверено на устройстве.
- `app/src/main/java/com/termux/agent/` — нативный слой.
- `ui/src/` — наш веб-UI.
- `.github/workflows/` — сборка bootstrap/APK/UI/тестов.
