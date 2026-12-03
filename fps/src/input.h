#pragma once

// Input state, filled by the platform layer every frame.
typedef struct {
    float mx, my;          // accumulated mouse movement (px)
    int fire;              // primary fire held
    int keys[256];         // 1 = key down (virtual key codes)
} Input;

void input_init(Input *in);
void input_set_key(Input *in, int vk, int down);
void input_add_mouse(Input *in, float dx, float dy);
int input_key(const Input *in, int vk);
void input_clear_mouse(Input *in);
