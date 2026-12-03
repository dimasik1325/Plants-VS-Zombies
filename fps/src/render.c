#include "render.h"
#include "textures.h"
#include "map.h"
#include "assets.h"
#include <math.h>
#include <string.h>
#include <stdlib.h>
#include <stdio.h>

#define FOV_DEG 66.0f
#define CAM_H CAM_HEIGHT

// ---------------------------------------------------------------------------
// low-level framebuffer helpers (BGRA)
// ---------------------------------------------------------------------------

static inline uint8_t *px(RenderBuffer *rb, int x, int y) {
    return rb->fb + ((size_t)y * RENDER_W + x) * 4;
}

static inline void set_px(RenderBuffer *rb, int x, int y, uint8_t r, uint8_t g, uint8_t b) {
    if (x < 0 || y < 0 || x >= RENDER_W || y >= RENDER_H) return;
    uint8_t *p = px(rb, x, y);
    p[0] = b; p[1] = g; p[2] = r; p[3] = 255;
}

static inline void blend_px(RenderBuffer *rb, int x, int y, uint8_t r, uint8_t g, uint8_t b, int a) {
    if (x < 0 || y < 0 || x >= RENDER_W || y >= RENDER_H || a <= 0) return;
    uint8_t *p = px(rb, x, y);
    if (a >= 255) {
        p[0] = b; p[1] = g; p[2] = r; p[3] = 255;
        return;
    }
    int ia = 255 - a;
    p[0] = (uint8_t)((b * a + p[0] * ia) / 255);
    p[1] = (uint8_t)((g * a + p[1] * ia) / 255);
    p[2] = (uint8_t)((r * a + p[2] * ia) / 255);
}

static void fill_rect(RenderBuffer *rb, int x, int y, int w, int h,
                      uint8_t r, uint8_t g, uint8_t b, int a) {
    if (w <= 0 || h <= 0) return;
    for (int yy = y; yy < y + h; ++yy) {
        for (int xx = x; xx < x + w; ++xx) {
            blend_px(rb, xx, yy, r, g, b, a);
        }
    }
}

static void draw_text(RenderBuffer *rb, int x, int y, const char *s,
                      uint8_t r, uint8_t g, uint8_t b, int scale) {
    for (int i = 0; s[i]; ++i) {
        unsigned c = (unsigned char)s[i];
        if (c < 32 || c >= 127) c = '?';
        const FontGlyph *glyph = &FONT_GLYPHS[c - 32];
        for (int gy = 0; gy < glyph->height; ++gy) {
            uint32_t row = glyph->rows[gy];
            for (int gx = 0; gx < glyph->width && row; ++gx, row >>= 1) {
                if (row & 1u) {
                    fill_rect(rb, x + gx * scale, y + gy * scale, scale, scale, r, g, b, 255);
                }
            }
        }
        x += 26 * scale;
    }
}

static void draw_text_centered(RenderBuffer *rb, int cx, int y, const char *s,
                               uint8_t r, uint8_t g, uint8_t b, int scale) {
    int width = 0;
    for (int i = 0; s[i]; ++i) width += 26 * scale;
    width -= 26 * scale;
    draw_text(rb, cx - width / 2, y, s, r, g, b, scale);
}

// ---------------------------------------------------------------------------
// texture sampling
// ---------------------------------------------------------------------------

static inline void tex_rgb(const uint8_t *data, int w, int h, int u, int v,
                           uint8_t *r, uint8_t *g, uint8_t *b) {
    if (u < 0) u = 0; else if (u >= w) u = w - 1;
    if (v < 0) v = 0; else if (v >= h) v = h - 1;
    const uint8_t *p = data + ((size_t)v * w + u) * 4;
    *r = p[2]; *g = p[1]; *b = p[0];
}

// ---------------------------------------------------------------------------
// scene
// ---------------------------------------------------------------------------

static void render_floor_ceiling(RenderBuffer *rb, float cx, float cz,
                                 const float *dirx, const float *dirz) {
    const AssetTex *floor_tex = tex_get(TEX_FLOOR);
    const AssetTex *ceil_tex = tex_get(TEX_CEILING);
    int horizon = RENDER_H / 2;

    // floor
    for (int y = horizon + 1; y < RENDER_H; ++y) {
        float dist = CAM_H * FOCAL / (float)(y - horizon);
        float fog = clampf(1.0f - dist * 0.085f, 0.16f, 1.0f) * 0.95f;
        for (int x = 0; x < RENDER_W; ++x) {
            float fx = cx + dirx[x] * dist;
            float fz = cz + dirz[x] * dist;
            int u = (int)(fmodf(fx, 1.0f) * floor_tex->width);
            int v = (int)(fmodf(fz, 1.0f) * floor_tex->height);
            if (u < 0) u += floor_tex->width;
            if (v < 0) v += floor_tex->height;
            uint8_t r, g, b;
            tex_rgb(floor_tex->data, floor_tex->width, floor_tex->height, u, v, &r, &g, &b);
            r = (uint8_t)(r * fog);
            g = (uint8_t)(g * fog);
            b = (uint8_t)(b * fog);
            set_px(rb, x, y, r, g, b);
        }
    }
    // ceiling
    for (int y = 0; y < horizon; ++y) {
        float dist = CAM_H * FOCAL / (float)(horizon - y);
        float fog = clampf(1.0f - dist * 0.085f, 0.16f, 1.0f) * 0.82f;
        for (int x = 0; x < RENDER_W; ++x) {
            float fx = cx - dirx[x] * dist;
            float fz = cz - dirz[x] * dist;
            int u = (int)(fmodf(fx, 1.0f) * ceil_tex->width);
            int v = (int)(fmodf(fz, 1.0f) * ceil_tex->height);
            if (u < 0) u += ceil_tex->width;
            if (v < 0) v += ceil_tex->height;
            uint8_t r, g, b;
            tex_rgb(ceil_tex->data, ceil_tex->width, ceil_tex->height, u, v, &r, &g, &b);
            r = (uint8_t)(r * fog);
            g = (uint8_t)(g * fog);
            b = (uint8_t)(b * fog);
            set_px(rb, x, y, r, g, b);
        }
    }
}

static void render_walls(RenderBuffer *rb, float cx, float cz,
                         const float *dirx, const float *dirz, float shake_x, float shake_z) {
    float cxs = cx + shake_x;
    float czs = cz + shake_z;
    for (int x = 0; x < RENDER_W; ++x) {
        MapRay ray = map_raycast(cxs, czs, dirx[x], dirz[x], 200.0f);
        rb->zb[x] = ray.dist;
        if (ray.dist >= 200.0f) {
            continue;
        }
        const AssetTex *tex = tex_get(ray.tex);
        int tw = tex->width;
        int th = tex->height;

        float line_h = FOCAL / ray.dist;
        int y0 = (int)((RENDER_H - line_h) * 0.5f);
        int y1 = (int)(y0 + line_h);

        // texture u coordinate along the hit
        int u;
        if (ray.side == 0) {
            u = (int)((ray.hit_x - floorf(ray.hit_x)) * (float)tw);
            if (dirx[x] < 0) u = tw - u;
        } else {
            u = (int)((ray.hit_z - floorf(ray.hit_z)) * (float)tw);
            if (dirz[x] < 0) u = tw - u;
        }
        if (u < 0) u = 0; else if (u >= tw) u = tw - 1;

        float fog = clampf(1.0f - ray.dist * 0.085f, 0.16f, 1.0f);
        float side_shade = (ray.side == 1) ? 0.72f : 1.0f;

        int ya = y0 < 0 ? 0 : y0;
        int yb = y1 > RENDER_H ? RENDER_H : y1;
        for (int y = ya; y < yb; ++y) {
            int v = (int)((float)(y - y0) / line_h * (float)th);
            uint8_t r, g, b;
            tex_rgb(tex->data, tw, th, u, v, &r, &g, &b);
            float s = fog * side_shade;
            set_px(rb, x, y, (uint8_t)(r * s), (uint8_t)(g * s), (uint8_t)(b * s));
        }
    }
}

typedef struct {
    float dist;
    float wx, wz;
    int sprite;      // which AssetSprite
    float world_w, world_h;
    float bob;
    float alpha_mod;
    int flash;
} DrawSprite;

static int cmp_sprite(const void *a, const void *b) {
    const DrawSprite *sa = a, *sb = b;
    if (sa->dist < sb->dist) return 1;
    if (sa->dist > sb->dist) return -1;
    return 0;
}

static void render_sprites(RenderBuffer *rb, const Game *g,
                           float cx, float cz, float ca, float sa,
                           const float *dirx, const float *dirz) {
    DrawSprite list[MAX_ZOMBIES + MAX_PICKUPS];
    int count = 0;

    for (int i = 0; i < g->zombie_count; ++i) {
        const Zombie *z = &g->zombies[i];
        float dx = z->pos.x - cx;
        float dz = z->pos.z - cz;
        float perp = ca * dz - sa * dx;
        float dist = sqrtf(dx * dx + dz * dz);
        if (dist < 0.25f) continue;
        if (fabsf(perp) > dist * 0.78f) continue; // outside view
        DrawSprite *ds = &list[count++];
        ds->dist = dist;
        ds->wx = z->pos.x;
        ds->wz = z->pos.z;
        ds->sprite = z->tex;
        ds->world_w = 2.0f * ((float)z->sprite_w / (float)z->sprite_h);
        ds->world_h = 2.0f;
        ds->bob = (z->state == ZS_DEAD) ? 0.0f : sinf(z->walk_phase) * 3.0f;
        ds->alpha_mod = 1.0f;
        ds->flash = z->hit_flash > 0.0f ? 1 : 0;
        if (z->state == ZS_DEAD) {
            float k = clampf(1.0f - z->dead_t / 0.8f, 0.0f, 1.0f);
            ds->alpha_mod = k;
            ds->world_h = 2.0f * k;
            ds->bob = (1.0f - k) * 46.0f;
        }
    }

    for (int i = 0; i < g->pickup_count; ++i) {
        const Pickup *pk = &g->pickups[i];
        float dx = pk->pos.x - cx;
        float dz = pk->pos.z - cz;
        float perp = ca * dz - sa * dx;
        float dist = sqrtf(dx * dx + dz * dz);
        if (dist < 0.25f) continue;
        if (fabsf(perp) > dist * 0.78f) continue;
        DrawSprite *ds = &list[count++];
        ds->dist = dist;
        ds->wx = pk->pos.x;
        ds->wz = pk->pos.z;
        ds->sprite = pk->type == 0 ? 2 : 3; // 2=health, 3=ammo
        ds->world_w = 0.55f;
        ds->world_h = 0.55f;
        ds->bob = sinf((float)g->frames * 0.09f + pk->phase) * 4.0f;
        ds->alpha_mod = 1.0f;
        ds->flash = 0;
    }

    qsort(list, (size_t)count, sizeof(DrawSprite), cmp_sprite);

    for (int i = 0; i < count; ++i) {
        const DrawSprite *ds = &list[i];
        const AssetSprite *sp = (ds->sprite == 0) ? &ASSET_ZOMBIE_A
                          : (ds->sprite == 1) ? &ASSET_ZOMBIE_B
                          : (ds->sprite == 2) ? &ASSET_HEALTH
                                              : &ASSET_AMMO;
        float screen_h = ds->world_h * FOCAL / ds->dist;
        float screen_w = ds->world_w * FOCAL / ds->dist;
        // Clamp close sprites so they never explode into an unrecognizable
        // full-screen blob: cap the height at the screen height and keep the
        // sprite anchored at the bottom, so a close enemy shows its full
        // texture (head -> feet) instead of a zoomed, blurry crop.
        float max_h = (float)RENDER_H;
        if (screen_h > max_h) {
            float scale = max_h / screen_h;
            screen_h = max_h;
            screen_w *= scale;
        }
        float floor_y = (float)RENDER_H / 2.0f + (CAM_H * FOCAL) / ds->dist;
        float bottom = floor_y + ds->bob;
        if (bottom > RENDER_H) bottom = (float)RENDER_H;
        float top = bottom - screen_h;
        float cx_s = (float)RENDER_W / 2.0f;
        float dx = ds->wx - cx;
        float dz = ds->wz - cz;
        float perp = ca * dz - sa * dx;
        float center_x = cx_s + perp * FOCAL / ds->dist;
        int left = (int)(center_x - screen_w * 0.5f);
        int right = (int)(center_x + screen_w * 0.5f);
        int yb = (int)bottom;
        int yt = (int)top;
        if (right <= left || yb <= yt) continue;

        float fog = clampf(1.0f - ds->dist * 0.085f, 0.16f, 1.0f) * ds->alpha_mod;

        for (int x = left; x < right; ++x) {
            if (x < 0 || x >= RENDER_W) continue;
            if (rb->zb[x] < ds->dist * 0.985f) continue;
            int u = (int)(((float)(x - left) / screen_w) * (float)sp->width);
            if (u < 0) u = 0; else if (u >= sp->width) u = sp->width - 1;
            int ya = yt < 0 ? 0 : yt;
            int yb2 = yb > RENDER_H ? RENDER_H : yb;
            for (int y = ya; y < yb2; ++y) {
                int v = (int)(((float)(y - yt) / screen_h) * (float)sp->height);
                const uint8_t *tp = sp->data + ((size_t)v * sp->width + u) * 4;
                int a = (tp[3] * (int)(fog * 255.0f)) / 255;
                if (a <= 0) continue;
                uint8_t r = tp[2], g = tp[1], b = tp[0];
                if (ds->flash) {
                    float f = ds->flash;
                    r = (uint8_t)(r * (1 - f) + 255 * f);
                    g = (uint8_t)(g * (1 - f) + 255 * f);
                    b = (uint8_t)(b * (1 - f) + 255 * f);
                }
                blend_px(rb, x, y, r, g, b, a);
            }
        }
    }
}

static void render_particles(RenderBuffer *rb, const Game *g) {
    for (int i = 0; i < g->particle_count; ++i) {
        const Particle *p = &g->particles[i];
        float a = clampf(p->life / p->max_life, 0.0f, 1.0f) * 255.0f;
        int s = (int)(p->size);
        if (s < 1) s = 1;
        fill_rect(rb, (int)p->x - s / 2, (int)p->y - s / 2, s, s, p->r, p->g, p->b, (int)a);
    }
}

static void render_weapon(RenderBuffer *rb, const Game *g) {
    const Player *p = &g->player;
    const AssetSprite *gun = &ASSET_GUN;
    const AssetSprite *muzzle = &ASSET_MUZZLE;

    float recoil_y = -p->recoil * 16.0f;
    float recoil_x = p->recoil * 5.0f;
    float bob_x = cosf(p->walk_phase) * 2.0f;
    float bob_y = sinf(p->walk_phase) * 2.0f;

    int gw = 470;
    int gh = (int)(470.0f * (float)gun->height / (float)gun->width);
    int gx = RENDER_W - gw + 10 + (int)recoil_x + (int)bob_x;
    int gy = RENDER_H - gh + 6 + (int)recoil_y + (int)bob_y;

    // muzzle flash
    if (p->flash_t > 0.0f) {
        int mw = 120;
        int mh = (int)(120.0f * (float)muzzle->height / (float)muzzle->width);
        int mx = gx + (int)(gw * 0.55f) - mw / 2;
        int my = gy + (int)(gh * 0.12f) - mh / 2;
        for (int y = 0; y < mh; ++y) {
            for (int x = 0; x < mw; ++x) {
                int u = (int)(((float)x / mw) * muzzle->width);
                int v = (int)(((float)y / mh) * muzzle->height);
                const uint8_t *tp = muzzle->data + ((size_t)v * muzzle->width + u) * 4;
                int a = (tp[3] * (int)(p->flash_t * 255.0f)) / 255;
                if (a > 0) blend_px(rb, mx + x, my + y, tp[2], tp[1], tp[0], a);
            }
        }
    }

    // gun
    for (int y = 0; y < gh; ++y) {
        for (int x = 0; x < gw; ++x) {
            int u = (int)(((float)x / gw) * gun->width);
            int v = (int)(((float)y / gh) * gun->height);
            const uint8_t *tp = gun->data + ((size_t)v * gun->width + u) * 4;
            int a = tp[3];
            if (a > 0) blend_px(rb, gx + x, gy + y, tp[2], tp[1], tp[0], a);
        }
    }
}

static void render_hud(RenderBuffer *rb, const Game *g) {
    const Player *p = &g->player;
    int cx = RENDER_W / 2;
    int cy = RENDER_H / 2;

    // crosshair
    float spread = 3.0f + (p->moving ? 2.0f : 0.0f) + p->recoil * 9.0f;
    fill_rect(rb, cx - (int)spread - 7, cy - 1, (int)spread, 2, 250, 250, 250, 255);
    fill_rect(rb, cx + 2, cy - 1, (int)spread, 2, 250, 250, 250, 255);
    fill_rect(rb, cx - 1, cy - (int)spread - 7, 2, (int)spread, 250, 250, 250, 255);
    fill_rect(rb, cx - 1, cy + 2, 2, (int)spread, 250, 250, 250, 255);
    fill_rect(rb, cx - 1, cy - 1, 2, 2, 250, 250, 250, 255);

    // hitmarker
    if (g->hitmarker > 0.0f) {
        int m = 7;
        fill_rect(rb, cx - m, cy - m, m, 2, 255, 255, 255, 255);
        fill_rect(rb, cx, cy - m, m, 2, 255, 255, 255, 255);
        fill_rect(rb, cx - m, cy, m, 2, 255, 255, 255, 255);
        fill_rect(rb, cx, cy, m, 2, 255, 255, 255, 255);
    }

    // health bar
    int bx = 14, by = RENDER_H - 42, bw = 210, bh = 18;
    fill_rect(rb, bx, by, bw, bh, 25, 25, 28, 255);
    float hp = clampf(p->health / PLAYER_HEALTH, 0.0f, 1.0f);
    uint8_t hr, hg, hb;
    if (hp > 0.6f) { hr = 90; hg = 200; hb = 90; }
    else if (hp > 0.3f) { hr = 225; hg = 190; hb = 70; }
    else { hr = 225; hg = 60; hb = 60; }
    fill_rect(rb, bx, by, (int)(bw * hp), bh, hr, hg, hb, 255);
    fill_rect(rb, bx, by, bw, bh, 200, 200, 200, 90);
    char buf[64];
    snprintf(buf, sizeof(buf), "HEALTH %d", (int)p->health);
    draw_text(rb, bx, by - 16, buf, 230, 230, 230, 1);

    // ammo
    snprintf(buf, sizeof(buf), "%d", p->mag);
    draw_text_centered(rb, RENDER_W - 90, RENDER_H - 66, buf, 255, 235, 120, 2);
    snprintf(buf, sizeof(buf), "AMMO   R:%d", p->reserve);
    draw_text_centered(rb, RENDER_W - 90, RENDER_H - 38, buf, 220, 220, 220, 1);
    if (p->reload_t > 0.0f) {
        draw_text_centered(rb, RENDER_W - 90, RENDER_H - 92, "RELOADING", 255, 90, 90, 1);
        int pw = 90;
        float k = clampf(1.0f - p->reload_t / RELOAD_TIME, 0.0f, 1.0f);
        fill_rect(rb, RENDER_W - 90 - pw / 2, RENDER_H - 99, pw, 4, 60, 60, 60, 255);
        fill_rect(rb, RENDER_W - 90 - pw / 2, RENDER_H - 99, (int)(pw * k), 4, 255, 200, 90, 255);
    }

    // top-center status
    snprintf(buf, sizeof(buf), "WAVE %d    KILLS %d    SCORE %d    ALIVE %d",
             g->wave, g->kills, g->score, g->zombies_alive);
    draw_text_centered(rb, cx, 12, buf, 235, 235, 235, 1);

    // wave announcement
    if (g->msg_t > 0.0f) {
        int a = (int)(clampf(g->msg_t, 0.0f, 1.0f) * 255.0f);
        draw_text_centered(rb, cx, 120, g->msg, 255, 220, 90, 3);
        (void)a;
    }

    // damage flash
    if (g->hurt_flash > 0.0f) {
        fill_rect(rb, 0, 0, RENDER_W, RENDER_H, 200, 20, 20, (int)(g->hurt_flash * 130.0f));
    }

    // low-health vignette
    if (p->health < 35.0f && p->health > 0.0f) {
        float pulse = 0.5f + 0.5f * sinf((float)g->frames * 0.12f);
        float a = (0.16f + 0.18f * pulse);
        int strips[3] = {54, 40, 26};
        for (int s = 0; s < 3; ++s) {
            int w = strips[s];
            float aa = a * (1.0f - (float)s / 3.0f) * 255.0f;
            fill_rect(rb, 0, 0, w, RENDER_H, 120, 0, 0, (int)aa);
            fill_rect(rb, RENDER_W - w, 0, w, RENDER_H, 120, 0, 0, (int)aa);
            fill_rect(rb, 0, 0, RENDER_W, w, 120, 0, 0, (int)aa);
            fill_rect(rb, 0, RENDER_H - w, RENDER_W, w, 120, 0, 0, (int)aa);
        }
    }
}

// ---------------------------------------------------------------------------
// menu / overlays
// ---------------------------------------------------------------------------

static uint8_t menu_bg[RENDER_W * RENDER_H * 4];
static int menu_bg_ready = 0;

static void render_overlay(RenderBuffer *rb, const Game *g) {
    fill_rect(rb, 0, 0, RENDER_W, RENDER_H, 8, 8, 12, 170);
    int cx = RENDER_W / 2;
    if (g->state == STATE_MENU) {
        draw_text_centered(rb, cx, 60, "ZOMBIE", 255, 120, 60, 4);
        draw_text_centered(rb, cx, 130, "OUTBREAK", 255, 160, 80, 4);
        draw_text_centered(rb, cx, 185, "FIRST-PERSON SURVIVE THE NIGHT", 220, 220, 220, 1);
        draw_text_centered(rb, cx, 230, "W A S D - move    MOUSE - look    SHIFT - sprint", 200, 200, 200, 1);
        draw_text_centered(rb, cx, 252, "LEFT CLICK - fire    R - reload    ESC - pause", 200, 200, 200, 1);
        if (((int)(g->frames * 0.03f)) % 2 == 0) {
            draw_text_centered(rb, cx, 296, "CLICK TO START", 255, 255, 255, 2);
        }
    } else if (g->state == STATE_PAUSED) {
        draw_text_centered(rb, cx, 150, "PAUSED", 255, 255, 255, 3);
        draw_text_centered(rb, cx, 200, "CLICK OR ESC TO RESUME", 200, 200, 200, 1);
    } else if (g->state == STATE_GAMEOVER) {
        draw_text_centered(rb, cx, 110, "YOU DIED", 255, 60, 60, 4);
        char buf[128];
        snprintf(buf, sizeof(buf), "WAVE %d     KILLS %d     SCORE %d", g->wave, g->kills, g->score);
        draw_text_centered(rb, cx, 170, buf, 230, 230, 230, 2);
        if (((int)(g->frames * 0.03f)) % 2 == 0) {
            draw_text_centered(rb, cx, 230, "CLICK TO RESTART", 255, 255, 255, 2);
        }
    }
}

// ---------------------------------------------------------------------------
// entry points
// ---------------------------------------------------------------------------

void render_init(RenderBuffer *rb) {
    memset(rb->fb, 0, (size_t)RENDER_W * RENDER_H * 4);
    for (int x = 0; x < RENDER_W; ++x) {
        rb->zb[x] = 1e9f;
    }
}

void render_menu_bg(const Game *g) {
    // Static buffers: a 900 KB framebuffer must NOT live on the stack
    // (the default Windows thread stack is only 1 MB -> stack overflow).
    static uint8_t fb_mem[RENDER_W * RENDER_H * 4];
    static float zb_mem[RENDER_W];
    static RenderBuffer rb;
    rb.fb = fb_mem;
    rb.zb = zb_mem;

    Game bg = *g;
    bg.state = STATE_PLAYING;
    bg.player.pos.x = (float)(MAP_W / 2) + 0.5f;
    bg.player.pos.z = (float)(MAP_H / 2) + 0.5f + 3.0f;
    bg.player.angle = 2.4f;
    render_init(&rb);
    render_frame(&rb, &bg);
    memcpy(menu_bg, fb_mem, sizeof(menu_bg));
    menu_bg_ready = 1;
}

const uint8_t *render_menu_bg_data(void) {
    return menu_bg;
}

void render_frame(RenderBuffer *rb, const Game *g) {
    const Player *p = &g->player;

    // menu background: reuse the pre-rendered frame when not playing
    if (g->state != STATE_PLAYING) {
        if (!menu_bg_ready) {
            render_menu_bg(g);
        }
        memcpy(rb->fb, menu_bg, sizeof(menu_bg));
        render_overlay(rb, g);
        return;
    }

    render_init(rb);

    float shake = g->shake;
    float shake_x = (randf() - 0.5f) * shake * 0.35f;
    float shake_z = (randf() - 0.5f) * shake * 0.35f;

    float cx = p->pos.x;
    float cz = p->pos.z;
    float ca = cosf(p->angle);
    float sa = sinf(p->angle);

    static float dirx[RENDER_W];
    static float dirz[RENDER_W];
    float fov_step = (FOV_DEG * PI / 180.0f) / (float)RENDER_W;
    for (int x = 0; x < RENDER_W; ++x) {
        float a = p->angle + (float)(x - RENDER_W / 2) * fov_step;
        dirx[x] = cosf(a);
        dirz[x] = sinf(a);
    }

    render_floor_ceiling(rb, cx + shake_x, cz + shake_z, dirx, dirz);
    render_walls(rb, cx, cz, dirx, dirz, shake_x, shake_z);
    render_sprites(rb, g, cx + shake_x, cz + shake_z, ca, sa, dirx, dirz);
    render_particles(rb, g);
    render_weapon(rb, g);
    render_hud(rb, g);
}
