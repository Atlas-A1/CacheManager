#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
OUT="${TMPDIR:-/data/data/com.termux/files/usr/tmp}/cachemanager-tests"
rm -rf "$OUT"
mkdir -p "$OUT"

javac -encoding UTF-8 -source 11 -target 11 -Xlint:-options \
  -d "$OUT" \
  "$ROOT/app/src/com/app/cachemanager/AppInfo.java" \
  "$ROOT/app/src/com/app/cachemanager/AppSort.java" \
  "$ROOT/tests/com/app/cachemanager/AppSortTest.java"

java -cp "$OUT" com.app.cachemanager.AppSortTest
