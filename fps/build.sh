#!/bin/sh
# Builds the Zombie Outbreak FPS.
# Requires: python3 with the "ziglang" package (pip install ziglang).
set -e
cd "$(dirname "$0")"

ZIG="python3 -m ziglang cc"
mkdir -p build

CORE="src/maths.c src/textures.c src/map.c src/input.c src/audio.c \
src/player.c src/zombie.c src/render.c src/game.c src/main.c src/assets.c"

echo "==> Building Windows x64 executable..."
$ZIG -O2 -Isrc -target x86_64-windows-gnu -Wl,--subsystem,windows \
    -luser32 -lgdi32 -lwinmm \
    $CORE src/platform_win32.c \
    -o build/zombie_outbreak_win64.exe

echo "==> Building Linux test harness..."
mkdir -p build/test
$ZIG -O2 -Isrc \
    $CORE src/platform_test.c \
    -o build/zombie_outbreak_test

echo "==> Done."
echo "    Windows .exe : build/zombie_outbreak_win64.exe"
echo "    Test binary  : build/zombie_outbreak_test"
