# STATUS

Обновлено: 2026-11-30

## 1. Идентификаторы и ключевые файлы

- **applicationId: `io.github.r.agentterm`** (укорочен из-за лимита пути сокета
  108 байт). Java-namespace остаётся `com.termux`.
- Ключевые файлы:
  - `app/build.gradle` — applicationId, placeholders, abiFilters `arm64-v8a`.
  - `termux-shared/src/main/java/com/termux/shared/termux/TermuxConstants.java` — `TERMUX_PACKAGE_NAME`, `TERMUX_APP_NAME`.
  - `app/src/main/java/com/termux/agent/` — `AgentActivity` (WebView-хост),
    `AgentService` (foreground, автозапуск OpenCode + UI-сервер),
    `OpenCodeServer`, `UiServer` (порт 8787, прокси `/api/*`),
    `ServiceConfig`, `AgentPaths`, `AssetManagerSource`.
  - `ui/` — наш веб-UI (SolidJS + Vite): `src/App.tsx`, `src/api.ts`.
  - `.github/workflows/` — `bootstrap.yml`, `apk.yml`, `ui.yml`, `android-test.yml`.
  - `scripts/verify-bootstrap.sh`, `scripts/install-opencode.sh`.
  - `docs/status.md` — журнал проблем; `docs/smoke-test.md` — проверки на устройстве.

## 2. Что уже точно работает

- **Bootstrap собирается** в CI под наш prefix: run `46269761579` (bash, node,
  **npm**, git, curl, openssh, ripgrep, jq). Проверка префикса и npm проходит.
- **APK собирается** в CI и ставится на телефон (Android 17, arm64):
  `adb install -r` (системный установщик блокирует Play Protect).
- **Приложение запускается**: foreground-сервис поднимается, UI-сервер слушает
  `127.0.0.1:8787`, WebView открывает наш интерфейс (виден экран AgentTerm).
- **Свой OpenCode-сервер стартует** в приложении: выбирается свободный порт
  (`opencode service set port`), конфликт с Termux устранён.
- Unit-тесты (`ServiceConfig`, `OpenCodeServer`, `UiServer`, `UiAuth`,
  `ProcessRunner`) запускаются в CI все (`:app:testDebugUnitTest`), тесты UI —
  `ui/src/api.test.ts`.

## 2.1. Безопасность и надёжность (2026-12-02)

- **UI-сервер требует собственный Basic-auth.** Случайный пароль создаётся при
  первом запуске в `files/home/.agentterm/ui-token`; WebView получает его через
  `onReceivedHttpAuthRequest`, в JS он не попадает. Пароль OpenCode остаётся
  только в нативном прокси.
- **Проверка Host/Origin**: только `127.0.0.1`/`localhost` и точный origin
  UI-сервера. Внешняя навигация WebView запрещена.
- **Пароль OpenCode больше не пишется в `boot.log`** (раньше туда попадал весь
  `service.json`).
- **Прокси больше не закрывает upstream-соединение до конца ответа** — SSE
  стримится целиком; добавлены connect timeout, лимит тела 8 МБ и заголовки
  `nosniff`/CSP.
- **Процессы**: `ProcessRunner` возвращает exit code, убивает зависшие
  процессы по таймауту; npm-установка OpenCode ждёт до 10 минут и логирует
  только exit code.
- **Манифест**: `RUN_COMMAND` теперь `signature`-permission; убраны
  неиспользуемые broad permissions (storage, overlay, install packages, dump,
  usage stats и т.п.).
- **`install-opencode.sh`** проверяет SHA-256 обоих артефактов и ставит их
  атомарно.

## 3. Что не работает сейчас

- **OpenCode не установлен в окружении нового приложения** (после переименования
  пакета старая установка удалена). В `boot.log`:
  `opencode: not running`, `status raw:` (пусто), `service.json:` (пусто).
- Из-за этого Web UI показывает `503 «opencode not running»`.
- Исправление уже в коде: `AgentService.ensureOpenCode()` при первом запуске
  выполняет `npm install -g @opencode/cli@2.0.31` (npm теперь в bootstrap).
  **Нужно проверить на устройстве**: поставить APK из run `46292393455`
  (или свежую сборку) и посмотреть `files/home/.agentterm/boot.log`.

## Ближайшие шаги

1. Поставить APK со свежей сборки, дождаться npm-установки OpenCode.
2. Проверить чат в UI (отправка сообщения, стриминг) — Task 7 плана M1.
3. Проверить на устройстве Basic-auth UI-сервера: WebView должен открыть UI
   без запроса пароля, а `curl` без заголовка — получить `401`.
