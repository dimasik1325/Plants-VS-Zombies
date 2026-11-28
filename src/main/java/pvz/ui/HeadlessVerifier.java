package pvz.ui;

import pvz.core.Constants;
import pvz.core.GameProfile;
import pvz.core.SoundEngine;
import pvz.model.BattleWorld;
import pvz.model.LevelConfig;
import pvz.model.Plant;
import pvz.model.PlantType;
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
        exportScreenshotsAndIcon(outDir);
        System.out.println("SELF-TEST PASSED: All mechanics verified & screenshots exported to " + outDir.getAbsolutePath());
    }

    private static void runSimulationAssertions() {
        GameProfile profile = new GameProfile();
        profile.setSoundEnabled(false);
        profile.setMusicEnabled(false);

        // 1. Test Peashooter + Snow Pea + Sunflower + Zombie kill
        BattleWorld w = new BattleWorld(
            LevelConfig.ADVENTURE_LEVELS.get(2),
            List.of(PlantType.SUNFLOWER, PlantType.PEASHOOTER, PlantType.SNOW_PEA,
                    PlantType.WALL_NUT, PlantType.CHERRY_BOMB, PlantType.CHOMPER),
            profile
        );
        w.sun = 1000;
        for (BattleWorld.SeedSlot s : w.seedSlots) s.cooldown = 0;

        // Place Sunflower at (0,0), Snow Pea at (1,0), Peashooter at (1,1), Chomper at (2,2)
        w.selectedSlotIndex = 0; assertTrue(w.tryClickCell(0, 0), "Plant Sunflower");
        w.selectedSlotIndex = 2; assertTrue(w.tryClickCell(1, 0), "Plant Snow Pea");
        w.selectedSlotIndex = 1; assertTrue(w.tryClickCell(1, 1), "Plant Peashooter");
        w.selectedSlotIndex = 5; assertTrue(w.tryClickCell(2, 2), "Plant Chomper");

        Zombie row1Z = new Zombie(ZombieType.NORMAL, 1, Constants.cellCenterX(6));
        Zombie row2Z = new Zombie(ZombieType.BUCKETHEAD, 2, Constants.cellCenterX(3));
        w.zombies.add(row1Z);
        w.zombies.add(row2Z);

        for (int i = 0; i < 60 * 12; i++) {
            w.update(Constants.DT);
        }
        assertTrue(row1Z.chillTimer > 0 || row1Z.dead, "Snow Pea chilled/killed zombie in row 1");
        assertTrue(row2Z.dead, "Chomper devoured Buckethead zombie whole in row 2");
        assertTrue(w.plants[2][2].chewTimer > 0, "Chomper entered chewing state");
        assertTrue(!w.suns.isEmpty(), "Sun orbs spawned");

        // 2. Test Pole Vaulter jumping over Wall-nut
        BattleWorld w2 = new BattleWorld(LevelConfig.ADVENTURE_LEVELS.get(2), List.of(PlantType.WALL_NUT), profile);
        w2.plants[0][4] = new Plant(PlantType.WALL_NUT, 0, 4);
        Zombie vaulter = new Zombie(ZombieType.POLE_VAULTER, 0, Constants.cellCenterX(5));
        w2.zombies.add(vaulter);
        for (int i = 0; i < 60 * 5; i++) {
            w2.update(Constants.DT);
        }
        assertTrue(!vaulter.hasPole && vaulter.x < w2.plants[0][4].x, "Pole Vaulter vaulted past Wall-nut");

        // 3. Test Gargantuar throwing Imp below 55% HP & Cherry Bomb detonation
        BattleWorld w3 = new BattleWorld(LevelConfig.ADVENTURE_LEVELS.get(7), List.of(PlantType.CHERRY_BOMB), profile);
        Zombie garg = new Zombie(ZombieType.GARGANTUAR, 2, Constants.cellCenterX(6));
        w3.zombies.add(garg);
        w3.plants[2][5] = new Plant(PlantType.CHERRY_BOMB, 2, 5);
        for (int i = 0; i < 60 * 3; i++) {
            w3.update(Constants.DT);
        }
        assertTrue(garg.impThrown, "Damaged Gargantuar threw Imp");
        assertTrue(w3.zombies.size() >= 2, "Imp spawned into BattleWorld");

        // 4. Test Lawnmower saving a breached lane
        BattleWorld w4 = new BattleWorld(LevelConfig.ADVENTURE_LEVELS.get(0), List.of(PlantType.PEASHOOTER), profile);
        Zombie runner = new Zombie(ZombieType.FLAG, 3, Constants.MOWER_X + 35);
        w4.zombies.add(runner);
        for (int i = 0; i < 60 * 4; i++) {
            w4.update(Constants.DT);
        }
        assertTrue(runner.dead && w4.outcome == BattleWorld.Outcome.PLAYING, "Lawnmower saved lane 3");
    }

    private static void exportScreenshotsAndIcon(File outDir) throws Exception {
        GameProfile profile = new GameProfile();
        profile.unlockAllLevels();
        profile.setSoundEnabled(true);
        profile.setMusicEnabled(true);

        GamePanel panel = new GamePanel(profile);
        panel.setSize(Constants.WIDTH, Constants.HEIGHT);

        // 1. Main Menu screenshot
        panel.setScreenForPreview(GamePanel.Screen.MAIN_MENU);
        savePanelPng(panel, new File(outDir, "01_main_menu.png"));

        // 2. Action-packed Day Battle screenshot
        BattleWorld dayBattle = new BattleWorld(
            LevelConfig.ADVENTURE_LEVELS.get(3),
            List.of(PlantType.SUNFLOWER, PlantType.PEASHOOTER, PlantType.SNOW_PEA, PlantType.REPEATER,
                    PlantType.WALL_NUT, PlantType.POTATO_MINE, PlantType.CHOMPER, PlantType.CHERRY_BOMB),
            profile
        );
        dayBattle.sun = 275;
        dayBattle.currentWave = 6;
        dayBattle.daveTimer = 0;
        dayBattle.showBanner("ОГРОМНАЯ ВОЛНА ЗОМБИ ПРИБЛИЖАЕТСЯ!", new java.awt.Color(255, 82, 54), 3.0);
        for (int r = 0; r < Constants.ROWS; r++) {
            dayBattle.plants[r][0] = new Plant(PlantType.SUNFLOWER, r, 0);
            dayBattle.plants[r][1] = new Plant(r % 2 == 0 ? PlantType.SNOW_PEA : PlantType.REPEATER, r, 1);
            dayBattle.plants[r][2] = new Plant(PlantType.PEASHOOTER, r, 2);
            if (r != 2) dayBattle.plants[r][4] = new Plant(PlantType.WALL_NUT, r, 4);
        }
        dayBattle.plants[2][3] = new Plant(PlantType.CHOMPER, 2, 3);
        Plant mine = new Plant(PlantType.POTATO_MINE, 4, 5);
        mine.armed = true;
        dayBattle.plants[4][5] = mine;

        dayBattle.zombies.add(new Zombie(ZombieType.FLAG, 2, 710));
        dayBattle.zombies.add(new Zombie(ZombieType.CONEHEAD, 0, 775));
        dayBattle.zombies.add(new Zombie(ZombieType.BUCKETHEAD, 1, 740));
        dayBattle.zombies.add(new Zombie(ZombieType.POLE_VAULTER, 3, 820));
        dayBattle.zombies.add(new Zombie(ZombieType.NORMAL, 4, 845));
        dayBattle.suns.add(SunOrb.skySun(520, 310));
        for (int i = 0; i < 38; i++) dayBattle.update(Constants.DT);

        panel.loadBattleDirectly(dayBattle);
        savePanelPng(panel, new File(outDir, "02_day_battle.png"));

        // 3. Dusk Boss Finale (Gargantuar + Melon-pult + Jalapeno) screenshot
        BattleWorld bossBattle = new BattleWorld(
            LevelConfig.ADVENTURE_LEVELS.get(7),
            List.of(PlantType.SUNFLOWER, PlantType.MELON_PULT, PlantType.SNOW_PEA, PlantType.REPEATER,
                    PlantType.WALL_NUT, PlantType.CHOMPER, PlantType.JALAPENO, PlantType.CHERRY_BOMB),
            profile
        );
        bossBattle.sun = 425;
        bossBattle.currentWave = 16;
        bossBattle.daveTimer = 0;
        bossBattle.showBanner("ФИНАЛЬНАЯ ВОЛНА!", new java.awt.Color(255, 68, 54), 3.0);
        for (int r = 0; r < Constants.ROWS; r++) {
            bossBattle.plants[r][0] = new Plant(PlantType.SUNFLOWER, r, 0);
            bossBattle.plants[r][1] = new Plant(PlantType.MELON_PULT, r, 1);
            bossBattle.plants[r][2] = new Plant(PlantType.SNOW_PEA, r, 2);
            bossBattle.plants[r][4] = new Plant(PlantType.WALL_NUT, r, 4);
        }
        bossBattle.plants[1][5] = new Plant(PlantType.JALAPENO, 1, 5);
        bossBattle.zombies.add(new Zombie(ZombieType.GARGANTUAR, 2, 835));
        bossBattle.zombies.add(new Zombie(ZombieType.FOOTBALL, 1, 770));
        bossBattle.zombies.add(new Zombie(ZombieType.NEWSPAPER, 3, 810));
        bossBattle.zombies.add(new Zombie(ZombieType.BUCKETHEAD, 0, 860));
        for (int i = 0; i < 42; i++) bossBattle.update(Constants.DT);

        panel.loadBattleDirectly(bossBattle);
        savePanelPng(panel, new File(outDir, "03_boss_gargantuar.png"));

        // 4. Almanac screenshot
        panel.setAlmanacTabForPreview(false, PlantType.MELON_PULT, ZombieType.GARGANTUAR);
        savePanelPng(panel, new File(outDir, "04_almanac.png"));

        // 5. Export multi-size Windows .ico (256x256, 48x48, 32x32, 16x16 PNG-packed ICO)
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
            // ICONDIR header (little-endian)
            writeLeShort(dos, 0);            // reserved
            writeLeShort(dos, 1);            // type = 1 (ICO)
            writeLeShort(dos, sizes.length); // count

            int offset = 6 + sizes.length * 16;
            for (int i = 0; i < sizes.length; i++) {
                int s = sizes[i];
                dos.writeByte(s == 256 ? 0 : s); // width (0 means 256)
                dos.writeByte(s == 256 ? 0 : s); // height
                dos.writeByte(0);                // color palette
                dos.writeByte(0);                // reserved
                writeLeShort(dos, 1);            // color planes
                writeLeShort(dos, 32);           // bits per pixel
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
