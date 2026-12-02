# Статус проекта

Обновлено: 2026-11-29

## Сделано

- **M0**: форк Termux со своим package, собственный bootstrap, exec проверен на
  Android 17. Релиз `v0.0.1-m0`.
- **M1 (частично)**: свой мобильный веб-UI уже открывается в приложении
  (экран AgentTerm, список сессий), есть UI-сервер, автозапуск OpenCode,
  foreground-сервис. `opencode` вручную установлен в окружение.

## Известные проблемы

1. **Автозапуск OpenCode зависает.** `boot.log` показывает `boot: start`, дальше
   ничего. То есть `OpenCodeServer.start()` не завершается. Проверено отдельно:
   `opencode service status` при остановленном сервере печатает `stopped` и
   выходит за 0,5 с, значит дело не в самой команде. Дальнейшие шаги:
   - добавить в `AgentService.boot()` лог перед/после каждого вызова
     (`status`, `start`) — чтобы увидеть, какой именно висит;
   - проверить в терминале приложения: `opencode service start; opencode service status` —
     если там всё ок, значит проблема в `ProcessBuilder` (Termux использует свой
     `termux-exec`/LD_PRELOAD, которого у нас нет), и запускать сервер нужно через
     собственный механизм Termux, а не через `ProcessBuilder`.
2. **`npm` нет в bootstrap** — пересборка падала дважды: битое зеркало `dialog`
   (починено, tarball из ассетов релиза) и транзиентный `429` от Maven Central.
   Перезапуск `bootstrap.yml` — в работе (`46252600518`).
3. Установщик APK в системе падает из-за Play Protect — ставим через adb
   (`adb install -r`), см. `docs/smoke-test.md`.

## Следующие шаги

1. Диагностика и починка автозапуска OpenCode (пункт 1).
2. Дождаться bootstrap с npm, пересобрать APK.
3. Проверить чат на устройстве (Task 7 плана M1), обновить `docs/smoke-test.md`.

План: `docs/superpowers/plans/2026-11-29-m1-ui.md`.

## Причина найдена: длина пути (108 байт)

Android/Unix ограничивает путь unix-сокета 108 байтами. У Termux сокет
`/data/data/com.termux/files/apps/com.termux/termux-am/am.sock` (~60 байт) влезает,
а наш package name был слишком длинным: путь доходил до ~106+ и TermuxAm падал
(`LocalSocket Error: ... is greater than 108 bytes`).

Решение: package name укорочен с `io.github.romanmankovic333wq.agentterm` до
**`io.github.r.agentterm`** (21 символ) → путь сокета ~83 байта. Это требует
пересборки bootstrap и APK под новое имя; старая установка не обновится —
её надо удалить и поставить заново.

## 2026-12-02: безопасность и надёжность

Применены предложения из архитектурного ревью (срез 1, без смены UI):

- UI-сервер защищён отдельным случайным Basic-auth паролем
  (`files/home/.agentterm/ui-token`); WebView получает его нативно через
  `onReceivedHttpAuthRequest`. Раньше `/api/*` был доступен любому локальному
  приложению.
- Проверяются `Host` и `Origin`; навигация WebView ограничена точным
  `http://127.0.0.1:8787`.
- Пароль OpenCode больше не попадает в `boot.log`.
- Исправлено преждевременное `disconnect()` upstream-соединения — SSE-поток
  теперь доживает до конца; добавлены timeouts, лимит тела и security-заголовки.
- `ProcessRunner` возвращает exit code, убивает зависшие процессы; npm-установка
  OpenCode больше не обрывается через 20 секунд.
- Манифест: `RUN_COMMAND` — `signature`, убраны неиспользуемые broad
  permissions.
- `install-opencode.sh` проверяет SHA-256 и ставит артефакты атомарно.
- CI запускает все unit-тесты приложения, добавлены тесты `UiAuth`,
  `ProcessRunner` и интеграционные тесты `UiServer` (auth, proxy, SSE).
