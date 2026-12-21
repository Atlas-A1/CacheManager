#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
ANDROID_JAR="${ANDROID_JAR:-$ROOT/tools/android.jar}"
BUILD="$ROOT/build"
OUT_APK="$ROOT/CacheManager.apk"
DIST="${DIST:-/storage/emulated/0/Download/my-projects}"
VERSION_CODE="${VERSION_CODE:-8}"
VERSION_NAME="${VERSION_NAME:-1.7}"

if [ ! -f "$ANDROID_JAR" ]; then
  echo "ERROR: android.jar not found at $ANDROID_JAR" >&2
  exit 1
fi

echo "[1/6] Cleaning build directory"
rm -rf "$BUILD"
mkdir -p "$BUILD/res" "$BUILD/gen" "$BUILD/classes" "$BUILD/dex"

echo "[2/6] Compiling resources with aapt2"
aapt2 compile --dir "$ROOT/app/res" -o "$BUILD/res/resources.zip"

echo "[3/6] Linking resources with aapt2"
aapt2 link \
  -o "$BUILD/app-unsigned.apk" \
  -I "$ANDROID_JAR" \
  --manifest "$ROOT/app/AndroidManifest.xml" \
  -R "$BUILD/res/resources.zip" \
  --java "$BUILD/gen" \
  --auto-add-overlay \
  --min-sdk-version 26 \
  --target-sdk-version 34 \
  --version-code "$VERSION_CODE" \
  --version-name "$VERSION_NAME"

echo "[4/6] Compiling Java sources"
find "$ROOT/app/src" "$BUILD/gen" -name '*.java' | sort > "$BUILD/sources.txt"
javac -encoding UTF-8 -source 11 -target 11 -Xlint:-options -Xlint:deprecation -Werror \
  -classpath "$ANDROID_JAR" \
  -d "$BUILD/classes" \
  @"$BUILD/sources.txt"

echo "[5/6] Converting bytecode to dex with d8"
CLASSES="$(find "$BUILD/classes" -name '*.class' | sort)"
d8 --lib "$ANDROID_JAR" --min-api 26 --output "$BUILD/dex" $CLASSES

( cd "$BUILD/dex" && zip -q -X "$BUILD/app-unsigned.apk" classes.dex )

echo "[6/6] Signing APK"
KEYSTORE="$ROOT/keystore/cachemanager.keystore"
if [ ! -f "$KEYSTORE" ]; then
  mkdir -p "$(dirname "$KEYSTORE")"
  keytool -genkeypair -v \
    -keystore "$KEYSTORE" \
    -storepass android -keypass android \
    -alias cachemanager \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=CacheManager, OU=Personal, O=Personal, L=Local, S=Local, C=US" \
    >/dev/null 2>&1
  echo "Generated signing key: $KEYSTORE"
fi

apksigner sign \
  --ks "$KEYSTORE" \
  --ks-pass pass:android \
  --key-pass pass:android \
  --ks-key-alias cachemanager \
  --out "$OUT_APK" \
  "$BUILD/app-unsigned.apk"

apksigner verify --verbose "$OUT_APK" | head -n 6

if mkdir -p "$DIST" 2>/dev/null; then
  cp -f "$OUT_APK" "$DIST/CacheManager.apk"
  if [ -f "$ROOT/README.txt" ]; then
    cp -f "$ROOT/README.txt" "$DIST/CacheManager-README.txt"
  fi
  echo "APK copied to: $DIST/CacheManager.apk"
else
  echo "WARNING: could not write to $DIST; APK is at $OUT_APK" >&2
fi

ls -lh "$OUT_APK"
