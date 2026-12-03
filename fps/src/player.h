#pragma once
#include "maths.h"
#include "config.h"
#include "input.h"

typedef struct {
    Vec2 pos;
    float angle;
    float health;
    int mag;
    int reserve;
    float fire_cd;
    float reload_t;
    float recoil;
    float flash_t;
    float walk_phase;
    float sensitivity;
    int moving;
} Player;

void player_reset(Player *p);
void player_update(Player *p, const Input *in, float dt);
// Returns 1 if any movement was applied.
int player_try_move(Player *p, float nx, float nz);
