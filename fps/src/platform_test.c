// Headless test platform for Linux: runs the exact same game code with
// scripted input, dumps frames to BMP for inspection, then exits.
#include "platform.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

typedef struct Platform {
    int frame;
    int target;
    int dump_every;
    int running;
    Game *game;
} Platform;

static int env_int(const char *name, int def) {
    const char *v = getenv(name);
    if (!v) return def;
    return atoi(v);
}

Platform *platform_create(Game *g, Input *in, RenderBuffer *rb) {
    (void)in; (void)rb;
    Platform *p = (Platform *)calloc(1, sizeof(Platform));
    p->game = g;
    p->target = env_int("ZOFP_TEST_FRAMES", 360);
    p->dump_every = env_int("ZOFP_TEST_DUMP_EVERY", 60);
    p->running = 1;
    return p;
}

int platform_running(Platform *p) {
    return p->frame < p->target;
}

void platform_poll(Platform *p, Input *in) {
    int f = p->frame;
    // optional fixed scene: zombies placed directly in front of the player
    if (getenv("ZOFP_TEST_SCENE") && f == 80) {
        for (int i = 0; i < 3 && p->game->zombie_count < MAX_ZOMBIES; ++i) {
            zombie_spawn(&p->game->zombies[p->game->zombie_count++], 22.5f + i * 0.9f, 16.5f, 1);
        }
        p->game->wave = 1;
    }
    // close-range scene: a zombie right in the player's face (tests sprite clamping)
    if (getenv("ZOFP_TEST_CLOSE") && f == 80) {
        zombie_spawn(&p->game->zombies[p->game->zombie_count++], 17.1f, 16.5f, 1);
        p->game->wave = 1;
    }
    // scripted look: sweep left then right (skipped in fixed-scene/close tests)
    if (!getenv("ZOFP_TEST_SCENE") && !getenv("ZOFP_TEST_CLOSE")) {
        if (f < 40) {
            input_add_mouse(in, -3.0f, 0.0f);
        } else if (f < 80) {
            input_add_mouse(in, 3.0f, 0.0f);
        }
    }
    if (!getenv("ZOFP_TEST_SCENE")) {
        if (f >= 30 && f < 120) {
            input_set_key(in, 'W', 1);
        } else if (f >= 120 && f < 200) {
            input_set_key(in, 'D', 1);
            input_set_key(in, 'W', 1);
        } else if (f >= 200 && f < 260) {
            input_set_key(in, 'S', 1);
            input_set_key(in, 'A', 1);
        } else if (f >= 260) {
            input_set_key(in, 'W', 1);
            input_set_key(in, 'D', 1);
        }
    }
    // fire in bursts from frame 40 onward
    in->fire = (f >= 40 && (f % 30) < 8) ? 1 : 0;
    if (f >= 150 && (f % 120) == 0) {
        input_set_key(in, 'R', 1);
    }
}

float platform_dt(Platform *p) {
    (void)p;
    return 1.0f / 60.0f;
}

static void write_bmp(const char *path, const uint8_t *fb) {
    FILE *f = fopen(path, "wb");
    if (!f) return;
    int w = RENDER_W, h = RENDER_H;
    int row_bytes = w * 3;
    int img_size = row_bytes * h;
    uint8_t header[54] = {0};
    header[0] = 'B'; header[1] = 'M';
    int32_t size = 54 + img_size;
    memcpy(header + 2, &size, 4);
    int32_t off = 54;
    memcpy(header + 10, &off, 4);
    header[14] = 40; // BITMAPINFOHEADER
    int32_t w32 = w, h32 = h;
    memcpy(header + 18, &w32, 4);
    memcpy(header + 22, &h32, 4); // bottom-up
    header[26] = 1;
    header[28] = 24;
    int32_t img_size32 = img_size;
    memcpy(header + 34, &img_size32, 4);
    fwrite(header, 1, 54, f);
    // bottom-up rows, BGR
    for (int y = h - 1; y >= 0; --y) {
        for (int x = 0; x < w; ++x) {
            const uint8_t *p = fb + ((size_t)y * w + x) * 4;
            uint8_t row[3] = {p[2], p[1], p[0]}; // RGB -> BGR
            fwrite(row, 1, 3, f);
        }
    }
    fclose(f);
}

void platform_present(Platform *p, RenderBuffer *rb) {
    p->frame++;
    if (p->dump_every > 0 && (p->frame % p->dump_every) == 0) {
        char path[256];
        snprintf(path, sizeof(path), "build/test/frame_%03d.bmp", p->frame);
        write_bmp(path, rb->fb);
    }
}

void platform_destroy(Platform *p) {
    free(p);
}

int main(void) {
    Game g;
    Input in;
    RenderBuffer rb;
    input_init(&in);
    rb.fb = (uint8_t *)malloc((size_t)RENDER_W * RENDER_H * 4);
    rb.zb = (float *)malloc(RENDER_W * sizeof(float));

    game_init(&g);
    Platform *pf = platform_create(&g, &in, &rb);
    game_main(&g, &in, &rb, pf);
    platform_destroy(pf);

    printf("TEST DONE frames=%d state=%d wave=%d kills=%d score=%d health=%d\n",
           g.frames, g.state, g.wave, g.kills, g.score, (int)g.player.health);
    free(rb.fb);
    free(rb.zb);
    return 0;
}
