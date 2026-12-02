#!/usr/bin/env bash
# Устанавливает бинарь OpenCode в окружение AgentTerm.
# Запускается внутри терминала приложения (пользователь AgentTerm).
set -euo pipefail

VERSION="2.0.31"
BASE="https://github.com/romanmankovic333-wq/agentterm/releases/download/v0.0.1-m0"
SHA256_OPENCODE="ac0d6c04e99d7561c282746787409fecac45bd1a4cee45bcd5160c3d80814416"
SHA256_LIB="33f51725ce36bde431a971e9b0fa9a19d71737aec38d8161f3365a36032280f5"

PREFIX="${PREFIX:-/data/data/io.github.r.agentterm/files/usr}"
TARGET="$PREFIX/bin/opencode"
LIBDIR="$PREFIX/lib/opencode"
LIB="$LIBDIR/libopencode-crhandler.so"

download() {
  local url="$1" dest="$2" sha="$3"
  curl -L --fail --retry 5 -o "$dest.part" "$url"
  echo "$sha  $dest.part" | sha256sum -c -
  mv -f "$dest.part" "$dest"
}

echo "Скачиваю OpenCode $VERSION..."
mkdir -p "$LIBDIR" "$PREFIX/bin"
download "$BASE/opencode-arm64" "$TARGET" "$SHA256_OPENCODE"
download "$BASE/libopencode-crhandler.so" "$LIB" "$SHA256_LIB"
chmod 700 "$TARGET"
echo "Готово: $("$TARGET" --version)"
