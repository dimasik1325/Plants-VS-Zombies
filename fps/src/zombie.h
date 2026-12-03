#pragma once
#include "maths.h"
#include "config.h"
#include "player.h"

enum {
    ZS_SPAWN = 0,
    ZS_CHASE,
    ZS_ATTACK,
    ZS_DEAD
};

typedef struct {
    Vec2 pos;
    float angle;
    float speed;
    float max_health;
    float health;
    float attack_cd;
    float state_t;
    int state;
    int tex;            // sprite asset index: 0 = zombie A, 1 = zombie B
    float walk_phase;
    float hit_flash;
    float dead_t;
    int sprite_w;
    int sprite_h;
} Zombie;

// Initializes a zombie for the given wave (0 = first wave).
void zombie_spawn(Zombie *z, float sx, float sz, int wave);

// Returns a bitmask: bit 0 = attacked the player this frame,
// bit 1 = dead and ready for removal.
int zombie_update(Zombie *z, const Player *p, float dt);

// Applies damage; returns 1 when the zombie was killed.
int zombie_damage(Zombie *z, float dmg);

// Ray-vs-sprite hit test. Returns 1 and sets *t_out when the ray hits.
int zombie_hit_test(const Zombie *z, float px, float pz, float dx, float dz, float *t_out);
