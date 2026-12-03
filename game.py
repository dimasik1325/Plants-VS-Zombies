#!/usr/bin/env python3
"""
Plants vs Zombies: Arena Shooter — desktop version (pygame).
Twin-stick arena shooter: you are the pea shooter, zombies come in waves.
WASD move, mouse aim, LMB shoot, R reload, Shift sprint, P pause.
Build to .exe with:  pyinstaller --onefile --windowed --name PlantsVsZombies game.py
"""
import math
import os
import random
import struct
import sys
import wave

import pygame

# ---------- paths (PyInstaller aware) ----------
def base_dir():
    if getattr(sys, "frozen", False):
        return sys._MEIPASS
    return os.path.dirname(os.path.abspath(__file__))

BASE = base_dir()
ASSETS = os.path.join(BASE, "assets")

W, H = 960, 640
FPS = 60
ARENA_PAD = 24

pygame.init()
pygame.display.set_caption("Plants vs Zombies: Arena Shooter")
screen = pygame.display.set_mode((W, H))
clock = pygame.time.Clock()
font_big = pygame.font.SysFont("arial", 44, bold=True)
font_med = pygame.font.SysFont("arial", 24, bold=True)
font_small = pygame.font.SysFont("arial", 16)

GREEN = (124, 252, 0)
DARK = (10, 20, 10)
RED = (244, 67, 54)
YELLOW = (255, 215, 0)


# ---------- procedural sounds (no external files) ----------
def make_wav(path, freq, dur, wave_type="sine", vol=0.4, slide=0):
    sr = 22050
    n = int(sr * dur)
    frames = bytearray()
    for i in range(n):
        t = i / sr
        f = freq + slide * (i / n)
        if wave_type == "square":
            v = 1.0 if math.sin(2 * math.pi * f * t) > 0 else -1.0
        elif wave_type == "saw":
            v = 2 * (f * t - math.floor(f * t + 0.5))
        else:
            v = math.sin(2 * math.pi * f * t)
        v *= vol * (1 - i / n)
        frames += struct.pack("<h", int(v * 32767))
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sr)
        wf.writeframes(bytes(frames))


SOUNDS = {}
try:
    pygame.mixer.init()
    tmp = os.path.join(BASE, "_sfx_tmp")
    os.makedirs(tmp, exist_ok=True)
    specs = {
        "shoot": (700, 0.08, "square", 0.25, -500),
        "hit": (200, 0.07, "sine", 0.4, -100),
        "kill": (400, 0.3, "saw", 0.3, -350),
        "hurt": (110, 0.25, "saw", 0.5, -60),
        "pickup": (880, 0.15, "sine", 0.4, 300),
        "reload": (300, 0.1, "square", 0.3, 200),
    }
    for name, (f, d, wt, v, sl) in specs.items():
        p = os.path.join(tmp, name + ".wav")
        make_wav(p, f, d, wt, v, sl)
        SOUNDS[name] = pygame.mixer.Sound(p)
except Exception:
    SOUNDS = {}


def sfx(name):
    if name in SOUNDS:
        SOUNDS[name].play()


# ---------- sprites (AI-generated images, bg removed by corner colorkey) ----------
def load_sprite(rel, size):
    path = os.path.join(BASE, rel)
    if not os.path.exists(path):
        return None
    try:
        img = pygame.image.load(path).convert()
        img = pygame.transform.smoothscale(img, (size, size))
        # corner color -> transparent
        corners = [img.get_at((2, 2)), img.get_at((size - 3, 2)),
                   img.get_at((2, size - 3)), img.get_at((size - 3, size - 3))]
        avg = tuple(sum(c[i] for c in corners) // 4 for i in range(3))
        img.set_colorkey(avg)
        return img
    except Exception:
        return None


player_img = load_sprite("assets/sprites/player.png", 72)
zombie_img = load_sprite("assets/sprites/zombie.png", 72)
logo_img = None
try:
    logo_path = os.path.join(BASE, "assets/textures/logo.jpg")
    if os.path.exists(logo_path):
        logo_img = pygame.image.load(logo_path).convert()
        logo_img = pygame.transform.smoothscale(logo_img, (480, 270))
except Exception:
    logo_img = None
ground_img = None
try:
    ground_path = os.path.join(BASE, "assets/textures/ground.jpg")
    if os.path.exists(ground_path):
        ground_img = pygame.image.load(ground_path).convert()
        ground_img = pygame.transform.smoothscale(ground_img, (240, 240))
except Exception:
    ground_img = None


def draw_token(surf, img, x, y, ring_color, r=36):
    pygame.draw.circle(surf, ring_color, (int(x), int(y)), r)
    pygame.draw.circle(surf, (20, 30, 20), (int(x), int(y)), r - 3)
    if img:
        surf.blit(img, (int(x - img.get_width() / 2), int(y - img.get_height() / 2)))
    else:
        pygame.draw.circle(surf, ring_color, (int(x), int(y)), r - 8)


# ---------- entities ----------
class Player:
    def __init__(self):
        self.x, self.y = W / 2, H / 2
        self.r = 26
        self.hp = 100
        self.speed = 4.2
        self.ammo = 30
        self.max_ammo = 30
        self.reloading = False
        self.reload_t = 0
        self.fire_cd = 0
        self.rapid_until = 0
        self.angle = 0

    def update(self, dt, keys, mouse_pos, mouse_down, peas, zombies):
        sprint = keys[pygame.K_LSHIFT] or keys[pygame.K_RSHIFT]
        sp = self.speed * (1.6 if sprint else 1.0)
        dx = dy = 0
        if keys[pygame.K_w] or keys[pygame.K_UP]:
            dy -= 1
        if keys[pygame.K_s] or keys[pygame.K_DOWN]:
            dy += 1
        if keys[pygame.K_a] or keys[pygame.K_LEFT]:
            dx -= 1
        if keys[pygame.K_d] or keys[pygame.K_RIGHT]:
            dx += 1
        if dx or dy:
            n = math.hypot(dx, dy)
            self.x += dx / n * sp * dt * 60
            self.y += dy / n * sp * dt * 60
        self.x = max(ARENA_PAD + self.r, min(W - ARENA_PAD - self.r, self.x))
        self.y = max(ARENA_PAD + self.r, min(H - ARENA_PAD - self.r, self.y))
        self.angle = math.atan2(mouse_pos[1] - self.y, mouse_pos[0] - self.x)
        self.fire_cd -= dt
        if self.reloading:
            self.reload_t -= dt
            if self.reload_t <= 0:
                self.ammo = self.max_ammo
                self.reloading = False
        rapid = pygame.time.get_ticks() < self.rapid_until
        if mouse_down and self.fire_cd <= 0 and not self.reloading:
            if self.ammo > 0:
                self.ammo -= 1
                self.fire_cd = 0.07 if rapid else 0.16
                sfx("shoot")
                peas.append(Pea(self.x + math.cos(self.angle) * 30,
                                self.y + math.sin(self.angle) * 30, self.angle))
            else:
                self.start_reload()
                sfx("reload")

    def start_reload(self):
        if not self.reloading and self.ammo < self.max_ammo:
            self.reloading = True
            self.reload_t = 1.2
            sfx("reload")


class Pea:
    def __init__(self, x, y, angle):
        self.x, self.y = x, y
        self.vx = math.cos(angle) * 620
        self.vy = math.sin(angle) * 620
        self.life = 1.6

    def update(self, dt):
        self.x += self.vx * dt
        self.y += self.vy * dt
        self.life -= dt
        return self.life > 0 and 0 < self.x < W and 0 < self.y < H

    def draw(self, surf):
        pygame.draw.circle(surf, (118, 255, 3), (int(self.x), int(self.y)), 6)
        pygame.draw.circle(surf, (220, 255, 180), (int(self.x), int(self.y)), 3)


class Zombie:
    def __init__(self, x, y, kind):
        self.x, self.y = x, y
        self.kind = kind
        if kind == "fast":
            self.hp = self.max_hp = 40
            self.speed = 190
            self.dmg = 8
            self.score = 150
            self.r = 24
        elif kind == "boss":
            self.hp = self.max_hp = 500
            self.speed = 95
            self.dmg = 25
            self.score = 1000
            self.r = 44
        else:
            self.hp = self.max_hp = 60
            self.speed = 120
            self.dmg = 10
            self.score = 100
            self.r = 26
        self.atk_cd = 0
        self.wob = random.random() * 10

    def update(self, dt, player, on_attack):
        dx, dy = player.x - self.x, player.y - self.y
        d = math.hypot(dx, dy) or 1
        if d > self.r + player.r - 4:
            self.x += dx / d * self.speed * dt
            self.y += dy / d * self.speed * dt
        self.wob += dt * 8
        self.atk_cd -= dt
        if d < self.r + player.r + 6 and self.atk_cd <= 0:
            self.atk_cd = 1.0
            on_attack(self.dmg)


class Pickup:
    def __init__(self, x, y):
        roll = random.random()
        self.kind = "health" if roll < 0.45 else "ammo" if roll < 0.8 else "rapid"
        self.x, self.y = x, y
        self.t = 0

    def draw(self, surf):
        self.t += 0.05
        y = self.y + math.sin(self.t) * 4
        colors = {"health": RED, "ammo": YELLOW, "rapid": (255, 145, 0)}
        c = colors[self.kind]
        pygame.draw.circle(surf, c, (int(self.x), int(y)), 12)
        pygame.draw.circle(surf, (255, 255, 255), (int(self.x), int(y)), 12, 2)
        if self.kind == "health":
            pygame.draw.rect(surf, (255, 255, 255), (int(self.x) - 2, int(y) - 7, 4, 14))
            pygame.draw.rect(surf, (255, 255, 255), (int(self.x) - 7, int(y) - 2, 14, 4))
        elif self.kind == "ammo":
            pygame.draw.rect(surf, (60, 60, 60), (int(self.x) - 6, int(y) - 7, 12, 14))
        else:
            pygame.draw.polygon(surf, (255, 255, 255),
                                [(int(self.x), int(y) - 8), (int(self.x) - 6, int(y) + 2),
                                 (int(self.x) - 1, int(y) + 2), (int(self.x) - 2, int(y) + 8),
                                 (int(self.x) + 6, int(y) - 2), (int(self.x) + 1, int(y) - 2)])


# ---------- game state ----------
class Game:
    def __init__(self):
        self.reset()

    def reset(self):
        self.player = Player()
        self.peas = []
        self.zombies = []
        self.pickups = []
        self.particles = []
        self.score = 0
        self.kills = 0
        self.wave = 0
        self.spawn_queue = []
        self.spawn_timer = 0
        self.start_wave(1)

    def start_wave(self, n):
        self.wave = n
        count = 4 + n * 2
        self.spawn_queue = []
        for _ in range(count):
            self.spawn_queue.append("fast" if n >= 2 and random.random() < 0.3 else "normal")
        if n % 5 == 0:
            self.spawn_queue.append("boss")
        self.spawn_timer = 0

    def spawn(self):
        side = random.randrange(4)
        if side == 0:
            x, y = random.uniform(40, W - 40), 40
        elif side == 1:
            x, y = random.uniform(40, W - 40), H - 40
        elif side == 2:
            x, y = 40, random.uniform(40, H - 40)
        else:
            x, y = W - 40, random.uniform(40, H - 40)
        self.zombies.append(Zombie(x, y, self.spawn_queue.pop()))

    def hurt(self, dmg):
        self.player.hp -= dmg
        sfx("hurt")
        if self.player.hp <= 0:
            self.player.hp = 0
            return False
        return True


def draw_arena(surf):
    if ground_img:
        for gx in range(0, W, 240):
            for gy in range(0, H, 240):
                surf.blit(ground_img, (gx, gy))
    else:
        surf.fill((46, 90, 40))
    pygame.draw.rect(surf, (120, 85, 50), (ARENA_PAD, ARENA_PAD, W - 2 * ARENA_PAD, H - 2 * ARENA_PAD), 6)


def draw_hud(surf, game):
    p = game.player
    # health
    pygame.draw.rect(surf, (0, 0, 0), (16, H - 46, 264, 30))
    pygame.draw.rect(surf, GREEN, (18, H - 44, 260, 26), 2)
    hpw = int(256 * max(0, p.hp) / 100)
    col = GREEN if p.hp > 50 else (255, 152, 0) if p.hp > 25 else RED
    pygame.draw.rect(surf, col, (20, H - 42, hpw, 22))
    surf.blit(font_small.render(f"HP {int(p.hp)}", True, (255, 255, 255)), (24, H - 38))
    # ammo
    surf.blit(font_med.render(f"{p.ammo} / ∞", True, GREEN), (W - 130, H - 48))
    if p.reloading:
        surf.blit(font_small.render("RELOADING...", True, YELLOW), (W - 130, H - 22))
    if pygame.time.get_ticks() < p.rapid_until:
        surf.blit(font_small.render("⚡ RAPID FIRE", True, YELLOW), (16, H - 70))
    # top bar
    surf.blit(font_med.render(f"WAVE {game.wave}", True, (255, 255, 255)), (W // 2 - 160, 12))
    surf.blit(font_med.render(f"SCORE {game.score}", True, GREEN), (W // 2 - 20, 12))
    left = len([z for z in game.zombies]) + len(game.spawn_queue)
    surf.blit(font_med.render(f"ZOMBIES {left}", True, RED), (W // 2 + 140, 12))
    # crosshair
    mx, my = pygame.mouse.get_pos()
    pygame.draw.circle(surf, GREEN, (mx, my), 10, 2)
    pygame.draw.line(surf, GREEN, (mx - 14, my), (mx - 5, my), 2)
    pygame.draw.line(surf, GREEN, (mx + 5, my), (mx + 14, my), 2)
    pygame.draw.line(surf, GREEN, (mx, my - 14), (mx, my - 5), 2)
    pygame.draw.line(surf, GREEN, (mx, my + 5), (mx, my + 14), 2)


def main():
    game = Game()
    state = "menu"  # menu | play | pause | over
    running = True
    while running:
        dt = min(clock.tick(FPS) / 1000.0, 0.05)
        keys = pygame.key.get_pressed()
        mouse_pos = pygame.mouse.get_pos()
        mouse_down = pygame.mouse.get_pressed()[0]

        for event in pygame.event.get():
            if event.type == pygame.QUIT:
                running = False
            if event.type == pygame.KEYDOWN:
                if event.key == pygame.K_r and state == "play":
                    game.player.start_reload()
                if event.key == pygame.K_p and state == "play":
                    state = "pause"
                elif event.key == pygame.K_p and state == "pause":
                    state = "play"
                if event.key == pygame.K_ESCAPE:
                    if state == "play":
                        state = "pause"
                    elif state in ("pause", "over"):
                        state = "menu"
                if event.key in (pygame.K_RETURN, pygame.K_SPACE):
                    if state == "menu":
                        game = Game()
                        state = "play"
                    elif state == "over":
                        game = Game()
                        state = "play"
            if event.type == pygame.MOUSEBUTTONDOWN and event.button == 1:
                if state == "menu":
                    game = Game()
                    state = "play"
                elif state == "over":
                    game = Game()
                    state = "play"

        if state == "play":
            p = game.player
            p.update(dt, keys, mouse_pos, mouse_down, game.peas, game.zombies)
            # spawning
            if game.spawn_queue:
                game.spawn_timer -= dt
                if game.spawn_timer <= 0:
                    game.spawn_timer = 1.1
                    game.spawn()
            elif not game.zombies:
                game.score += 250
                game.start_wave(game.wave + 1)
            # peas
            game.peas = [pea for pea in game.peas if pea.update(dt)]
            for pea in list(game.peas):
                for z in list(game.zombies):
                    if math.hypot(pea.x - z.x, pea.y - z.y) < z.r + 6:
                        z.hp -= 25
                        sfx("hit")
                        game.peas.remove(pea)
                        for _ in range(6):
                            game.particles.append([pea.x, pea.y, random.uniform(-120, 120),
                                                   random.uniform(-120, 120), 0.4, (118, 255, 3)])
                        if z.hp <= 0:
                            game.zombies.remove(z)
                            game.kills += 1
                            game.score += z.score
                            sfx("kill")
                            if random.random() < 0.18:
                                game.pickups.append(Pickup(z.x, z.y))
                        break
            # zombies
            alive = True
            for z in list(game.zombies):
                z.update(dt, p, lambda d: setattr(game, "_dmg", d))
                if getattr(game, "_dmg", None) is not None:
                    if not game.hurt(game._dmg):
                        alive = False
                    game._dmg = None
            if not alive:
                state = "over"
            # pickups
            for pk in list(game.pickups):
                if math.hypot(pk.x - p.x, pk.y - p.y) < p.r + 14:
                    sfx("pickup")
                    if pk.kind == "health":
                        p.hp = min(100, p.hp + 35)
                    elif pk.kind == "ammo":
                        p.ammo = p.max_ammo
                    else:
                        p.rapid_until = pygame.time.get_ticks() + 10000
                    game.pickups.remove(pk)
            # particles
            for pt in list(game.particles):
                pt[0] += pt[2] * dt
                pt[1] += pt[3] * dt
                pt[4] -= dt
                if pt[4] <= 0:
                    game.particles.remove(pt)

        # ---------- draw ----------
        if state == "menu":
            screen.fill(DARK)
            if logo_img:
                screen.blit(logo_img, (W // 2 - 240, 40))
            screen.blit(font_big.render("PLANTS vs ZOMBIES", True, GREEN), (W // 2 - 260, 330))
            screen.blit(font_big.render("ARENA SHOOTER", True, YELLOW), (W // 2 - 200, 380))
            screen.blit(font_med.render("Click or press ENTER to play", True, (255, 255, 255)), (W // 2 - 170, 440))
            screen.blit(font_small.render("WASD move · Mouse aim · LMB shoot · R reload · Shift sprint · P pause", True, (200, 200, 200)), (W // 2 - 280, 480))
            screen.blit(font_small.render("Sprites: AI-generated · 3D web version in index.html", True, (150, 150, 150)), (W // 2 - 220, 510))
        elif state in ("play", "pause", "over"):
            draw_arena(screen)
            for pk in game.pickups:
                pk.draw(screen)
            for z in game.zombies:
                wob = math.sin(z.wob) * 3
                draw_token(screen, zombie_img, z.x, z.y + wob, (110, 140, 60), z.r + 8)
                # hp bar
                bw = z.r * 2
                pygame.draw.rect(screen, (0, 0, 0), (int(z.x - bw / 2), int(z.y - z.r - 18), int(bw), 6))
                pygame.draw.rect(screen, RED, (int(z.x - bw / 2), int(z.y - z.r - 18), int(bw * max(0, z.hp / z.max_hp)), 6))
            for pea in game.peas:
                pea.draw(screen)
            for pt in game.particles:
                pygame.draw.circle(screen, pt[5], (int(pt[0]), int(pt[1])), 3)
            p = game.player
            draw_token(screen, player_img, p.x, p.y, GREEN, p.r + 8)
            # gun barrel
            gx = p.x + math.cos(p.angle) * 34
            gy = p.y + math.sin(p.angle) * 34
            pygame.draw.line(screen, (46, 125, 50), (int(p.x), int(p.y)), (int(gx), int(gy)), 8)
            draw_hud(screen, game)
            if state == "pause":
                ov = pygame.Surface((W, H), pygame.SRCALPHA)
                ov.fill((0, 0, 0, 140))
                screen.blit(ov, (0, 0))
                screen.blit(font_big.render("PAUSED", True, YELLOW), (W // 2 - 110, H // 2 - 30))
                screen.blit(font_small.render("P — resume · ESC — menu", True, (255, 255, 255)), (W // 2 - 110, H // 2 + 30))
            if state == "over":
                ov = pygame.Surface((W, H), pygame.SRCALPHA)
                ov.fill((0, 0, 0, 160))
                screen.blit(ov, (0, 0))
                screen.blit(font_big.render("ZOMBIES ATE YOU!", True, RED), (W // 2 - 230, H // 2 - 90))
                screen.blit(font_med.render(f"Wave: {game.wave}   Score: {game.score}   Kills: {game.kills}", True, (255, 255, 255)), (W // 2 - 210, H // 2 - 20))
                screen.blit(font_med.render("Click or ENTER to retry", True, YELLOW), (W // 2 - 160, H // 2 + 30))
        pygame.display.flip()

    pygame.quit()
    sys.exit()


if __name__ == "__main__":
    main()
