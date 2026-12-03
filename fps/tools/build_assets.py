#!/usr/bin/env python3
"""Build assets.h / assets.c for the Zombie Outbreak FPS.

Reads PNGs from ../assets/, preprocesses them (resize, background keying,
cropping for sprites), synthesizes SFX WAVs, extracts a bitmap font, and
emits two C files with all data embedded as static arrays.
"""
import io
import math
import os
import random
import wave

from PIL import Image, ImageDraw, ImageFont, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "assets")
OUT_SRC = os.path.join(HERE, "..", "src")

random.seed(1234)

# ---------------------------------------------------------------------------
# helpers
# ---------------------------------------------------------------------------

def load(name):
    return Image.open(os.path.join(ASSETS, name)).convert("RGBA")


def bg_color(im):
    """Estimate background color from edge pixels."""
    w, h = im.size
    px = im.load()
    samples = []
    for x in range(0, w, max(1, w // 16)):
        samples.append(px[x, 0])
        samples.append(px[x, h - 1])
    for y in range(0, h, max(1, h // 16)):
        samples.append(px[0, y])
        samples.append(px[w - 1, y])
    r = sum(s[0] for s in samples) // len(samples)
    g = sum(s[1] for s in samples) // len(samples)
    b = sum(s[2] for s in samples) // len(samples)
    return r, g, b


def key_bg(im, t0=22, t1=95):
    """Remove uniform background -> alpha channel via color distance."""
    im = im.copy()
    br, bg, bb = bg_color(im)
    px = im.load()
    w, h = im.size
    alpha = im.getchannel("A")
    ap = alpha.load()
    for y in range(h):
        for x in range(w):
            r, g, b = px[x, y][:3]
            d = max(abs(r - br), abs(g - bg), abs(b - bb))
            a = (d - t0) / (t1 - t0)
            if a < 0:
                a = 0
            elif a > 1:
                a = 1
            ap[x, y] = int(a * 255 + 0.5)
    # kill isolated noise pixels from imperfect background estimation
    alpha = alpha.filter(ImageFilter.MedianFilter(3))
    ap = alpha.load()
    for y in range(h):
        for x in range(w):
            if ap[x, y] < 24:
                ap[x, y] = 0
    im.putalpha(alpha)
    return im


def crop_alpha(im, solid_threshold=200, pad=3):
    """Crop to the bounding box of solid (opaque) pixels, keeping a soft edge."""
    solid = im.getchannel("A").point(lambda p: 255 if p > solid_threshold else 0)
    bbox = solid.getbbox()
    if bbox is None:
        return im
    x0 = max(0, bbox[0] - pad)
    y0 = max(0, bbox[1] - pad)
    x1 = min(im.width, bbox[2] + pad)
    y1 = min(im.height, bbox[3] + pad)
    return im.crop((x0, y0, x1, y1))


def to_rgba_bytes(im):
    return list(im.convert("RGBA").tobytes())


# ---------------------------------------------------------------------------
# textures (opaque, tiled)
# ---------------------------------------------------------------------------

TEXTURES = {
    "tex_wall_brick": 256,
    "tex_floor": 256,
    "tex_ceiling": 256,
    "tex_wall_metal": 256,
}

textures_out = {}
for name, size in TEXTURES.items():
    im = load(name + ".png").convert("RGB")
    im = im.resize((size, size), Image.LANCZOS)
    textures_out[name] = to_rgba_bytes(im)

# ---------------------------------------------------------------------------
# sprites (background keyed, cropped, resized)
# ---------------------------------------------------------------------------

def make_sprite(name, target_w, key=True, t0=22, t1=95):
    im = load(name + ".png")
    if key:
        im = key_bg(im, t0, t1)
    im = crop_alpha(im)
    if target_w:
        w, h = im.size
        im = im.resize((target_w, max(1, int(round(h * target_w / w)))), Image.LANCZOS)
    return im


def draw_ammo_icon(size=96):
    """Procedural ammo box icon (green box, yellow label, bullets)."""
    im = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    m = size // 8
    d.rounded_rectangle([m, m, size - m, size - m], radius=size // 8,
                        fill=(58, 74, 44, 255), outline=(28, 36, 22, 255), width=3)
    d.rounded_rectangle([m + 6, m + size // 4, size - m - 6, size - m - 6],
                        radius=size // 12, fill=(214, 182, 62, 255))
    for i in range(3):
        x0 = m + 10 + i * (size // 5)
        d.rounded_rectangle([x0, m + 8, x0 + size // 12, m + size // 4 - 6],
                            radius=3, fill=(240, 240, 220, 255))
    d.text((size // 2, size - m - 8), "AMMO", fill=(30, 30, 20, 255))
    return im


SPRITES = {
    "spr_zombie_a": lambda: make_sprite("tex_zombie_a", 120),
    "spr_zombie_b": lambda: make_sprite("tex_zombie_b", 120),
    "spr_muzzle": lambda: make_sprite("tex_muzzle", 96),
    "spr_health": lambda: make_sprite("tex_health", 84),
    "spr_ammo": lambda: (load("tex_ammo.png").convert("RGBA") if os.path.exists(
        os.path.join(ASSETS, "tex_ammo.png")) else draw_ammo_icon()),
    "spr_gun": lambda: make_sprite("tex_gun", 380),
}

sprites_out = {}
for name, fn in SPRITES.items():
    im = fn()
    if name == "spr_ammo" and not os.path.exists(os.path.join(ASSETS, "tex_ammo.png")):
        im = draw_ammo_icon()
    im = crop_alpha(im)
    sprites_out[name] = to_rgba_bytes(im)
    print(f"{name}: {im.size}")

# ---------------------------------------------------------------------------
# font (8-bit bitmap glyphs from PIL default font)
# ---------------------------------------------------------------------------

def build_font():
    try:
        font = ImageFont.load_default(size=26)
    except TypeError:
        font = ImageFont.load_default()
    glyphs = []
    for c in range(32, 127):
        cell = Image.new("1", (48, 48), 0)
        d = ImageDraw.Draw(cell)
        d.text((4, 0), chr(c), fill=1, font=font)
        bbox = cell.getbbox()
        if bbox is None:
            glyphs.append((0, 0, []))
            continue
        x0, y0, x1, y1 = bbox
        w = x1 - x0
        rows = []
        for y in range(y0, y1):
            row = 0
            for x in range(x0, min(x1, 32)):
                if cell.getpixel((x, y)):
                    row |= 1 << x
            rows.append(row)
        glyphs.append((w, y1 - y0, rows))
    return glyphs


font_glyphs = build_font()

# ---------------------------------------------------------------------------
# synthesized SFX (22050 Hz mono 16-bit)
# ---------------------------------------------------------------------------

SR = 22050

def wav_bytes(samples):
    buf = io.BytesIO()
    with wave.open(buf, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(b"".join(int(max(-32768, min(32767, s))).to_bytes(2, "little", signed=True)
                               for s in samples))
    return buf.getvalue()


def env(n, attack, decay, sustain=0.0, release=0.0, length=None):
    length = length or n
    out = []
    for i in range(length):
        t = i / SR
        if t < attack:
            e = t / max(0.0001, attack)
        elif t < attack + decay:
            e = 1.0 - (t - attack) / max(0.0001, decay)
        elif t < attack + decay + release:
            e = max(0.0, 1.0 - (t - attack - decay) / max(0.0001, release))
        else:
            e = 0.0
        out.append(e)
    return out[:n]


def sfx_gunshot():
    n = int(0.14 * SR)
    out = []
    for i in range(n):
        noise = random.uniform(-1, 1)
        thump = 0.5 * math.sin(2 * math.pi * 90 * i / SR)
        out.append((noise * math.exp(-i / (0.02 * SR)) * 0.8 + thump * math.exp(-i / (0.05 * SR))) * 0.9)
    return wav_bytes(out)


def sfx_click(freq=1400, dur=0.05, amp=0.35):
    n = int(dur * SR)
    out = []
    for i in range(n):
        out.append(amp * math.sin(2 * math.pi * freq * i / SR) * math.exp(-i / (0.01 * SR)))
    return wav_bytes(out)


def sfx_reload():
    a = sfx_click(1200, 0.04, 0.3)
    b = sfx_click(900, 0.05, 0.3)
    return a + b


def sfx_hit():
    n = int(0.07 * SR)
    out = []
    for i in range(n):
        out.append(random.uniform(-1, 1) * math.exp(-i / (0.015 * SR)) * 0.5)
    return wav_bytes(out)


def sfx_groan():
    n = int(0.6 * SR)
    out = []
    for i in range(n):
        t = i / SR
        f = 85 + 18 * math.sin(2 * math.pi * 4 * t)
        saw = 2 * (t * f % 1.0) - 1
        hiss = random.uniform(-1, 1) * 0.15
        e = math.exp(-t / 0.35)
        out.append((saw * 0.5 + hiss) * e * 0.6)
    return wav_bytes(out)


def sfx_zombie_die():
    n = int(0.7 * SR)
    out = []
    for i in range(n):
        t = i / SR
        f = 170 * math.exp(-t / 0.3) + 45
        saw = 2 * (t * f % 1.0) - 1
        noise = random.uniform(-1, 1) * 0.25
        e = math.exp(-t / 0.4)
        out.append((saw * 0.55 + noise) * e * 0.7)
    return wav_bytes(out)


def sfx_hurt():
    n = int(0.28 * SR)
    out = []
    for i in range(n):
        t = i / SR
        noise = random.uniform(-1, 1) * math.exp(-t / 0.09) * 0.6
        thump = 0.4 * math.sin(2 * math.pi * 70 * t) * math.exp(-t / 0.1)
        out.append((noise + thump) * 0.8)
    return wav_bytes(out)


def sfx_pickup():
    out = []
    for f0, f1, d0, d1 in ((620, 880, 0.0, 0.07), (880, 1240, 0.08, 0.14)):
        n = int((d1 - d0) * SR)
        for i in range(n):
            t = (i / SR) + d0
            f = f0 + (f1 - f0) * min(1.0, (t - d0) / (d1 - d0))
            out.append(0.35 * math.sin(2 * math.pi * f * t))
    return wav_bytes(out)


def sfx_wave():
    out = []
    for f, d0, d1 in ((620, 0.0, 0.13), (880, 0.16, 0.30), (880, 0.36, 0.5)):
        n = int((d1 - d0) * SR)
        for i in range(n):
            t = (i / SR) + d0
            out.append(0.32 * math.sin(2 * math.pi * f * t))
    return wav_bytes(out)


def sfx_gameover():
    out = []
    for f, d0, d1 in ((440, 0.0, 0.22), (330, 0.24, 0.46), (220, 0.48, 0.9)):
        n = int((d1 - d0) * SR)
        for i in range(n):
            t = (i / SR) + d0
            out.append(0.35 * math.sin(2 * math.pi * f * t) * math.exp(-(t - d0) / 0.12))
    return wav_bytes(out)


SFX = {
    "sfx_gunshot": sfx_gunshot,
    "sfx_empty": lambda: sfx_click(1300, 0.04, 0.25),
    "sfx_reload": sfx_reload,
    "sfx_hit": sfx_hit,
    "sfx_groan": sfx_groan,
    "sfx_zombie_die": sfx_zombie_die,
    "sfx_hurt": sfx_hurt,
    "sfx_pickup": sfx_pickup,
    "sfx_wave": sfx_wave,
    "sfx_gameover": sfx_gameover,
}

sfx_out = {k: fn() for k, fn in SFX.items()}

# ---------------------------------------------------------------------------
# emit C
# ---------------------------------------------------------------------------

def emit_array(f, name, data, per_line=24):
    f.write(f"static const uint8_t {name}[{len(data)}] = {{\n")
    for i in range(0, len(data), per_line):
        f.write("  " + ",".join(str(b) for b in data[i:i + per_line]) + ",\n")
    f.write("};\n\n")


def main():
    os.makedirs(OUT_SRC, exist_ok=True)

    # header
    with open(os.path.join(OUT_SRC, "assets.h"), "w") as f:
        f.write("// Generated by tools/build_assets.py — do not edit by hand.\n")
        f.write("#ifndef ASSETS_H\n#define ASSETS_H\n\n")
        f.write("#include <stdint.h>\n\n")
        f.write("#define ASSET_COUNT_TEXTURES 4\n#define ASSET_COUNT_SPRITES 6\n")
        f.write("#define ASSET_COUNT_SFX 10\n\n")
        f.write("typedef struct {\n  const uint8_t *data;\n  int width;\n  int height;\n} AssetTex;\n\n")
        f.write("typedef struct {\n  const uint8_t *data;\n  int width;\n  int height;\n} AssetSprite;\n\n")
        f.write("typedef struct {\n  const uint8_t *data;\n  int length;\n} AssetSfx;\n\n")
        f.write("extern const AssetTex ASSET_TEX[ASSET_COUNT_TEXTURES];\n")
        f.write("extern const AssetSfx ASSET_SFX[ASSET_COUNT_SFX];\n")
        for i, name in enumerate(SPRITES):
            f.write(f"extern const AssetSprite ASSET_{name[4:].upper()};\n")
        f.write("\ntypedef struct {\n  int width;\n  int height;\n  uint32_t rows[32];\n} FontGlyph;\n\n")
        f.write("extern const FontGlyph FONT_GLYPHS[95];\n\n")
        f.write("#endif\n")

    # sources
    with open(os.path.join(OUT_SRC, "assets.c"), "w") as f:
        f.write("// Generated by tools/build_assets.py — do not edit by hand.\n")
        f.write("#include \"assets.h\"\n\n")

        tex_names = list(TEXTURES.keys())
        tex_refs = []
        for i, name in enumerate(tex_names):
            emit_array(f, f"TEX_{name.upper()}", textures_out[name])
            tex_refs.append(f"  {{ TEX_{name.upper()}, {TEXTURES[name]}, {TEXTURES[name]} }}")
        f.write("const AssetTex ASSET_TEX[ASSET_COUNT_TEXTURES] = {\n" + ",\n".join(tex_refs) + "\n};\n\n")

        for name in SPRITES:
            im_w = (sprites_out[name] and 0) or 0  # width known below
        # need sizes: recompute quickly
        sprite_sizes = {}
        for name, fn in SPRITES.items():
            im = fn()
            if name == "spr_ammo" and not os.path.exists(os.path.join(ASSETS, "tex_ammo.png")):
                im = draw_ammo_icon()
            im = crop_alpha(im)
            sprite_sizes[name] = im.size
        for name in SPRITES:
            w, h = sprite_sizes[name]
            emit_array(f, f"SPR_{name[4:].upper()}", sprites_out[name])
            f.write(f"const AssetSprite ASSET_{name[4:].upper()} = {{ SPR_{name[4:].upper()}, {w}, {h} }};\n\n")

        sfx_names = list(SFX.keys())
        sfx_refs = []
        for i, name in enumerate(sfx_names):
            emit_array(f, f"WAV_{name.upper()}", sfx_out[name])
            sfx_refs.append(f"  {{ WAV_{name.upper()}, {len(sfx_out[name])} }}")
        f.write("const AssetSfx ASSET_SFX[ASSET_COUNT_SFX] = {\n" + ",\n".join(sfx_refs) + "\n};\n\n")

        f.write("const FontGlyph FONT_GLYPHS[95] = {\n")
        for c, (w, h, rows) in enumerate(font_glyphs):
            while len(rows) < 32:
                rows = rows + [0]
            row_str = ", ".join(str(r) for r in rows[:32])
            f.write(f"  {{{w}, {h}, {{{row_str}}}}}," + ("  // " + chr(c) if 32 <= c < 127 else "") + "\n")
        f.write("};\n")

    print("assets.h / assets.c written to", OUT_SRC)
    print("textures:", len(textures_out), "sprites:", len(sprites_out),
          "sfx:", len(sfx_out), "glyphs:", len(font_glyphs))


if __name__ == "__main__":
    main()
