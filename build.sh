#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
BUILD="$ROOT/build"
OUT_APK="$ROOT/CacheManager.apk"
DIST="${DIST:-/storage/emulated/0/Download/my-projects}"
VERSION_CODE="${VERSION_CODE:-9}"
VERSION_NAME="${VERSION_NAME:-1.8}"
# Rust target triples to build the native helper for (space separated).
# Local Termux build: arm64 only (the package's default toolchain target).
# CI builds all four Android ABIs by setting RUST_TARGETS and the linkers.
RUST_TARGETS="${RUST_TARGETS:-aarch64-linux-android}"

find_android_jar() {
  if [ -n "${ANDROID_JAR:-}" ] && [ -f "$ANDROID_JAR" ]; then
    printf '%s\n' "$ANDROID_JAR"
    return 0
  fi
  local c
  for c in \
      "$ROOT/tools/android.jar" \
      "$HOME/MP/sdk/platforms/android-35/android.jar" \
      "$HOME/MP/sdk/platforms/android-34/android.jar" \
      "${ANDROID_HOME:-/nonexistent}/platforms/android-35/android.jar" \
      "${ANDROID_HOME:-/nonexistent}/platforms/android-34/android.jar" \
      "${ANDROID_SDK_ROOT:-/nonexistent}/platforms/android-35/android.jar" \
      "${ANDROID_SDK_ROOT:-/nonexistent}/platforms/android-34/android.jar"; do
    if [ -f "$c" ]; then
      printf '%s\n' "$c"
      return 0
    fi
  done
  return 1
}

if ! ANDROID_JAR_FOUND="$(find_android_jar)"; then
  echo "ERROR: android.jar not found (set ANDROID_JAR=/path/to/android.jar)" >&2
  exit 1
fi
ANDROID_JAR="$ANDROID_JAR_FOUND"

abi_for_target() {
  case "$1" in
    aarch64-linux-android) echo "arm64-v8a" ;;
    armv7-linux-androideabi|thumbv7neon-linux-androideabi) echo "armeabi-v7a" ;;
    i686-linux-android) echo "x86" ;;
    x86_64-linux-android) echo "x86_64" ;;
    *) return 1 ;;
  esac
}

echo "[1/7] Cleaning build directory"
rm -rf "$BUILD"
mkdir -p "$BUILD/res" "$BUILD/gen" "$BUILD/classes" "$BUILD/dex" "$BUILD/apk-lib"

echo "[2/7] Building Rust cachehelper ($RUST_TARGETS)"
if ! command -v cargo >/dev/null 2>&1; then
  echo "ERROR: cargo not found. Install Rust first: pkg install rust" >&2
  exit 1
fi
HELPER_MANIFEST="$ROOT/native/cachehelper/Cargo.toml"
for TARGET in $RUST_TARGETS; do
  ABI="$(abi_for_target "$TARGET")" || {
    echo "ERROR: unsupported Rust target: $TARGET" >&2
    exit 1
  }
  EXTRA_FLAGS=""
  case "$TARGET" in
    aarch64-linux-android|x86_64-linux-android) EXTRA_FLAGS="-C link-arg=-Wl,-z,max-page-size=16384" ;;
  esac
  (
    cd "$ROOT"
    # shellcheck disable=SC2086
    RUSTFLAGS="${RUSTFLAGS:-} $EXTRA_FLAGS" cargo build --release \
      --manifest-path "$HELPER_MANIFEST" \
      --target "$TARGET" \
      --target-dir "$BUILD/rust-target"
  )
  HELPER_BIN="$BUILD/rust-target/$TARGET/release/cachehelper"
  if [ ! -f "$HELPER_BIN" ]; then
    echo "ERROR: cachehelper binary not produced for $TARGET" >&2
    exit 1
  fi
  mkdir -p "$BUILD/apk-lib/lib/$ABI"
  cp "$HELPER_BIN" "$BUILD/apk-lib/lib/$ABI/libcachehelper.so"
  chmod 755 "$BUILD/apk-lib/lib/$ABI/libcachehelper.so"
  ls -lh "$BUILD/apk-lib/lib/$ABI/libcachehelper.so"
done

echo "[3/7] Compiling resources with aapt2"
aapt2 compile --dir "$ROOT/app/res" -o "$BUILD/res/resources.zip"

echo "[4/7] Linking resources with aapt2"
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

echo "[5/7] Compiling Java sources"
find "$ROOT/app/src" "$BUILD/gen" -name '*.java' | sort > "$BUILD/sources.txt"
javac -encoding UTF-8 -source 11 -target 11 -Xlint:-options -Xlint:deprecation -Werror \
  -classpath "$ANDROID_JAR" \
  -d "$BUILD/classes" \
  @"$BUILD/sources.txt"

echo "[6/7] Converting bytecode to dex with d8"
CLASSES="$(find "$BUILD/classes" -name '*.class' | sort)"
d8 --lib "$ANDROID_JAR" --min-api 26 --output "$BUILD/dex" $CLASSES

( cd "$BUILD/dex" && zip -q -X "$BUILD/app-unsigned.apk" classes.dex )
( cd "$BUILD/apk-lib" && zip -q -X -r "$BUILD/app-unsigned.apk" lib )

echo "[7/7] Signing APK"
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
