#!/usr/bin/env bash
set -euo pipefail

# Builds libtinyasr_jni.so (arm64-v8a, 16 KB ELF page-aligned for Android 15/16)
# from upstream dkaraush/tinyasr (Apache 2.0) and app/src/main/cpp/tinyasr_jni.c.
#
# Usage:
#   TINYASR_SRC=/path/to/tinyasr ANDROID_NDK_HOME=/path/to/ndk ./scripts/build_tinyasr_android.sh

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
TINYASR_SRC="${TINYASR_SRC:-}"
ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-${ANDROID_HOME:-/opt/android-sdk}/ndk/28.2.13676358}"
OUT_DIR="${REPO_ROOT}/app/src/main/jniLibs/arm64-v8a"
JNI_SRC="${REPO_ROOT}/app/src/main/cpp/tinyasr_jni.c"
HEADER_DEST="${REPO_ROOT}/app/src/main/cpp/include/tinyasr.h"

if [[ -z "${TINYASR_SRC}" || ! -f "${TINYASR_SRC}/Cargo.toml" ]]; then
    echo "ERROR: Set TINYASR_SRC to a local clone of https://github.com/dkaraush/tinyasr" >&2
    exit 1
fi

TOOLCHAIN="${ANDROID_NDK_HOME}/toolchains/llvm/prebuilt/linux-x86_64/bin"
CLANG="${TOOLCHAIN}/aarch64-linux-android28-clang"
AR="${TOOLCHAIN}/llvm-ar"
STRIP="${TOOLCHAIN}/llvm-strip"
READELF="${TOOLCHAIN}/llvm-readelf"

if [[ ! -x "${CLANG}" ]]; then
    echo "ERROR: NDK compiler not found at ${CLANG}" >&2
    exit 1
fi

mkdir -p "$(dirname "${HEADER_DEST}")" "${OUT_DIR}"
cp "${TINYASR_SRC}/include/tinyasr.h" "${HEADER_DEST}"

echo "==> Building libtinyasr.a (aarch64-linux-android, c-api)..."
(
    cd "${TINYASR_SRC}"
    CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="${CLANG}" \
    CARGO_TARGET_AARCH64_LINUX_ANDROID_AR="${AR}" \
    cargo build --release --target aarch64-linux-android --features c-api
)

STATIC_LIB="${TINYASR_SRC}/target/aarch64-linux-android/release/libtinyasr.a"
if [[ ! -f "${STATIC_LIB}" ]]; then
    echo "ERROR: Static library missing at ${STATIC_LIB}" >&2
    exit 1
fi

echo "==> Linking libtinyasr_jni.so with 16 KB ELF page alignment..."
"${CLANG}" -shared -fPIC -O3 \
    -I"${REPO_ROOT}/app/src/main/cpp" \
    -Wl,-z,max-page-size=16384 \
    -Wl,--gc-sections \
    -Wl,--exclude-libs,ALL \
    -o "${OUT_DIR}/libtinyasr_jni.so" \
    "${JNI_SRC}" \
    "${STATIC_LIB}" \
    -lm -ldl -llog

"${STRIP}" --strip-unneeded "${OUT_DIR}/libtinyasr_jni.so"

echo "==> Verifying ELF architecture and 16 KB LOAD alignment:"
"${READELF}" -l "${OUT_DIR}/libtinyasr_jni.so" | grep -E "LOAD|Align" || true
ls -lh "${OUT_DIR}/libtinyasr_jni.so"
