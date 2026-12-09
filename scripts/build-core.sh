#!/usr/bin/env bash
# Builds the Rust core for Android and generates the Kotlin bindings.
#
#   bash scripts/build-core.sh [release|debug]
#
# Needs: rustup targets aarch64-linux-android armv7-linux-androideabi
# x86_64-linux-android, `cargo install cargo-ndk`, and ANDROID_NDK_HOME.
set -euo pipefail
cd "$(dirname "$0")/.."

PROFILE="${1:-release}"
FLAG=""
[ "$PROFILE" = "release" ] && FLAG="--release"

# 1. libmelora_ffi.so for every ABI, straight into the app's jniLibs.
cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 \
  -o android/app/src/main/jniLibs build $FLAG -p melora-ffi

# 2. Kotlin bindings. UniFFI reads its metadata from symbols inside a built
#    library, and the release profile strips them (the generator then writes
#    nothing and still exits 0). The bindings are the same for every platform,
#    so read them from an unstripped host build instead.
cargo build -p melora-ffi
if [ -f target/debug/libmelora_ffi.so ]; then
  HOST_LIB=target/debug/libmelora_ffi.so
elif [ -f target/debug/libmelora_ffi.dylib ]; then
  HOST_LIB=target/debug/libmelora_ffi.dylib
else
  echo "error: cargo build did not produce the host melora_ffi library" >&2
  exit 1
fi
cargo run -p uniffi-bindgen -- generate \
  --library "$HOST_LIB" \
  --language kotlin \
  --out-dir android/app/src/main/java \
  --no-format

BINDINGS=android/app/src/main/java/uniffi/melora_ffi/melora_ffi.kt
if [ ! -s "$BINDINGS" ]; then
  echo "error: UniFFI did not write $BINDINGS" >&2
  exit 1
fi

echo "Done. Now: gradle -p android assemble${PROFILE^}"
