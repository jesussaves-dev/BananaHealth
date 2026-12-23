#!/bin/sh
# Rebuild the arm64 helper. Needs an aarch64 GCC (Arch: aarch64-linux-gnu-gcc).
# The .so name is only so that Android installs it as an executable file.
set -eu
cd "$(dirname "$0")"
out=${1:-../app/src/main/jniLibs/arm64-v8a/libbananaufs.so}
"${CC:-aarch64-linux-gnu-gcc}" -std=gnu99 -Os -Wall -Wextra -Werror \
  -ffreestanding -fno-stack-protector -fno-asynchronous-unwind-tables -fno-pie -no-pie \
  -nostdlib -static -s -Wl,--build-id=none -Wl,-z,max-page-size=16384 -Wl,-z,noexecstack \
  -o "$out" bananaufs.c
sha256sum "$out"
