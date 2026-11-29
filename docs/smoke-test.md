# M0 smoke test

Дата: 2026-11-29
Устройство: MTN-NX1 (Honor), Android 17, arm64-v8a
APK: `agentterm-debug.apk` (sha256 проверен). Установка: системный установщик
закрывался из-за проверки Play Protect (`INSTALL_FAILED_VERIFICATION_FAILURE`);
установлено через adb по TCP (`127.0.0.1:5555`) с
`settings put global verifier_verify_adb_installs 0`. Debug-подпись, обновление
поверх будущей release-сборки невозможно без переустановки.

## Что проверено

- Установка APK рядом с обычным Termux (обе программы установлены).
- Первый запуск: bootstrap распаковывается, открывается терминал с префиксом
  `/data/data/io.github.romanmankovic333wq.agentterm/files/usr`.
- `targetSdk 28` не мешает исполнять бинарники из приватной папки на Android 17.

## Вывод инструментов

```
PREFIX=/data/data/io.github.romanmankovic333wq.agentterm/files/usr
uname -m -> aarch64
node -v  -> v26.13.1
git --version -> git version 2.56.1
curl --version -> curl 8.23.0 (aarch64-unknown-linux-android)
jq --version -> jq-1.8.2
rg --version -> ripgrep 16.0.0
ssh -V -> OpenSSH_10.6p2
```

Скриншот: `docs/assets/m0-terminal.png`.

## Чего ещё нет (следующие этапы)

- OpenCode не установлен (`opencode: inaccessible or not found` — ожидаемо).
- Своего веб-UI нет, показывается терминал Termux.

## OpenCode внутри AgentTerm (ручная проверка)

OpenCode установлен в окружение приложения скриптом `scripts/install-opencode.sh`
(ассеты релиза `v0.0.1-m0`): бинарь + `libopencode-crhandler.so` в
`$PREFIX/lib/opencode`. В терминале AgentTerm:

```
$ opencode --version
opencode v2.0.31
```

Скриншот: `docs/assets/m1-opencode-running.png`.
