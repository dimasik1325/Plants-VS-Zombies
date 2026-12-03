#pragma once
#include "maths.h"

#define MAP_W 32
#define MAP_H 32

// Texture ids returned for walls/crates.
enum {
    CELL_EMPTY = 0,
    CELL_WALL_BRICK,
    CELL_CRATE_METAL
};

// Returns 1 if the world point (x, z) lies in a solid cell.
int map_solid_world(float x, float z);

// Returns 1 if the circle of radius r at (x, z) overlaps any solid cell.
int map_solid_circle(float x, float z, float r);

// Cell texture at integer cell coords (defaults to brick).
int map_cell_tex(int cell_x, int cell_z);

typedef struct {
    float dist;       // ray distance to the hit
    int side;         // 0 = x-side, 1 = z-side
    int tex;          // texture id of the hit cell
    float hit_x, hit_z; // exact world position of the hit
} MapRay;

// DDA raycast against the map. dx/dz must be a unit direction.
MapRay map_raycast(float px, float pz, float dx, float dz, float max_dist);

// Flood-fills reachable floor cells, returns the count and fills `out`
// with world coordinates of cell centers (max `max_count` entries).
int map_build_spawns(Vec2 *out, int max_count);
