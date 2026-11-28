#!/usr/bin/env bash
set -euo pipefail
ZIP="${1:?usage: verify-bootstrap.sh <bootstrap.zip>}"
PREFIX="/data/data/io.github.romanmankovic333wq.agentterm/files/usr"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
unzip -q "$ZIP" -d "$TMP"
BIN="$TMP/bin/bash"
[ -f "$BIN" ] || { echo "FAIL: bin/bash missing"; exit 1; }
if grep -aq "$PREFIX" "$BIN" && ! grep -aq "/data/data/com.termux/files" "$BIN"; then
  echo "PASS: prefix $PREFIX"
else
  echo "FAIL: wrong prefix in $BIN"
  exit 1
fi