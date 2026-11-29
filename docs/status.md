# Статус проекта

Обновлено: 2026-11-29

## Сделано

- **M0**: форк Termux со своим package, собственный bootstrap, exec проверен на
  Android 17. Релиз `v0.0.1-m0`.
- **M1 (частично)**: свой мобильный веб-UI уже открывается в приложении
  (экран AgentTerm, список сессий), есть UI-сервер, автозапуск OpenCode,
  foreground-сервис. `opencode` вручную установлен в окружение.

## Известные проблемы

1. **UI показывает 503 «opencode not running».** Причина: `opencode service status`
   печатает только URL, а пароль лежит в `~/.config/opencode/service.json`.
   `OpenCodeServer.status()` парсит и порт, и пароль из одного вывода → null.
   Исправление: `ServiceConfig.parse(statusText, passwordText)` — порт из status,
   пароль из service.json (файл `AgentPaths.serviceJson()`); обновить тесты
   `OpenCodeServerTest` (инжектить источник текста service.json).
2. **`opencode` не находится через PATH** в `ProcessRunner`: `ProcessBuilder` не
   ищет по PATH. Исправление: если у `cmd[0]` нет `/`, подставлять
   `AgentPaths.bin(cmd[0]).getAbsolutePath()`.
3. **`npm` нет в bootstrap** — пересборка падала дважды: сначала битое зеркало
   `dialog` (починили — tarball берём из ассетов релиза), потом транзиентный
   `429 Too Many Requests` от Maven Central при сборке `apt`. Правка сработала,
   нужно просто перезапустить workflow `bootstrap.yml`.
4. Установщик APK в системе падает из-за Play Protect — ставим через adb
   (`adb install -r`), см. `docs/smoke-test.md`.

## Следующие шаги

1. Починить пункты 1–2, пересобрать APK, проверить чат на устройстве (Task 7 плана M1).
2. Дождаться bootstrap с npm, пересобрать APK уже с ним.
3. Обновить `docs/smoke-test.md` и README по итогам M1.

План: `docs/superpowers/plans/2026-11-29-m1-ui.md`.
