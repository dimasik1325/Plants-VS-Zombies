#include "input.h"

void input_init(Input *in) {
    in->mx = 0.0f;
    in->my = 0.0f;
    in->fire = 0;
    for (int i = 0; i < 256; ++i) {
        in->keys[i] = 0;
    }
}

void input_set_key(Input *in, int vk, int down) {
    if (vk >= 0 && vk < 256) {
        in->keys[vk] = down ? 1 : 0;
    }
}

void input_add_mouse(Input *in, float dx, float dy) {
    in->mx += dx;
    in->my += dy;
}

int input_key(const Input *in, int vk) {
    if (vk < 0 || vk >= 256) {
        return 0;
    }
    return in->keys[vk];
}

void input_clear_mouse(Input *in) {
    in->mx = 0.0f;
    in->my = 0.0f;
}
