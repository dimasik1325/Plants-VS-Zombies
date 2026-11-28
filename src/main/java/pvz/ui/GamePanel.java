package pvz.ui;

import pvz.core.Constants;
import pvz.core.GameProfile;
import pvz.core.SoundEngine;
import pvz.model.BattleWorld;
import pvz.model.LevelConfig;
import pvz.model.Particle;
import pvz.model.PlantType;
import pvz.model.Projectile;
import pvz.model.SunOrb;
import pvz.model.Zombie;
import pvz.model.ZombieType;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class GamePanel extends JPanel {
    private static final long serialVersionUID = 1L;

    public enum Screen {
        MAIN_MENU,
        LEVEL_SELECT,
        SEED_CHOOSER,
        BATTLE,
        ALMANAC
    }

    private static class UiButton {
        final String id;
        final Rectangle rect;
        final String label;
        final String subLabel;
        final Color baseColor;

        UiButton(String id, int x, int y, int w, int h, String label, String subLabel, Color baseColor) {
            this.id = id;
            this.rect = new Rectangle(x, y, w, h);
            this.label = label;
            this.subLabel = subLabel;
            this.baseColor = baseColor;
        }
    }

    private final GameProfile profile;
    private Screen screen = Screen.MAIN_MENU;

    private BattleWorld world;
    private LevelConfig pendingLevel;
    private final List<PlantType> chosenSeeds = new ArrayList<>();

    // Almanac state
    private boolean almanacShowZombies = false;
    private PlantType selectedAlmanacPlant = PlantType.PEASHOOTER;
    private ZombieType selectedAlmanacZombie = ZombieType.NORMAL;

    // Battle UI state
    private boolean paused = false;
    private boolean fastForward = false;

    // Mouse in logical 1180x740 coordinates
    private double mouseX = -100;
    private double mouseY = -100;
    private double uiAnimTime = 0.0;

    private final List<UiButton> activeButtons = new ArrayList<>();
    private final Timer gameTimer;

    public GamePanel(GameProfile profile) {
        this.profile = profile;
        setPreferredSize(new Dimension(Constants.WIDTH, Constants.HEIGHT));
        setBackground(new Color(18, 22, 18));
        setFocusable(true);

        SoundEngine.setSfxEnabled(profile.isSoundEnabled());
        SoundEngine.setMusicEnabled(profile.isMusicEnabled());

        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                updateLogicalMouse(e.getX(), e.getY());
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                updateLogicalMouse(e.getX(), e.getY());
                if (screen == Screen.BATTLE && world != null && !paused) {
                    world.tryCollectSunAt(mouseX, mouseY);
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                updateLogicalMouse(e.getX(), e.getY());
                handleMousePress(e);
            }
        };
        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                handleKeyPress(e);
            }
        });

        rebuildButtons();

        gameTimer = new Timer(1000 / Constants.FPS, e -> tick());
    }

    public void startLoop() {
        gameTimer.start();
        SoundEngine.startMusicIfEnabled();
    }

    public void stopLoop() {
        gameTimer.stop();
    }

    // Hooks for automated verification & screenshot generation
    public void setScreenForPreview(Screen screen) {
        this.screen = screen;
        rebuildButtons();
    }

    public void setAlmanacTabForPreview(boolean zombiesTab, PlantType pt, ZombieType zt) {
        this.screen = Screen.ALMANAC;
        this.almanacShowZombies = zombiesTab;
        if (pt != null) this.selectedAlmanacPlant = pt;
        if (zt != null) this.selectedAlmanacZombie = zt;
        rebuildButtons();
    }

    public void loadBattleDirectly(BattleWorld customWorld) {
        this.world = customWorld;
        this.paused = false;
        this.screen = Screen.BATTLE;
        rebuildButtons();
    }

    public BattleWorld getWorld() {
        return world;
    }

    private void tick() {
        uiAnimTime += Constants.DT;
        if (screen == Screen.BATTLE && world != null && !paused) {
            int steps = fastForward ? 2 : 1;
            for (int i = 0; i < steps; i++) {
                world.update(Constants.DT);
            }
        }
        repaint();
    }

    private double computeScale() {
        int w = Math.max(1, getWidth());
        int h = Math.max(1, getHeight());
        return Math.min((double) w / Constants.WIDTH, (double) h / Constants.HEIGHT);
    }

    private void updateLogicalMouse(int rawX, int rawY) {
        double scale = computeScale();
        double ox = (getWidth() - Constants.WIDTH * scale) * 0.5;
        double oy = (getHeight() - Constants.HEIGHT * scale) * 0.5;
        mouseX = (rawX - ox) / scale;
        mouseY = (rawY - oy) / scale;
    }

    private void rebuildButtons() {
        activeButtons.clear();
        switch (screen) {
            case MAIN_MENU -> {
                int bx = 650;
                activeButtons.add(new UiButton("menu_adventure", bx, 195, 455, 82,
                    "ПРИКЛЮЧЕНИЕ (КАМПАНИЯ)",
                    "Открыто уровней: " + profile.getUnlockedAdventureLevel() + " из 8",
                    new Color(66, 158, 48)));
                activeButtons.add(new UiButton("menu_endless", bx, 292, 455, 76,
                    "БЕСКОНЕЧНОЕ ВЫЖИВАНИЕ",
                    "Рекорд волн: " + profile.getBestEndlessWave(),
                    new Color(186, 102, 34)));
                activeButtons.add(new UiButton("menu_bowling", bx, 383, 455, 76,
                    "МИНИ-ИГРА: БОУЛИНГ ОРЕХАМИ",
                    "Сбивай толпы зомби рикошетами и взрывами!",
                    new Color(168, 56, 52)));
                activeButtons.add(new UiButton("menu_almanac", bx, 474, 455, 72,
                    "АЛЬМАНАХ ПРИГОРОДА",
                    "Энциклопедия: 12 растений и 9 видов зомби",
                    new Color(108, 76, 148)));

                activeButtons.add(new UiButton("toggle_sfx", 34, 668, 150, 44,
                    profile.isSoundEnabled() ? "Звук: ВКЛ" : "Звук: ВЫКЛ", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("toggle_music", 196, 668, 165, 44,
                    profile.isMusicEnabled() ? "Музыка: ВКЛ" : "Музыка: ВЫКЛ", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("toggle_autosun", 373, 668, 210, 44,
                    profile.isAutoCollectSun() ? "Авто-солнце: ВКЛ" : "Авто-солнце: ВЫКЛ", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("menu_exit", 1020, 668, 128, 44,
                    "Выход", null, new Color(138, 44, 42)));
            }

            case LEVEL_SELECT -> {
                activeButtons.add(new UiButton("back_menu", 32, 26, 165, 48,
                    "← В меню", null, Constants.WOOD_MID));
                if (profile.getUnlockedAdventureLevel() < 8) {
                    activeButtons.add(new UiButton("unlock_all", 928, 26, 220, 48,
                        "Открыть все уровни", null, new Color(168, 112, 36)));
                }
                for (int i = 0; i < LevelConfig.ADVENTURE_LEVELS.size(); i++) {
                    LevelConfig lv = LevelConfig.ADVENTURE_LEVELS.get(i);
                    int col = i % 4;
                    int row = i / 4;
                    int cx = 52 + col * 274;
                    int cy = 128 + row * 255;
                    boolean unlocked = lv.id <= profile.getUnlockedAdventureLevel();
                    Color colBg = switch (lv.theme) {
                        case DAY -> new Color(68, 148, 52);
                        case NIGHT -> new Color(56, 62, 118);
                        case DUSK -> new Color(164, 82, 54);
                    };
                    if (!unlocked) colBg = new Color(78, 78, 84);
                    activeButtons.add(new UiButton("level_" + lv.id, cx, cy, 254, 224,
                        "Уровень " + lv.code, lv.titleRu, colBg));
                }
            }

            case SEED_CHOOSER -> {
                activeButtons.add(new UiButton("back_menu", 26, 668, 160, 48,
                    "← Назад", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("auto_deck", 202, 668, 220, 48,
                    "Рекомендуемый набор", null, new Color(86, 118, 168)));
                activeButtons.add(new UiButton("start_battle", 442, 660, 290, 58,
                    "В БОЙ! (САЖАТЬ!)", null, new Color(64, 172, 48)));
            }

            case ALMANAC -> {
                activeButtons.add(new UiButton("back_menu", 30, 24, 160, 46,
                    "← В меню", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("alm_plants", 220, 24, 210, 46,
                    "Растения (12)", null,
                    !almanacShowZombies ? new Color(64, 158, 48) : Constants.WOOD_MID));
                activeButtons.add(new UiButton("alm_zombies", 444, 24, 210, 46,
                    "Зомби (9)", null,
                    almanacShowZombies ? new Color(138, 64, 156) : Constants.WOOD_MID));
            }

            case BATTLE -> {
                activeButtons.add(new UiButton("hud_speed", 826, 16, 72, 38,
                    fastForward ? "2x >>" : "1x >", null,
                    fastForward ? new Color(208, 124, 28) : Constants.WOOD_MID));
                activeButtons.add(new UiButton("hud_autosun", 904, 16, 132, 38,
                    profile.isAutoCollectSun() ? "Автосбор: ВКЛ" : "Автосбор: ВЫКЛ", null,
                    profile.isAutoCollectSun() ? new Color(72, 154, 54) : Constants.WOOD_MID));
                activeButtons.add(new UiButton("hud_pause", 1042, 16, 118, 38,
                    paused ? "Продолжить" : "Пауза [P]", null, Constants.WOOD_MID));

                activeButtons.add(new UiButton("hud_sfx", 826, 60, 108, 36,
                    profile.isSoundEnabled() ? "Звук: ВКЛ" : "Звук: ВЫКЛ", null, Constants.WOOD_DARK));
                activeButtons.add(new UiButton("hud_music", 940, 60, 118, 36,
                    profile.isMusicEnabled() ? "Муз.: ВКЛ" : "Муз.: ВЫКЛ", null, Constants.WOOD_DARK));
                activeButtons.add(new UiButton("hud_menu", 1064, 60, 96, 36,
                    "Меню", null, new Color(132, 48, 44)));
            }
        }
    }

    private void prepareLevelLaunch(LevelConfig level) {
        this.pendingLevel = level;
        this.paused = false;
        if (level.mode == LevelConfig.Mode.BOWLING) {
            this.world = new BattleWorld(level, List.of(), profile);
            this.screen = Screen.BATTLE;
            rebuildButtons();
            return;
        }

        int unlockedStage = (level.mode == LevelConfig.Mode.ENDLESS)
            ? 8 : Math.max(level.id, profile.getUnlockedAdventureLevel());
        List<PlantType> unlockedPlants = PlantType.unlockedUpTo(unlockedStage);

        if (unlockedPlants.size() <= Constants.MAX_SEED_SLOTS && level.mode == LevelConfig.Mode.ADVENTURE && level.id <= 3) {
            // Start right away with all available plants on early levels!
            this.world = new BattleWorld(level, unlockedPlants, profile);
            this.screen = Screen.BATTLE;
            rebuildButtons();
        } else {
            chosenSeeds.clear();
            fillRecommendedDeck(level, unlockedPlants);
            this.screen = Screen.SEED_CHOOSER;
            rebuildButtons();
        }
    }

    private void fillRecommendedDeck(LevelConfig level, List<PlantType> pool) {
        chosenSeeds.clear();
        List<PlantType> priority = (level.theme == LevelConfig.Theme.NIGHT)
            ? List.of(PlantType.SUN_SHROOM, PlantType.PUFF_SHROOM, PlantType.PEASHOOTER,
                      PlantType.SNOW_PEA, PlantType.WALL_NUT, PlantType.CHOMPER,
                      PlantType.JALAPENO, PlantType.CHERRY_BOMB, PlantType.MELON_PULT)
            : List.of(PlantType.SUNFLOWER, PlantType.PEASHOOTER, PlantType.SNOW_PEA,
                      PlantType.WALL_NUT, PlantType.POTATO_MINE, PlantType.REPEATER,
                      PlantType.MELON_PULT, PlantType.CHERRY_BOMB, PlantType.JALAPENO);
        for (PlantType pt : priority) {
            if (pool.contains(pt) && chosenSeeds.size() < Constants.MAX_SEED_SLOTS) {
                chosenSeeds.add(pt);
            }
        }
        for (PlantType pt : pool) {
            if (!chosenSeeds.contains(pt) && chosenSeeds.size() < Constants.MAX_SEED_SLOTS) {
                chosenSeeds.add(pt);
            }
        }
    }

    private void handleKeyPress(KeyEvent e) {
        if (screen != Screen.BATTLE || world == null) {
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE && screen != Screen.MAIN_MENU) {
                screen = Screen.MAIN_MENU;
                rebuildButtons();
            }
            return;
        }

        int code = e.getKeyCode();
        if (code == KeyEvent.VK_SPACE || code == KeyEvent.VK_P) {
            if (world.outcome == BattleWorld.Outcome.PLAYING) {
                paused = !paused;
                rebuildButtons();
            }
        } else if (code == KeyEvent.VK_F) {
            fastForward = !fastForward;
            rebuildButtons();
        } else if (code == KeyEvent.VK_S || code == KeyEvent.VK_BACK_QUOTE) {
            if (world.level.mode != LevelConfig.Mode.BOWLING) {
                world.shovelSelected = !world.shovelSelected;
                world.selectedSlotIndex = -1;
                SoundEngine.play(SoundEngine.Sfx.CLICK);
            }
        } else if (code == KeyEvent.VK_ESCAPE) {
            if (world.selectedSlotIndex != -1 || world.shovelSelected) {
                world.selectedSlotIndex = -1;
                world.shovelSelected = false;
            } else {
                paused = !paused;
                rebuildButtons();
            }
        } else if (code >= KeyEvent.VK_1 && code <= KeyEvent.VK_8) {
            int idx = code - KeyEvent.VK_1;
            selectSeedSlot(idx);
        }
    }

    private void selectSeedSlot(int idx) {
        if (world == null || idx < 0 || idx >= world.seedSlots.size()) return;
        BattleWorld.SeedSlot slot = world.seedSlots.get(idx);
        if (world.level.mode == LevelConfig.Mode.BOWLING || slot.isReady(world.sun)) {
            world.selectedSlotIndex = (world.selectedSlotIndex == idx) ? -1 : idx;
            world.shovelSelected = false;
            SoundEngine.play(SoundEngine.Sfx.CLICK);
        }
    }

    private void handleMousePress(MouseEvent e) {
        // Right click cancels selection & collects sun
        if (SwingUtilities.isRightMouseButton(e)) {
            if (screen == Screen.BATTLE && world != null) {
                world.selectedSlotIndex = -1;
                world.shovelSelected = false;
                world.tryCollectSunAt(mouseX, mouseY);
            }
            return;
        }

        // Check active UI buttons first
        for (UiButton btn : new ArrayList<>(activeButtons)) {
            if (btn.rect.contains(mouseX, mouseY)) {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                onButtonClicked(btn.id);
                return;
            }
        }

        if (screen == Screen.SEED_CHOOSER) {
            handleSeedChooserClick();
            return;
        }

        if (screen == Screen.ALMANAC) {
            handleAlmanacClick();
            return;
        }

        if (screen == Screen.BATTLE && world != null) {
            handleBattleClick();
        }
    }

    private void onButtonClicked(String id) {
        switch (id) {
            case "menu_adventure" -> {
                screen = Screen.LEVEL_SELECT;
                rebuildButtons();
            }
            case "menu_endless" -> prepareLevelLaunch(LevelConfig.createEndless());
            case "menu_bowling" -> prepareLevelLaunch(LevelConfig.createBowling());
            case "menu_almanac" -> {
                screen = Screen.ALMANAC;
                rebuildButtons();
            }
            case "menu_exit" -> System.exit(0);
            case "back_menu", "hud_menu" -> {
                paused = false;
                screen = Screen.MAIN_MENU;
                rebuildButtons();
            }
            case "unlock_all" -> {
                profile.unlockAllLevels();
                rebuildButtons();
            }
            case "toggle_sfx", "hud_sfx" -> {
                boolean next = !profile.isSoundEnabled();
                profile.setSoundEnabled(next);
                SoundEngine.setSfxEnabled(next);
                rebuildButtons();
            }
            case "toggle_music", "hud_music" -> {
                boolean next = !profile.isMusicEnabled();
                profile.setMusicEnabled(next);
                SoundEngine.setMusicEnabled(next);
                rebuildButtons();
            }
            case "toggle_autosun", "hud_autosun" -> {
                profile.setAutoCollectSun(!profile.isAutoCollectSun());
                rebuildButtons();
            }
            case "hud_speed" -> {
                fastForward = !fastForward;
                rebuildButtons();
            }
            case "hud_pause" -> {
                if (world != null && world.outcome == BattleWorld.Outcome.PLAYING) {
                    paused = !paused;
                    rebuildButtons();
                }
            }
            case "alm_plants" -> {
                almanacShowZombies = false;
                rebuildButtons();
            }
            case "alm_zombies" -> {
                almanacShowZombies = true;
                rebuildButtons();
            }
            case "auto_deck" -> {
                if (pendingLevel != null) {
                    int st = pendingLevel.mode == LevelConfig.Mode.ENDLESS
                        ? 8 : Math.max(pendingLevel.id, profile.getUnlockedAdventureLevel());
                    fillRecommendedDeck(pendingLevel, PlantType.unlockedUpTo(st));
                }
            }
            case "start_battle" -> {
                if (pendingLevel != null && !chosenSeeds.isEmpty()) {
                    world = new BattleWorld(pendingLevel, chosenSeeds, profile);
                    paused = false;
                    screen = Screen.BATTLE;
                    rebuildButtons();
                }
            }
            default -> {
                if (id.startsWith("level_")) {
                    int lvId = Integer.parseInt(id.substring(6));
                    if (lvId <= profile.getUnlockedAdventureLevel()) {
                        prepareLevelLaunch(LevelConfig.ADVENTURE_LEVELS.get(lvId - 1));
                    }
                }
            }
        }
    }

    private void handleSeedChooserClick() {
        // Click top chosen bar to remove a plant
        for (int i = 0; i < chosenSeeds.size(); i++) {
            int sx = 138 + i * 74;
            Rectangle r = new Rectangle(sx, 14, 68, 86);
            if (r.contains(mouseX, mouseY)) {
                chosenSeeds.remove(i);
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                return;
            }
        }

        // Click available plant grid to add/remove
        int unlockedStage = pendingLevel.mode == LevelConfig.Mode.ENDLESS
            ? 8 : Math.max(pendingLevel.id, profile.getUnlockedAdventureLevel());
        List<PlantType> pool = PlantType.unlockedUpTo(unlockedStage);
        for (int i = 0; i < pool.size(); i++) {
            int col = i % 6;
            int row = i / 6;
            Rectangle card = new Rectangle(48 + col * 114, 196 + row * 140, 102, 126);
            if (card.contains(mouseX, mouseY)) {
                PlantType pt = pool.get(i);
                if (chosenSeeds.contains(pt)) {
                    chosenSeeds.remove(pt);
                } else if (chosenSeeds.size() < Constants.MAX_SEED_SLOTS) {
                    chosenSeeds.add(pt);
                }
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                return;
            }
        }
    }

    private void handleAlmanacClick() {
        if (!almanacShowZombies) {
            List<PlantType> list = PlantType.regularPlants();
            for (int i = 0; i < list.size(); i++) {
                int col = i % 4;
                int row = i / 4;
                Rectangle r = new Rectangle(38 + col * 144, 110 + row * 184, 130, 168);
                if (r.contains(mouseX, mouseY)) {
                    selectedAlmanacPlant = list.get(i);
                    SoundEngine.play(SoundEngine.Sfx.CLICK);
                    return;
                }
            }
        } else {
            ZombieType[] zts = ZombieType.values();
            for (int i = 0; i < zts.length; i++) {
                int col = i % 3;
                int row = i / 3;
                Rectangle r = new Rectangle(38 + col * 192, 110 + row * 184, 178, 168);
                if (r.contains(mouseX, mouseY)) {
                    selectedAlmanacZombie = zts[i];
                    SoundEngine.play(SoundEngine.Sfx.CLICK);
                    return;
                }
            }
        }
    }

    private void handleBattleClick() {
        // Handle Victory / Defeat / Pause modal buttons
        if (world.outcome != BattleWorld.Outcome.PLAYING) {
            Rectangle btnPrimary = new Rectangle(Constants.WIDTH / 2 - 220, 492, 210, 56);
            Rectangle btnMenu = new Rectangle(Constants.WIDTH / 2 + 10, 492, 210, 56);
            if (btnPrimary.contains(mouseX, mouseY)) {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                if (world.outcome == BattleWorld.Outcome.VICTORY
                        && world.level.mode == LevelConfig.Mode.ADVENTURE
                        && world.level.id < LevelConfig.ADVENTURE_LEVELS.size()) {
                    prepareLevelLaunch(LevelConfig.ADVENTURE_LEVELS.get(world.level.id));
                } else {
                    prepareLevelLaunch(world.level);
                }
                return;
            }
            if (btnMenu.contains(mouseX, mouseY)) {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                screen = Screen.MAIN_MENU;
                rebuildButtons();
                return;
            }
            return;
        }

        if (paused) {
            Rectangle resumeBtn = new Rectangle(Constants.WIDTH / 2 - 140, 330, 280, 54);
            Rectangle restartBtn = new Rectangle(Constants.WIDTH / 2 - 140, 398, 280, 54);
            Rectangle exitBtn = new Rectangle(Constants.WIDTH / 2 - 140, 466, 280, 54);
            if (resumeBtn.contains(mouseX, mouseY)) {
                paused = false;
                rebuildButtons();
                SoundEngine.play(SoundEngine.Sfx.CLICK);
            } else if (restartBtn.contains(mouseX, mouseY)) {
                paused = false;
                prepareLevelLaunch(world.level);
                SoundEngine.play(SoundEngine.Sfx.CLICK);
            } else if (exitBtn.contains(mouseX, mouseY)) {
                paused = false;
                screen = Screen.MAIN_MENU;
                rebuildButtons();
                SoundEngine.play(SoundEngine.Sfx.CLICK);
            }
            return;
        }

        // Dismiss Crazy Dave tip if clicked
        if (world.daveTimer > 0 && new Rectangle(28, 636, 660, 86).contains(mouseX, mouseY)) {
            world.daveTimer = 0;
            return;
        }

        // Priority 1: Sun orbs!
        if (world.tryCollectSunAt(mouseX, mouseY)) {
            return;
        }

        // Priority 2: Seed packet slots
        for (int i = 0; i < world.seedSlots.size(); i++) {
            BattleWorld.SeedSlot slot = world.seedSlots.get(i);
            int sx = world.level.mode == LevelConfig.Mode.BOWLING ? (int) slot.beltX : (138 + i * 74);
            Rectangle card = new Rectangle(sx, 12, 68, 88);
            if (card.contains(mouseX, mouseY)) {
                selectSeedSlot(i);
                return;
            }
        }

        // Priority 3: Shovel slot
        if (world.level.mode != LevelConfig.Mode.BOWLING) {
            Rectangle shovelRect = new Rectangle(742, 14, 72, 84);
            if (shovelRect.contains(mouseX, mouseY)) {
                world.shovelSelected = !world.shovelSelected;
                world.selectedSlotIndex = -1;
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                return;
            }
        }

        // Priority 4: Lawn grid cell!
        int col = Constants.screenToCol(mouseX);
        int row = Constants.screenToRow(mouseY);
        if (row >= 0 && col >= 0) {
            world.tryClickCell(row, col);
        }
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        SpriteRenderer.enableQuality(g);

        double scale = computeScale();
        double ox = (getWidth() - Constants.WIDTH * scale) * 0.5;
        double oy = (getHeight() - Constants.HEIGHT * scale) * 0.5;
        g.translate(ox, oy);
        g.scale(scale, scale);
        g.clipRect(0, 0, Constants.WIDTH, Constants.HEIGHT);

        switch (screen) {
            case MAIN_MENU -> drawMainMenu(g);
            case LEVEL_SELECT -> drawLevelSelect(g);
            case SEED_CHOOSER -> drawSeedChooser(g);
            case ALMANAC -> drawAlmanac(g);
            case BATTLE -> drawBattle(g);
        }

        g.dispose();
    }

    private void drawMainMenu(Graphics2D g) {
        // Animated sunny lawn diorama in background!
        g.drawImage(SpriteRenderer.getLawnBackground(LevelConfig.Theme.DAY), 0, 0, null);

        // Showcase animated plants on left & shambling zombies on right
        SpriteRenderer.drawPlantIcon(g, PlantType.SUNFLOWER, Constants.cellCenterX(0), Constants.cellCenterY(1), 1.05, uiAnimTime);
        SpriteRenderer.drawPlantIcon(g, PlantType.SUNFLOWER, Constants.cellCenterX(0), Constants.cellCenterY(3), 1.05, uiAnimTime + 1.2);
        SpriteRenderer.drawPlantIcon(g, PlantType.PEASHOOTER, Constants.cellCenterX(1), Constants.cellCenterY(1), 1.08, uiAnimTime + 0.5);
        SpriteRenderer.drawPlantIcon(g, PlantType.SNOW_PEA, Constants.cellCenterX(1), Constants.cellCenterY(2), 1.08, uiAnimTime + 1.8);
        SpriteRenderer.drawPlantIcon(g, PlantType.MELON_PULT, Constants.cellCenterX(1), Constants.cellCenterY(3), 1.08, uiAnimTime + 0.9);
        SpriteRenderer.drawPlantIcon(g, PlantType.WALL_NUT, Constants.cellCenterX(2), Constants.cellCenterY(2), 1.05, uiAnimTime);
        SpriteRenderer.drawPlantIcon(g, PlantType.CHOMPER, Constants.cellCenterX(2), Constants.cellCenterY(4), 1.05, uiAnimTime + 2.1);

        SpriteRenderer.drawZombiePreview(g, ZombieType.FLAG, 540, Constants.cellCenterY(2), 1.05, uiAnimTime);
        SpriteRenderer.drawZombiePreview(g, ZombieType.CONEHEAD, 585, Constants.cellCenterY(1), 1.0, uiAnimTime + 1.1);
        SpriteRenderer.drawZombiePreview(g, ZombieType.BUCKETHEAD, 575, Constants.cellCenterY(3), 1.0, uiAnimTime + 2.3);

        // Soft dark gradient on right side for menu buttons readability
        g.setPaint(new GradientPaint(560, 0, new Color(12, 18, 12, 35), 760, 0, new Color(14, 22, 14, 215)));
        g.fillRect(540, 0, Constants.WIDTH - 540, Constants.HEIGHT);

        // Title Wood Signboard
        drawWoodPanel(g, 28, 24, 598, 138);
        SpriteRenderer.drawSunIcon(g, 86, 92, 34, uiAnimTime * 0.4);
        g.setFont(Constants.fontBold(36));
        drawShadowText(g, "PLANTS vs. ZOMBIES", 138, 76, new Color(124, 238, 72));
        g.setFont(Constants.fontBold(18));
        drawShadowText(g, "РАСТЕНИЯ ПРОТИВ ЗОМБИ  •  JAVA EDITION", 140, 110, new Color(255, 226, 98));
        g.setFont(Constants.fontPlain(14));
        g.setColor(new Color(228, 218, 195));
        g.drawString("Побеждено зомби всего: " + profile.getTotalZombiesKilled(), 140, 139);

        // Golden Sunflower Trophy badge if campaign beaten!
        if (profile.hasGoldenTrophy()) {
            drawWoodPanel(g, 650, 32, 455, 136);
            SpriteRenderer.drawGoldenTrophy(g, 706, 104, 1.35);
            g.setFont(Constants.fontBold(20));
            drawShadowText(g, "ЗОЛОТОЙ ТРОФЕЙ ЗАВОЁВАН!", 756, 84, new Color(255, 226, 74));
            g.setFont(Constants.fontPlain(14));
            g.setColor(Constants.PARCHMENT);
            g.drawString("Вы одолели Гаргантюа и спасли пригород!", 756, 114);
        } else {
            drawWoodPanel(g, 650, 42, 455, 122);
            SpriteRenderer.drawCrazyDave(g, 46, 535,
                "Добро пожаловать! Начни с «Приключения», испытай «Боулинг орехами» или загляни в Альманах!");
            g.setFont(Constants.fontBold(20));
            drawShadowText(g, "ЗАЩИТИ СВОЙ ДОМ И МОЗГИ!", 678, 86, new Color(255, 232, 120));
            g.setFont(Constants.fontPlain(14));
            g.setColor(Constants.PARCHMENT);
            g.drawString("8 уровней кампании • Босс Гаргантюа • Мини-игры", 678, 116);
            g.drawString("Горячие клавиши в бою: [1-8] слоты, [S] лопата, [F] 2x", 678, 140);
        }

        drawButtons(g);
    }

    private void drawLevelSelect(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, new Color(28, 48, 32), 0, Constants.HEIGHT, new Color(16, 24, 18)));
        g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);

        g.setFont(Constants.fontBold(32));
        drawShadowText(g, "ВЫБОР УРОВНЯ КАМПАНИИ", 230, 60, new Color(255, 232, 110));
        g.setFont(Constants.fontPlain(15));
        g.setColor(new Color(210, 226, 205));
        g.drawString("Пройдите все 8 этапов (День, Ночь, Сумерки и Босс Гаргантюа), чтобы завоевать Золотой Подсолнух!", 230, 88);

        for (UiButton btn : activeButtons) {
            if (!btn.id.startsWith("level_")) continue;
            int lvId = Integer.parseInt(btn.id.substring(6));
            LevelConfig lv = LevelConfig.ADVENTURE_LEVELS.get(lvId - 1);
            boolean unlocked = lv.id <= profile.getUnlockedAdventureLevel();
            boolean completed = lv.id < profile.getUnlockedAdventureLevel() || profile.hasGoldenTrophy();
            boolean hover = unlocked && btn.rect.contains(mouseX, mouseY);

            Rectangle r = btn.rect;
            g.setColor(new Color(0, 0, 0, 95));
            g.fillRoundRect(r.x + 4, r.y + 6, r.width, r.height, 20, 20);

            Color bg = hover ? btn.baseColor.brighter() : btn.baseColor;
            g.setColor(bg);
            g.fillRoundRect(r.x, r.y, r.width, r.height, 20, 20);
            g.setColor(unlocked ? new Color(245, 222, 142) : new Color(120, 120, 128));
            g.setStroke(new BasicStroke(hover ? 3.5f : 2.2f));
            g.drawRoundRect(r.x, r.y, r.width, r.height, 20, 20);

            g.setFont(Constants.fontBold(20));
            drawShadowText(g, btn.label + (completed ? "  ✓" : ""), r.x + 16, r.y + 32, Color.WHITE);
            g.setFont(Constants.fontBold(15));
            g.setColor(new Color(255, 238, 158));
            g.drawString(lv.titleRu, r.x + 16, r.y + 56);

            g.setFont(Constants.fontPlain(13));
            g.setColor(new Color(236, 236, 236));
            g.drawString(lv.theme.titleRu + " • Волн: " + lv.totalWaves, r.x + 16, r.y + 78);

            // Mini illustration on card
            ZombieType showcaseZ = lv.zombiePool.get(lv.zombiePool.size() - 1);
            double zScale = showcaseZ == ZombieType.GARGANTUAR ? 0.78 : 0.92;
            SpriteRenderer.drawZombiePreview(g, showcaseZ, r.x + 185, r.y + 162, zScale, uiAnimTime + lv.id);
            if (lv.rewardPlant != null) {
                SpriteRenderer.drawPlantIcon(g, lv.rewardPlant, r.x + 64, r.y + 158, 0.95, uiAnimTime);
                g.setFont(Constants.fontPlain(12));
                g.setColor(new Color(220, 255, 200));
                g.drawString("Награда: " + lv.rewardPlant.nameRu, r.x + 14, r.y + 208);
            } else if (lv.id == 8) {
                SpriteRenderer.drawGoldenTrophy(g, r.x + 62, r.y + 158, 1.05);
                g.setFont(Constants.fontBold(12));
                g.setColor(new Color(255, 232, 92));
                g.drawString("Трофей: Золотой Подсолнух!", r.x + 14, r.y + 208);
            }

            if (!unlocked) {
                g.setColor(new Color(12, 12, 16, 155));
                g.fillRoundRect(r.x, r.y, r.width, r.height, 20, 20);
                g.setFont(Constants.fontBold(18));
                drawShadowText(g, "ЗАКРЫТО", r.x + 76, r.y + 122, new Color(220, 220, 226));
            }
        }

        // Top non-level buttons
        for (UiButton btn : activeButtons) {
            if (!btn.id.startsWith("level_")) {
                drawSingleButton(g, btn);
            }
        }
    }

    private void drawSeedChooser(Graphics2D g) {
        g.drawImage(SpriteRenderer.getLawnBackground(pendingLevel.theme), 0, 0, null);
        g.setColor(new Color(10, 14, 18, 145));
        g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);

        // Top Seed Bank bar showing currently chosen plants
        drawWoodPanel(g, 14, 6, 730, 100);
        drawSunCounterBox(g, pendingLevel.startingSun, 0);
        for (int i = 0; i < Constants.MAX_SEED_SLOTS; i++) {
            int sx = 138 + i * 74;
            if (i < chosenSeeds.size()) {
                drawSeedPacketCard(g, chosenSeeds.get(i), sx, 12, true, false, 0.0, i + 1);
            } else {
                g.setColor(new Color(42, 26, 14));
                g.fillRoundRect(sx, 12, 68, 88, 10, 10);
                g.setColor(new Color(92, 62, 36));
                g.drawRoundRect(sx, 12, 68, 88, 10, 10);
            }
        }

        // Main Seed Chooser tray
        drawWoodPanel(g, 26, 122, 730, 524);
        g.setFont(Constants.fontBold(24));
        drawShadowText(g, "ВЫБЕРИТЕ СВОИ РАСТЕНИЯ! (" + chosenSeeds.size() + " / " + Constants.MAX_SEED_SLOTS + ")",
            48, 162, new Color(255, 228, 102));
        g.setFont(Constants.fontPlain(14));
        g.setColor(Constants.PARCHMENT);
        g.drawString("Уровень " + pendingLevel.code + ": " + pendingLevel.titleRu + " (" + pendingLevel.theme.titleRu + ")", 48, 184);

        int unlockedStage = pendingLevel.mode == LevelConfig.Mode.ENDLESS
            ? 8 : Math.max(pendingLevel.id, profile.getUnlockedAdventureLevel());
        List<PlantType> pool = PlantType.unlockedUpTo(unlockedStage);
        for (int i = 0; i < pool.size(); i++) {
            PlantType pt = pool.get(i);
            int col = i % 6;
            int row = i / 6;
            int cx = 48 + col * 114;
            int cy = 196 + row * 140;
            boolean picked = chosenSeeds.contains(pt);
            boolean hover = new Rectangle(cx, cy, 102, 126).contains(mouseX, mouseY);

            g.setColor(picked ? new Color(64, 92, 58) : new Color(238, 226, 192));
            g.fillRoundRect(cx, cy, 102, 126, 12, 12);
            g.setColor(picked ? new Color(138, 232, 92) : (hover ? new Color(255, 214, 68) : Constants.WOOD_BORDER));
            g.setStroke(new BasicStroke(picked || hover ? 3f : 2f));
            g.drawRoundRect(cx, cy, 102, 126, 12, 12);

            SpriteRenderer.drawPlantIcon(g, pt, cx + 51, cy + 56, 0.90, uiAnimTime);
            g.setFont(Constants.fontBold(11));
            g.setColor(picked ? new Color(210, 240, 198) : new Color(42, 32, 20));
            String shortName = fitStringToWidth(g, pt.nameRu, 90);
            g.drawString(shortName, cx + 6, cy + 99);
            SpriteRenderer.drawSunIcon(g, cx + 16, cy + 114, 7.5, 0.0);
            g.setFont(Constants.fontBold(13));
            g.setColor(picked ? new Color(255, 232, 110) : new Color(168, 96, 12));
            g.drawString(String.valueOf(pt.sunCost), cx + 28, cy + 119);
        }

        // Right panel: Zombie Crowd Preview!
        drawWoodPanel(g, 774, 122, 380, 524);
        g.setFont(Constants.fontBold(20));
        drawShadowText(g, "РАЗВЕДКА: ЗОМБИ НА УЛИЦЕ", 796, 160, new Color(255, 198, 98));
        for (int i = 0; i < pendingLevel.zombiePool.size(); i++) {
            ZombieType zt = pendingLevel.zombiePool.get(i);
            int col = i % 2;
            int row = i / 2;
            int zx = 858 + col * 170;
            int zy = 242 + row * 116;
            double sc = zt == ZombieType.GARGANTUAR ? 0.72 : 0.88;
            SpriteRenderer.drawZombiePreview(g, zt, zx, zy, sc, uiAnimTime + i * 0.8);
            g.setFont(Constants.fontBold(12));
            drawShadowText(g, zt.nameRu, zx - 58, zy + 40, Constants.PARCHMENT);
        }

        drawButtons(g);
    }

    private void drawAlmanac(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, new Color(56, 38, 22), 0, Constants.HEIGHT, new Color(32, 20, 12)));
        g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);

        g.setFont(Constants.fontBold(28));
        drawShadowText(g, "АЛЬМАНАХ ПРИГОРОДА", 686, 56, new Color(255, 226, 98));

        drawButtons(g);

        if (!almanacShowZombies) {
            List<PlantType> list = PlantType.regularPlants();
            for (int i = 0; i < list.size(); i++) {
                PlantType pt = list.get(i);
                int col = i % 4;
                int row = i / 4;
                int cx = 38 + col * 144;
                int cy = 110 + row * 184;
                boolean sel = (pt == selectedAlmanacPlant);

                g.setColor(sel ? new Color(255, 244, 204) : Constants.PARCHMENT);
                g.fillRoundRect(cx, cy, 130, 168, 14, 14);
                g.setColor(sel ? new Color(104, 224, 68) : Constants.WOOD_BORDER);
                g.setStroke(new BasicStroke(sel ? 4f : 2f));
                g.drawRoundRect(cx, cy, 130, 168, 14, 14);

                // Lawn mini backdrop inside card
                g.setColor(new Color(98, 186, 58));
                g.fillRoundRect(cx + 10, cy + 10, 110, 96, 10, 10);
                SpriteRenderer.drawPlantIcon(g, pt, cx + 65, cy + 68, 1.0, uiAnimTime);

                g.setFont(Constants.fontBold(12));
                g.setColor(new Color(38, 28, 18));
                String nm = fitStringToWidth(g, pt.nameRu, 114);
                g.drawString(nm, cx + 8, cy + 128);
                SpriteRenderer.drawSunIcon(g, cx + 18, cy + 146, 7.5, 0.0);
                g.setFont(Constants.fontBold(13));
                g.setColor(new Color(172, 102, 12));
                g.drawString("Солнце: " + pt.sunCost, cx + 30, cy + 151);
            }

            // Right detail page
            drawAlmanacDetailPanel(g);
        } else {
            ZombieType[] zts = ZombieType.values();
            for (int i = 0; i < zts.length; i++) {
                ZombieType zt = zts[i];
                int col = i % 3;
                int row = i / 3;
                int cx = 38 + col * 192;
                int cy = 110 + row * 184;
                boolean sel = (zt == selectedAlmanacZombie);

                g.setColor(sel ? new Color(242, 232, 250) : Constants.PARCHMENT);
                g.fillRoundRect(cx, cy, 178, 168, 14, 14);
                g.setColor(sel ? new Color(188, 98, 245) : Constants.WOOD_BORDER);
                g.setStroke(new BasicStroke(sel ? 4f : 2f));
                g.drawRoundRect(cx, cy, 178, 168, 14, 14);

                g.setColor(new Color(52, 62, 86));
                g.fillRoundRect(cx + 10, cy + 10, 158, 102, 10, 10);
                double sc = zt == ZombieType.GARGANTUAR ? 0.72 : 0.90;
                SpriteRenderer.drawZombiePreview(g, zt, cx + 92, cy + 84, sc, uiAnimTime);

                g.setFont(Constants.fontBold(14));
                g.setColor(new Color(38, 28, 18));
                g.drawString(zt.nameRu, cx + 12, cy + 134);
                g.setFont(Constants.fontPlain(12));
                g.setColor(new Color(98, 52, 118));
                g.drawString("Прочность: " + zt.totalHp() + " ед.", cx + 12, cy + 154);
            }

            drawAlmanacDetailPanel(g);
        }
    }

    private void drawAlmanacDetailPanel(Graphics2D g) {
        int px = 632;
        int py = 110;
        int pw = 514;
        int ph = 588;

        g.setColor(Constants.PARCHMENT);
        g.fillRoundRect(px, py, pw, ph, 22, 22);
        g.setColor(Constants.WOOD_LIGHT);
        g.setStroke(new BasicStroke(5f));
        g.drawRoundRect(px, py, pw, ph, 22, 22);

        if (!almanacShowZombies) {
            PlantType pt = selectedAlmanacPlant;
            g.setPaint(new GradientPaint(px + 28, py + 24, new Color(115, 202, 250),
                px + 28, py + 234, new Color(88, 182, 54)));
            g.fillRoundRect(px + 28, py + 24, pw - 56, 206, 16, 16);
            SpriteRenderer.drawPlantIcon(g, pt, px + pw / 2.0, py + 148, 1.85, uiAnimTime);

            g.setFont(Constants.fontBold(26));
            g.setColor(new Color(44, 92, 28));
            g.drawString(pt.nameRu + " (" + pt.nameEn + ")", px + 30, py + 270);

            g.setFont(Constants.fontBold(14));
            g.setColor(new Color(148, 86, 18));
            g.drawString("Солнце: " + pt.sunCost + "  •  Перезарядка: "
                + pt.cooldownSec + " с  •  Прочность: " + pt.maxHp, px + 30, py + 302);

            g.setFont(Constants.fontPlain(16));
            g.setColor(new Color(38, 30, 22));
            SpriteRenderer.drawWrappedString(g, pt.description, px + 30, py + 342, pw - 60, 24);

            g.setColor(Constants.PARCHMENT_DARK);
            g.fillRoundRect(px + 28, py + 432, pw - 56, 126, 14, 14);
            g.setFont(Constants.fontSerifBold(15));
            g.setColor(new Color(88, 56, 28));
            SpriteRenderer.drawWrappedString(g, pt.loreQuote, px + 44, py + 464, pw - 88, 23);
        } else {
            ZombieType zt = selectedAlmanacZombie;
            g.setPaint(new GradientPaint(px + 28, py + 24, new Color(28, 34, 66),
                px + 28, py + 234, new Color(46, 86, 68)));
            g.fillRoundRect(px + 28, py + 24, pw - 56, 206, 16, 16);
            double sc = zt == ZombieType.GARGANTUAR ? 1.32 : 1.65;
            SpriteRenderer.drawZombiePreview(g, zt, px + pw / 2.0 + 10, py + 178, sc, uiAnimTime);

            g.setFont(Constants.fontBold(26));
            g.setColor(new Color(88, 42, 114));
            g.drawString(zt.nameRu + " (" + zt.nameEn + ")", px + 30, py + 270);

            g.setFont(Constants.fontBold(15));
            g.setColor(new Color(128, 52, 42));
            String armorInfo = zt.armorHp > 0 ? (" + броня " + zt.armorHp) : "";
            g.drawString("Здоровье: " + zt.baseHp + armorInfo + "   |   Скорость: "
                + (int) zt.speedPxPerSec + " пкс/с", px + 30, py + 302);

            g.setFont(Constants.fontPlain(16));
            g.setColor(new Color(38, 30, 22));
            SpriteRenderer.drawWrappedString(g, zt.description, px + 30, py + 342, pw - 60, 24);

            g.setColor(Constants.PARCHMENT_DARK);
            g.fillRoundRect(px + 28, py + 432, pw - 56, 126, 14, 14);
            g.setFont(Constants.fontSerifBold(15));
            g.setColor(new Color(88, 56, 28));
            SpriteRenderer.drawWrappedString(g, zt.loreQuote, px + 44, py + 464, pw - 88, 23);
        }
    }

    private void drawBattle(Graphics2D g) {
        if (world == null) return;

        AffineTransform shakeOld = g.getTransform();
        if (world.shakeTimer > 0) {
            double sx = (Math.random() - 0.5) * 2.0 * world.shakeMagnitude;
            double sy = (Math.random() - 0.5) * 2.0 * world.shakeMagnitude;
            g.translate(sx, sy);
        }

        // 1. Static cached lawn background
        g.drawImage(SpriteRenderer.getLawnBackground(world.level.theme), 0, 0, null);
        if (world.level.mode == LevelConfig.Mode.BOWLING) {
            SpriteRenderer.drawBowlingLine(g);
        }

        // 2. Hover cell & lane highlight when holding a plant or shovel
        int hoverCol = Constants.screenToCol(mouseX);
        int hoverRow = Constants.screenToRow(mouseY);
        if (world.outcome == BattleWorld.Outcome.PLAYING && !paused && hoverRow >= 0 && hoverCol >= 0) {
            int cx = Constants.LAWN_X + hoverCol * Constants.CELL_W;
            int cy = Constants.LAWN_Y + hoverRow * Constants.CELL_H;

            if (world.selectedSlotIndex >= 0 && world.selectedSlotIndex < world.seedSlots.size()) {
                boolean valid = world.canPlaceAt(hoverRow, hoverCol);
                g.setColor(new Color(255, 255, 255, 24));
                g.fillRect(Constants.LAWN_X, cy, Constants.LAWN_W, Constants.CELL_H);
                g.setColor(valid ? new Color(140, 255, 120, 75) : new Color(255, 80, 70, 85));
                g.fillRect(cx, cy, Constants.CELL_W, Constants.CELL_H);
                if (valid) {
                    PlantType ghostType = world.seedSlots.get(world.selectedSlotIndex).type;
                    java.awt.Composite cOld = g.getComposite();
                    g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.58f));
                    SpriteRenderer.drawPlantIcon(g, ghostType,
                        Constants.cellCenterX(hoverCol), Constants.cellCenterY(hoverRow), 1.0, uiAnimTime);
                    g.setComposite(cOld);
                }
            } else if (world.shovelSelected && world.plants[hoverRow][hoverCol] != null) {
                g.setColor(new Color(255, 72, 62, 110));
                g.fillRect(cx, cy, Constants.CELL_W, Constants.CELL_H);
            }
        }

        // 3. Draw rows top-to-bottom for proper depth layering!
        List<Zombie> sortedZombies = new ArrayList<>(world.zombies);
        sortedZombies.sort(Comparator.comparingInt((Zombie z) -> z.row).thenComparingDouble(z -> z.x));

        for (int r = 0; r < Constants.ROWS; r++) {
            // Graves in row
            for (int c = 0; c < Constants.COLS; c++) {
                if (world.graves[r][c] != null) {
                    SpriteRenderer.drawGrave(g, world.graves[r][c]);
                }
            }
            // Plants in row
            for (int c = 0; c < Constants.COLS; c++) {
                if (world.plants[r][c] != null) {
                    SpriteRenderer.drawPlant(g, world.plants[r][c]);
                }
            }
            // Lawnmower in row
            SpriteRenderer.drawLawnmower(g, world.mowers[r]);
            // Zombies in row
            for (Zombie z : sortedZombies) {
                if (z.row == r) {
                    SpriteRenderer.drawZombie(g, z);
                }
            }
        }

        // 4. Projectiles
        for (Projectile pr : world.projectiles) {
            SpriteRenderer.drawProjectile(g, pr);
        }

        // 5. Particles
        for (Particle pt : world.particles) {
            SpriteRenderer.drawParticle(g, pt);
        }

        // 6. Sun orbs
        for (SunOrb s : world.suns) {
            SpriteRenderer.drawSunOrb(g, s);
        }

        g.setTransform(shakeOld);

        // 7. Top Wooden Seed Bank HUD
        drawBattleHud(g);

        // 8. Crazy Dave intro speech bubble
        if (world.daveTimer > 0 && world.level.daveQuote != null) {
            SpriteRenderer.drawCrazyDave(g, 28, 566, world.level.daveQuote);
        }

        // 9. Dramatic Wave Banner
        if (world.bannerTimer > 0 && world.bannerText != null) {
            g.setFont(Constants.fontBold(36));
            FontMetrics fm = g.getFontMetrics();
            int bw = fm.stringWidth(world.bannerText);
            int bx = (Constants.WIDTH - bw) / 2;
            int by = 392;
            g.setColor(new Color(0, 0, 0, 175));
            g.fillRoundRect(bx - 28, by - 42, bw + 56, 62, 20, 20);
            drawShadowText(g, world.bannerText, bx, by, world.bannerColor);
        }

        // 10. Floating cursor attachment when plant/shovel selected
        if (world.outcome == BattleWorld.Outcome.PLAYING && !paused) {
            if (world.selectedSlotIndex >= 0 && world.selectedSlotIndex < world.seedSlots.size()) {
                PlantType held = world.seedSlots.get(world.selectedSlotIndex).type;
                SpriteRenderer.drawPlantIcon(g, held, mouseX, mouseY, 0.85, uiAnimTime);
            } else if (world.shovelSelected) {
                drawShovelIcon(g, (int) mouseX, (int) mouseY, 1.0);
            }
        }

        // 11. Pause or Victory/Defeat modal overlays
        if (paused) {
            drawPauseOverlay(g);
        } else if (world.outcome != BattleWorld.Outcome.PLAYING) {
            drawOutcomeOverlay(g);
        }
    }

    private void drawBattleHud(Graphics2D g) {
        drawWoodPanel(g, 12, 4, 808, 104);

        if (world.level.mode == LevelConfig.Mode.BOWLING) {
            // Conveyor belt header!
            g.setColor(new Color(38, 40, 46));
            g.fillRoundRect(132, 10, 674, 92, 12, 12);
            g.setColor(new Color(82, 88, 98));
            for (int rx = 148; rx < 795; rx += 32) {
                int shift = (int) ((uiAnimTime * 45) % 32);
                g.drawLine(rx - shift, 14, rx - shift, 98);
            }
            g.setFont(Constants.fontBold(15));
            drawShadowText(g, "КОНВЕЙЕР", 26, 48, new Color(255, 224, 92));
            g.setFont(Constants.fontPlain(12));
            g.setColor(Constants.PARCHMENT);
            g.drawString("Боулинг", 36, 70);

            for (int i = 0; i < world.seedSlots.size(); i++) {
                BattleWorld.SeedSlot slot = world.seedSlots.get(i);
                drawSeedPacketCard(g, slot.type, (int) slot.beltX, 12, true,
                    world.selectedSlotIndex == i, 0.0, i + 1);
            }
        } else {
            drawSunCounterBox(g, world.sun, world.sunBankPulse);
            for (int i = 0; i < Constants.MAX_SEED_SLOTS; i++) {
                int sx = 138 + i * 74;
                if (i < world.seedSlots.size()) {
                    BattleWorld.SeedSlot slot = world.seedSlots.get(i);
                    boolean ready = slot.isReady(world.sun);
                    drawSeedPacketCard(g, slot.type, sx, 12, ready,
                        world.selectedSlotIndex == i, slot.cooldownFraction(), i + 1);
                } else {
                    g.setColor(new Color(44, 28, 15));
                    g.fillRoundRect(sx, 12, 68, 88, 10, 10);
                }
            }

            // Shovel slot
            boolean shSel = world.shovelSelected;
            g.setColor(shSel ? new Color(118, 178, 72) : new Color(62, 40, 22));
            g.fillRoundRect(742, 14, 68, 84, 12, 12);
            g.setColor(shSel ? new Color(220, 255, 140) : Constants.WOOD_LIGHT);
            g.setStroke(new BasicStroke(shSel ? 3f : 2f));
            g.drawRoundRect(742, 14, 68, 84, 12, 12);
            drawShovelIcon(g, 776, 48, 0.95);
            g.setFont(Constants.fontBold(11));
            g.setColor(Constants.PARCHMENT);
            g.drawString("Лопата [S]", 746, 90);
        }

        // Top-right control buttons
        drawButtons(g);

        // Bottom Status & Wave Progress Bar!
        g.setFont(Constants.fontBold(17));
        String stageText = world.level.mode == LevelConfig.Mode.ENDLESS
            ? ("Бесконечное выживание  •  Волна " + world.currentWave + " (Рекорд: " + profile.getBestEndlessWave() + ")")
            : ("Уровень " + world.level.code + ": " + world.level.titleRu
               + "  •  Волна " + world.currentWave + " / " + world.level.totalWaves);
        drawShadowText(g, stageText, 24, 706, new Color(255, 236, 146));

        g.setFont(Constants.fontPlain(13));
        g.setColor(new Color(204, 198, 182));
        g.drawString("ЛКМ — посадить / собрать солнце   |   ПКМ — отмена   |   [1-8] выбор   |   [F] ускорение 2x", 24, 728);

        // Wave progress bar on bottom-right
        int barX = 870;
        int barY = 694;
        int barW = 276;
        int barH = 22;
        g.setColor(new Color(32, 36, 28));
        g.fillRoundRect(barX, barY, barW, barH, 12, 12);

        double prog = world.waveProgressFraction();
        int fillW = (int) (barW * prog);
        if (fillW > 0) {
            // Fills right-to-left like classic PvZ!
            g.setPaint(new GradientPaint(barX + barW - fillW, barY, new Color(138, 228, 64),
                barX + barW, barY, new Color(68, 158, 38)));
            g.fillRoundRect(barX + barW - fillW, barY, fillW, barH, 12, 12);
        }
        g.setColor(new Color(188, 174, 134));
        g.setStroke(new BasicStroke(2.2f));
        g.drawRoundRect(barX, barY, barW, barH, 12, 12);

        // Flag markers on progress bar
        if (world.level.mode != LevelConfig.Mode.ENDLESS && world.level.totalWaves > 0) {
            for (int fw : world.level.flagWaves) {
                double fRatio = (double) fw / world.level.totalWaves;
                int fx = barX + barW - (int) (barW * fRatio);
                g.setColor(new Color(220, 185, 120));
                g.drawLine(fx, barY + 2, fx, barY - 14);
                g.setColor(new Color(232, 46, 42));
                g.fillPolygon(new int[]{fx, fx - 12, fx}, new int[]{barY - 14, barY - 9, barY - 4}, 3);
            }
        }

        // Zombie mini-head slider along progress bar!
        int headX = barX + barW - fillW;
        g.setColor(new Color(138, 178, 122));
        g.fillOval(headX - 11, barY - 1, 22, 22);
        g.setColor(new Color(48, 68, 42));
        g.drawOval(headX - 11, barY - 1, 22, 22);
        g.setColor(Color.WHITE);
        g.fillOval(headX - 7, barY + 5, 5, 5);
        g.fillOval(headX + 1, barY + 6, 4, 4);
    }

    private void drawSunCounterBox(Graphics2D g, int sunAmount, double pulse) {
        g.setColor(new Color(52, 32, 16));
        g.fillRoundRect(20, 10, 108, 90, 14, 14);
        g.setColor(pulse > 0 ? new Color(255, 232, 92) : Constants.WOOD_LIGHT);
        g.setStroke(new BasicStroke(pulse > 0 ? 3.2f : 2f));
        g.drawRoundRect(20, 10, 108, 90, 14, 14);

        SpriteRenderer.drawSunIcon(g, 74, 42, 22 * (1.0 + pulse * 0.16), uiAnimTime * 0.5);

        g.setColor(Constants.PARCHMENT);
        g.fillRoundRect(28, 68, 92, 26, 8, 8);
        g.setFont(Constants.fontBold(18));
        g.setColor(new Color(38, 26, 12));
        String sText = String.valueOf(sunAmount);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(sText, 74 - fm.stringWidth(sText) / 2, 87);
    }

    private void drawSeedPacketCard(Graphics2D g, PlantType pt, int x, int y,
                                    boolean affordableAndReady, boolean selected,
                                    double cooldownFrac, int hotkeyNum) {
        g.setColor(affordableAndReady ? new Color(242, 232, 198) : new Color(148, 142, 128));
        g.fillRoundRect(x, y, 68, 88, 10, 10);

        // Mini lawn sky/grass strip
        g.setColor(affordableAndReady ? new Color(118, 196, 78) : new Color(92, 118, 78));
        g.fillRoundRect(x + 4, y + 16, 60, 48, 6, 6);

        SpriteRenderer.drawPlantIcon(g, pt, x + 34, y + 45, 0.72, 0.0);

        // Hotkey tag top-left
        if (hotkeyNum >= 1 && hotkeyNum <= 8) {
            g.setFont(Constants.fontBold(10));
            g.setColor(new Color(62, 48, 30));
            g.drawString("[" + hotkeyNum + "]", x + 5, y + 12);
        }

        // Sun cost bottom strip
        if (!pt.specialMinigameOnly) {
            g.setFont(Constants.fontBold(13));
            g.setColor(affordableAndReady ? new Color(36, 26, 14) : new Color(142, 34, 28));
            String cost = String.valueOf(pt.sunCost);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(cost, x + 34 - fm.stringWidth(cost) / 2, y + 81);
        } else {
            g.setFont(Constants.fontBold(10));
            g.setColor(new Color(44, 30, 18));
            g.drawString(pt == PlantType.EXPLODE_O_NUT ? "ВЗРЫВ!" : "ШАР", x + 14, y + 80);
        }

        // Recharge dark curtain
        if (cooldownFrac > 0.001) {
            int ch = (int) (88 * cooldownFrac);
            g.setColor(new Color(12, 14, 18, 158));
            g.fillRoundRect(x, y, 68, ch, 10, 10);
        }

        g.setColor(selected ? new Color(116, 255, 86) : Constants.WOOD_BORDER);
        g.setStroke(new BasicStroke(selected ? 3.5f : 2f));
        g.drawRoundRect(x, y, 68, 88, 10, 10);
    }

    private void drawShovelIcon(Graphics2D g, int cx, int cy, double sc) {
        AffineTransform old = g.getTransform();
        g.translate(cx, cy);
        g.scale(sc, sc);
        g.rotate(-0.6);
        g.setColor(new Color(168, 114, 58));
        g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(0, -18, 0, 8);
        g.drawLine(-6, -18, 6, -18);
        g.setColor(new Color(188, 198, 210));
        g.fillRoundRect(-10, 4, 20, 20, 8, 8);
        g.setColor(new Color(82, 90, 102));
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(-10, 4, 20, 20, 8, 8);
        g.setTransform(old);
    }

    private void drawPauseOverlay(Graphics2D g) {
        g.setColor(new Color(8, 12, 10, 175));
        g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);
        drawWoodPanel(g, Constants.WIDTH / 2 - 210, 210, 420, 340);

        g.setFont(Constants.fontBold(34));
        drawShadowText(g, "ПАУЗА", Constants.WIDTH / 2 - 62, 276, new Color(255, 228, 102));

        drawModalButton(g, Constants.WIDTH / 2 - 140, 330, 280, 54, "Продолжить игру", new Color(66, 162, 48));
        drawModalButton(g, Constants.WIDTH / 2 - 140, 398, 280, 54, "Начать уровень заново", new Color(178, 112, 36));
        drawModalButton(g, Constants.WIDTH / 2 - 140, 466, 280, 54, "Выйти в главное меню", new Color(148, 48, 44));
    }

    private void drawOutcomeOverlay(Graphics2D g) {
        g.setColor(new Color(8, 10, 12, 185));
        g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);

        drawWoodPanel(g, Constants.WIDTH / 2 - 290, 150, 580, 430);

        if (world.outcome == BattleWorld.Outcome.VICTORY) {
            g.setFont(Constants.fontBold(36));
            drawShadowText(g, "ПОБЕДА! ГАЗОН СПАСЁН!", Constants.WIDTH / 2 - 224, 212, new Color(128, 245, 78));

            if (world.level.rewardPlant != null) {
                PlantType reward = world.level.rewardPlant;
                g.setColor(Constants.PARCHMENT);
                g.fillRoundRect(Constants.WIDTH / 2 - 230, 240, 460, 216, 18, 18);
                SpriteRenderer.drawPlantIcon(g, reward, Constants.WIDTH / 2.0 - 150, 355, 1.55, uiAnimTime);
                g.setFont(Constants.fontBold(20));
                g.setColor(new Color(44, 102, 28));
                g.drawString("НОВОЕ РАСТЕНИЕ ОТКРЫТО:", Constants.WIDTH / 2 - 72, 284);
                g.setFont(Constants.fontBold(22));
                g.setColor(new Color(168, 92, 16));
                g.drawString(reward.nameRu + " (солнце: " + reward.sunCost + ")", Constants.WIDTH / 2 - 72, 316);
                g.setFont(Constants.fontPlain(14));
                g.setColor(new Color(42, 32, 22));
                SpriteRenderer.drawWrappedString(g, reward.description, Constants.WIDTH / 2 - 72, 348, 280, 20);
            } else if (world.level.id == 8) {
                SpriteRenderer.drawGoldenTrophy(g, Constants.WIDTH / 2.0, 326, 2.0);
                g.setFont(Constants.fontBold(22));
                drawShadowText(g, "ВЫ ЗАВОЕВАЛИ ЗОЛОТОЙ ПОДСОЛНУХ!", Constants.WIDTH / 2 - 216, 424, new Color(255, 226, 72));
            } else {
                SpriteRenderer.drawPlantIcon(g, PlantType.SUNFLOWER, Constants.WIDTH / 2.0, 342, 1.9, uiAnimTime);
                g.setFont(Constants.fontBold(20));
                drawShadowText(g, "Отличная работа! Уничтожено зомби: " + world.zombiesKilledThisMatch,
                    Constants.WIDTH / 2 - 208, 434, Constants.PARCHMENT);
            }

            String nextLabel = (world.level.mode == LevelConfig.Mode.ADVENTURE
                && world.level.id < LevelConfig.ADVENTURE_LEVELS.size())
                ? "Следующий уровень →" : "Сыграть ещё раз";
            drawModalButton(g, Constants.WIDTH / 2 - 220, 492, 210, 56, nextLabel, new Color(66, 168, 48));
            drawModalButton(g, Constants.WIDTH / 2 + 10, 492, 210, 56, "В главное меню", Constants.WOOD_MID);
        } else {
            g.setFont(Constants.fontBold(34));
            drawShadowText(g, "ЗОМБИ СЪЕЛИ ВАШИ МОЗГИ!", Constants.WIDTH / 2 - 248, 224, new Color(128, 236, 98));
            SpriteRenderer.drawZombiePreview(g, ZombieType.CONEHEAD, Constants.WIDTH / 2.0, 376, 1.75, uiAnimTime);
            g.setFont(Constants.fontPlain(16));
            g.setColor(Constants.PARCHMENT);
            g.drawString("Пройдено волн: " + world.currentWave + "   •   Побеждено зомби: " + world.zombiesKilledThisMatch,
                Constants.WIDTH / 2 - 190, 456);

            drawModalButton(g, Constants.WIDTH / 2 - 220, 492, 210, 56, "Попробовать снова", new Color(66, 162, 48));
            drawModalButton(g, Constants.WIDTH / 2 + 10, 492, 210, 56, "В главное меню", Constants.WOOD_MID);
        }
    }

    private void drawWoodPanel(Graphics2D g, int x, int y, int w, int h) {
        g.setColor(new Color(0, 0, 0, 95));
        g.fillRoundRect(x + 4, y + 6, w, h, 20, 20);
        g.setPaint(new GradientPaint(x, y, Constants.WOOD_MID, x, y + h, Constants.WOOD_DARK));
        g.fillRoundRect(x, y, w, h, 20, 20);
        g.setColor(Constants.WOOD_LIGHT);
        g.setStroke(new BasicStroke(3f));
        g.drawRoundRect(x, y, w, h, 20, 20);
    }

    private void drawButtons(Graphics2D g) {
        boolean anyHover = false;
        for (UiButton btn : activeButtons) {
            if (btn.rect.contains(mouseX, mouseY)) anyHover = true;
            drawSingleButton(g, btn);
        }
        setCursor(Cursor.getPredefinedCursor(anyHover ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
    }

    private void drawSingleButton(Graphics2D g, UiButton btn) {
        Rectangle r = btn.rect;
        boolean hover = r.contains(mouseX, mouseY);
        Color fill = hover ? btn.baseColor.brighter() : btn.baseColor;

        g.setColor(new Color(0, 0, 0, 85));
        g.fillRoundRect(r.x + 3, r.y + 4, r.width, r.height, 14, 14);
        g.setColor(fill);
        g.fillRoundRect(r.x, r.y, r.width, r.height, 14, 14);
        g.setColor(hover ? new Color(255, 236, 130) : new Color(224, 198, 144));
        g.setStroke(new BasicStroke(hover ? 2.8f : 1.8f));
        g.drawRoundRect(r.x, r.y, r.width, r.height, 14, 14);

        if (btn.subLabel == null) {
            g.setFont(Constants.fontBold(r.height >= 46 ? 16 : 13));
            FontMetrics fm = g.getFontMetrics();
            int tx = r.x + (r.width - fm.stringWidth(btn.label)) / 2;
            int ty = r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2;
            drawShadowText(g, btn.label, tx, ty, Color.WHITE);
        } else {
            g.setFont(Constants.fontBold(20));
            drawShadowText(g, btn.label, r.x + 22, r.y + 34, Color.WHITE);
            g.setFont(Constants.fontPlain(14));
            g.setColor(new Color(248, 240, 212));
            g.drawString(btn.subLabel, r.x + 22, r.y + 58);
        }
    }

    private void drawModalButton(Graphics2D g, int x, int y, int w, int h, String label, Color color) {
        UiButton b = new UiButton("modal", x, y, w, h, label, null, color);
        drawSingleButton(g, b);
    }

    private static String fitStringToWidth(Graphics2D g, String s, int maxW) {
        FontMetrics fm = g.getFontMetrics();
        if (fm.stringWidth(s) <= maxW) return s;
        String cur = s;
        while (cur.length() > 3 && fm.stringWidth(cur + "..") > maxW) {
            cur = cur.substring(0, cur.length() - 1);
        }
        return cur + "..";
    }

    private static void drawShadowText(Graphics2D g, String s, int x, int y, Color color) {
        g.setColor(new Color(0, 0, 0, 185));
        g.drawString(s, x + 2, y + 2);
        g.setColor(color);
        g.drawString(s, x, y);
    }
}
