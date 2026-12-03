#include "zombie.h"
#include "player.h"
#include "map.h"
#include "maths.h"
#include "audio.h"
#include <math.h>

void zombie_spawn(Zombie *z, float sx, float sz, int wave) {
    z->pos.x = sx;
    z->pos.z = sz;
    z->angle = 0.0f;
    z->max_health = (float)(ZOMBIE_BASE_HP + wave / 4);
    if (z->max_health > 12.0f) z->max_health = 12.0f;
    z->health = z->max_health;
    z->speed = ZOMBIE_BASE_SPEED + (float)wave * 0.035f;
    if (z->speed > 2.1f) z->speed = 2.1f;
    z->attack_cd = 0.0f;
    z->state = ZS_SPAWN;
    z->state_t = 0.45f;
    z->tex = (int)(randf() * 2.0f);
    z->walk_phase = randf() * 6.28f;
    z->hit_flash = 0.0f;
    z->dead_t = 0.0f;
    z->sprite_w = (z->tex == 0) ? 118 : 113;
    z->sprite_h = (z->tex == 0) ? 193 : 116;
}

int zombie_damage(Zombie *z, float dmg) {
    z->health -= dmg;
    z->hit_flash = 0.12f;
    if (z->health <= 0.0f) {
        z->health = 0.0f;
        z->state = ZS_DEAD;
        z->dead_t = 0.0f;
        return 1;
    }
    return 0;
}

int zombie_hit_test(const Zombie *z, float px, float pz, float dx, float dz, float *t_out) {
    float vx = z->pos.x - px;
    float vz = z->pos.z - pz;
    float perp = dx * vz - dz * vx;
    if (fabsf(perp) > ZOMBIE_RADIUS) {
        return 0;
    }
    float dot = vx * dx + vz * dz;
    if (dot <= 0.0f) {
        return 0;
    }
    float t = dot - sqrtf(ZOMBIE_RADIUS * ZOMBIE_RADIUS - perp * perp);
    if (t < 0.0f) {
        t = 0.0f;
    }
    *t_out = t;
    return 1;
}

// Finds a steering angle (relative to desired) that has clear space ahead.
static float find_clear_angle(float x, float z, float desired) {
    float deltas[5] = {0.0f, 0.55f, -0.55f, 1.1f, -1.1f};
    for (int i = 0; i < 5; ++i) {
        float a = desired + deltas[i];
        MapRay ray = map_raycast(x, z, cosf(a), sinf(a), 1.7f);
        if (ray.dist > 1.55f) {
            return a;
        }
    }
    return desired + 0.55f;
}

int zombie_update(Zombie *z, const Player *p, float dt) {
    int flags = 0;

    if (z->state == ZS_DEAD) {
        z->dead_t += dt;
        return (z->dead_t > 0.8f) ? 2 : 0;
    }

    z->state_t -= dt;
    if (z->hit_flash > 0.0f) z->hit_flash = clampf(z->hit_flash - dt, 0.0f, 1.0f);

    float dx = p->pos.x - z->pos.x;
    float dz = p->pos.z - z->pos.z;
    float dist = sqrtf(dx * dx + dz * dz);

    if (dist < ZOMBIE_ATTACK_RANGE && z->state_t <= 0.0f) {
        z->state = ZS_ATTACK;
        z->attack_cd -= dt;
        if (z->attack_cd <= 0.0f && p->health > 0.0f) {
            z->attack_cd = 0.9f;
            // damage applied by the caller via the attack flag
            flags |= 1;
        }
        // face the player while attacking
        z->angle = atan2f(dz, dx);
        return flags;
    }
    z->state = ZS_CHASE;

    float speed = z->speed;
    if (z->state_t > 0.0f) {
        speed *= 0.35f; // spawn fade-in: crawl out slowly
    }

    float desired;
    if (dist > 1e-4f) {
        desired = atan2f(dz, dx);
    } else {
        desired = z->angle;
    }
    float steer = find_clear_angle(z->pos.x, z->pos.z, desired);

    float dir_x = cosf(steer);
    float dir_z = sinf(steer);
    float nx = z->pos.x + dir_x * speed * dt;
    float nz = z->pos.z + dir_z * speed * dt;
    if (map_solid_circle(nx, nz, 0.3f)) {
        if (!map_solid_circle(nx, z->pos.z, 0.3f)) {
            nx = z->pos.x; // keep x, move z only
            z->pos.z = nz;
        } else if (!map_solid_circle(z->pos.x, nz, 0.3f)) {
            z->pos.z = nz;
        }
        // blocked on both axes: try a wider detour
        float detour = steer + ((randf() < 0.5f) ? 1.4f : -1.4f);
        dir_x = cosf(detour);
        dir_z = sinf(detour);
        nx = z->pos.x + dir_x * speed * dt;
        nz = z->pos.z + dir_z * speed * dt;
        if (!map_solid_circle(nx, nz, 0.3f)) {
            z->pos.x = nx;
            z->pos.z = nz;
        }
    } else {
        z->pos.x = nx;
        z->pos.z = nz;
    }

    z->angle = steer;
    z->walk_phase += dt * speed * 3.0f;
    return flags;
}
