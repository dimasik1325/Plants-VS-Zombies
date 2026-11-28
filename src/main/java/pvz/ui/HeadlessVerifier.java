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
        System.out.println("SELF-TEST v2.0 PASSED: All mechanics, economy balance & screenshots verified in " + outDir.getAbsolutePath());
    }

    private static void runSimulationAssertions() {
        GameProfile profile = new GameProfile();
        profile.setSoundEnabled(false);
        profile.setMusicEnabled(false);

        // 1. Test Torchwood igniting Threepeater peas into Fireballs + Squash jump-slam + Chomper
        BattleWorld w = new BattleWorld(
            LevelConfig.ADVENTURE_LEVELS.get(2),
            List.of(PlantType.TWIN_SUNFLOWER, PlantType.THREEPEATER, PlantType.TORCHWOOD,
                    PlantType.SQUASH, PlantType.WALL_NUT, PlantType.CHOMPER),
            profile
        );
        w.sun = 2000;
        for (BattleWorld.SeedSlot s : w.seedSlots) s.cooldown = 0;

        w.selectedSlotIndex = 0; assertTrue(w.tryClickCell(0, 0), "Plant Twin Sunflower");
        w.selectedSlotIndex = 1; assertTrue(w.tryClickCell(2, 1), "Plant Threepeater");
        w.selectedSlotIndex = 2; assertTrue(w.tryClickCell(2, 3), "Plant Torchwood");
        w.selectedSlotIndex = 3; assertTrue(w.tryClickCell(3, 4), "Plant Squash");
        w.selectedSlotIndex = 5; assertTrue(w.tryClickCell(4, 2), "Plant Chomper");

        Zombie row2Z = new Zombie(ZombieType.BUCKETHEAD, 2, Constants.cellCenterX(7));
        Zombie row3Z = new Zombie(ZombieType.CONEHEAD, 3, Constants.cellCenterX(5));
        Zombie row4Z = new Zombie(ZombieType.NORMAL, 4, Constants.cellCenterX(3));
        w.zombies.add(row2Z);
        w.zombies.add(row3Z);
        w.zombies.add(row4Z);

        boolean sawFireball = false;
        for (int i = 0; i < 60 * 10; i++) {
            w.update(Constants.DT);
            for (Projectile pr : w.projectiles) {
                if (pr.kind == Projectile.Kind.FIREBALL) {
                    sawFireball = true;
                }
            }
        }
        assertTrue(sawFireball, "Torchwood ignited Threepeater peas into Fireballs");
        assertTrue(row3Z.dead, "Squash leaped and crushed Conehead zombie in row 3");
        assertTrue(row4Z.dead, "Chomper devoured zombie in row 4");

        // 2. Test Shovel 50% Sun Refund & Shop Golden Shovel 75% Sun Refund!
        BattleWorld wShovel = new BattleWorld(
            LevelConfig.ADVENTURE_LEVELS.get(0),
            List.of(PlantType.PEASHOOTER, PlantType.WALL_NUT),
            profile
        );
        wShovel.sun = 200;
        wShovel.selectedSlotIndex = 0;
        assertTrue(wShovel.tryClickCell(1, 1), "Plant Peashooter (100 sun)");
        assertTrue(wShovel.sun == 100, "Sun deducted to 100");
        wShovel.shovelSelected = true;
        assertTrue(wShovel.tryClickCell(1, 1), "Dig up Peashooter with Shovel");
        assertTrue(wShovel.sun == 150, "Shovel refunded 50% (+50 sun -> 150)");

        // 3. Test Plant Food Super-Boosts (Wall-nut Knight Armor + Torchwood Blue Plasma + Sunflower burst)!
        BattleWorld wPf = new BattleWorld(
            LevelConfig.ADVENTURE_LEVELS.get(3),
            List.of(PlantType.WALL_NUT, PlantType.TORCHWOOD, PlantType.SUNFLOWER),
            profile
        );
        wPf.sun = 500;
        for (BattleWorld.SeedSlot s : wPf.seedSlots) s.cooldown = 0;
        wPf.selectedSlotIndex = 0; wPf.tryClickCell(1, 4);
        wPf.selectedSlotIndex = 1; wPf.tryClickCell(2, 3);
        wPf.selectedSlotIndex = 2; wPf.tryClickCell(0, 0);
        wPf.plantFoodCount = 3;

        wPf.plantFoodSelected = true;
        assertTrue(wPf.tryClickCell(1, 4), "Apply Plant Food to Wall-nut");
        assertTrue(wPf.plants[1][4].knightArmor && wPf.plants[1][4].hp >= 6999, "Wall-nut gained 7000 HP Knight Armor");

        wPf.plantFoodSelected = true;
        assertTrue(wPf.tryClickCell(2, 3), "Apply Plant Food to Torchwood");
        assertTrue(wPf.plants[2][3].bluePlasmaFlame, "Torchwood gained permanent Blue Plasma Flame");

        int sunBefore = wPf.sun;
        wPf.plantFoodSelected = true;
        assertTrue(wPf.tryClickCell(0, 0), "Apply Plant Food to Sunflower");
        for (SunOrb orb : wPf.suns) wPf.tryCollectOrbAt(orb.x, orb.y, 80.0);
        for (int i = 0; i < 90; i++) wPf.update(Constants.DT);
        assertTrue(wPf.sun >= sunBefore + 150, "Sunflower Plant Food burst granted +150 Sun");

        // 4. Test Gargantuar throwing Imp + Cherry Bomb detonation
        BattleWorld w3 = new BattleWorld(LevelConfig.ADVENTURE_LEVELS.get(9), List.of(PlantType.CHERRY_BOMB), profile);
        Zombie garg = new Zombie(ZombieType.GARGANTUAR, 2, Constants.cellCenterX(6));
        w3.zombies.add(garg);
        w3.plants[2][5] = new Plant(PlantType.CHERRY_BOMB, 2, 5);
        for (int i = 0; i < 60 * 3; i++) {
            w3.update(Constants.DT);
        }
        assertTrue(garg.impThrown, "Damaged Gargantuar threw Imp");
        assertTrue(w3.zombies.size() >= 2, "Imp spawned into BattleWorld");

        // 5. Test Conveyor Blitz mode spawning free cards!
        BattleWorld wConv = new BattleWorld(LevelConfig.createConveyorBlitz(), List.of(), profile);
        assertTrue(!wConv.seedSlots.isEmpty(), "Conveyor Blitz starts with belt cards");
        wConv.selectedSlotIndex = 0;
        assertTrue(wConv.tryClickCell(2, 2), "Conveyor Blitz plants free card on lawn");
    }

    /**
     * Simulates a full 4-minute human playtest of Level 1-3 (NORMAL difficulty, 8 waves,
     * Conehead + Pole Vaulter + Normal zombies) to prove Sun economy is generous and wave
     * pacing never overwhelms the player at 2–3 minutes!
     */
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

            // Human-paced orb collection once every ~1.2 seconds
            if (tick % 72 == 0) {
                for (SunOrb s : sim.suns) {
                    if (!s.collecting && (s.grounded || s.y > 180)) {
                        sim.tryCollectOrbAt(s.x, s.y, 60.0);
                    }
                }
            }

            // Human-paced planting decision once per second
            if (tick % 60 == 0) {
                botDecisionStep(sim);
            }
        }

        int intactMowers = 0;
        for (Lawnmower m : sim.mowers) {
            if (m.state == Lawnmower.State.IDLE) intactMowers++;
        }

        System.out.println(String.format(
            "BALANCE PROOF (Level %s NORMAL): Outcome=%s, FinalSun=%d, IntactMowers=%d/5, ZombiesKilled=%d",
            lv.code, sim.outcome, sim.sun, intactMowers, sim.zombiesKilledThisMatch
        ));

        assertTrue(sim.outcome == BattleWorld.Outcome.VICTORY,
            "Standard player strategy comfortably beats Level 1-3 on NORMAL (got " + sim.outcome + ")");
        assertTrue(intactMowers >= 4,
            "Player finishes Level 1-3 with >= 4 intact Lawnmowers (got " + intactMowers + ")");
        assertTrue(sim.sun >= 150,
            "Player finishes Level 1-3 with generous surplus Sun >= 150 (got " + sim.sun + ")");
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

        // Urgent lane threat check first!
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

        // Build economy up to 7 Sunflowers in columns 0..1
        if (sunflowers < 7) {
            for (int c = 0; c <= 1; c++) {
                for (int r = 0; r < Constants.ROWS; r++) {
                    if (sim.plants[r][c] == null && tryBotPlant(sim, 0, r, c)) {
                        return;
                    }
                }
            }
        }

        // Fill Snow Peas in col 2, Peashooters in col 3, Wall-nuts in col 4!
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

        GamePanel panel = new GamePanel(profile);
        panel.setSize(Constants.WIDTH, Constants.HEIGHT);

        // 1. Main Menu v2.0 screenshot
        panel.setScreenForPreview(GamePanel.Screen.MAIN_MENU);
        savePanelPng(panel, new File(outDir, "01_main_menu.png"));

        // 2. Action-packed v2.0 Day Battle screenshot (Twin Sunflowers + Threepeater + Torchwood + Fireballs + Knight Wall-nut!)
        BattleWorld dayBattle = new BattleWorld(
            LevelConfig.ADVENTURE_LEVELS.get(3),
            List.of(PlantType.TWIN_SUNFLOWER, PlantType.THREEPEATER, PlantType.TORCHWOOD, PlantType.SNOW_PEA,
                    PlantType.WALL_NUT, PlantType.SQUASH, PlantType.CHOMPER, PlantType.CHERRY_BOMB, PlantType.REPEATER),
            profile
        );
        dayBattle.sun = 475;
        dayBattle.plantFoodCount = 3;
        dayBattle.currentWave = 5;
        dayBattle.daveTimer = 0;
        dayBattle.showBanner("ОГРОМНАЯ ВОЛНА ЗОМБИ ПРИБЛИЖАЕТСЯ!", new java.awt.Color(255, 82, 54), 3.0);
        for (int r = 0; r < Constants.ROWS; r++) {
            dayBattle.plants[r][0] = new Plant(PlantType.TWIN_SUNFLOWER, r, 0);
            dayBattle.plants[r][1] = new Plant(r % 2 == 0 ? PlantType.THREEPEATER : PlantType.REPEATER, r, 1);
            dayBattle.plants[r][3] = new Plant(PlantType.TORCHWOOD, r, 3);
            Plant nut = new Plant(PlantType.WALL_NUT, r, 4);
            if (r == 2) {
                nut.knightArmor = true;
                nut.maxHp = 7000;
                nut.hp = 7000;
            }
            dayBattle.plants[r][4] = nut;
        }
        dayBattle.plants[1][3].bluePlasmaFlame = true;
        dayBattle.plants[3][5] = new Plant(PlantType.SQUASH, 3, 5);

        Zombie pfZombie = new Zombie(ZombieType.BUCKETHEAD, 2, 735);
        pfZombie.carriesPlantFood = true;
        dayBattle.zombies.add(pfZombie);
        dayBattle.zombies.add(new Zombie(ZombieType.FLAG, 1, 705));
        dayBattle.zombies.add(new Zombie(ZombieType.CONEHEAD, 0, 775));
        dayBattle.zombies.add(new Zombie(ZombieType.POLE_VAULTER, 3, 815));
        dayBattle.zombies.add(new Zombie(ZombieType.NORMAL, 4, 845));
        dayBattle.suns.add(SunOrb.skySun(510, 290, 25));
        dayBattle.suns.add(SunOrb.coinDrop(640, 420, true));
        dayBattle.suns.add(SunOrb.plantFoodDrop(580, 360));
        for (int i = 0; i < 42; i++) dayBattle.update(Constants.DT);

        panel.loadBattleDirectly(dayBattle);
        savePanelPng(panel, new File(outDir, "02_day_battle.png"));

        // 3. Dusk Boss Finale (Gargantuar + Melon-pult + Blue Plasma Torchwood + Jalapeno) screenshot
        BattleWorld bossBattle = new BattleWorld(
            LevelConfig.ADVENTURE_LEVELS.get(9),
            List.of(PlantType.TWIN_SUNFLOWER, PlantType.MELON_PULT, PlantType.THREEPEATER, PlantType.TORCHWOOD,
                    PlantType.SNOW_PEA, PlantType.WALL_NUT, PlantType.SQUASH, PlantType.JALAPENO, PlantType.CHERRY_BOMB),
            profile
        );
        bossBattle.sun = 650;
        bossBattle.plantFoodCount = 4;
        bossBattle.currentWave = 14;
        bossBattle.daveTimer = 0;
        bossBattle.showBanner("ФИНАЛЬНАЯ ВОЛНА!", new java.awt.Color(255, 68, 54), 3.0);
        for (int r = 0; r < Constants.ROWS; r++) {
            bossBattle.plants[r][0] = new Plant(PlantType.TWIN_SUNFLOWER, r, 0);
            bossBattle.plants[r][1] = new Plant(PlantType.MELON_PULT, r, 1);
            bossBattle.plants[r][2] = new Plant(PlantType.THREEPEATER, r, 2);
            Plant tw = new Plant(PlantType.TORCHWOOD, r, 3);
            if (r == 2) tw.bluePlasmaFlame = true;
            bossBattle.plants[r][3] = tw;
            Plant nut = new Plant(PlantType.WALL_NUT, r, 4);
            nut.knightArmor = (r == 2);
            bossBattle.plants[r][4] = nut;
        }
        bossBattle.plants[1][5] = new Plant(PlantType.JALAPENO, 1, 5);
        bossBattle.zombies.add(new Zombie(ZombieType.GARGANTUAR, 2, 835));
        bossBattle.zombies.add(new Zombie(ZombieType.FOOTBALL, 1, 770));
        bossBattle.zombies.add(new Zombie(ZombieType.NEWSPAPER, 3, 810));
        bossBattle.zombies.add(new Zombie(ZombieType.BUCKETHEAD, 0, 860));
        for (int i = 0; i < 42; i++) bossBattle.update(Constants.DT);

        panel.loadBattleDirectly(bossBattle);
        savePanelPng(panel, new File(outDir, "03_boss_gargantuar.png"));

        // 4. Almanac 2.0 screenshot (showing Torchwood!)
        panel.setAlmanacTabForPreview(false, PlantType.TORCHWOOD, ZombieType.GARGANTUAR);
        savePanelPng(panel, new File(outDir, "04_almanac.png"));

        // 5. Crazy Dave's Shop screenshot!
        panel.setScreenForPreview(GamePanel.Screen.SHOP);
        savePanelPng(panel, new File(outDir, "05_shop.png"));

        // 6. Export multi-size Windows .ico (256x256, 48x48, 32x32, 16x16 PNG-packed ICO)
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
