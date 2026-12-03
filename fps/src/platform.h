#pragma once
#include "render.h"
#include "input.h"
#include "game.h"

typedef struct Platform Platform;

Platform *platform_create(Game *g, Input *in, RenderBuffer *rb);
int platform_running(Platform *p);
void platform_poll(Platform *p, Input *in);
float platform_dt(Platform *p);
void platform_present(Platform *p, RenderBuffer *rb);
void platform_destroy(Platform *p);

// Shared game loop used by both the Windows build and the test harness.
int game_main(Game *g, Input *in, RenderBuffer *rb, Platform *pf);
