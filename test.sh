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

SRC="$ROOT/app/src/com/app/cachemanager"
TESTS="$ROOT/tests/com/app/cachemanager"

javac -encoding UTF-8 -source 11 -target 11 -Xlint:-options \
  -d "$OUT" \
  "$SRC/AppInfo.java" \
  "$SRC/AppSort.java" \
  "$SRC/CleanRules.java" \
  "$SRC/ScanParser.java" \
  "$SRC/Fmt.java" \
  "$TESTS/AppSortTest.java" \
  "$TESTS/CleanRulesTest.java" \
  "$TESTS/ScanParserTest.java" \
  "$TESTS/FmtTest.java"

for TEST in AppSortTest CleanRulesTest ScanParserTest FmtTest; do
  java -cp "$OUT" "com.app.cachemanager.$TEST"
done

if command -v cargo >/dev/null 2>&1; then
  CARGO_OUT="$OUT/cargo-target"
  cargo test --quiet \
    --manifest-path "$ROOT/native/cachehelper/Cargo.toml" \
    --target-dir "$CARGO_OUT"
else
  echo "cargo not found; skipping Rust cachehelper tests" >&2
fi
