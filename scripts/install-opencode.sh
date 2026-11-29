#!/usr/bin/env bash
# Устанавливает бинарь OpenCode в окружение AgentTerm.
# Запускается внутри терминала приложения (пользователь AgentTerm).
set -euo pipefail

VERSION="2.0.31"
BASE="https://github.com/romanmankovic333-wq/agentterm/releases/download/v0.0.1-m0"
SHA256=""

PREFIX="${PREFIX:-/data/data/io.github.romanmankovic333wq.agentterm/files/usr}"
TARGET="$PREFIX/bin/opencode"
LIBDIR="$PREFIX/lib/opencode"

echo "Скачиваю OpenCode $VERSION..."
mkdir -p "$LIBDIR"
curl -L --fail --retry 5 -o "$TARGET.part" "$BASE/opencode-arm64"
curl -L --fail --retry 5 -o "$LIBDIR/libopencode-crhandler.so" "$BASE/libopencode-crhandler.so"

if [ -n "$SHA256" ]; then
  echo "$SHA256  $TARGET.part" | sha256sum -c -
fi

chmod 700 "$TARGET.part"
mv -f "$TARGET.part" "$TARGET"
echo "Готово: $("$TARGET" --version)"