#include "game.h"
#include "render.h"
#include "map.h"
#include "player.h"
#include "zombie.h"
#include "audio.h"
#include "maths.h"
#include <math.h>
#include <string.h>
#include <stdio.h>
#include <stdlib.h>

static int prev_esc = 0;

void game_show_msg(Game *g, const char *text, float t) {
    snprintf(g->msg, sizeof(g->msg), "%s", text);
    g->msg_t = t;
}

void game_init(Game *g) {
    memset(g, 0, sizeof(*g));
    player_reset(&g->player);
    g->state = STATE_MENU;
    g->wave = 0;
    g->wave_state = 0;
    g->wave_timer = 2.0f;
    g->spawn_count = map_build_spawns(g->spawns, MAX_SPAWNS);
    audio_init();
}

void game_start(Game *g) {
    player_reset(&g->player);
    g->zombie_count = 0;
    g->pickup_count = 0;
    g->particle_count = 0;
    g->kills = 0;
    g->score = 0;
    g->wave = 0;
    g->wave_state = 0;
    g->wave_timer = 2.6f;
    g->elapsed = 0.0f;
    g->shake = 0.0f;
    g->hurt_flash = 0.0f;
    g->hitmarker = 0.0f;
    g->msg_t = 0.0f;
    g->state = STATE_PLAYING;
    g->frames = 0;
}

static void start_wave(Game *g) {
    g->wave++;
    if (g->wave > WAVE_MAX) g->wave = WAVE_MAX;
    int count = 4 + g->wave * 2;
    if (count > MAX_ZOMBIES) count = MAX_ZOMBIES;
    g->to_spawn = count;
    g->spawn_timer = 0.2f;
    g->wave_state = 1; // spawning
    game_show_msg(g, "WAVE ", 1.6f);
    sfx_play(SFX_WAVE);
}

static void drop_pickup(Game *g, float x, float z) {
    if (g->pickup_count >= MAX_PICKUPS) return;
    Pickup *pk = &g->pickups[g->pickup_count++];
    pk->pos.x = x;
    pk->pos.z = z;
    pk->phase = randf() * 6.28f;
    pk->type = (randf() < 0.55f) ? 0 : 1;
}

static void spawn_blood(Game *g, float screen_x, float screen_y) {
    for (int i = 0; i < 8; ++i) {
        if (g->particle_count >= MAX_PARTICLES) return;
        Particle *p = &g->particles[g->particle_count++];
        p->x = screen_x + (randf() - 0.5f) * 10.0f;
        p->y = screen_y + (randf() - 0.5f) * 10.0f;
        p->vx = (randf() - 0.5f) * 90.0f;
        p->vy = -randf() * 70.0f - 10.0f;
        p->life = 0.45f + randf() * 0.35f;
        p->max_life = p->life;
        p->r = 170; p->g = 30; p->b = 30;
        p->size = 2.0f + randf() * 3.0f;
    }
}

static void spawn_dust(Game *g, float screen_x, float screen_y) {
    for (int i = 0; i < 5; ++i) {
        if (g->particle_count >= MAX_PARTICLES) return;
        Particle *p = &g->particles[g->particle_count++];
        p->x = screen_x + (randf() - 0.5f) * 8.0f;
        p->y = screen_y + (randf() - 0.5f) * 8.0f;
        p->vx = (randf() - 0.5f) * 50.0f;
        p->vy = -randf() * 40.0f;
        p->life = 0.3f + randf() * 0.3f;
        p->max_life = p->life;
        p->r = 160; p->g = 150; p->b = 140;
        p->size = 1.5f + randf() * 2.0f;
    }
}

void game_shoot(Game *g) {
    Player *p = &g->player;
    if (p->mag <= 0 || p->reload_t > 0.0f || p->fire_cd > 0.0f) {
        return;
    }
    if (getenv("ZOFP_DEBUG")) {
        fprintf(stderr, "SHOOT mag=%d angle=%.3f pos=(%.1f,%.1f)\n",
                p->mag, p->angle, p->pos.x, p->pos.z);
    }
    p->mag--;
    p->fire_cd = FIRE_CD;
    p->recoil = 1.0f;
    p->flash_t = 0.055f;
    g->shake = (g->shake > 0.3f) ? g->shake : 0.3f;
    sfx_play(SFX_GUNSHOT);

    float px = p->pos.x;
    float pz = p->pos.z;
    float dx = cosf(p->angle);
    float dz = sinf(p->angle);

    MapRay wall = map_raycast(px, pz, dx, dz, 100.0f);
    float best_t = wall.dist;
    int hit_zombie = -1;
    float hit_zt = 0.0f;

    for (int i = 0; i < g->zombie_count; ++i) {
        Zombie *z = &g->zombies[i];
        if (z->state == ZS_DEAD) continue;
        float t;
        if (zombie_hit_test(z, px, pz, dx, dz, &t) && t < best_t) {
            best_t = t;
            hit_zombie = i;
            hit_zt = t;
        }
    }

    if (hit_zombie >= 0) {
        if (getenv("ZOFP_DEBUG")) {
            fprintf(stderr, "  HIT zombie %d at t=%.2f (wall=%.2f)\n", hit_zombie, hit_zt, wall.dist);
        }
        Zombie *z = &g->zombies[hit_zombie];
        // screen position of the zombie body for blood
        float vx = z->pos.x - px;
        float vz = z->pos.z - pz;
        float perp = dx * vz - dz * vx;
        float dist = sqrtf(vx * vx + vz * vz);
        float screen_x = RENDER_W / 2.0f + perp * FOCAL / dist;
        float screen_y = RENDER_H / 2.0f + (CAM_HEIGHT - 1.0f) * FOCAL / dist;

        if (zombie_damage(z, GUN_DAMAGE)) {
            g->kills++;
            g->score += 100 * g->wave;
            sfx_play(SFX_ZOMBIE_DIE);
            if (randf() < 0.12f) drop_pickup(g, z->pos.x, z->pos.z);
        } else {
            sfx_play(SFX_HIT);
        }
        spawn_blood(g, screen_x, screen_y);
        g->hitmarker = 0.12f;
    } else if (wall.dist < 100.0f) {
        // impact dust on the wall
        float hx = wall.hit_x - px;
        float hz = wall.hit_z - pz;
        float perp = dx * hz - dz * hx;
        float screen_x = RENDER_W / 2.0f + perp * FOCAL / wall.dist;
        float screen_y = RENDER_H / 2.0f + CAM_HEIGHT * FOCAL / wall.dist;
        spawn_dust(g, screen_x, screen_y);
    }
}

static void compact_arrays(Game *g) {
    int nz = 0;
    for (int i = 0; i < g->zombie_count; ++i) {
        if (g->zombies[i].state != ZS_DEAD || g->zombies[i].dead_t <= 0.8f) {
            if (nz != i) g->zombies[nz] = g->zombies[i];
            nz++;
        }
    }
    g->zombie_count = nz;

    int np = 0;
    for (int i = 0; i < g->pickup_count; ++i) {
        if (np != i) g->pickups[np] = g->pickups[i];
        np++;
    }
    g->pickup_count = np;

    int nt = 0;
    for (int i = 0; i < g->particle_count; ++i) {
        if (g->particles[i].life > 0.0f) {
            if (nt != i) g->particles[nt] = g->particles[i];
            nt++;
        }
    }
    g->particle_count = nt;
}

void game_update(Game *g, Input *in, float dt) {
    g->frames++;
    g->elapsed += dt;

    if (g->shake > 0.0f) g->shake = clampf(g->shake - dt * 4.0f, 0.0f, 1.0f);
    if (g->hurt_flash > 0.0f) g->hurt_flash = clampf(g->hurt_flash - dt * 2.5f, 0.0f, 1.0f);
    if (g->hitmarker > 0.0f) g->hitmarker = clampf(g->hitmarker - dt, 0.0f, 1.0f);
    if (g->msg_t > 0.0f) g->msg_t = clampf(g->msg_t - dt, 0.0f, 1.6f);

    int esc = input_key(in, 0x1B);
    if (esc && !prev_esc) {
        if (g->state == STATE_PLAYING) {
            g->state = STATE_PAUSED;
        } else if (g->state == STATE_PAUSED) {
            g->state = STATE_PLAYING;
        }
    }
    prev_esc = esc;

    switch (g->state) {
        case STATE_MENU:
            if (in->fire || input_key(in, 0x0D)) {
                game_start(g);
            }
            break;

        case STATE_PLAYING: {
            player_update(&g->player, in, dt);

            // firing
            if (g->player.reload_t > 0.0f) {
                g->player.reload_t = clampf(g->player.reload_t - dt, 0.0f, RELOAD_TIME);
                if (g->player.reload_t <= 0.0f) {
                    int need = MAG_SIZE - g->player.mag;
                    int take = need < g->player.reserve ? need : g->player.reserve;
                    g->player.mag += take;
                    g->player.reserve -= take;
                    sfx_play(SFX_RELOAD);
                }
            }
            if (input_key(in, 'R') && g->player.reload_t <= 0.0f &&
                g->player.mag < MAG_SIZE && g->player.reserve > 0) {
                g->player.reload_t = RELOAD_TIME;
                sfx_play(SFX_RELOAD);
            }
            if (in->fire) {
                if (g->player.mag > 0) {
                    game_shoot(g);
                } else if (g->player.reload_t <= 0.0f) {
                    g->player.fire_cd = 0.25f;
                    sfx_play(SFX_EMPTY);
                    if (g->player.reserve > 0) {
                        g->player.reload_t = RELOAD_TIME;
                        sfx_play(SFX_RELOAD);
                    }
                }
            }

            // waves
            if (g->wave_state == 0) {
                g->wave_timer -= dt;
                if (g->wave_timer <= 0.0f) {
                    start_wave(g);
                }
            } else if (g->wave_state == 1) {
                if (g->to_spawn > 0) {
                    g->spawn_timer -= dt;
                    if (g->spawn_timer <= 0.0f) {
                        g->spawn_timer = WAVE_SPAWN_INTERVAL;
                        if (g->zombie_count < MAX_ZOMBIES) {
                            for (int tries = 0; tries < 12; ++tries) {
                                Vec2 s = g->spawns[(int)(randf() * (float)g->spawn_count)];
                                float ddx = s.x - g->player.pos.x;
                                float ddz = s.z - g->player.pos.z;
                                if (ddx * ddx + ddz * ddz > 110.0f && !map_solid_circle(s.x, s.z, 0.35f)) {
                                    zombie_spawn(&g->zombies[g->zombie_count++], s.x, s.z, g->wave);
                                    g->to_spawn--;
                                    break;
                                }
                            }
                        } else {
                            g->spawn_timer = 0.3f;
                        }
                    }
                } else {
                    g->wave_state = 2; // active
                }
            } else if (g->wave_state == 2) {
                int alive = 0;
                for (int i = 0; i < g->zombie_count; ++i) {
                    if (g->zombies[i].state != ZS_DEAD) alive++;
                }
                g->zombies_alive = alive;
                if (alive == 0) {
                    g->score += 500 * g->wave;
                    game_show_msg(g, "WAVE CLEARED", 1.6f);
                    sfx_play(SFX_PICKUP);
                    g->wave_state = 0;
                    g->wave_timer = WAVE_BREAK;
                }
            }

            // zombies
            for (int i = 0; i < g->zombie_count; ++i) {
                Zombie *z = &g->zombies[i];
                int flags = zombie_update(z, &g->player, dt);
                if (flags & 1) {
                    float dmg = ZOMBIE_BASE_DMG + (float)g->wave * 1.2f;
                    if (dmg > 20.0f) dmg = 20.0f;
                    g->player.health -= dmg;
                    g->hurt_flash = 1.0f;
                    g->shake = 1.0f;
                    sfx_play(SFX_HURT);
                }
            }
            compact_arrays(g);

            // pickups
            for (int i = 0; i < g->pickup_count; ++i) {
                Pickup *pk = &g->pickups[i];
                float dx = pk->pos.x - g->player.pos.x;
                float dz = pk->pos.z - g->player.pos.z;
                if (dx * dx + dz * dz < 0.81f) {
                    if (pk->type == 0) {
                        g->player.health = clampf(g->player.health + 30.0f, 0.0f, PLAYER_HEALTH);
                    } else {
                        g->player.reserve += MAG_SIZE;
                    }
                    sfx_play(SFX_PICKUP);
                    g->pickups[i] = g->pickups[g->pickup_count - 1];
                    g->pickup_count--;
                    i--;
                }
            }

            // particles
            for (int i = 0; i < g->particle_count; ++i) {
                Particle *p = &g->particles[i];
                p->x += p->vx * dt;
                p->y += p->vy * dt;
                p->vy += 120.0f * dt;
                p->life -= dt;
            }

            if (g->player.health <= 0.0f) {
                g->player.health = 0.0f;
                g->state = STATE_GAMEOVER;
                sfx_play(SFX_GAMEOVER);
            }
            break;
        }

        case STATE_PAUSED:
            if (in->fire) {
                g->state = STATE_PLAYING;
            }
            break;

        case STATE_GAMEOVER:
            if (in->fire || input_key(in, 0x0D)) {
                game_start(g);
            }
            break;
    }

    // mouse deltas must be consumed exactly once per frame
    input_clear_mouse(in);
}
