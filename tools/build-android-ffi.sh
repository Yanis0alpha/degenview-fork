#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JNI_LIBS_DIR="$ROOT_DIR/android/app/src/main/jniLibs"
KOTLIN_OUT_DIR="$ROOT_DIR/android/app/src/main/java"

# Optional ABI argument (e.g. armeabi-v7a, arm64-v8a, x86_64).
# Defaults to all 3 ABIs if omitted.
if [ $# -gt 0 ]; then
  ABIS=("$@")
else
  ABIS=("armeabi-v7a" "arm64-v8a" "x86_64")
fi

NDK_ARGS=()
for abi in "${ABIS[@]}"; do
  NDK_ARGS+=(-t "$abi")
done

echo "==> Building Rust Android FFI (.so) for: ${ABIS[*]}..."
cargo ndk \
  "${NDK_ARGS[@]}" \
  -o "$JNI_LIBS_DIR" \
  build --release -p degenview-android-ffi

FIRST_ABI="${ABIS[0]}"
echo "==> Generating Kotlin UniFFI bindings from $FIRST_ABI..."
cargo run -p degenview-android-ffi --bin uniffi-bindgen -- generate \
  --library "$JNI_LIBS_DIR/$FIRST_ABI/libdegenview_android_ffi.so" \
  --language kotlin \
  --out-dir "$KOTLIN_OUT_DIR"

echo "==> Done! Native libs in $JNI_LIBS_DIR and Kotlin bindings in $KOTLIN_OUT_DIR"
