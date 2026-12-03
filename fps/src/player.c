#include "player.h"
#include "map.h"
#include <math.h>

void player_reset(Player *p) {
    p->pos.x = (float)(MAP_W / 2) + 0.5f;
    p->pos.z = (float)(MAP_H / 2) + 0.5f;
    // nudge the player into a valid cell if the center happens to be blocked
    if (map_solid_circle(p->pos.x, p->pos.z, PLAYER_RADIUS)) {
        p->pos.x = 10.5f;
        p->pos.z = 10.5f;
    }
    p->angle = 0.0f;
    p->health = PLAYER_HEALTH;
    p->mag = MAG_SIZE;
    p->reserve = MAG_SIZE * 6;
    p->fire_cd = 0.0f;
    p->reload_t = 0.0f;
    p->recoil = 0.0f;
    p->flash_t = 0.0f;
    p->walk_phase = 0.0f;
    p->sensitivity = PLAYER_SENS;
    p->moving = 0;
}

int player_try_move(Player *p, float nx, float nz) {
    float r = PLAYER_RADIUS;
    if (!map_solid_circle(nx, nz, r)) {
        p->pos.x = nx;
        p->pos.z = nz;
        return 1;
    }
    if (!map_solid_circle(nx, p->pos.z, r)) {
        p->pos.x = nx;
        return 1;
    }
    if (!map_solid_circle(p->pos.x, nz, r)) {
        p->pos.z = nz;
        return 1;
    }
    return 0;
}

void player_update(Player *p, const Input *in, float dt) {
    // mouse look
    p->angle += in->mx * p->sensitivity;

    // movement
    float fwd = 0.0f, str = 0.0f;
    if (input_key(in, 'W') || input_key(in, 0x25)) fwd += 1.0f;   // W / UP
    if (input_key(in, 'S') || input_key(in, 0x28)) fwd -= 1.0f;   // S / DOWN
    if (input_key(in, 'A') || input_key(in, 0x26)) str -= 1.0f;   // A / LEFT
    if (input_key(in, 'D') || input_key(in, 0x27)) str += 1.0f;   // D / RIGHT

    float len = sqrtf(fwd * fwd + str * str);
    p->moving = 0;
    if (len > 0.001f) {
        fwd /= len;
        str /= len;
        float sprint = input_key(in, 0x10) ? PLAYER_SPRINT : PLAYER_SPEED;
        // forward = (cos a, sin a), right = (-sin a, cos a)
        float mvx = (fwd * cosf(p->angle) - str * sinf(p->angle)) * sprint * dt;
        float mvz = (fwd * sinf(p->angle) + str * cosf(p->angle)) * sprint * dt;
        if (player_try_move(p, p->pos.x + mvx, p->pos.z + mvz)) {
            p->moving = 1;
            p->walk_phase += dt * sprint * 3.2f;
        }
    }

    // sensitivity +/-
    if (input_key(in, 0x6B) || input_key(in, 0xBB)) {
        p->sensitivity = clampf(p->sensitivity + dt * 0.5f, 0.0005f, 0.02f);
    }
    if (input_key(in, 0x6D) || input_key(in, 0xBD)) {
        p->sensitivity = clampf(p->sensitivity - dt * 0.5f, 0.0005f, 0.02f);
    }

    // decay timers
    if (p->recoil > 0.0f) p->recoil = clampf(p->recoil - dt * 7.0f, 0.0f, 1.0f);
    if (p->flash_t > 0.0f) p->flash_t = clampf(p->flash_t - dt, 0.0f, 1.0f);
    if (p->fire_cd > 0.0f) p->fire_cd = clampf(p->fire_cd - dt, 0.0f, 1.0f);
}
