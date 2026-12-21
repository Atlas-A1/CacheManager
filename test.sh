#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
BASE_TMP="${TMPDIR:-}"
if [ -z "$BASE_TMP" ] || [ ! -d "$BASE_TMP" ] || [ ! -w "$BASE_TMP" ]; then
  if [ -d /data/data/com.termux/files/usr/tmp ] && [ -w /data/data/com.termux/files/usr/tmp ]; then
    BASE_TMP=/data/data/com.termux/files/usr/tmp
  else
    BASE_TMP=/tmp
  fi
fi
OUT="$(mktemp -d "$BASE_TMP/cachemanager-tests.XXXXXX")"
trap 'rm -rf "$OUT"' EXIT

javac -encoding UTF-8 -source 11 -target 11 -Xlint:-options \
  -d "$OUT" \
  "$ROOT/app/src/com/app/cachemanager/AppInfo.java" \
  "$ROOT/app/src/com/app/cachemanager/AppSort.java" \
  "$ROOT/tests/com/app/cachemanager/AppSortTest.java"

java -cp "$OUT" com.app.cachemanager.AppSortTest
