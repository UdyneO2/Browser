#!/usr/bin/env bash
# Builds the Rust core for Android (arm64) and regenerates the Kotlin bindings.
# Needs: rustup target aarch64-linux-android, cargo-ndk, ANDROID_NDK_HOME.
set -euo pipefail
cd "$(dirname "$0")/.."

JNI=app/src/main/jniLibs
mkdir -p "$JNI"

# 1. Native library for the phone.
( cd core && cargo ndk -t arm64-v8a -o "../$JNI" build --release )

# 2. Kotlin bindings come from an unstripped host build (release builds are stripped
#    and carry no UniFFI metadata).
( cd core && cargo build && \
  cargo run --quiet --bin uniffi-bindgen -- generate \
    --library target/debug/libudyneos_core.so --language kotlin --no-format \
    --out-dir ../app/src/main/java )

ls -la "$JNI"/arm64-v8a
