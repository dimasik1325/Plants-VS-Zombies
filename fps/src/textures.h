#pragma once
#include <stdint.h>
#include "assets.h"

enum {
    TEX_WALL_BRICK = 0,
    TEX_FLOOR = 1,
    TEX_CEILING = 2,
    TEX_WALL_METAL = 3,
    TEX_COUNT
};

// Returns the asset texture for the given id, or NULL when out of range.
const AssetTex *tex_get(int id);
