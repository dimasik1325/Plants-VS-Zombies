#pragma once
#include <stdint.h>
#include "game.h"

#define RENDER_W 640
#define RENDER_H 360
#define FOCAL 492.0f // pixels per world unit at distance 1 (isotropic)

typedef struct {
    uint8_t *fb; // BGRA8, RENDER_W * RENDER_H * 4
    float *zb;   // per-column wall distance
} RenderBuffer;

void render_init(RenderBuffer *rb);
void render_frame(RenderBuffer *rb, const Game *g);
// Renders one static frame into an internal buffer for menu backgrounds.
void render_menu_bg(const Game *g);
const uint8_t *render_menu_bg_data(void);
