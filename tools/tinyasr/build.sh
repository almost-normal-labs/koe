#!/usr/bin/env bash
# Rebuild the precompiled Android library on Linux with rustup, clang (NDK) and Git.
set -euo pipefail
cd "$(dirname "$0")"
ndk="${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME}/toolchains/llvm/prebuilt/linux-x86_64/bin"
commit=c2e03f26442ab2e4b9e14c3919a85eede2f86d84
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
git -C "$work" init -q
git -C "$work" fetch --depth 1 https://github.com/dkaraush/tinyasr.git "$commit"
git -C "$work" checkout -q FETCH_HEAD
for arch in aarch64 x86_64; do
  target=$arch-linux-android
  abi=$arch
  if [[ $arch == aarch64 ]]; then abi=arm64-v8a; fi
  rustup target add "$target"
  opts=(--target "$target" --edition=2024 -C opt-level=3 -C panic=abort -C relocation-model=pic)
  rustc "${opts[@]}" --crate-name tinyasr --crate-type=rlib --cfg 'feature="std"' "$work/src/lib.rs" -o "$work/libtinyasr.rlib"
  rustc "${opts[@]}" --crate-type staticlib bridge.rs --extern tinyasr="$work/libtinyasr.rlib" -o "$work/libbridge.a"
  out="../../app/src/main/jniLibs/$abi"
  mkdir -p "$out"
  "$ndk/${target}34-clang" -shared -fPIC -O3 -Wl,-z,max-page-size=16384,--gc-sections,--version-script=jni.map,-z,defs -s jni.c "$work/libbridge.a" -ldl -lm -llog -o "$out/libkoetiny.so"
done
assets=../../app/src/main/assets/tinyasr
mkdir -p "$assets"
cp "$work/models/"{en-es-it-pt.tzf.gz,tinylid.bin.gz,silero_vad.onnx.gz} "$work/LICENSE" "$assets/"
