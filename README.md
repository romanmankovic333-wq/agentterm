# AgentTerm

Открытая агентная оболочка для Android: мобильный UI агента, встроенное
окружение Termux, OpenCode как движок.

Статус: **M0 (каркас) + hardening** — приложение собирается и запускается,
окружение разворачивается на телефоне. Агент и свой UI — в следующих этапах.
Локальный UI-сервер и прокси закрыты Basic-auth, секреты не пишутся в логи.

## Что уже работает

- APK со своим package `io.github.r.agentterm` (ставится рядом
  с обычным Termux).
- Своё окружение Termux под наш префикс: bash, node, git, curl, openssh,
  ripgrep, jq.
- Терминал внутри приложения, исполнение бинарников из приватной папки
  (проверено на Android 17, arm64).

## Установка (M0)

Сборка M0 — **debug/test**, подписана debug-ключом. Позже release-подпись будет
другой, и такую сборку нельзя будет обновить поверх — только переустановить.

1. Скачай `agentterm-debug.apk` из [Releases](../../releases).
2. Установи (нужен sideload: неизвестные источники).
3. Открой AgentTerm, дождись распаковки окружения.

Системный установщик может не поставить APK, если включена проверка Play Protect
(ошибка `INSTALL_FAILED_VERIFICATION_FAILURE`, иногда установщик просто
закрывается). Тогда ставь через adb:

```bash
adb connect 127.0.0.1:5555
adb shell settings put global verifier_verify_adb_installs 0
adb install -r agentterm-debug.apk
```

## Требования

- Android 7+ (проверено на Android 17), arm64-v8a.
- ~400 МБ свободного места.

## Сборка

Всё в GitHub Actions: `Build bootstrap` (один раз, ~2.5 ч) → `Build APK`.
См. `docs/superpowers/`.

## Документы

- Дизайн: `docs/superpowers/specs/2026-11-28-agentterm-design.md`
- План M0: `docs/superpowers/plans/2026-11-28-m0-skeleton.md`
- Смоук-тест: `docs/smoke-test.md`

Лицензия: GPL-3.0 (форк Termux). Подробности — в NOTICE.
