#pragma once
#include <stdint.h>
#include "maths.h"
#include "config.h"
#include "input.h"
#include "map.h"
#include "player.h"
#include "zombie.h"

#define MAX_ZOMBIES 40
#define MAX_PICKUPS 12
#define MAX_PARTICLES 220
#define MAX_SPAWNS 800

enum {
    STATE_MENU = 0,
    STATE_PLAYING,
    STATE_PAUSED,
    STATE_GAMEOVER
};

typedef struct {
    Vec2 pos;
    int type; // 0 = health, 1 = ammo
    float phase;
} Pickup;

typedef struct {
    float x, y;
    float vx, vy;
    float life;
    float max_life;
    uint8_t r, g, b;
    float size;
} Particle;

typedef struct {
    int state;
    Player player;
    Zombie zombies[MAX_ZOMBIES];
    int zombie_count;
    Pickup pickups[MAX_PICKUPS];
    int pickup_count;
    Particle particles[MAX_PARTICLES];
    int particle_count;
    Vec2 spawns[MAX_SPAWNS];
    int spawn_count;

    int wave;
    int wave_state; // 0 = break, 1 = spawning, 2 = active
    float wave_timer;
    int to_spawn;
    float spawn_timer;
    int zombies_alive;

    int kills;
    int score;
    float shake;
    float hurt_flash;
    float hitmarker;
    float msg_t;
    char msg[96];
    float elapsed;
    int frames;
} Game;

void game_init(Game *g);
void game_update(Game *g, Input *in, float dt);
void game_shoot(Game *g);
void game_start(Game *g);
void game_show_msg(Game *g, const char *text, float t);
