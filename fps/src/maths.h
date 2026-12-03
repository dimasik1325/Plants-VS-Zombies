#pragma once
#include <math.h>

#define clampf(v, a, b) ((v) < (a) ? (a) : ((v) > (b) ? (b) : (v)))
#define lerpf(a, b, t) ((a) + ((b) - (a)) * (t))

typedef struct {
    float x, z;
} Vec2;

static inline float v2_len(Vec2 v) {
    return sqrtf(v.x * v.x + v.z * v.z);
}

static inline Vec2 v2_norm(Vec2 v) {
    float l = v2_len(v);
    if (l > 1e-8f) {
        v.x /= l;
        v.z /= l;
    }
    return v;
}

static inline float randf(void) {
    // xorshift32
    static unsigned s = 0x9E3779B9u;
    s ^= s << 13;
    s ^= s >> 17;
    s ^= s << 5;
    return (float)((s & 0x7FFFFFFFu) / (float)0x7FFFFFFFu);
}
