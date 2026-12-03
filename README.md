# Plants-VS-Zombies

This repository now hosts **Zombie Outbreak FPS** — a first-person shooter
built from scratch in C with a hand-written raycasting 3D engine.

## The game

A survival FPS: fight endless waves of mutants in a dark industrial compound.

- **First-person** raycasting engine (textured walls, floor & ceiling, sprite
  enemies with Z-buffer occlusion, hitscan shooting, particles, screen shake).
- **AI-generated art**: all textures and sprites (walls, floor, mutants,
  weapon viewmodel, muzzle flash, pickups) were generated as images and
  processed into the game; sound effects are synthesized.
- **Standalone Windows x64 executable** — no installer, no dependencies.

### Download the .exe

The ready-to-run game: **`dist/zombie_outbreak_win64.exe`**

A live download link is served from this sandbox (see the chat). Just
download it and double-click to play (runs fullscreen).

### Controls

`WASD`/Arrows — move · Mouse — look · Left click — fire · Shift — sprint ·
`R` — reload · `+`/`-` — sensitivity · `ESC` — pause

### Rebuild

```sh
pip install ziglang pillow
cd fps && ./build.sh
```

See `fps/README.md` for full details on the engine and sources.
