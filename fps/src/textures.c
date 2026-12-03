#include "textures.h"

const AssetTex *tex_get(int id) {
    if (id < 0 || id >= TEX_COUNT) {
        return &ASSET_TEX[TEX_WALL_BRICK];
    }
    return &ASSET_TEX[id];
}
