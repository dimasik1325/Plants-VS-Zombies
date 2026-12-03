#include "map.h"
#include "textures.h"
#include <stddef.h>

static const char MAP[MAP_H][MAP_W + 1] = {
  "################################",
  "#..............................#",
  "#.............###..............#",
  "#..............................#",
  "#..............................#",
  "#...########.......########....#",
  "#..............................#",
  "#..............................#",
  "#..............................#",
  "#............C....C#...........#",
  "#..#...........#............#..#",
  "#..#...........#............#..#",
  "#..#....#......#.......#....#..#",
  "#..#.......CC..#....C.....#.#..#",
  "#..#.......C...#....C.......#..#",
  "#..#...........#............#..#",
  "#..#...........#............#..#",
  "#.............####.............#",
  "#....#.........................#",
  "#.......#..............#.......#",
  "#...............CC.............#",
  "#..............................#",
  "#.........C.#......#.C.........#",
  "#....................C.........#",
  "#..............................#",
  "#..............................#",
  "#...########.......########....#",
  "#..............................#",
  "#..............................#",
  "#..............................#",
  "#..............................#",
  "################################",
};

int map_cell_solid(int cell_x, int cell_z) {
    if (cell_x < 0 || cell_z < 0 || cell_x >= MAP_W || cell_z >= MAP_H) {
        return 1;
    }
    char c = MAP[cell_z][cell_x];
    return (c == '#' || c == 'C') ? 1 : 0;
}

int map_solid_world(float x, float z) {
    return map_cell_solid((int)floorf(x), (int)floorf(z));
}

int map_solid_circle(float x, float z, float r) {
    int x0 = (int)floorf(x - r);
    int x1 = (int)floorf(x + r);
    int z0 = (int)floorf(z - r);
    int z1 = (int)floorf(z + r);
    for (int zz = z0; zz <= z1; ++zz) {
        for (int xx = x0; xx <= x1; ++xx) {
            if (map_cell_solid(xx, zz)) {
                return 1;
            }
        }
    }
    return 0;
}

int map_cell_tex(int cell_x, int cell_z) {
    if (cell_x < 0 || cell_z < 0 || cell_x >= MAP_W || cell_z >= MAP_H) {
        return TEX_WALL_BRICK;
    }
    char c = MAP[cell_z][cell_x];
    if (c == 'C') {
        return TEX_WALL_METAL;
    }
    return TEX_WALL_BRICK;
}

MapRay map_raycast(float px, float pz, float dx, float dz, float max_dist) {
    MapRay r;
    r.dist = max_dist;
    r.side = 0;
    r.tex = TEX_WALL_BRICK;
    r.hit_x = px;
    r.hit_z = pz;

    if (fabsf(dx) < 1e-9f && fabsf(dz) < 1e-9f) {
        return r;
    }

    int map_x = (int)floorf(px);
    int map_z = (int)floorf(pz);

    float delta_x = (fabsf(dx) > 1e-9f) ? 1.0f / fabsf(dx) : 1e30f;
    float delta_z = (fabsf(dz) > 1e-9f) ? 1.0f / fabsf(dz) : 1e30f;

    float side_x = (dx < 0) ? (px - map_x) * delta_x : (map_x + 1.0f - px) * delta_x;
    float side_z = (dz < 0) ? (pz - map_z) * delta_z : (map_z + 1.0f - pz) * delta_z;

    int step_x = (dx < 0) ? -1 : 1;
    int step_z = (dz < 0) ? -1 : 1;

    float dist = 0.0f;
    int side = 0;
    int wall_x = map_x;
    int wall_z = map_z;
    int hit = 0;

    while (!hit) {
        if (side_x < side_z) {
            side_x += delta_x;
            map_x += step_x;
            side = 0;
            if (map_x < 0 || map_z < 0 || map_x >= MAP_W || map_z >= MAP_H) {
                break;
            }
            dist = side_x;
            wall_x = map_x;
        } else {
            side_z += delta_z;
            map_z += step_z;
            side = 1;
            if (map_x < 0 || map_z < 0 || map_x >= MAP_W || map_z >= MAP_H) {
                break;
            }
            dist = side_z;
            wall_z = map_z;
        }
        if (dist > max_dist) {
            break;
        }
        char c = MAP[map_z][map_x];
        if (c == '#' || c == 'C') {
            hit = 1;
        }
    }

    r.side = side;
    r.dist = dist;
    r.tex = map_cell_tex(wall_x, wall_z);

    if (hit) {
        if (side == 0) {
            float bx = (step_x > 0) ? (float)wall_x : (float)wall_x + 1.0f;
            float bz = pz + (bx - px) * (dz / dx);
            r.hit_x = bx;
            r.hit_z = bz;
        } else {
            float bz = (step_z > 0) ? (float)wall_z : (float)wall_z + 1.0f;
            float bx = px + (bz - pz) * (dx / dz);
            r.hit_x = bx;
            r.hit_z = bz;
        }
    } else {
        r.hit_x = px + dx * dist;
        r.hit_z = pz + dz * dist;
    }
    return r;
}

int map_build_spawns(Vec2 *out, int max_count) {
    // BFS flood fill from the map center; every reachable floor cell
    // becomes a potential zombie spawn point.
    static int visited[MAP_H][MAP_W];
    static int queue[MAP_H * MAP_W][2];
    for (int z = 0; z < MAP_H; ++z) {
        for (int x = 0; x < MAP_W; ++x) {
            visited[z][x] = 0;
        }
    }
    int qh = 0, qt = 0;
    int sx = MAP_W / 2, sz = MAP_H / 2;
    if (map_cell_solid(sx, sz)) {
        return 0;
    }
    visited[sz][sx] = 1;
    queue[qt][0] = sx;
    queue[qt][1] = sz;
    qt++;

    int written = 0;
    while (qh < qt) {
        int cx = queue[qh][0];
        int cz = queue[qh][1];
        qh++;

        if (MAP[cz][cx] == '.') {
            if (out && written < max_count) {
                out[written].x = (float)cx + 0.5f;
                out[written].z = (float)cz + 0.5f;
                written++;
            }
        }

        int nb[4][2] = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int i = 0; i < 4; ++i) {
            int nx = cx + nb[i][0];
            int nz = cz + nb[i][1];
            if (nx >= 0 && nz >= 0 && nx < MAP_W && nz < MAP_H && !visited[nz][nx] && !map_cell_solid(nx, nz)) {
                visited[nz][nx] = 1;
                queue[qt][0] = nx;
                queue[qt][1] = nz;
                qt++;
            }
        }
    }
    return written;
}
