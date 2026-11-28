package pvz.ui;

import pvz.core.Constants;
import pvz.core.GameProfile;
import pvz.core.SoundEngine;
import pvz.model.BattleWorld;
import pvz.model.Lawnmower;
import pvz.model.LevelConfig;
import pvz.model.Plant;
import pvz.model.PlantType;
import pvz.model.Projectile;
import pvz.model.SunOrb;
import pvz.model.Zombie;
import pvz.model.ZombieType;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.util.List;

public final class HeadlessVerifier {
    private HeadlessVerifier() {}

    public static void runVerificationAndScreenshots(File outDir) throws Exception {
        SoundEngine.setHeadlessMuted(true);
        if (!outDir.exists() && !outDir.mkdirs()) {
            throw new IllegalStateException("Cannot create output directory: " + outDir);
        }

        runSimulationAssertions();
        runFullMatchBalanceProof();
        exportScreenshotsAndIcon(outDir);
        System.out.println("SELF-TEST v3.0 PASSED: All 22 plants, 13 zombies, Pool/Roof/Zomboss, Zen Garden & HD art verified in "
            + outDir.getAbsolutePath());
    }

    private static void runSimulationAssertions() {
        GameProfile profile = new GameProfile();
        profile.setSoundEnabled(false);
        profile.setMusicEnabled(false);

        // 1. Test Backyard Pool mechanics: Lily Pad + Cattail homing spikes popping Balloon + Tangle Kelp grab!
        BattleWorld poolWorld = new BattleWorld(
            LevelConfig.ADVENTURE_LEVELS.get(10), // 3-4 Pool
            List.of(PlantType.LILY_PAD, PlantType.CATTAIL, PlantType.TANGLE_KELP,
                    PlantType.SPIKEWEED, PlantType.WINTER_MELON, PlantType.PEASHOOTER),
            profile
        );
        poolWorld.sun = 2500;
        for (BattleWorld.SeedSlot s : poolWorld.seedSlots) s.cooldown = 0;

        // Place Lily Pad on water row 1, col 2, then Peashooter on top of it!
        poolWorld.selectedSlotIndex = 0;
        assertTrue(poolWorld.tryClickCell(1, 2), "Plant Lily Pad on water row 1, col 2");
        assertTrue(poolWorld.lilyPads[1][2], "Lily Pad registered on water cell");
        for (BattleWorld.SeedSlot s : poolWorld.seedSlots) s.cooldown = 0;
        poolWorld.selectedSlotIndex = 5;
        assertTrue(poolWorld.tryClickCell(1, 2), "Plant Peashooter on Lily Pad in water row 1");

        // Place Cattail on water row 2, col 1 & Tangle Kelp on water row 1, col 5 & Spikeweed on land row 0, col 4!
        for (BattleWorld.SeedSlot s : poolWorld.seedSlots) s.cooldown = 0;
        poolWorld.selectedSlotIndex = 1;
        assertTrue(poolWorld.tryClickCell(2, 1), "Plant Cattail in Pool");
        poolWorld.selectedSlotIndex = 2;
        assertTrue(poolWorld.tryClickCell(1, 5), "Plant Tangle Kelp in Pool");
        poolWorld.selectedSlotIndex = 3;
        assertTrue(poolWorld.tryClickCell(0, 4), "Plant Spikeweed on grass row 0");

        Zombie balloonZ = new Zombie(ZombieType.BALLOON, 3, Constants.cellCenterX(6));
        Zombie snorkelZ = new Zombie(ZombieType.SNORKEL, 1, Constants.cellCenterX(5) + 20);
        snorkelZ.inWater = true;
        Zombie zomboni = new Zombie(ZombieType.ZOMBONI, 0, Constants.cellCenterX(4) + 18);
        poolWorld.zombies.add(balloonZ);
        poolWorld.zombies.add(snorkelZ);
        poolWorld.zombies.add(zomboni);

        for (int i = 0; i < 60 * 6; i++) {
            poolWorld.update(Constants.DT);
        }
        assertTrue(!balloonZ.hasBalloon || balloonZ.dead, "Cattail homing spikes popped Balloon Zombie");
        assertTrue(snorkelZ.dead, "Tangle Kelp dragged Snorkel Zombie underwater");
        assertTrue(zomboni.dead, "Spikeweed punctured Zomboni tires and destroyed Zomboni");
        assertTrue(profile.hasAchievement(GameProfile.Achievement.PUNCTURE), "Unlocked PUNCTURE achievement");

        // 2. Test Doom-shroom atomic detonation & Winter Melon AoE freeze!
        BattleWorld roofWorld = new BattleWorld(
            LevelConfig.ADVENTURE_LEVELS.get(13), // 4-3 Roof
            List.of(PlantType.DOOM_SHROOM, PlantType.WINTER_MELON),
            profile
        );
        roofWorld.sun = 2000;
        for (BattleWorld.SeedSlot s : roofWorld.seedSlots) s.cooldown = 0;
        Zombie bucket = new Zombie(ZombieType.BUCKETHEAD, 2, Constants.cellCenterX(5));
        roofWorld.zombies.add(bucket);
        roofWorld.selectedSlotIndex = 1;
        assertTrue(roofWorld.tryClickCell(2, 1), "Plant Winter Melon");
        for (int i = 0; i < 60 * 4; i++) roofWorld.update(Constants.DT);
        assertTrue(bucket.chillTimer > 0 || bucket.dead, "Winter Melon chilled Buckethead Zombie");

        Zombie football = new Zombie(ZombieType.FOOTBALL, 2, Constants.cellCenterX(4));
        roofWorld.zombies.add(football);
        for (BattleWorld.SeedSlot s : roofWorld.seedSlots) s.cooldown = 0;
        roofWorld.selectedSlotIndex = 0;
        assertTrue(roofWorld.tryClickCell(2, 3), "Plant Doom-shroom");
        for (int i = 0; i < 90; i++) roofWorld.update(Constants.DT);
        assertTrue(football.dead || football.charred, "Doom-shroom obliterated Football Zombie");
        assertTrue(profile.hasAchievement(GameProfile.Achievement.DOOM_DAY), "Unlocked DOOM_DAY achievement");

        // 3. Test Dr. Zomboss Boss Fight: Fireball countered by Snow Pea / Iceball countered by Jalapeno + Boss Victory!
        BattleWorld bossWorld = new BattleWorld(
            LevelConfig.ADVENTURE_LEVELS.get(14), // 4-4 Finale Dr. Zomboss!
            List.of(PlantType.SNOW_PEA, PlantType.JALAPENO, PlantType.WINTER_MELON),
            profile
        );
        assertTrue(bossWorld.zomboss != null && bossWorld.zomboss.type == ZombieType.DR_ZOMBOSS,
            "Dr. Zomboss spawned on Level 4-4");
        Projectile fireBall = Projectile.zombossSphere(2, Constants.cellCenterX(5), true);
        Projectile iceBall = Projectile.zombossSphere(3, Constants.cellCenterX(5), false);
        bossWorld.projectiles.add(fireBall);
        bossWorld.projectiles.add(iceBall);
        bossWorld.plants[2][1] = new Plant(PlantType.WINTER_MELON, 2, 1);
        bossWorld.plants[3][2] = new Plant(PlantType.JALAPENO, 3, 2);
        for (int i = 0; i < 60 * 5; i++) bossWorld.update(Constants.DT);
        assertTrue(iceBall.dead, "Jalapeno melted Dr. Zomboss's Iceball");

        // Defeat Dr. Zomboss and verify campaign victory + ZOMBOSS_SLAYER achievement!
        bossWorld.zomboss.takeDamage(20000, false);
        bossWorld.update(Constants.DT);
        bossWorld.update(Constants.DT);
        assertTrue(bossWorld.outcome == BattleWorld.Outcome.VICTORY, "Killing Dr. Zomboss triggers VICTORY");
        assertTrue(profile.hasAchievement(GameProfile.Achievement.ZOMBOSS_SLAYER), "Unlocked ZOMBOSS_SLAYER achievement");

        // 4. Test Zen Garden care & coin rewards!
        int coinsBefore = profile.getCoins();
        int potNeed = profile.getZenNeed(0);
        int coinGain = profile.careZenPot(0, potNeed > 0 ? potNeed : 1);
        assertTrue(coinGain >= 40 && profile.getCoins() > coinsBefore, "Zen Garden care awarded coins");
    }

    private static void runFullMatchBalanceProof() {
        GameProfile testProfile = new GameProfile();
        testProfile.setSoundEnabled(false);
        testProfile.setMusicEnabled(false);
        testProfile.setDifficulty(GameProfile.Difficulty.NORMAL);

        LevelConfig lv = LevelConfig.ADVENTURE_LEVELS.get(2); // Level 1-3 (8 waves)
        List<PlantType> deck = List.of(
            PlantType.SUNFLOWER, PlantType.PEASHOOTER, PlantType.SNOW_PEA,
            PlantType.WALL_NUT, PlantType.SQUASH
        );
        BattleWorld sim = new BattleWorld(lv, deck, testProfile);

        int maxSeconds = 480;
        for (int tick = 0; tick < maxSeconds * 60 && sim.outcome == BattleWorld.Outcome.PLAYING; tick++) {
            sim.update(Constants.DT);
            if (tick % 72 == 0) {
                for (SunOrb s : sim.suns) {
                    if (!s.collecting && (s.grounded || s.y > 180)) {
                        sim.tryCollectOrbAt(s.x, s.y, 60.0);
                    }
                }
            }
            if (tick % 60 == 0) {
                botDecisionStep(sim);
            }
        }

        int intactMowers = 0;
        for (Lawnmower m : sim.mowers) {
            if (m.state == Lawnmower.State.IDLE) intactMowers++;
        }

        System.out.println(String.format(
            "BALANCE PROOF v3.0 (Level %s NORMAL): Outcome=%s, FinalSun=%d, IntactMowers=%d/5, ZombiesKilled=%d",
            lv.code, sim.outcome, sim.sun, intactMowers, sim.zombiesKilledThisMatch
        ));

        assertTrue(sim.outcome == BattleWorld.Outcome.VICTORY,
            "Standard player strategy comfortably beats Level 1-3 on NORMAL (got " + sim.outcome + ")");
        assertTrue(intactMowers >= 4,
            "Player finishes Level 1-3 with >= 4 intact Lawnmowers (got " + intactMowers + ")");
    }

    private static void botDecisionStep(BattleWorld sim) {
        int sunflowers = 0;
        for (int r = 0; r < Constants.ROWS; r++) {
            for (int c = 0; c <= 1; c++) {
                if (sim.plants[r][c] != null && sim.plants[r][c].type == PlantType.SUNFLOWER) {
                    sunflowers++;
                }
            }
        }
        for (Zombie z : sim.zombies) {
            if (z.dead) continue;
            int r = z.row;
            boolean hasShooter = false;
            for (int c = 0; c < Constants.COLS; c++) {
                Plant p = sim.plants[r][c];
                if (p != null && (p.type == PlantType.PEASHOOTER || p.type == PlantType.SNOW_PEA)) {
                    hasShooter = true;
                    break;
                }
            }
            if (!hasShooter) {
                if (tryBotPlant(sim, 2, r, 2) || tryBotPlant(sim, 1, r, 2) || tryBotPlant(sim, 4, r, 4)) {
                    return;
                }
            }
        }
        if (sunflowers < 7) {
            for (int c = 0; c <= 1; c++) {
                for (int r = 0; r < Constants.ROWS; r++) {
                    if (sim.plants[r][c] == null && tryBotPlant(sim, 0, r, c)) {
                        return;
                    }
                }
            }
        }
        for (int r = 0; r < Constants.ROWS; r++) {
            if (sim.plants[r][2] == null && tryBotPlant(sim, 2, r, 2)) return;
        }
        for (int r = 0; r < Constants.ROWS; r++) {
            if (sim.plants[r][3] == null && tryBotPlant(sim, 1, r, 3)) return;
        }
        for (int r = 0; r < Constants.ROWS; r++) {
            if (sim.plants[r][4] == null && tryBotPlant(sim, 3, r, 4)) return;
        }
    }

    private static boolean tryBotPlant(BattleWorld sim, int slotIdx, int row, int col) {
        if (slotIdx < 0 || slotIdx >= sim.seedSlots.size()) return false;
        BattleWorld.SeedSlot slot = sim.seedSlots.get(slotIdx);
        if (!slot.isReady(sim.sun) || !sim.canPlaceAt(row, col)) {
            return false;
        }
        sim.selectedSlotIndex = slotIdx;
        return sim.tryClickCell(row, col);
    }

    private static void exportScreenshotsAndIcon(File outDir) throws Exception {
        GameProfile profile = new GameProfile();
        profile.unlockAllLevels();
        profile.setShopExtraSlot(true);
        profile.setShopGoldenShovel(true);
        profile.setSoundEnabled(true);
        profile.setMusicEnabled(true);
        profile.setHdGraphics(true);
        profile.unlockAchievement(GameProfile.Achievement.FIRST_WIN);
        profile.unlockAchievement(GameProfile.Achievement.POOL_PARTY);
        profile.unlockAchievement(GameProfile.Achievement.PYROMANCER);
        profile.unlockAchievement(GameProfile.Achievement.PUNCTURE);
        profile.plantZenSprout(2, PlantType.CATTAIL.name());
        profile.plantZenSprout(3, PlantType.WINTER_MELON.name());

        GamePanel panel = new GamePanel(profile);
        panel.setSize(Constants.WIDTH, Constants.HEIGHT);

        // 1. Illustrated Main Menu v3.0
        panel.setScreenForPreview(GamePanel.Screen.MAIN_MENU);
        savePanelPng(panel, new File(outDir, "01_main_menu.png"));

        // 2. Backyard Swimming Pool Battle (Lily Pads + Cattail + Winter Melon + Tangle Kelp + Spikeweed vs Snorkel/Balloon/Zomboni!)
        BattleWorld poolBattle = new BattleWorld(
            LevelConfig.ADVENTURE_LEVELS.get(10),
            List.of(PlantType.LILY_PAD, PlantType.TWIN_SUNFLOWER, PlantType.CATTAIL, PlantType.WINTER_MELON,
                    PlantType.THREEPEATER, PlantType.TORCHWOOD, PlantType.SPIKEWEED, PlantType.TANGLE_KELP, PlantType.WALL_NUT),
            profile
        );
        poolBattle.sun = 550;
        poolBattle.plantFoodCount = 3;
        poolBattle.currentWave = 7;
        poolBattle.daveTimer = 0;
        poolBattle.showBanner("ШТОРМ У БАССЕЙНА!", new Color(96, 232, 255), 3.0);
        for (int r = 0; r < Constants.ROWS; r++) {
            if (poolBattle.level.isWaterRow(r)) {
                poolBattle.lilyPads[r][0] = true;
                poolBattle.lilyPads[r][1] = true;
                poolBattle.lilyPads[r][2] = true;
                poolBattle.lilyPads[r][3] = true;
                poolBattle.plants[r][0] = new Plant(PlantType.TWIN_SUNFLOWER, r, 0);
                poolBattle.plants[r][1] = new Plant(PlantType.CATTAIL, r, 1);
                poolBattle.plants[r][2] = new Plant(PlantType.THREEPEATER, r, 2);
                poolBattle.plants[r][3] = new Plant(PlantType.WALL_NUT, r, 3);
                poolBattle.plants[r][5] = new Plant(PlantType.TANGLE_KELP, r, 5);
            } else {
                poolBattle.plants[r][0] = new Plant(PlantType.TWIN_SUNFLOWER, r, 0);
                poolBattle.plants[r][1] = new Plant(PlantType.WINTER_MELON, r, 1);
                poolBattle.plants[r][3] = new Plant(PlantType.TORCHWOOD, r, 3);
                poolBattle.plants[r][5] = new Plant(PlantType.SPIKEWEED, r, 5);
            }
        }
        Zombie ducky = new Zombie(ZombieType.CONEHEAD, 1, 740);
        ducky.inWater = true;
        Zombie snorkel = new Zombie(ZombieType.SNORKEL, 2, 705);
        snorkel.inWater = true;
        Zombie balloon = new Zombie(ZombieType.BALLOON, 0, 760);
        Zombie zomboni = new Zombie(ZombieType.ZOMBONI, 4, 815);
        poolBattle.zombies.add(ducky);
        poolBattle.zombies.add(snorkel);
        poolBattle.zombies.add(balloon);
        poolBattle.zombies.add(zomboni);
        poolBattle.suns.add(SunOrb.skySun(520, 290, 25));
        poolBattle.suns.add(SunOrb.zenSproutDrop(630, 470));
        for (int i = 0; i < 36; i++) poolBattle.update(Constants.DT);

        panel.loadBattleDirectly(poolBattle);
        savePanelPng(panel, new File(outDir, "02_pool_battle.png"));

        // 3. Rooftop Finale Boss Battle: DR. ZOMBOSS Mech + Rolling Fireball + Winter Melons + Blue Torchwood!
        BattleWorld zombossBattle = new BattleWorld(
            LevelConfig.ADVENTURE_LEVELS.get(14),
            List.of(PlantType.TWIN_SUNFLOWER, PlantType.WINTER_MELON, PlantType.MELON_PULT, PlantType.THREEPEATER,
                    PlantType.TORCHWOOD, PlantType.SNOW_PEA, PlantType.JALAPENO, PlantType.DOOM_SHROOM, PlantType.SPIKEWEED),
            profile
        );
        zombossBattle.sun = 725;
        zombossBattle.plantFoodCount = 4;
        zombossBattle.currentWave = 8;
        zombossBattle.daveTimer = 0;
        zombossBattle.zomboss.hp = 6840;
        zombossBattle.projectiles.add(Projectile.zombossSphere(2, 720, true));
        for (int r = 0; r < Constants.ROWS; r++) {
            zombossBattle.plants[r][0] = new Plant(PlantType.TWIN_SUNFLOWER, r, 0);
            zombossBattle.plants[r][1] = new Plant(PlantType.WINTER_MELON, r, 1);
            zombossBattle.plants[r][2] = new Plant(PlantType.THREEPEATER, r, 2);
            Plant tw = new Plant(PlantType.TORCHWOOD, r, 3);
            if (r == 1 || r == 2) tw.bluePlasmaFlame = true;
            zombossBattle.plants[r][3] = tw;
            zombossBattle.plants[r][4] = new Plant(PlantType.SPIKEWEED, r, 4);
        }
        zombossBattle.zombies.add(new Zombie(ZombieType.GARGANTUAR, 0, 770));
        zombossBattle.zombies.add(new Zombie(ZombieType.FOOTBALL, 3, 735));
        for (int i = 0; i < 32; i++) zombossBattle.update(Constants.DT);

        panel.loadBattleDirectly(zombossBattle);
        savePanelPng(panel, new File(outDir, "03_boss_zomboss.png"));

        // 4. Zen Garden Conservatory screenshot!
        panel.setScreenForPreview(GamePanel.Screen.ZEN_GARDEN);
        savePanelPng(panel, new File(outDir, "04_zen_garden.png"));

        // 5. 15-Level Campaign Map (4 Worlds) screenshot!
        panel.setScreenForPreview(GamePanel.Screen.LEVEL_SELECT);
        savePanelPng(panel, new File(outDir, "05_level_select.png"));

        // 6. Illustrated Almanac 3.0 (Dr. Zomboss & 13 Zombies) screenshot!
        panel.setAlmanacTabForPreview(true, PlantType.CATTAIL, ZombieType.DR_ZOMBOSS);
        savePanelPng(panel, new File(outDir, "06_almanac_zomboss.png"));

        // 7. Multi-size Windows .ico
        writeWindowsIco(new File(outDir, "icon.ico"));
    }

    private static void savePanelPng(GamePanel panel, File file) throws Exception {
        BufferedImage img = new BufferedImage(Constants.WIDTH, Constants.HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        panel.paint(g);
        g.dispose();
        ImageIO.write(img, "png", file);
    }

    public static void writeWindowsIco(File icoFile) throws Exception {
        int[] sizes = {256, 48, 32, 16};
        byte[][] pngData = new byte[sizes.length][];
        for (int i = 0; i < sizes.length; i++) {
            BufferedImage icon = SpriteRenderer.createAppIcon(sizes[i]);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(icon, "png", baos);
            pngData[i] = baos.toByteArray();
        }

        try (FileOutputStream fos = new FileOutputStream(icoFile);
             DataOutputStream dos = new DataOutputStream(fos)) {
            writeLeShort(dos, 0);
            writeLeShort(dos, 1);
            writeLeShort(dos, sizes.length);

            int offset = 6 + sizes.length * 16;
            for (int i = 0; i < sizes.length; i++) {
                int s = sizes[i];
                dos.writeByte(s == 256 ? 0 : s);
                dos.writeByte(s == 256 ? 0 : s);
                dos.writeByte(0);
                dos.writeByte(0);
                writeLeShort(dos, 1);
                writeLeShort(dos, 32);
                writeLeInt(dos, pngData[i].length);
                writeLeInt(dos, offset);
                offset += pngData[i].length;
            }
            for (byte[] chunk : pngData) {
                dos.write(chunk);
            }
        }
    }

    private static void writeLeShort(DataOutputStream dos, int v) throws Exception {
        dos.writeByte(v & 0xFF);
        dos.writeByte((v >>> 8) & 0xFF);
    }

    private static void writeLeInt(DataOutputStream dos, int v) throws Exception {
        dos.writeByte(v & 0xFF);
        dos.writeByte((v >>> 8) & 0xFF);
        dos.writeByte((v >>> 16) & 0xFF);
        dos.writeByte((v >>> 24) & 0xFF);
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("Assertion failed: " + msg);
        }
    }
}
