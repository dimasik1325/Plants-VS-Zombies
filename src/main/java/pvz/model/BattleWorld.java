package pvz.model;

import pvz.core.Constants;
import pvz.core.GameProfile;
import pvz.core.SoundEngine;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class BattleWorld {
    public enum Outcome {
        PLAYING,
        VICTORY,
        DEFEAT
    }

    public static class SeedSlot {
        public final PlantType type;
        public double cooldown = 0.0;
        // For bowling conveyor belt slide animation
        public double beltX = 0.0;

        public SeedSlot(PlantType type) {
            this.type = type;
            if (type == PlantType.CHERRY_BOMB || type == PlantType.JALAPENO) {
                this.cooldown = type.cooldownSec * 0.45;
            } else if (type == PlantType.WALL_NUT) {
                this.cooldown = 5.0;
            }
        }

        public boolean isReady(int currentSun) {
            return cooldown <= 0.001 && currentSun >= type.sunCost;
        }

        public double cooldownFraction() {
            if (type.cooldownSec <= 0) return 0.0;
            return Math.max(0.0, Math.min(1.0, cooldown / type.cooldownSec));
        }
    }

    public final LevelConfig level;
    public final GameProfile profile;
    public final Random rng = new Random();

    public final Plant[][] plants = new Plant[Constants.ROWS][Constants.COLS];
    public final Grave[][] graves = new Grave[Constants.ROWS][Constants.COLS];
    public final Lawnmower[] mowers = new Lawnmower[Constants.ROWS];

    public final List<SeedSlot> seedSlots = new ArrayList<>();
    public final List<Zombie> zombies = new ArrayList<>();
    public final List<Projectile> projectiles = new ArrayList<>();
    public final List<SunOrb> suns = new ArrayList<>();
    public final List<Particle> particles = new ArrayList<>();

    public int sun;
    public double sunBankPulse = 0.0;

    // Selection state
    public int selectedSlotIndex = -1;
    public boolean shovelSelected = false;

    // Wave state
    public double elapsed = 0.0;
    public int currentWave = 0;
    public double nextWaveTimer;
    public boolean allWavesSpawned = false;
    private final List<PendingSpawn> pendingSpawns = new ArrayList<>();

    // Bowling conveyor timer
    private double conveyorTimer = 0.8;

    // Sky sun timer
    private double skySunTimer = 4.2;

    // Dramatic callout banner
    public String bannerText = "Приготовьтесь... САЖАЙТЕ!";
    public Color bannerColor = new Color(245, 72, 52);
    public double bannerTimer = 2.4;

    // Crazy Dave tip
    public double daveTimer = 7.2;

    // Camera screen shake
    public double shakeTimer = 0.0;
    public double shakeMagnitude = 0.0;

    public Outcome outcome = Outcome.PLAYING;
    public int defeatRow = -1;
    public int zombiesKilledThisMatch = 0;

    private static class PendingSpawn {
        double delay;
        ZombieType type;
        int row;

        PendingSpawn(double delay, ZombieType type, int row) {
            this.delay = delay;
            this.type = type;
            this.row = row;
        }
    }

    public BattleWorld(LevelConfig level, List<PlantType> loadout, GameProfile profile) {
        this.level = level;
        this.profile = profile;
        this.sun = level.startingSun;

        for (int r = 0; r < Constants.ROWS; r++) {
            mowers[r] = new Lawnmower(r);
        }

        if (level.mode == LevelConfig.Mode.BOWLING) {
            // Pre-populate 3 bowling nuts on the conveyor
            for (int i = 0; i < 3; i++) {
                SeedSlot s = new SeedSlot(i == 2 ? PlantType.EXPLODE_O_NUT : PlantType.BOWLING_NUT);
                s.beltX = 145 + i * 74;
                seedSlots.add(s);
            }
            this.nextWaveTimer = 3.2;
        } else {
            for (PlantType pt : loadout) {
                if (seedSlots.size() < Constants.MAX_SEED_SLOTS) {
                    seedSlots.add(new SeedSlot(pt));
                }
            }
            this.nextWaveTimer = 13.5;
        }

        spawnInitialGraves();
    }

    private void spawnInitialGraves() {
        int count = level.initialGraves;
        int attempts = 0;
        while (count > 0 && attempts < 80) {
            attempts++;
            int r = rng.nextInt(Constants.ROWS);
            int c = 5 + rng.nextInt(4); // cols 5..8
            if (graves[r][c] == null) {
                graves[r][c] = new Grave(r, c, rng.nextInt(3));
                count--;
            }
        }
    }

    public void showBanner(String text, Color color, double duration) {
        this.bannerText = text;
        this.bannerColor = color;
        this.bannerTimer = duration;
    }

    public void triggerShake(double duration, double magnitude) {
        this.shakeTimer = Math.max(this.shakeTimer, duration);
        this.shakeMagnitude = Math.max(this.shakeMagnitude, magnitude);
    }

    public boolean canPlaceAt(int row, int col) {
        if (row < 0 || row >= Constants.ROWS || col < 0 || col >= Constants.COLS) return false;
        if (level.mode == LevelConfig.Mode.BOWLING) {
            return col <= Constants.BOWLING_MAX_COL;
        }
        return plants[row][col] == null && graves[row][col] == null;
    }

    public boolean tryClickCell(int row, int col) {
        if (outcome != Outcome.PLAYING) return false;
        if (row < 0 || row >= Constants.ROWS || col < 0 || col >= Constants.COLS) return false;

        if (shovelSelected) {
            if (plants[row][col] != null) {
                Plant removed = plants[row][col];
                plants[row][col] = null;
                shovelSelected = false;
                SoundEngine.play(SoundEngine.Sfx.SHOVEL);
                spawnDirtBurst(removed.x, removed.y + 18, new Color(128, 92, 54));
                return true;
            }
            shovelSelected = false;
            return false;
        }

        if (selectedSlotIndex < 0 || selectedSlotIndex >= seedSlots.size()) return false;
        SeedSlot slot = seedSlots.get(selectedSlotIndex);

        if (level.mode == LevelConfig.Mode.BOWLING) {
            if (col > Constants.BOWLING_MAX_COL) {
                particles.add(Particle.textPopup(Constants.cellCenterX(col), Constants.cellCenterY(row),
                    "Левее красной линии!", new Color(255, 90, 80), 16));
                return false;
            }
            boolean explosive = (slot.type == PlantType.EXPLODE_O_NUT);
            projectiles.add(Projectile.bowlingNut(row, Constants.cellCenterX(col), explosive));
            seedSlots.remove(selectedSlotIndex);
            selectedSlotIndex = -1;
            SoundEngine.play(SoundEngine.Sfx.PLANT);
            return true;
        }

        if (!slot.isReady(sun) || !canPlaceAt(row, col)) {
            return false;
        }

        sun -= slot.type.sunCost;
        slot.cooldown = slot.type.cooldownSec;
        Plant p = new Plant(slot.type, row, col);
        plants[row][col] = p;
        selectedSlotIndex = -1;
        SoundEngine.play(SoundEngine.Sfx.PLANT);
        spawnDirtBurst(p.x, p.y + 22, new Color(115, 165, 68));
        return true;
    }

    public boolean tryCollectSunAt(double mx, double my) {
        boolean any = false;
        for (SunOrb s : suns) {
            if (s.contains(mx, my)) {
                s.collect();
                any = true;
            }
        }
        if (any) {
            SoundEngine.play(SoundEngine.Sfx.SUN);
        }
        return any;
    }

    public void update(double dt) {
        if (outcome != Outcome.PLAYING) {
            updateParticles(dt);
            return;
        }

        elapsed += dt;
        if (bannerTimer > 0) bannerTimer = Math.max(0.0, bannerTimer - dt);
        if (daveTimer > 0) daveTimer = Math.max(0.0, daveTimer - dt);
        if (sunBankPulse > 0) sunBankPulse = Math.max(0.0, sunBankPulse - dt * 3.5);
        if (shakeTimer > 0) shakeTimer = Math.max(0.0, shakeTimer - dt);

        // Update seed cooldowns or bowling conveyor belt
        if (level.mode == LevelConfig.Mode.BOWLING) {
            updateBowlingConveyor(dt);
        } else {
            for (SeedSlot s : seedSlots) {
                if (s.cooldown > 0) {
                    s.cooldown = Math.max(0.0, s.cooldown - dt);
                }
            }
        }

        // Sky sun drops
        if (level.isSkySunDropping()) {
            skySunTimer -= dt;
            if (skySunTimer <= 0) {
                skySunTimer = 7.8 + rng.nextDouble() * 3.0;
                double sx = Constants.LAWN_X + 55 + rng.nextDouble() * (Constants.LAWN_W - 110);
                double sy = Constants.LAWN_Y + 70 + rng.nextDouble() * (Constants.LAWN_H - 110);
                suns.add(SunOrb.skySun(sx, sy));
            }
        }

        // Update graves
        for (int r = 0; r < Constants.ROWS; r++) {
            for (int c = 0; c < Constants.COLS; c++) {
                if (graves[r][c] != null) {
                    graves[r][c].update(dt);
                }
            }
        }

        // Update wave director & pending wave spawns
        updateWaves(dt);

        // Update plants
        updatePlants(dt);

        // Update projectiles
        updateProjectiles(dt);

        // Update zombies
        updateZombies(dt);

        // Update lawnmowers
        updateLawnmowers(dt);

        // Update suns
        boolean autoSun = profile != null && profile.isAutoCollectSun();
        Iterator<SunOrb> sunIt = suns.iterator();
        while (sunIt.hasNext()) {
            SunOrb orb = sunIt.next();
            int gained = orb.update(dt, autoSun);
            if (gained > 0) {
                sun = Math.min(9990, sun + gained);
                sunBankPulse = 1.0;
                particles.add(Particle.textPopup(SunOrb.BANK_X + 26, SunOrb.BANK_Y + 12,
                    "+" + gained, new Color(255, 236, 95), 16));
            }
            if (orb.dead) {
                sunIt.remove();
            }
        }

        // Update particles
        updateParticles(dt);

        // Check victory condition
        if (level.mode != LevelConfig.Mode.ENDLESS && allWavesSpawned
                && pendingSpawns.isEmpty() && zombies.isEmpty()) {
            outcome = Outcome.VICTORY;
            SoundEngine.play(SoundEngine.Sfx.WIN);
            if (profile != null && level.mode == LevelConfig.Mode.ADVENTURE) {
                profile.recordLevelWin(level.id);
            }
        }
    }

    private void updateBowlingConveyor(double dt) {
        if (seedSlots.size() < Constants.MAX_SEED_SLOTS) {
            conveyorTimer -= dt;
            if (conveyorTimer <= 0) {
                conveyorTimer = 2.85 + rng.nextDouble() * 0.9;
                PlantType next = rng.nextDouble() < 0.24 ? PlantType.EXPLODE_O_NUT : PlantType.BOWLING_NUT;
                SeedSlot slot = new SeedSlot(next);
                slot.beltX = 760.0;
                seedSlots.add(slot);
            }
        }
        for (int i = 0; i < seedSlots.size(); i++) {
            double targetX = 140.0 + i * 74.0;
            SeedSlot slot = seedSlots.get(i);
            if (slot.beltX > targetX) {
                slot.beltX = Math.max(targetX, slot.beltX - 180.0 * dt);
            } else {
                slot.beltX = targetX;
            }
        }
    }

    private void updateWaves(double dt) {
        // Process staggered pending spawns inside a wave
        Iterator<PendingSpawn> it = pendingSpawns.iterator();
        while (it.hasNext()) {
            PendingSpawn ps = it.next();
            ps.delay -= dt;
            if (ps.delay <= 0) {
                double sx = Constants.WIDTH + 22 + rng.nextDouble() * 48.0;
                zombies.add(new Zombie(ps.type, ps.row, sx));
                it.remove();
            }
        }

        if (allWavesSpawned) return;

        // Fast-track next wave if player cleared the field after wave 1
        if (currentWave >= 1 && zombies.isEmpty() && pendingSpawns.isEmpty() && nextWaveTimer > 2.4) {
            nextWaveTimer = 2.4;
        }

        nextWaveTimer -= dt;
        if (nextWaveTimer <= 0) {
            currentWave++;
            if (profile != null && level.mode == LevelConfig.Mode.ENDLESS) {
                profile.recordEndlessWave(currentWave);
            }
            spawnWave(currentWave);

            if (level.mode != LevelConfig.Mode.ENDLESS && currentWave >= level.totalWaves) {
                allWavesSpawned = true;
            } else {
                boolean nextIsFlag = isFlagWave(currentWave + 1);
                nextWaveTimer = nextIsFlag ? 22.0 : (16.5 + Math.min(6.0, currentWave * 0.35));
            }
        }
    }

    public boolean isFlagWave(int waveNum) {
        if (level.mode == LevelConfig.Mode.ENDLESS) {
            return waveNum > 0 && waveNum % 5 == 0;
        }
        return level.flagWaves.contains(waveNum);
    }

    private void spawnWave(int waveNum) {
        boolean flagWave = isFlagWave(waveNum);
        boolean finalWave = (level.mode != LevelConfig.Mode.ENDLESS && waveNum == level.totalWaves);

        if (flagWave) {
            SoundEngine.play(SoundEngine.Sfx.SIREN);
            if (finalWave) {
                showBanner("ФИНАЛЬНАЯ ВОЛНА!", new Color(255, 68, 54), 3.2);
            } else {
                showBanner("ОГРОМНАЯ ВОЛНА ЗОМБИ ПРИБЛИЖАЕТСЯ!", new Color(255, 86, 58), 3.2);
            }
            // Flag leader up front
            pendingSpawns.add(new PendingSpawn(0.2, ZombieType.FLAG, rng.nextInt(Constants.ROWS)));
            // Grave ambush!
            spawnGraveAmbush();
        }

        // Calculate wave threat budget
        int budget;
        if (level.mode == LevelConfig.Mode.BOWLING) {
            budget = 2 + waveNum * 2 + (flagWave ? 5 : 0);
        } else if (level.mode == LevelConfig.Mode.ENDLESS) {
            budget = 2 + (int) Math.round(waveNum * 2.4) + (flagWave ? 7 + waveNum : 0);
        } else {
            double stageFactor = 0.85 + level.id * 0.22;
            budget = Math.max(1, (int) Math.round((1.0 + waveNum * 1.15) * stageFactor));
            if (flagWave) {
                budget = (int) Math.round(budget * 1.85) + 3;
            }
            if (waveNum == 1 && level.id <= 2) {
                budget = 1; // Gentle classic single-zombie opening!
            }
        }

        // Boss guarantee on Level 8 Flag Waves 10 & 16, or Endless waves 10, 15, 20...
        if (level.zombiePool.contains(ZombieType.GARGANTUAR)) {
            boolean spawnBoss = (level.id == 8 && (waveNum == 10 || waveNum == 16))
                || (level.mode == LevelConfig.Mode.ENDLESS && waveNum >= 10 && waveNum % 5 == 0);
            if (spawnBoss) {
                int bossCount = (level.mode == LevelConfig.Mode.ENDLESS && waveNum >= 20) ? 2 : 1;
                for (int b = 0; b < bossCount; b++) {
                    pendingSpawns.add(new PendingSpawn(1.2 + b * 2.5, ZombieType.GARGANTUAR, rng.nextInt(Constants.ROWS)));
                    budget = Math.max(2, budget - 6);
                }
            }
        }

        int safety = 0;
        double delayCursor = flagWave ? 1.0 : 0.1;
        while (budget > 0 && safety++ < 60) {
            List<ZombieType> candidates = new ArrayList<>();
            for (ZombieType zt : level.zombiePool) {
                if (zt == ZombieType.GARGANTUAR && (waveNum < 8 || budget < 8)) continue;
                if (zt.threatWeight <= budget || zt == ZombieType.NORMAL) {
                    // Bias earlier waves toward lighter zombies
                    if (waveNum <= 2 && zt.threatWeight > 2) continue;
                    if (waveNum <= 4 && zt.threatWeight > 4) continue;
                    candidates.add(zt);
                }
            }
            if (candidates.isEmpty()) {
                candidates.add(ZombieType.NORMAL);
            }
            ZombieType pick = candidates.get(rng.nextInt(candidates.size()));
            int row = rng.nextInt(Constants.ROWS);
            pendingSpawns.add(new PendingSpawn(delayCursor, pick, row));
            delayCursor += flagWave ? (0.45 + rng.nextDouble() * 0.75) : (0.9 + rng.nextDouble() * 1.6);
            budget -= Math.max(1, pick.threatWeight);
        }
    }

    private void spawnGraveAmbush() {
        for (int r = 0; r < Constants.ROWS; r++) {
            for (int c = 0; c < Constants.COLS; c++) {
                Grave g = graves[r][c];
                if (g != null) {
                    g.shakeTimer = 1.2;
                    ZombieType zt = rng.nextDouble() < 0.35 ? ZombieType.CONEHEAD : ZombieType.NORMAL;
                    Zombie ambush = new Zombie(zt, r, g.x + 8);
                    zombies.add(ambush);
                    spawnDirtBurst(g.x, g.y + 18, new Color(96, 78, 62));
                }
            }
        }
    }

    private void updatePlants(double dt) {
        for (int r = 0; r < Constants.ROWS; r++) {
            for (int c = 0; c < Constants.COLS; c++) {
                Plant p = plants[r][c];
                if (p == null) continue;

                p.age += dt;
                p.swayPhase += dt * 3.1;
                if (p.shootAnim > 0) p.shootAnim = Math.max(0.0, p.shootAnim - dt);
                if (p.hurtFlash > 0) p.hurtFlash = Math.max(0.0, p.hurtFlash - dt);
                if (p.lungeAnim > 0) p.lungeAnim = Math.max(0.0, p.lungeAnim - dt);

                switch (p.type) {
                    case SUNFLOWER -> {
                        p.actionTimer -= dt;
                        if (p.actionTimer <= 0) {
                            p.actionTimer = 20.0 + rng.nextDouble() * 2.5;
                            double dir = rng.nextBoolean() ? 1.0 : -1.0;
                            suns.add(SunOrb.plantSun(p.x, p.y, 25, dir));
                        }
                    }
                    case SUN_SHROOM -> {
                        if (!p.grown && p.age >= 40.0) {
                            p.grown = true;
                            spawnSparkles(p.x, p.y, new Color(255, 240, 120), 10);
                        }
                        p.actionTimer -= dt;
                        if (p.actionTimer <= 0) {
                            p.actionTimer = 20.0 + rng.nextDouble() * 2.5;
                            int val = p.grown ? 25 : 15;
                            double dir = rng.nextBoolean() ? 1.0 : -1.0;
                            suns.add(SunOrb.plantSun(p.x, p.y, val, dir));
                        }
                    }
                    case PEASHOOTER, SNOW_PEA -> {
                        p.actionTimer -= dt;
                        if (p.actionTimer <= 0 && hasTargetAhead(r, p.x, 1200.0)) {
                            p.actionTimer = 1.40;
                            p.shootAnim = 0.22;
                            boolean snow = (p.type == PlantType.SNOW_PEA);
                            projectiles.add(Projectile.pea(r, p.x + 24, p.y - 16, snow));
                            SoundEngine.play(SoundEngine.Sfx.SHOOT);
                        }
                    }
                    case REPEATER -> {
                        p.actionTimer -= dt;
                        if (p.actionTimer <= 0 && hasTargetAhead(r, p.x, 1200.0)) {
                            p.actionTimer = 1.42;
                            p.shootAnim = 0.24;
                            p.burstQueued = true;
                            p.burstTimer = 0.17;
                            projectiles.add(Projectile.pea(r, p.x + 26, p.y - 16, false));
                            SoundEngine.play(SoundEngine.Sfx.SHOOT);
                        }
                        if (p.burstQueued) {
                            p.burstTimer -= dt;
                            if (p.burstTimer <= 0) {
                                p.burstQueued = false;
                                p.shootAnim = 0.20;
                                projectiles.add(Projectile.pea(r, p.x + 26, p.y - 16, false));
                                SoundEngine.play(SoundEngine.Sfx.SHOOT);
                            }
                        }
                    }
                    case PUFF_SHROOM -> {
                        p.actionTimer -= dt;
                        if (p.actionTimer <= 0 && hasTargetAhead(r, p.x, Constants.CELL_W * 3.5)) {
                            p.actionTimer = 1.42;
                            p.shootAnim = 0.20;
                            projectiles.add(Projectile.spore(r, p.x + 18, p.y - 2));
                            SoundEngine.play(SoundEngine.Sfx.SHOOT);
                        }
                    }
                    case MELON_PULT -> {
                        p.actionTimer -= dt;
                        Zombie target = findFrontZombieInRow(r, p.x - 10, 1200.0);
                        if (p.actionTimer <= 0 && target != null) {
                            p.actionTimer = 2.85;
                            p.shootAnim = 0.32;
                            double leadX = Math.max(p.x + 45, target.x - target.currentSpeed() * 0.45);
                            projectiles.add(Projectile.melon(r, p.x - 8, p.y - 26, leadX));
                            SoundEngine.play(SoundEngine.Sfx.SHOOT);
                        }
                    }
                    case POTATO_MINE -> {
                        if (!p.armed && p.age >= 13.0) {
                            p.armed = true;
                            SoundEngine.play(SoundEngine.Sfx.PLANT);
                            spawnDirtBurst(p.x, p.y + 16, new Color(165, 125, 76));
                        }
                        if (p.armed) {
                            Zombie contact = findFrontZombieInRow(r, p.x - 36, 46.0);
                            if (contact != null) {
                                detonateArea(p.x, p.y, 78.0, 1800, "БАБАХ!", new Color(255, 195, 70));
                                plants[r][c] = null;
                                continue;
                            }
                        }
                    }
                    case CHERRY_BOMB -> {
                        if (p.age >= 1.05) {
                            detonateArea(p.x, p.y, 148.0, 1800, "БАБАХ!", new Color(255, 72, 64));
                            plants[r][c] = null;
                            continue;
                        }
                    }
                    case JALAPENO -> {
                        if (p.age >= 0.92) {
                            detonateJalapenoRow(r, p.x, p.y);
                            plants[r][c] = null;
                            continue;
                        }
                    }
                    case CHOMPER -> {
                        if (p.chewTimer > 0) {
                            p.chewTimer = Math.max(0.0, p.chewTimer - dt);
                        } else {
                            Zombie victim = findFrontZombieInRow(r, p.x - 18, Constants.CELL_W * 1.55);
                            if (victim != null) {
                                p.lungeAnim = 0.36;
                                SoundEngine.play(SoundEngine.Sfx.BIG_CHOMP);
                                if (victim.type == ZombieType.GARGANTUAR) {
                                    damageZombieAndSpawnDebris(victim, 260, false);
                                    p.chewTimer = 1.4; // Quick bite against giant boss!
                                } else {
                                    victim.dead = true;
                                    onZombieKilled(victim, false);
                                    p.chewTimer = 20.0;
                                    particles.add(Particle.textPopup(p.x + 20, p.y - 28,
                                        "АМ!", new Color(216, 136, 255), 18));
                                }
                            }
                        }
                    }
                    default -> {
                    }
                }

                if (p.dead) {
                    plants[r][c] = null;
                }
            }
        }
    }

    private void detonateArea(double cx, double cy, double radius, int dmg, String label, Color color) {
        SoundEngine.play(SoundEngine.Sfx.EXPLOSION);
        triggerShake(0.42, 9.0);
        particles.add(Particle.shockwave(cx, cy, radius, color));
        particles.add(Particle.textPopup(cx, cy - 26, label, color, 26));
        for (int i = 0; i < 24; i++) {
            double ang = rng.nextDouble() * Math.PI * 2;
            double spd = 60 + rng.nextDouble() * 220;
            Particle pt = new Particle(Particle.Kind.SMOKE, cx, cy,
                Math.cos(ang) * spd, Math.sin(ang) * spd - 35, 160.0,
                10 + rng.nextDouble() * 14, 0.5 + rng.nextDouble() * 0.45,
                i % 2 == 0 ? new Color(255, 145, 38) : new Color(90, 82, 76), null);
            particles.add(pt);
        }
        for (Zombie z : zombies) {
            if (!z.dead && !z.charred) {
                double dist = Math.hypot(z.x - cx, z.baseGroundY - cy);
                if (dist <= radius) {
                    damageZombieAndSpawnDebris(z, dmg, true);
                }
            }
        }
    }

    private void detonateJalapenoRow(int row, double cx, double cy) {
        SoundEngine.play(SoundEngine.Sfx.EXPLOSION);
        triggerShake(0.45, 8.5);
        particles.add(Particle.laneFire(row, Constants.cellCenterY(row)));
        particles.add(Particle.textPopup(cx, cy - 28, "ПШШШ-ОГОНЬ!", new Color(255, 108, 36), 24));
        for (Zombie z : zombies) {
            if (z.row == row && !z.dead && !z.charred) {
                z.chillTimer = 0;
                damageZombieAndSpawnDebris(z, 1800, true);
            }
        }
    }

    private void updateProjectiles(double dt) {
        Iterator<Projectile> it = projectiles.iterator();
        while (it.hasNext()) {
            Projectile pr = it.next();
            boolean melonLanded = pr.update(dt);

            if (melonLanded) {
                // Lobbed watermelon impact!
                SoundEngine.play(SoundEngine.Sfx.SPLAT);
                spawnPeaSplat(pr.x, pr.groundY - 12, new Color(235, 76, 82), 10);
                spawnPeaSplat(pr.x, pr.groundY - 12, new Color(72, 175, 68), 6);
                Zombie primary = null;
                double bestDist = 62.0;
                for (Zombie z : zombies) {
                    if (z.row == pr.row && z.isTargetable()) {
                        double d = Math.abs(z.x - pr.x);
                        if (d < bestDist) {
                            bestDist = d;
                            primary = z;
                        }
                    }
                }
                if (primary != null) {
                    damageZombieAndSpawnDebris(primary, pr.damage, false);
                }
                // Splash damage to all nearby zombies across adjacent rows too!
                for (Zombie z : zombies) {
                    if (z != primary && z.isTargetable()) {
                        if (Math.hypot(z.x - pr.x, z.baseGroundY - pr.groundY) <= 108.0) {
                            damageZombieAndSpawnDebris(z, 32, false);
                        }
                    }
                }
                it.remove();
                continue;
            }

            if (pr.kind == Projectile.Kind.BOWLING_NORMAL || pr.kind == Projectile.Kind.BOWLING_EXPLODE) {
                for (Zombie z : zombies) {
                    if (!z.isTargetable() || pr.hitZombieIds.contains(z.id)) continue;
                    if (Math.abs(z.x - pr.x) <= 34.0 && Math.abs(z.baseGroundY - pr.y) <= 44.0) {
                        pr.hitZombieIds.add(z.id);
                        if (pr.kind == Projectile.Kind.BOWLING_EXPLODE) {
                            detonateArea(pr.x, pr.y, 145.0, 1800, "СТРАЙК-БАБАХ!", new Color(255, 82, 56));
                            pr.dead = true;
                        } else {
                            SoundEngine.play(z.armorHp > 0 && z.type.metallicArmor
                                ? SoundEngine.Sfx.METAL_HIT : SoundEngine.Sfx.SPLAT);
                            damageZombieAndSpawnDebris(z, pr.damage, false);
                            pr.bounceCount++;
                            if (pr.bounceCount >= 2) {
                                particles.add(Particle.textPopup(pr.x, pr.y - 28,
                                    "РИКОШЕТ x" + pr.bounceCount + "!", new Color(255, 224, 78), 16));
                            }
                            if (Math.abs(pr.vy) < 10.0) {
                                if (pr.row == 0) pr.vy = 190.0;
                                else if (pr.row == Constants.ROWS - 1) pr.vy = -190.0;
                                else pr.vy = rng.nextBoolean() ? 190.0 : -190.0;
                            } else {
                                pr.vy = -pr.vy;
                            }
                        }
                        break;
                    }
                }
                if (pr.dead) {
                    it.remove();
                }
                continue;
            }

            // Linear projectiles: PEA, SNOW_PEA, SPORE
            Zombie hit = findFrontZombieInRow(pr.row, pr.x - 24, 42.0);
            if (hit != null && pr.x >= hit.x - 24 && pr.x <= hit.x + 28) {
                pr.dead = true;
                if (pr.kind == Projectile.Kind.SNOW_PEA) {
                    boolean wasChilled = hit.chillTimer > 0;
                    hit.applyChill(8.0);
                    if (!wasChilled) {
                        SoundEngine.play(SoundEngine.Sfx.FREEZE);
                    }
                    spawnSparkles(pr.x, pr.y, new Color(150, 228, 255), 6);
                } else {
                    Color c = pr.kind == Projectile.Kind.SPORE
                        ? new Color(190, 120, 245) : new Color(118, 224, 74);
                    spawnPeaSplat(pr.x, pr.y, c, 6);
                }
                if (hit.armorHp > 0 && hit.type.metallicArmor) {
                    SoundEngine.play(SoundEngine.Sfx.METAL_HIT);
                } else {
                    SoundEngine.play(SoundEngine.Sfx.SPLAT);
                }
                damageZombieAndSpawnDebris(hit, pr.damage, false);
            }

            if (pr.dead) {
                it.remove();
            }
        }
    }

    private void updateZombies(double dt) {
        List<Zombie> newlySpawned = null;
        Iterator<Zombie> it = zombies.iterator();
        while (it.hasNext()) {
            Zombie z = it.next();

            if (z.hurtFlash > 0) z.hurtFlash = Math.max(0.0, z.hurtFlash - dt);
            if (z.chillTimer > 0) z.chillTimer = Math.max(0.0, z.chillTimer - dt);
            if (z.chompSoundCooldown > 0) z.chompSoundCooldown = Math.max(0.0, z.chompSoundCooldown - dt);

            if (z.charred) {
                z.charredTimer -= dt;
                if (z.charredTimer <= 0) {
                    onZombieKilled(z, true);
                    it.remove();
                }
                continue;
            }

            if (z.dead) {
                onZombieKilled(z, false);
                it.remove();
                continue;
            }

            // Airborne Imp tossed by Gargantuar
            if (z.airborne) {
                z.airElapsed += dt;
                double t = Math.min(1.0, z.airElapsed / z.airDuration);
                z.x = z.airStartX + (z.airTargetX - z.airStartX) * t;
                z.y = z.baseGroundY - 4.0 * 115.0 * t * (1.0 - t);
                if (t >= 1.0) {
                    z.airborne = false;
                    z.y = z.baseGroundY;
                    spawnDirtBurst(z.x, z.y + 18, new Color(118, 152, 72));
                }
                continue;
            }

            // Pole Vaulter mid-jump arc
            if (z.vaultTimer > 0) {
                z.vaultTimer = Math.max(0.0, z.vaultTimer - dt);
                double t = 1.0 - (z.vaultTimer / Zombie.VAULT_DURATION);
                z.x = z.vaultStartX + (z.vaultEndX - z.vaultStartX) * t;
                z.y = z.baseGroundY - 4.0 * 88.0 * t * (1.0 - t);
                if (z.vaultTimer <= 0) {
                    z.y = z.baseGroundY;
                }
                continue;
            }

            // Newspaper rage stun ("?!")
            if (z.rageStunTimer > 0) {
                z.rageStunTimer = Math.max(0.0, z.rageStunTimer - dt);
                continue;
            }

            // Gargantuar throws Imp when damaged below 55% HP!
            if (z.type == ZombieType.GARGANTUAR && !z.impThrown
                    && z.hp <= z.maxHp * 0.55 && z.x > Constants.LAWN_X + 310) {
                z.impThrown = true;
                double landX = Constants.cellCenterX(2) + rng.nextDouble() * Constants.CELL_W;
                if (newlySpawned == null) newlySpawned = new ArrayList<>();
                newlySpawned.add(Zombie.thrownImp(z.row, z.x - 24, landX));
                particles.add(Particle.textPopup(z.x, z.y - 78, "БРОСОК ЧЕРТЁНКА!", new Color(255, 196, 76), 15));
            }

            // Gargantuar pole smash animation
            if (z.type == ZombieType.GARGANTUAR && z.smashTimer > 0) {
                double rate = z.chillTimer > 0 ? 0.55 : 1.0;
                z.smashTimer -= dt * rate;
                if (!z.smashDealt && z.smashTimer <= 0.25) {
                    z.smashDealt = true;
                    SoundEngine.play(SoundEngine.Sfx.EXPLOSION);
                    triggerShake(0.28, 6.5);
                    if (z.smashTarget != null && !z.smashTarget.dead) {
                        z.smashTarget.takeDamage(9999);
                        if (plants[z.smashTarget.row][z.smashTarget.col] == z.smashTarget) {
                            plants[z.smashTarget.row][z.smashTarget.col] = null;
                        }
                        spawnDirtBurst(z.smashTarget.x, z.smashTarget.y + 16, new Color(138, 102, 62));
                    }
                }
                if (z.smashTimer <= 0) {
                    z.smashTimer = 0;
                    z.smashTarget = null;
                }
                continue;
            }

            // Check plant collision in zombie's cell
            Plant blocking = findBlockingPlant(z);
            if (blocking != null) {
                if (z.type == ZombieType.POLE_VAULTER && z.hasPole) {
                    z.hasPole = false;
                    z.vaultTimer = Zombie.VAULT_DURATION;
                    z.vaultStartX = z.x;
                    z.vaultEndX = Math.max(Constants.MOWER_X + 10, blocking.x - Constants.CELL_W * 0.72);
                    SoundEngine.play(SoundEngine.Sfx.SHOOT);
                    continue;
                }
                if (z.type == ZombieType.GARGANTUAR) {
                    z.smashTimer = 0.72;
                    z.smashDealt = false;
                    z.smashTarget = blocking;
                    z.eating = false;
                    continue;
                }

                // Eat plant!
                z.eating = true;
                z.walkPhase += dt * (z.chillTimer > 0 ? 4.5 : 9.0);
                blocking.takeDamage(z.currentDps() * dt);
                if (z.chompSoundCooldown <= 0) {
                    z.chompSoundCooldown = z.chillTimer > 0 ? 0.75 : 0.45;
                    SoundEngine.play(SoundEngine.Sfx.CHOMP);
                }
                if (blocking.dead && plants[blocking.row][blocking.col] == blocking) {
                    plants[blocking.row][blocking.col] = null;
                }
            } else {
                z.eating = false;
                double spd = z.currentSpeed();
                z.x -= spd * dt;
                z.walkPhase += dt * (spd * 0.22);
            }

            // Check Lawnmower trigger or House Breach!
            Lawnmower mower = mowers[z.row];
            if (mower.state == Lawnmower.State.IDLE && z.x <= mower.x + 26) {
                mower.trigger();
                SoundEngine.play(SoundEngine.Sfx.MOWER);
            } else if (z.x <= Constants.BREACH_X) {
                outcome = Outcome.DEFEAT;
                defeatRow = z.row;
                SoundEngine.play(SoundEngine.Sfx.LOSE);
                return;
            }
        }

        if (newlySpawned != null) {
            zombies.addAll(newlySpawned);
        }
    }

    private Plant findBlockingPlant(Zombie z) {
        int col = Constants.screenToCol(z.x - 10);
        if (col >= 0 && col < Constants.COLS) {
            Plant p = plants[z.row][col];
            if (p != null && !p.dead && Math.abs(z.x - p.x) <= 38.0) {
                // Unarmed potato mine still gets eaten if zombie walks on it; armed explodes in updatePlants
                return p;
            }
        }
        return null;
    }

    private void updateLawnmowers(double dt) {
        for (Lawnmower m : mowers) {
            m.update(dt);
            if (m.state == Lawnmower.State.ACTIVE) {
                if (m.smokeTimer >= 0.06) {
                    m.smokeTimer = 0;
                    particles.add(new Particle(Particle.Kind.SMOKE, m.x - 24, m.y - 14,
                        -45 - rng.nextDouble() * 30, -25 - rng.nextDouble() * 25, 0,
                        9 + rng.nextDouble() * 6, 0.45, new Color(195, 195, 195), null));
                }
                for (Zombie z : zombies) {
                    if (z.row == m.row && !z.dead && !z.charred && Math.abs(z.x - m.x) <= 42.0) {
                        z.dead = true;
                        SoundEngine.play(SoundEngine.Sfx.SPLAT);
                    }
                }
            }
        }
    }

    private void damageZombieAndSpawnDebris(Zombie z, double dmg, boolean explosive) {
        boolean hadCone = (z.type == ZombieType.CONEHEAD && z.armorHp > 0);
        boolean hadBucket = ((z.type == ZombieType.BUCKETHEAD || z.type == ZombieType.FOOTBALL) && z.armorHp > 0);
        boolean brokeArmor = z.takeDamage(dmg, explosive);

        if (brokeArmor) {
            if (hadCone) {
                Particle cone = new Particle(Particle.Kind.HELMET_CONE, z.x, z.y - 44,
                    35 + rng.nextDouble() * 45, -145, 420, 20, 0.85, new Color(242, 126, 28), null);
                cone.rotSpeed = 7.5;
                cone.floorY = z.baseGroundY + 18;
                particles.add(cone);
            } else if (hadBucket) {
                Particle bucket = new Particle(Particle.Kind.HELMET_BUCKET, z.x, z.y - 44,
                    40 + rng.nextDouble() * 45, -150, 440, 22, 0.90, new Color(168, 178, 188), null);
                bucket.rotSpeed = 8.0;
                bucket.floorY = z.baseGroundY + 18;
                particles.add(bucket);
            } else if (z.type == ZombieType.NEWSPAPER) {
                particles.add(Particle.textPopup(z.x, z.y - 58, "?! МОЯ ГАЗЕТА!", new Color(255, 76, 68), 15));
            }
        }

        if (!z.armLost && z.hp > 0 && z.hp <= z.maxHp * 0.5 && z.type != ZombieType.GARGANTUAR) {
            z.armLost = true;
            Particle arm = new Particle(Particle.Kind.LIMB_ARM, z.x - 8, z.y - 10,
                -35 - rng.nextDouble() * 25, -95, 380, 14, 0.80, new Color(132, 168, 122), null);
            arm.rotSpeed = -8.0;
            arm.floorY = z.baseGroundY + 20;
            particles.add(arm);
        }
    }

    private void onZombieKilled(Zombie z, boolean fromAsh) {
        zombiesKilledThisMatch++;
        if (profile != null) {
            profile.addZombieKill();
        }
        if (fromAsh) {
            for (int i = 0; i < 12; i++) {
                particles.add(new Particle(Particle.Kind.DOT, z.x + (rng.nextDouble() - 0.5) * 28,
                    z.y - rng.nextDouble() * 42, (rng.nextDouble() - 0.5) * 45,
                    -20 - rng.nextDouble() * 35, 110, 6, 0.65, new Color(56, 54, 54), null));
            }
        } else {
            Particle head = new Particle(Particle.Kind.LIMB_HEAD, z.x, z.y - 34,
                28 + rng.nextDouble() * 40, -135, 420, z.type == ZombieType.GARGANTUAR ? 28 : 19,
                0.95, new Color(136, 174, 122), null);
            head.rotSpeed = 7.0;
            head.floorY = z.baseGroundY + 16;
            particles.add(head);
        }
    }

    private boolean hasTargetAhead(int row, double fromX, double maxDist) {
        return findFrontZombieInRow(row, fromX - 10, maxDist) != null;
    }

    private Zombie findFrontZombieInRow(int row, double minX, double maxDist) {
        Zombie best = null;
        double bestX = Double.MAX_VALUE;
        for (Zombie z : zombies) {
            if (z.row == row && z.isTargetable()
                    && z.x >= minX && z.x <= Constants.LAWN_X + Constants.LAWN_W + 45
                    && (z.x - minX) <= maxDist) {
                if (z.x < bestX) {
                    bestX = z.x;
                    best = z;
                }
            }
        }
        return best;
    }

    private void spawnPeaSplat(double x, double y, Color color, int count) {
        for (int i = 0; i < count; i++) {
            double ang = rng.nextDouble() * Math.PI * 2;
            double spd = 45 + rng.nextDouble() * 95;
            particles.add(new Particle(Particle.Kind.DOT, x, y,
                Math.cos(ang) * spd, Math.sin(ang) * spd - 20, 260,
                5 + rng.nextDouble() * 4, 0.32 + rng.nextDouble() * 0.16, color, null));
        }
    }

    private void spawnSparkles(double x, double y, Color color, int count) {
        for (int i = 0; i < count; i++) {
            double ang = rng.nextDouble() * Math.PI * 2;
            double spd = 35 + rng.nextDouble() * 85;
            particles.add(new Particle(Particle.Kind.SPARKLE, x, y,
                Math.cos(ang) * spd, Math.sin(ang) * spd - 20, 90,
                6 + rng.nextDouble() * 4, 0.45 + rng.nextDouble() * 0.2, color, null));
        }
    }

    private void spawnDirtBurst(double x, double y, Color color) {
        for (int i = 0; i < 8; i++) {
            particles.add(new Particle(Particle.Kind.DOT, x + (rng.nextDouble() - 0.5) * 24, y,
                (rng.nextDouble() - 0.5) * 90, -55 - rng.nextDouble() * 65, 320,
                5 + rng.nextDouble() * 3, 0.38, color, null));
        }
    }

    private void updateParticles(double dt) {
        Iterator<Particle> it = particles.iterator();
        while (it.hasNext()) {
            if (!it.next().update(dt)) {
                it.remove();
            }
        }
    }

    public double waveProgressFraction() {
        if (level.mode == LevelConfig.Mode.ENDLESS) {
            return (currentWave % 5) / 5.0;
        }
        if (level.totalWaves <= 0) return 0.0;
        return Math.max(0.0, Math.min(1.0, (double) currentWave / level.totalWaves));
    }
}
