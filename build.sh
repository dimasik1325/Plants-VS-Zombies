#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

JAVA_BIN="${JAVA_BIN:-/tmp/tools/jdk-linux/jdk4py/java-runtime/bin/java}"
ECJ_JAR="${ECJ_JAR:-/tmp/tools/ecj.jar}"
ZIG_BIN="${ZIG_BIN:-/tmp/tools/zig/ziglang/zig}"
WIN_JRE_WHL="${WIN_JRE_WHL:-/tmp/tools/jdk4py-win64.whl}"

rm -rf build/classes
mkdir -p build/classes release launcher-win

echo "[1/4] Compiling Java 17 sources..."
if command -v javac >/dev/null 2>&1; then
    find src/main/java -name "*.java" > build/sources.txt
    javac --release 17 -encoding UTF-8 -d build/classes @build/sources.txt
else
    "$JAVA_BIN" -jar "$ECJ_JAR" -17 -encoding UTF-8 -d build/classes src/main/java/pvz
fi

if [ -d "src/main/resources/assets" ]; then
    mkdir -p build/classes/assets
    cp -r src/main/resources/assets/* build/classes/assets/
fi

echo "[2/4] Packaging executable release/PlantsVsZombies.jar..."
python3 - <<'PY'
import os, zipfile

manifest = "Manifest-Version: 1.0\nMain-Class: pvz.Main\n\n"
with zipfile.ZipFile("release/PlantsVsZombies.jar", "w", zipfile.ZIP_DEFLATED, compresslevel=9) as zf:
    zf.writestr("META-INF/MANIFEST.MF", manifest)
    for root, _, files in os.walk("build/classes"):
        for f in sorted(files):
            full = os.path.join(root, f)
            rel = os.path.relpath(full, "build/classes").replace(os.sep, "/")
            zf.write(full, rel)
print("  -> release/PlantsVsZombies.jar:", os.path.getsize("release/PlantsVsZombies.jar"), "bytes")
PY

echo "[3/4] Running automated simulation tests & generating Windows icon..."
JAVA_RUN="$(command -v java || echo "$JAVA_BIN")"
"$JAVA_RUN" -jar release/PlantsVsZombies.jar --self-test build/verify
cp build/verify/icon.ico launcher-win/icon.ico
rm -f "${HOME}/.pvz_java_save.properties"

if [ -x "$ZIG_BIN" ]; then
    echo "[4/4] Building native Windows x64 executables (.exe)..."
    "$ZIG_BIN" rc /fo build/pvz.res launcher-win/pvz.rc
    "$ZIG_BIN" cc -target x86_64-windows-gnu -O2 -Wl,--subsystem,windows -municode \
        launcher-win/launcher.c build/pvz.res -lgdi32 -luser32 -o build/stub.exe

    python3 - "$WIN_JRE_WHL" <<'PY'
import os, struct, sys, zipfile

win_whl = sys.argv[1]
stub_bytes = open("build/stub.exe", "rb").read()
jar_bytes = open("release/PlantsVsZombies.jar", "rb").read()

# 1. Build lightweight PlantsVsZombies-Lite.exe (no embedded JRE, uses system Java 17+)
with open("release/PlantsVsZombies-Lite.exe", "wb") as f:
    f.write(stub_bytes)
    jar_offset = f.tell()
    f.write(jar_bytes)
    footer = struct.pack("<QQQQ8s", 0, 0, jar_offset, len(jar_bytes), b"PVZJAVA1")
    f.write(footer)
print(f"  -> release/PlantsVsZombies-Lite.exe: {os.path.getsize('release/PlantsVsZombies-Lite.exe') / 1024:.1f} KB")

# 2. Repack Windows x64 OpenJDK 21 runtime cleanly under jre21/ and build standalone PlantsVsZombies.exe
if os.path.isfile(win_whl):
    rt_zip_path = "build/jre21-win64.zip"
    prefix = "jdk4py/java-runtime/"
    with zipfile.ZipFile(win_whl, "r") as zin, \
         zipfile.ZipFile(rt_zip_path, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as zout:
        for info in zin.infolist():
            if info.filename.startswith(prefix) and not info.is_dir():
                rel = "jre21/" + info.filename[len(prefix):]
                data = zin.read(info.filename)
                zout.writestr(rel, data)

    rt_bytes = open(rt_zip_path, "rb").read()
    with open("release/PlantsVsZombies.exe", "wb") as f:
        f.write(stub_bytes)
        rt_offset = f.tell()
        f.write(rt_bytes)
        jar_offset = f.tell()
        f.write(jar_bytes)
        footer = struct.pack("<QQQQ8s", rt_offset, len(rt_bytes), jar_offset, len(jar_bytes), b"PVZJAVA1")
        f.write(footer)
    print(f"  -> release/PlantsVsZombies.exe (Standalone w/ OpenJDK 21): {os.path.getsize('release/PlantsVsZombies.exe') / (1024*1024):.2f} MB")
PY
fi

echo "Build complete!"
