#!/usr/bin/env bash
# Builds libkirie_asr.so, Kirie's offline voice library, for each Android ABI into
# app/src/main/jniLibs: tinyasr (Rust, github.com/dkaraush/tinyasr, Apache-2.0) at a fixed commit,
# linked with the small JNI bridge beside this script.
#
# Needs Rust (rustup) and the Android NDK (ANDROID_NDK_HOME, or the ones GitHub's runners set).
# Without the library the app still builds and runs; only offline voice says it can't work.
set -euo pipefail

# Keep in step with VoicePacks.TINYASR_COMMIT: the language files are for this version.
TINYASR_COMMIT=82df8aaa266baacd80f54f80459028dd24e55b31
API=26

here="$(cd "$(dirname "$0")" && pwd)"
root="$(cd "$here/../.." && pwd)"
work="$here/.build"
out="$root/app/src/main/jniLibs"

ndk="${ANDROID_NDK_HOME:-${ANDROID_NDK_LATEST_HOME:-${ANDROID_NDK_ROOT:-}}}"
if [ -z "$ndk" ] || [ ! -d "$ndk" ]; then
    echo "Set ANDROID_NDK_HOME to the Android NDK" >&2
    exit 1
fi
toolchain="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
[ -d "$toolchain" ] || toolchain="$ndk/toolchains/llvm/prebuilt/darwin-x86_64/bin"

# The source without the models (the repository holds gigabytes of them, which the app downloads instead).
src="$work/tinyasr"
if [ ! -d "$src/.git" ]; then
    rm -rf "$src"
    git init -q "$src"
    git -C "$src" remote add origin https://github.com/dkaraush/tinyasr.git
    git -C "$src" sparse-checkout set --no-cone /src /include /Cargo.toml /LICENSE
fi
if [ "$(git -C "$src" rev-parse -q --verify HEAD 2>/dev/null || true)" != "$TINYASR_COMMIT" ]; then
    git -C "$src" fetch -q --depth 1 --filter=blob:none origin "$TINYASR_COMMIT"
    git -C "$src" checkout -q --detach "$TINYASR_COMMIT"
fi

build() {
    local abi="$1" rust="$2" clang="$3"
    rustup target add "$rust" >/dev/null
    local cc="$toolchain/${clang}${API}-clang"
    local upper
    upper="$(echo "$rust" | tr 'a-z-' 'A-Z_')"
    export "CARGO_TARGET_${upper}_LINKER=$cc"
    # tinyasr's 32-bit ARM code is NEON, which every armeabi-v7a phone on Android 8 and newer has.
    if [ "$rust" = armv7-linux-androideabi ]; then export "CARGO_TARGET_${upper}_RUSTFLAGS=-C target-feature=+neon"; fi
    cargo build --quiet --release --features c-api --target "$rust" --manifest-path "$src/Cargo.toml" --target-dir "$work/target"
    mkdir -p "$out/$abi"
    # 16 KB pages: Google Play requires it for apps that target Android 15 and newer.
    "$cc" -shared -fPIC -O2 -Wall -Wextra -Werror \
        -I "$src/include" \
        "$here/kirie_asr_jni.c" \
        "$work/target/$rust/release/libtinyasr.a" \
        -llog -lm -ldl \
        -Wl,--no-undefined -Wl,--gc-sections -Wl,--exclude-libs,ALL -Wl,-z,max-page-size=16384 -s \
        -o "$out/$abi/libkirie_asr.so"
    echo "$abi: $(du -h "$out/$abi/libkirie_asr.so" | cut -f1)"
}

build arm64-v8a aarch64-linux-android aarch64-linux-android
build x86_64 x86_64-linux-android x86_64-linux-android
build armeabi-v7a armv7-linux-androideabi armv7a-linux-androideabi
