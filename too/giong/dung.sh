#!/usr/bin/env bash
# Dựng libzengiong.so cho Android. Cần Rust và NDK (ANDROID_NDK_HOME hoặc ANDROID_NDK_LATEST_HOME).
set -euo pipefail
cd "$(dirname "$0")"
goc=../..
ghim=c2e03f26442ab2e4b9e14c3919a85eede2f86d84
if [ "$(git -C tinyasr rev-parse HEAD 2>/dev/null || true)" != "$ghim" ]; then
  rm -rf tinyasr
  # Kho này nặng hơn 1 GB vì chứa mọi mô hình, nên chỉ lấy phần mã.
  git clone -q --filter=blob:none --no-checkout https://github.com/dkaraush/tinyasr tinyasr
  git -C tinyasr sparse-checkout set --no-cone /src/ /include/ /Cargo.toml /LICENSE
  git -C tinyasr checkout -q "$ghim"
fi
ndk=${ANDROID_NDK_HOME:-${ANDROID_NDK_LATEST_HOME:?Thiếu NDK}}
bin=$(echo "$ndk"/toolchains/llvm/prebuilt/*/bin)
dung(){ # đích của Rust, tên của Android, nơi đặt
  local v; v=$(echo "$1" | tr a-z- A-Z_)
  env "CARGO_TARGET_${v}_LINKER=$bin/$1"30-clang \
    "CARGO_TARGET_${v}_RUSTFLAGS=-Clink-arg=-Wl,-z,max-page-size=16384" \
    cargo build --release --target "$1"
  mkdir -p "$goc/$3/$2"; cp "target/$1/release/libzengiong.so" "$goc/$3/$2/"
}
rustup target add aarch64-linux-android x86_64-linux-android
dung aarch64-linux-android arm64-v8a src/main/jniLibs
# Chỉ để thử trên máy ảo, không vào bản phát hành.
dung x86_64-linux-android x86_64 src/debug/jniLibs
ls -l $goc/src/*/jniLibs/*/
