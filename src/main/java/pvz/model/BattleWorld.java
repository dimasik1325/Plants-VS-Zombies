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
        public double beltX = 0.0;

        public SeedSlot(PlantType type) {
            this.type = type;
            if (type == PlantType.CHERRY_BOMB || type == PlantType.JALAPENO) {
                this.cooldown = type.cooldownSec * 0.35;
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
    public final GameProfile.Difficulty difficulty;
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

    // Plant Food super-boost inventory
    public int plantFoodCount;
    public boolean plantFoodSelected = false;

    // Garden Rake (Crazy Dave Shop upgrade)
    public boolean rakeActive = false;
    public int rakeRow = 2;
    public double rakeX = Constants.cellCenterX(5);

    // Selection state
    public int selectedSlotIndex = -1;
    public boolean shovelSelected = false;

    // Wave state
    public double elapsed = 0.0;
    public int currentWave = 0;
    public double nextWaveTimer;
    public boolean allWavesSpawned = false;
    private final List<PendingSpawn> pendingSpawns = new ArrayList<>();

    private double conveyorTimer = 0.7;
    private double skySunTimer = 3.0;

    public String bannerText = "Приготовьтесь... САЖАЙТЕ!";
    public Color bannerColor = new Color(245, 72, 52);
    public double bannerTimer = 2.4;

    public double daveTimer = 7.5;

    public double shakeTimer = 0.0;
    public double shakeMagnitude = 0.0;

    public Outcome outcome = Outcome.PLAYING;
    public int defeatRow = -1;
    public int zombiesKilledThisMatch = 0;
    public int coinsEarnedThisMatch = 0;

    private static class PendingSpawn {
        double delay;
        ZombieType type;
        int row;
        boolean plantFoodCarrier;

        PendingSpawn(double delay, ZombieType type, int row, boolean plantFoodCarrier) {
            this.delay = delay;
            this.type = type;
            this.row = row;
            this.plantFoodCarrier = plantFoodCarrier;
        }
    }

    public BattleWorld(LevelConfig level, List<PlantType> loadout, GameProfile profile) {
        this.level = level;
        this.profile = profile;
        this.difficulty = (profile != null) ? profile.getDifficulty() : GameProfile.Difficulty.NORMAL;

        int baseStart = (int) Math.round(level.startingSun * difficulty.sunMultiplier);
        // Round neatly to multiple of 25
        baseStart = ((baseStart + 12) / 25) * 25;
        if (!level.usesConveyor() && profile != null && profile.hasShopSunBattery()) {
            baseStart += 50;
        }
        this.sun = baseStart;
        this.plantFoodCount = (level.mode == LevelConfig.Mode.BOWLING) ? 0
            : (difficulty == GameProfile.Difficulty.EASY ? 2 : 1);

        for (int r = 0; r < Constants.ROWS; r++) {
            mowers[r] = new Lawnmower(r);
        }

        if (level.mode == LevelConfig.Mode.BOWLING) {
            for (int i = 0; i < 3; i++) {
                SeedSlot s = new SeedSlot(i == 2 ? PlantType.EXPLODE_O_NUT : PlantType.BOWLING_NUT);
                s.beltX = 136 + i * 68;
                seedSlots.add(s);
            }
            this.nextWaveTimer = 4.0;
        } else if (level.mode == LevelConfig.Mode.CONVEYOR_BLITZ) {
            PlantType[] opening = {PlantType.THREEPEATER, PlantType.TORCHWOOD, PlantType.MELON_PULT, PlantType.WALL_NUT};
            for (int i = 0; i < opening.length; i++) {
                SeedSlot s = new SeedSlot(opening[i]);
                s.beltX = 136 + i * 68;
                seedSlots.add(s);
            }
            this.nextWaveTimer = 5.0;
        } else {
            int maxSlots = profile != null ? profile.getMaxSeedSlots() : Constants.BASE_SEED_SLOTS;
            for (PlantType pt : loadout) {
                if (seedSlots.size() < maxSlots) {
                    seedSlots.add(new SeedSlot(pt));
                }
            }
            // Generous 22-second peaceful setup before Wave 1!
            this.nextWaveTimer = 22.0;
        }

        if (profile != null && profile.hasShopGardenRake() && level.mode != LevelConfig.Mode.BOWLING) {
            this.rakeActive = true;
            this.rakeRow = rng.nextInt(Constants.ROWS);
            this.rakeX = Constants.cellCenterX(5);
        }

        spawnInitialGraves();
    }

    private void spawnInitialGraves() {
        int count = level.initialGraves;
        int attempts = 0;
        while (count > 0 && attempts < 80) {
            attempts++;
            int r = rng.nextInt(Constants.ROWS);
            int c = 6 + rng.nextInt(3); // cols 6..8 so player has 6 full columns!
            if (graves[r][c] == null) {
                graves[r][c] = new Grave(r, c, rng.nextInt(3));
                count--;
            }
        }
    }

    public int unitSunValue() {
        return difficulty == GameProfile.Difficulty.EASY ? 35 : 25;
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

    public void clearToolsSelection() {
        selectedSlotIndex = -1;
        shovelSelected = false;
        plantFoodSelected = false;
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

        if (plantFoodSelected) {
            Plant target = plants[row][col];
            if (target != null && !target.dead && plantFoodCount > 0) {
                if (activatePlantFoodOn(target)) {
                    plantFoodCount--;
                    plantFoodSelected = false;
                    return true;
                }
            }
            plantFoodSelected = false;
            return false;
        }

        if (shovelSelected) {
            if (plants[row][col] != null) {
                Plant removed = plants[row][col];
                plants[row][col] = null;
                shovelSelected = false;
                SoundEngine.play(SoundEngine.Sfx.SHOVEL);
                spawnDirtBurst(removed.x, removed.y + 18, new Color(128, 92, 54));

                // Shovel Sun Refund!
                if (!level.usesConveyor() && removed.type.sunCost > 0) {
                    double ratio = profile != null ? profile.getShovelRefundRatio() : 0.50;
                    int refund = ((int) Math.round(removed.type.sunCost * ratio) / 5) * 5;
                    if (refund > 0) {
                        sun = Math.min(9990, sun + refund);
                        sunBankPulse = 0.8;
                        particles.add(Particle.textPopup(removed.x, removed.y - 16,
                            "+" + refund + " возврат", new Color(255, 236, 98), 15));
                    }
                }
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

        if (level.mode == LevelConfig.Mode.CONVEYOR_BLITZ) {
            if (!canPlaceAt(row, col)) return false;
            Plant p = new Plant(slot.type, row, col);
            plants[row][col] = p;
            seedSlots.remove(selectedSlotIndex);
            selectedSlotIndex = -1;
            SoundEngine.play(SoundEngine.Sfx.PLANT);
            spawnDirtBurst(p.x, p.y + 22, new Color(115, 165, 68));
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

    private boolean activatePlantFoodOn(Plant p) {
        if (p.type == PlantType.CHERRY_BOMB || p.type == PlantType.JALAPENO || p.type == PlantType.SQUASH) {
            return false;
        }
        SoundEngine.play(SoundEngine.Sfx.POWERUP);
        spawnSparkles(p.x, p.y - 10, new Color(120, 255, 110), 16);
        particles.add(Particle.shockwave(p.x, p.y, 72.0, new Color(120, 255, 110)));

        switch (p.type) {
            case SUNFLOWER, TWIN_SUNFLOWER, SUN_SHROOM -> {
                p.grown = true;
                int count = (p.type == PlantType.TWIN_SUNFLOWER) ? 8 : 6;
                for (int i = 0; i < count; i++) {
                    double dir = (i % 2 == 0 ? 1.0 : -1.0) * (0.5 + 0.35 * (i / 2));
                    suns.add(SunOrb.plantSun(p.x, p.y, 25, dir));
                }
                particles.add(Particle.textPopup(p.x, p.y - 34, "СОЛНЕЧНЫЙ ВЗРЫВ!", new Color(255, 238, 86), 18));
            }
            case WALL_NUT -> {
                p.knightArmor = true;
                p.maxHp = 7000;
                p.hp = 7000;
                particles.add(Particle.textPopup(p.x, p.y - 34, "СТАЛЬНАЯ БРОНЯ 7000!", new Color(205, 228, 250), 17));
            }
            case TORCHWOOD -> {
                p.bluePlasmaFlame = true;
                p.maxHp = 1200;
                p.hp = 1200;
                particles.add(Particle.textPopup(p.x, p.y - 34, "СИНЕЕ ПЛАМЯ x3!", new Color(98, 205, 255), 18));
            }
            case MELON_PULT -> {
                p.shootAnim = 0.45;
                int launched = 0;
                for (Zombie z : zombies) {
                    if (z.isTargetable()) {
                        Projectile m = Projectile.melon(z.row, p.x, p.y - 28, Math.max(p.x + 60, z.x - 12));
                        projectiles.add(m);
                        launched++;
                    }
                }
                for (int extra = launched; extra < 6; extra++) {
                    int rr = extra % Constants.ROWS;
                    double tx = Constants.LAWN_X + 280 + rng.nextDouble() * 480;
                    projectiles.add(Projectile.melon(rr, p.x, p.y - 28, tx));
                }
                particles.add(Particle.textPopup(p.x, p.y - 34, "АРБУЗНЫЙ ДОЖДЬ!", new Color(128, 246, 98), 19));
            }
            case CHOMPER -> {
                p.chewTimer = 0;
                p.hp = p.maxHp;
                int eaten = 0;
                for (Zombie z : zombies) {
                    if (z.row == p.row && z.isTargetable() && z.x >= p.x - 20 && eaten < 2) {
                        if (z.type == ZombieType.GARGANTUAR) {
                            damageZombieAndSpawnDebris(z, 650, false);
                        } else {
                            z.dead = true;
                            onZombieKilled(z, false);
                        }
                        eaten++;
                    }
                }
                particles.add(Particle.textPopup(p.x, p.y - 34, "МЕГА-УКУС!", new Color(216, 138, 255), 18));
            }
            case POTATO_MINE -> {
                p.armed = true;
                int spawned = 0;
                for (int c = Math.min(Constants.COLS - 1, p.col + 1); c < Constants.COLS && spawned < 2; c++) {
                    if (canPlaceAt(p.row, c)) {
                        Plant clone = new Plant(PlantType.POTATO_MINE, p.row, c);
                        clone.armed = true;
                        plants[p.row][c] = clone;
                        spawnDirtBurst(clone.x, clone.y + 16, new Color(168, 128, 74));
                        spawned++;
                    }
                }
                particles.add(Particle.textPopup(p.x, p.y - 34, "МИННОЕ ПОЛЕ!", new Color(255, 206, 92), 18));
            }
            default -> {
                // Shooters: PEASHOOTER, SNOW_PEA, REPEATER, THREEPEATER, PUFF_SHROOM
                p.plantFoodTimer = 2.35;
                p.barrageCooldown = 0.02;
                particles.add(Particle.textPopup(p.x, p.y - 34, "СУПЕР-ЗАЛП!", new Color(138, 255, 98), 18));
            }
        }
        return true;
    }

    public boolean tryCollectOrbAt(double mx, double my, double radiusBonus) {
        boolean anySun = false;
        boolean anyCoin = false;
        boolean anyPf = false;
        for (SunOrb s : suns) {
            if (s.contains(mx, my, radiusBonus)) {
                s.collect();
                if (s.kind == SunOrb.OrbKind.SUN) anySun = true;
                else if (s.kind == SunOrb.OrbKind.PLANT_FOOD) anyPf = true;
                else anyCoin = true;
            }
        }
        if (anyPf) SoundEngine.play(SoundEngine.Sfx.POWERUP);
        else if (anyCoin) SoundEngine.play(SoundEngine.Sfx.COIN);
        else if (anySun) SoundEngine.play(SoundEngine.Sfx.SUN);
        return anySun || anyCoin || anyPf;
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

        if (level.usesConveyor()) {
            updateConveyorBelt(dt);
        } else {
            for (SeedSlot s : seedSlots) {
                if (s.cooldown > 0) {
                    s.cooldown = Math.max(0.0, s.cooldown - dt);
                }
            }
        }

        // Frequent, generous Sky Sun drops!
        if (level.isSkySunDropping()) {
            skySunTimer -= dt;
            if (skySunTimer <= 0) {
                skySunTimer = (5.2 + rng.nextDouble() * 1.5) / difficulty.sunMultiplier;
                double sx = Constants.LAWN_X + 55 + rng.nextDouble() * (Constants.LAWN_W - 110);
                double sy = Constants.LAWN_Y + 70 + rng.nextDouble() * (Constants.LAWN_H - 110);
                suns.add(SunOrb.skySun(sx, sy, unitSunValue()));
            }
        }

        for (int r = 0; r < Constants.ROWS; r++) {
            for (int c = 0; c < Constants.COLS; c++) {
                if (graves[r][c] != null) graves[r][c].update(dt);
            }
        }

        updateWaves(dt);
        updatePlants(dt);
        updateProjectiles(dt);
        updateZombies(dt);
        updateLawnmowers(dt);

        boolean autoSun = profile != null && profile.isAutoCollectSun();
        Iterator<SunOrb> sunIt = suns.iterator();
        while (sunIt.hasNext()) {
            SunOrb orb = sunIt.next();
            boolean arrived = orb.update(dt, autoSun);
            if (arrived) {
                switch (orb.kind) {
                    case SUN -> {
                        sun = Math.min(9990, sun + orb.value);
                        sunBankPulse = 1.0;
                        particles.add(Particle.textPopup(SunOrb.SUN_BANK_X + 26, SunOrb.SUN_BANK_Y + 12,
                            "+" + orb.value, new Color(255, 236, 95), 16));
                    }
                    case PLANT_FOOD -> {
                        if (plantFoodCount < Constants.MAX_PLANT_FOOD) {
                            plantFoodCount++;
                            particles.add(Particle.textPopup(SunOrb.PF_BANK_X, SunOrb.PF_BANK_Y - 18,
                                "+1 УДОБРЕНИЕ!", new Color(118, 255, 110), 15));
                        } else {
                            sun = Math.min(9990, sun + 50);
                        }
                    }
                    case COIN_SILVER, COIN_GOLD -> {
                        coinsEarnedThisMatch += orb.value;
                        if (profile != null) {
                            profile.addCoins(orb.value);
                            profile.save();
                        }
                        particles.add(Particle.textPopup(SunOrb.COIN_BANK_X, SunOrb.COIN_BANK_Y - 18,
                            "+$" + orb.value, new Color(255, 224, 68), 16));
                    }
                }
            }
            if (orb.dead) {
                sunIt.remove();
            }
        }

        updateParticles(dt);

        if (level.mode != LevelConfig.Mode.ENDLESS && allWavesSpawned
                && pendingSpawns.isEmpty() && zombies.isEmpty()) {
            outcome = Outcome.VICTORY;
            SoundEngine.play(SoundEngine.Sfx.WIN);
            coinsEarnedThisMatch += level.rewardCoins;
            if (profile != null) {
                if (level.mode == LevelConfig.Mode.ADVENTURE) {
                    profile.recordLevelWin(level.id, level.rewardCoins);
                } else {
                    profile.addCoins(level.rewardCoins);
                    profile.save();
                }
            }
        }
    }

    private void updateConveyorBelt(double dt) {
        int cap = 8;
        if (seedSlots.size() < cap) {
            conveyorTimer -= dt;
            if (conveyorTimer <= 0) {
                PlantType next;
                if (level.mode == LevelConfig.Mode.BOWLING) {
                    conveyorTimer = 2.6 + rng.nextDouble() * 0.7;
                    next = rng.nextDouble() < 0.26 ? PlantType.EXPLODE_O_NUT : PlantType.BOWLING_NUT;
                } else {
                    conveyorTimer = 2.1 + rng.nextDouble() * 0.6;
                    PlantType[] blitzPool = {
                        PlantType.MELON_PULT, PlantType.THREEPEATER, PlantType.REPEATER,
                        PlantType.TORCHWOOD, PlantType.SNOW_PEA, PlantType.WALL_NUT,
                        PlantType.SQUASH, PlantType.CHERRY_BOMB, PlantType.JALAPENO, PlantType.CHOMPER
                    };
                    next = blitzPool[rng.nextInt(blitzPool.length)];
                }
                SeedSlot slot = new SeedSlot(next);
                slot.beltX = 740.0;
                seedSlots.add(slot);
            }
        }
        for (int i = 0; i < seedSlots.size(); i++) {
            double targetX = 132.0 + i * 66.0;
            SeedSlot slot = seedSlots.get(i);
            if (slot.beltX > targetX) {
                slot.beltX = Math.max(targetX, slot.beltX - 200.0 * dt);
            } else {
                slot.beltX = targetX;
            }
        }
    }

    private void updateWaves(double dt) {
        Iterator<PendingSpawn> it = pendingSpawns.iterator();
        while (it.hasNext()) {
            PendingSpawn ps = it.next();
            ps.delay -= dt;
            if (ps.delay <= 0) {
                double sx = Constants.WIDTH + 22 + rng.nextDouble() * 48.0;
                Zombie z = new Zombie(ps.type, ps.row, sx);
                z.difficultySpeedMult = difficulty.zombieSpeedMult;
                z.carriesPlantFood = ps.plantFoodCarrier;
                zombies.add(z);
                it.remove();
            }
        }

        if (allWavesSpawned) return;

        // Only advance early once ALL zombies from current wave are cleared!
        if (currentWave >= 1 && zombies.isEmpty() && pendingSpawns.isEmpty() && nextWaveTimer > 3.2) {
            nextWaveTimer = 3.2;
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
                // Generous PopCap wave spacing (30-35 seconds) so waves NEVER overlap overwhelmingly!
                nextWaveTimer = nextIsFlag ? 35.0 : 30.0;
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
                showBanner("БОЛЬШАЯ ВОЛНА ЗОМБИ ПРИБЛИЖАЕТСЯ!", new Color(255, 86, 58), 3.2);
            }
            PendingSpawn leader = new PendingSpawn(0.2, ZombieType.FLAG, rng.nextInt(Constants.ROWS), true);
            pendingSpawns.add(leader);
            spawnGraveAmbush();
        }

        // Smooth, fair PopCap-style wave threat curve!
        int budget;
        if (level.mode == LevelConfig.Mode.BOWLING || level.mode == LevelConfig.Mode.CONVEYOR_BLITZ) {
            budget = 2 + (int) Math.round(waveNum * 1.5) + (flagWave ? 4 : 0);
        } else if (level.mode == LevelConfig.Mode.ENDLESS) {
            budget = (int) Math.max(1, Math.round((1.2 + (waveNum - 1) * 1.35) * difficulty.waveBudgetMult));
            if (flagWave) budget += 5 + waveNum / 2;
        } else {
            // Wave 1 is ALWAYS 1 single Normal Zombie; Wave 2 is 1-2; ramps smoothly!
            if (waveNum == 1) {
                int firstRow = rakeActive ? rakeRow : rng.nextInt(Constants.ROWS);
                pendingSpawns.add(new PendingSpawn(0.2, ZombieType.NORMAL, firstRow, false));
                return;
            }
            if (waveNum == 2) {
                budget = (level.id <= 4) ? 1 : 2;
            } else {
                double raw = (1.0 + (waveNum - 1) * (0.62 + level.id * 0.065)) * difficulty.waveBudgetMult;
                if (flagWave) {
                    raw = raw * 1.55 + 2.0;
                }
                budget = Math.max(1, (int) Math.round(raw));
            }
        }

        // Boss guarantee on Level 10 Finale (Wave 10 & 14) or Endless 10, 15, 20...
        if (level.zombiePool.contains(ZombieType.GARGANTUAR)) {
            boolean spawnBoss = (level.id == 10 && (waveNum == 10 || waveNum == 14))
                || (level.mode == LevelConfig.Mode.CONVEYOR_BLITZ && waveNum == 12)
                || (level.mode == LevelConfig.Mode.ENDLESS && waveNum >= 10 && waveNum % 5 == 0);
            if (spawnBoss) {
                pendingSpawns.add(new PendingSpawn(1.6, ZombieType.GARGANTUAR, rng.nextInt(Constants.ROWS), true));
                budget = Math.max(1, budget - 6);
            }
        }

        int safety = 0;
        double delayCursor = flagWave ? 1.2 : 0.3;
        while (budget > 0 && safety++ < 50) {
            List<ZombieType> candidates = new ArrayList<>();
            for (ZombieType zt : level.zombiePool) {
                if (zt == ZombieType.GARGANTUAR) continue;
                if (zt.threatWeight <= budget || zt == ZombieType.NORMAL) {
                    if (waveNum <= 3 && zt.threatWeight > 2) continue;
                    if (waveNum <= 5 && zt.threatWeight > 4) continue;
                    candidates.add(zt);
                }
            }
            if (candidates.isEmpty()) candidates.add(ZombieType.NORMAL);
            ZombieType pick = candidates.get(rng.nextInt(candidates.size()));
            int row = rng.nextInt(Constants.ROWS);
            boolean hasPf = rng.nextDouble() < 0.20;
            pendingSpawns.add(new PendingSpawn(delayCursor, pick, row, hasPf));
            delayCursor += flagWave ? (0.85 + rng.nextDouble() * 1.1) : (1.8 + rng.nextDouble() * 2.4);
            budget -= Math.max(1, pick.threatWeight);
        }
    }

    private void spawnGraveAmbush() {
        for (int r = 0; r < Constants.ROWS; r++) {
            for (int c = 0; c < Constants.COLS; c++) {
                Grave g = graves[r][c];
                if (g != null) {
                    g.shakeTimer = 1.2;
                    Zombie ambush = new Zombie(ZombieType.NORMAL, r, g.x + 8);
                    ambush.difficultySpeedMult = difficulty.zombieSpeedMult;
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

                // Plant Food machine-gun barrage for shooters!
                if (p.plantFoodTimer > 0) {
                    p.plantFoodTimer = Math.max(0.0, p.plantFoodTimer - dt);
                    p.barrageCooldown -= dt;
                    if (p.barrageCooldown <= 0) {
                        p.barrageCooldown = 0.095;
                        p.shootAnim = 0.16;
                        boolean snow = (p.type == PlantType.SNOW_PEA);
                        if (p.type == PlantType.THREEPEATER) {
                            for (int dr = -1; dr <= 1; dr++) {
                                int tr = r + dr;
                                if (tr >= 0 && tr < Constants.ROWS) {
                                    projectiles.add(Projectile.pea(tr, p.x + 24, p.y - 16, false));
                                }
                            }
                        } else if (p.type == PlantType.PUFF_SHROOM) {
                            projectiles.add(Projectile.spore(r, p.x + 18, p.y - 2));
                        } else {
                            projectiles.add(Projectile.pea(r, p.x + 24, p.y - 16, snow));
                        }
                        SoundEngine.play(SoundEngine.Sfx.SHOOT);
                    }
                }

                switch (p.type) {
                    case SUNFLOWER -> {
                        p.actionTimer -= dt;
                        if (p.actionTimer <= 0) {
                            p.actionTimer = (13.0 + rng.nextDouble() * 1.4) / difficulty.sunMultiplier;
                            double dir = rng.nextBoolean() ? 1.0 : -1.0;
                            suns.add(SunOrb.plantSun(p.x, p.y, unitSunValue(), dir));
                        }
                    }
                    case TWIN_SUNFLOWER -> {
                        p.actionTimer -= dt;
                        if (p.actionTimer <= 0) {
                            p.actionTimer = (13.2 + rng.nextDouble() * 1.5) / difficulty.sunMultiplier;
                            suns.add(SunOrb.plantSun(p.x - 8, p.y, unitSunValue(), -1.0));
                            suns.add(SunOrb.plantSun(p.x + 8, p.y, unitSunValue(), 1.0));
                        }
                    }
                    case SUN_SHROOM -> {
                        if (!p.grown && p.age >= 22.0) {
                            p.grown = true;
                            spawnSparkles(p.x, p.y, new Color(255, 240, 120), 10);
                        }
                        p.actionTimer -= dt;
                        if (p.actionTimer <= 0) {
                            p.actionTimer = (13.2 + rng.nextDouble() * 1.4) / difficulty.sunMultiplier;
                            int val = p.grown ? unitSunValue() : 15;
                            double dir = rng.nextBoolean() ? 1.0 : -1.0;
                            suns.add(SunOrb.plantSun(p.x, p.y, val, dir));
                        }
                    }
                    case PEASHOOTER, SNOW_PEA -> {
                        p.actionTimer -= dt;
                        if (p.actionTimer <= 0 && hasTargetAhead(r, p.x, 1200.0)) {
                            p.actionTimer = 1.35;
                            p.shootAnim = 0.22;
                            boolean snow = (p.type == PlantType.SNOW_PEA);
                            projectiles.add(Projectile.pea(r, p.x + 24, p.y - 16, snow));
                            SoundEngine.play(SoundEngine.Sfx.SHOOT);
                        }
                    }
                    case REPEATER -> {
                        p.actionTimer -= dt;
                        if (p.actionTimer <= 0 && hasTargetAhead(r, p.x, 1200.0)) {
                            p.actionTimer = 1.36;
                            p.shootAnim = 0.24;
                            p.burstQueued = true;
                            p.burstTimer = 0.16;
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
                    case THREEPEATER -> {
                        p.actionTimer -= dt;
                        boolean anyLaneTarget = false;
                        for (int dr = -1; dr <= 1; dr++) {
                            int tr = r + dr;
                            if (tr >= 0 && tr < Constants.ROWS && hasTargetAhead(tr, p.x, 1200.0)) {
                                anyLaneTarget = true;
                                break;
                            }
                        }
                        if (p.actionTimer <= 0 && anyLaneTarget) {
                            p.actionTimer = 1.38;
                            p.shootAnim = 0.24;
                            for (int dr = -1; dr <= 1; dr++) {
                                int tr = r + dr;
                                if (tr >= 0 && tr < Constants.ROWS) {
                                    projectiles.add(Projectile.pea(tr, p.x + 24, p.y - 16, false));
                                }
                            }
                            SoundEngine.play(SoundEngine.Sfx.SHOOT);
                        }
                    }
                    case PUFF_SHROOM -> {
                        p.actionTimer -= dt;
                        if (p.actionTimer <= 0 && hasTargetAhead(r, p.x, Constants.CELL_W * 4.0)) {
                            p.actionTimer = 1.35;
                            p.shootAnim = 0.20;
                            projectiles.add(Projectile.spore(r, p.x + 18, p.y - 2));
                            SoundEngine.play(SoundEngine.Sfx.SHOOT);
                        }
                    }
                    case MELON_PULT -> {
                        p.actionTimer -= dt;
                        Zombie target = findFrontZombieInRow(r, p.x - 10, 1200.0);
                        if (p.actionTimer <= 0 && target != null) {
                            p.actionTimer = 2.65;
                            p.shootAnim = 0.32;
                            double leadX = Math.max(p.x + 45, target.x - target.currentSpeed() * 0.45);
                            projectiles.add(Projectile.melon(r, p.x - 8, p.y - 26, leadX));
                            SoundEngine.play(SoundEngine.Sfx.SHOOT);
                        }
                    }
                    case SQUASH -> {
                        if (!p.squashJumping) {
                            Zombie near = findNearestZombieAround(r, p.x, 118.0);
                            if (near != null) {
                                p.squashJumping = true;
                                p.squashTimer = Plant.SQUASH_DURATION;
                                p.squashStartX = p.x;
                                p.squashTargetX = near.x;
                                particles.add(Particle.textPopup(p.x, p.y - 34, "ХММ?!", new Color(188, 255, 138), 16));
                            }
                        } else {
                            p.squashTimer -= dt;
                            double t = 1.0 - Math.max(0.0, p.squashTimer / Plant.SQUASH_DURATION);
                            p.x = p.squashStartX + (p.squashTargetX - p.squashStartX) * t;
                            p.y = p.baseGroundY - 4.0 * 120.0 * t * (1.0 - t);
                            if (p.squashTimer <= 0) {
                                SoundEngine.play(SoundEngine.Sfx.SQUASH);
                                triggerShake(0.30, 7.0);
                                particles.add(Particle.shockwave(p.x, p.baseGroundY, 68.0, new Color(164, 232, 98)));
                                particles.add(Particle.textPopup(p.x, p.baseGroundY - 28,
                                    "ПЛЮХ!", new Color(168, 245, 92), 22));
                                for (Zombie z : zombies) {
                                    if (z.row == r && !z.dead && !z.charred && Math.abs(z.x - p.x) <= 64.0) {
                                        damageZombieAndSpawnDebris(z, 1800, false);
                                    }
                                }
                                plants[r][c] = null;
                                continue;
                            }
                        }
                    }
                    case POTATO_MINE -> {
                        if (!p.armed && p.age >= 9.5) {
                            p.armed = true;
                            SoundEngine.play(SoundEngine.Sfx.PLANT);
                            spawnDirtBurst(p.x, p.y + 16, new Color(165, 125, 76));
                        }
                        if (p.armed) {
                            Zombie contact = findFrontZombieInRow(r, p.x - 36, 48.0);
                            if (contact != null) {
                                detonateArea(p.x, p.y, 82.0, 1800, "БАБАХ!", new Color(255, 195, 70));
                                plants[r][c] = null;
                                continue;
                            }
                        }
                    }
                    case CHERRY_BOMB -> {
                        if (p.age >= 0.95) {
                            detonateArea(p.x, p.y, 152.0, 1800, "БАБАХ!", new Color(255, 72, 64));
                            plants[r][c] = null;
                            continue;
                        }
                    }
                    case JALAPENO -> {
                        if (p.age >= 0.88) {
                            detonateJalapenoRow(r, p.x, p.y);
                            plants[r][c] = null;
                            continue;
                        }
                    }
                    case CHOMPER -> {
                        if (p.chewTimer > 0) {
                            p.chewTimer = Math.max(0.0, p.chewTimer - dt);
                        } else {
                            Zombie victim = findFrontZombieInRow(r, p.x - 18, Constants.CELL_W * 1.6);
                            if (victim != null) {
                                p.lungeAnim = 0.36;
                                SoundEngine.play(SoundEngine.Sfx.BIG_CHOMP);
                                if (victim.type == ZombieType.GARGANTUAR) {
                                    damageZombieAndSpawnDebris(victim, 300, false);
                                    p.chewTimer = 1.3;
                                } else {
                                    victim.dead = true;
                                    onZombieKilled(victim, false);
                                    p.chewTimer = 14.0;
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

    private Zombie findNearestZombieAround(int row, double cx, double maxDist) {
        Zombie best = null;
        double bestDist = maxDist;
        for (Zombie z : zombies) {
            if (z.row == row && z.isTargetable()) {
                double d = Math.abs(z.x - cx);
                if (d <= bestDist) {
                    bestDist = d;
                    best = z;
                }
            }
        }
        return best;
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
                SoundEngine.play(SoundEngine.Sfx.SPLAT);
                spawnPeaSplat(pr.x, pr.groundY - 12, new Color(235, 76, 82), 10);
                spawnPeaSplat(pr.x, pr.groundY - 12, new Color(72, 175, 68), 6);
                Zombie primary = null;
                double bestDist = 66.0;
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
                for (Zombie z : zombies) {
                    if (z != primary && z.isTargetable()) {
                        if (Math.hypot(z.x - pr.x, z.baseGroundY - pr.groundY) <= 112.0) {
                            damageZombieAndSpawnDebris(z, 36, false);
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
                if (pr.dead) it.remove();
                continue;
            }

            // Check Torchwood ignition in current cell!
            if (pr.kind == Projectile.Kind.PEA || pr.kind == Projectile.Kind.SNOW_PEA) {
                int col = Constants.screenToCol(pr.x);
                if (col >= 0 && col < Constants.COLS) {
                    Plant cellPlant = plants[pr.row][col];
                    if (cellPlant != null && cellPlant.type == PlantType.TORCHWOOD
                            && Math.abs(pr.x - cellPlant.x) <= 22.0 && pr.lastTorchCol != col) {
                        pr.igniteViaTorchwood(col);
                        if (pr.kind == Projectile.Kind.FIREBALL && cellPlant.bluePlasmaFlame) {
                            pr.damage = 66;
                        }
                        SoundEngine.play(SoundEngine.Sfx.FIREBALL);
                    }
                }
            }

            // Linear projectiles: PEA, SNOW_PEA, FIREBALL, SPORE
            Zombie hit = findFrontZombieInRow(pr.row, pr.x - 24, 42.0);
            if (hit != null && pr.x >= hit.x - 24 && pr.x <= hit.x + 28) {
                pr.dead = true;
                if (pr.kind == Projectile.Kind.SNOW_PEA) {
                    boolean wasChilled = hit.chillTimer > 0;
                    hit.applyChill(8.0);
                    if (!wasChilled) SoundEngine.play(SoundEngine.Sfx.FREEZE);
                    spawnSparkles(pr.x, pr.y, new Color(150, 228, 255), 6);
                } else if (pr.kind == Projectile.Kind.FIREBALL) {
                    hit.chillTimer = 0; // Fire melts ice!
                    SoundEngine.play(SoundEngine.Sfx.FIREBALL);
                    spawnPeaSplat(pr.x, pr.y, new Color(255, 132, 34), 9);
                    // Fireball splash to nearby zombies in same lane!
                    for (Zombie other : zombies) {
                        if (other != hit && other.row == pr.row && other.isTargetable()
                                && Math.abs(other.x - hit.x) <= 58.0) {
                            other.chillTimer = 0;
                            damageZombieAndSpawnDebris(other, 18, false);
                        }
                    }
                } else {
                    Color c = pr.kind == Projectile.Kind.SPORE
                        ? new Color(190, 120, 245) : new Color(118, 224, 74);
                    spawnPeaSplat(pr.x, pr.y, c, 6);
                }
                if (hit.armorHp > 0 && hit.type.metallicArmor) {
                    SoundEngine.play(SoundEngine.Sfx.METAL_HIT);
                } else if (pr.kind != Projectile.Kind.FIREBALL) {
                    SoundEngine.play(SoundEngine.Sfx.SPLAT);
                }
                damageZombieAndSpawnDebris(hit, pr.damage, false);
            }

            if (pr.dead) it.remove();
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

            // Check Crazy Dave's Garden Rake!
            if (rakeActive && z.row == rakeRow && Math.abs(z.x - rakeX) <= 28.0) {
                rakeActive = false;
                SoundEngine.play(SoundEngine.Sfx.SQUASH);
                triggerShake(0.24, 5.5);
                particles.add(Particle.textPopup(rakeX, z.baseGroundY - 32,
                    "ГРАБЛИ ДЭЙВА — БАЦ!", new Color(255, 224, 92), 18));
                damageZombieAndSpawnDebris(z, 1800, false);
                if (z.dead) {
                    onZombieKilled(z, false);
                    it.remove();
                    continue;
                }
            }

            if (z.vaultTimer > 0) {
                z.vaultTimer = Math.max(0.0, z.vaultTimer - dt);
                double t = 1.0 - (z.vaultTimer / Zombie.VAULT_DURATION);
                z.x = z.vaultStartX + (z.vaultEndX - z.vaultStartX) * t;
                z.y = z.baseGroundY - 4.0 * 88.0 * t * (1.0 - t);
                if (z.vaultTimer <= 0) z.y = z.baseGroundY;
                continue;
            }

            if (z.rageStunTimer > 0) {
                z.rageStunTimer = Math.max(0.0, z.rageStunTimer - dt);
                continue;
            }

            if (z.type == ZombieType.GARGANTUAR && !z.impThrown
                    && z.hp <= z.maxHp * 0.55 && z.x > Constants.LAWN_X + 310) {
                z.impThrown = true;
                double landX = Constants.cellCenterX(2) + rng.nextDouble() * Constants.CELL_W;
                if (newlySpawned == null) newlySpawned = new ArrayList<>();
                newlySpawned.add(Zombie.thrownImp(z.row, z.x - 24, landX, difficulty.zombieSpeedMult));
                particles.add(Particle.textPopup(z.x, z.y - 78, "БРОСОК ЧЕРТЁНКА!", new Color(255, 196, 76), 15));
            }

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
                    z.smashTimer = 0.78;
                    z.smashDealt = false;
                    z.smashTarget = blocking;
                    z.eating = false;
                    continue;
                }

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
                z.walkPhase += dt * (spd * 0.25);
            }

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
            if (p != null && !p.dead && !p.squashJumping && Math.abs(z.x - p.x) <= 38.0) {
                return p;
            }
        }
        return null;
    }

    private void updateLawnmowers(double dt) {
        boolean turbo = profile != null && profile.hasShopTurboMowers();
        for (Lawnmower m : mowers) {
            m.update(turbo ? dt * 1.35 : dt);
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
                        if (turbo && !level.usesConveyor()) {
                            sun = Math.min(9990, sun + 25);
                            particles.add(Particle.textPopup(z.x, z.y - 30, "+25 турбо!", new Color(255, 238, 86), 15));
                        }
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

        // Drop Plant Food Leaf if carrier!
        if (z.carriesPlantFood && level.mode != LevelConfig.Mode.BOWLING) {
            suns.add(SunOrb.plantFoodDrop(z.x, z.baseGroundY));
        } else if (!level.usesConveyor() && rng.nextDouble() < 0.14) {
            // Bonus Sun drop from defeated zombies to reward active defense!
            suns.add(SunOrb.plantSun(z.x, z.baseGroundY, 25, 0.4));
        } else if (rng.nextDouble() < 0.24) {
            // Silver ($10) or Gold ($50) coin drop for Crazy Dave's Shop!
            boolean gold = (z.type == ZombieType.GARGANTUAR || rng.nextDouble() < 0.22);
            suns.add(SunOrb.coinDrop(z.x, z.baseGroundY, gold));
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
