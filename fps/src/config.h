// Zombie Outbreak FPS — global configuration
#pragma once

#define CAM_HEIGHT 0.6f          // player eye height above floor
#define PLAYER_RADIUS 0.22f      // player collision radius (cell units)
#define PLAYER_SPEED 3.1f        // walk speed
#define PLAYER_SPRINT 5.2f       // sprint speed
#define PLAYER_HEALTH 100.0f
#define PLAYER_SENS 0.0022f      // default mouse sensitivity (rad per px)

#define MAG_SIZE 30               // rounds per magazine
#define FIRE_CD 0.11f             // seconds between shots
#define RELOAD_TIME 1.5f          // reload duration
#define GUN_DAMAGE 34.0f          // damage per shot

#define ZOMBIE_RADIUS 0.7f      // hit radius for bullets (world units)
#define ZOMBIE_ATTACK_RANGE 1.35f
#define ZOMBIE_BASE_HP 3
#define ZOMBIE_BASE_SPEED 1.15f
#define ZOMBIE_BASE_DMG 8.0f

#define WAVE_BREAK 3.0f           // seconds between waves
#define WAVE_SPAWN_INTERVAL 0.55f
#define WAVE_MAX 60               // hard cap for wave number scaling

#define PI 3.14159265f
