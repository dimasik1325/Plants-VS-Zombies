#include "audio.h"
#include "assets.h"
#include <stddef.h>
#include <stdio.h>
#include <string.h>

#ifdef _WIN32
#include <windows.h>

static char sfx_paths[SFX_COUNT][MAX_PATH];
static int audio_ready = 0;

static void write_temp_wav(int id, const uint8_t *data, int len) {
    char path[MAX_PATH];
    GetTempPathA(MAX_PATH, path);
    char name[64];
    snprintf(name, sizeof(name), "zofp_sfx_%d.wav", id);
    size_t n = strlen(path);
    if (n + strlen(name) + 1 < sizeof(path)) {
        strcpy(path + n, name);
        HANDLE f = CreateFileA(path, GENERIC_WRITE, 0, NULL,
                               CREATE_ALWAYS, FILE_ATTRIBUTE_NORMAL, NULL);
        if (f != INVALID_HANDLE_VALUE) {
            DWORD written = 0;
            WriteFile(f, data, (DWORD)len, &written, NULL);
            CloseHandle(f);
            snprintf(sfx_paths[id], sizeof(sfx_paths[id]), "%s", path);
        }
    }
}

void audio_init(void) {
    if (audio_ready) {
        return;
    }
    for (int i = 0; i < SFX_COUNT; ++i) {
        write_temp_wav(i, ASSET_SFX[i].data, ASSET_SFX[i].length);
    }
    audio_ready = 1;
}

void sfx_play(int id) {
    if (!audio_ready || id < 0 || id >= SFX_COUNT) {
        return;
    }
    PlaySoundA(sfx_paths[id], NULL, SND_ASYNC | SND_NODEFAULT);
}

#else
// Test/headless build: silent.
void audio_init(void) {}
void sfx_play(int id) { (void)id; }
#endif
