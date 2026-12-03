# Zombie Outbreak FPS

A first-person shooter built from scratch in **C** with a hand-written
raycasting engine (Wolfenstein-style 3D), rendered with generated textures.
Packaged as a standalone **Windows x64 `.exe`** (no installer, no dependencies).

## Download / run

The ready-to-run executable:

```
dist/zombie_outbreak_win64.exe
```

Just double-click it — it runs fullscreen. (A live download link is also
provided in the chat via the preview server.)

## Controls

| Key | Action |
|-----|--------|
| `W A S D` / Arrows | Move |
| Mouse | Look around |
| `Left Click` | Fire (hold for auto-fire) |
| `Shift` | Sprint |
| `R` | Reload |
| `+` / `-` | Mouse sensitivity |
| `ESC` | Pause |

## Gameplay

Survive endless waves of mutants in a dark industrial compound. Each wave
spawns more and tougher enemies. Kill them for score, pick up health packs
and ammo drops, and don't let them get close — their melee attacks will
drain your health fast.

## How it's built

- **Engine**: pure C11 raycasting renderer — DDA wall casting with textured
  walls/floor/ceiling, sprite billboards with a per-column Z-buffer, hitscan
  shooting, particle effects, screen shake, HUD.
- **Art**: all textures and sprites (walls, floor, ceiling, mutants, weapon
  viewmodel, muzzle flash, pickups) are AI-generated images, processed into
  the game with `tools/build_assets.py` (background keying, cropping,
  resize). Sound effects are synthesized WAVs (`tools/build_assets.py`).
- **Cross-compilation**: the Windows executable is produced on Linux with the
  Zig compiler (`pip install ziglang`), targeting `x86_64-windows-gnu`.

## Rebuild

```sh
pip install ziglang pillow
./build.sh
```

This produces:
- `build/zombie_outbreak_win64.exe` — the Windows game
- `build/zombie_outbreak_test` — a headless test harness (Linux) that runs
  the same code with scripted input and dumps frames to `build/test/`

## Project layout

```
fps/
  assets/          generated source images (PNG)
  tools/           build_assets.py — turns images/audio into src/assets.c
  src/             game engine (C): map, render, player, zombie, game,
                   platform_win32.c (Windows), platform_test.c (test)
  build.sh         build script (zig cc)
```
