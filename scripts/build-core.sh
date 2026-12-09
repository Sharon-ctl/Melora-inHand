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

# 2. Kotlin bindings, read from the library's embedded metadata.
cargo run -p uniffi-bindgen -- generate \
  --library "target/aarch64-linux-android/$PROFILE/libmelora_ffi.so" \
  --language kotlin \
  --out-dir android/app/src/main/java \
  --no-format

echo "Done. Now: gradle -p android assemble${PROFILE^}"
