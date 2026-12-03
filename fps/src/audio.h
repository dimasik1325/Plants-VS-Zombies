#pragma once

enum {
    SFX_GUNSHOT = 0,
    SFX_EMPTY,
    SFX_RELOAD,
    SFX_HIT,
    SFX_GROAN,
    SFX_ZOMBIE_DIE,
    SFX_HURT,
    SFX_PICKUP,
    SFX_WAVE,
    SFX_GAMEOVER,
    SFX_COUNT
};

void audio_init(void);
void sfx_play(int id);
