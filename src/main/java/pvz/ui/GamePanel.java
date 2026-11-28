package pvz.ui;

import pvz.core.Constants;
import pvz.core.GameProfile;
import pvz.core.SoundEngine;
import pvz.model.BattleWorld;
import pvz.model.Grave;
import pvz.model.LevelConfig;
import pvz.model.Particle;
import pvz.model.Plant;
import pvz.model.PlantType;
import pvz.model.Projectile;
import pvz.model.SunOrb;
import pvz.model.Zombie;
import pvz.model.ZombieType;

import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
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
        SHOP,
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

    private record ShopItem(String id, String title, String desc, int price, PlantType iconPlant) {}

    private static final List<ShopItem> SHOP_ITEMS = List.of(
        new ShopItem("extra_slot", "9-й СЛОТ СЕМЯН",
            "Берите в каждый бой сразу 9 видов растений вместо 8!", 300, PlantType.TWIN_SUNFLOWER),
        new ShopItem("sun_battery", "СОЛНЕЧНЫЙ АККУМУЛЯТОР",
            "+50 бонусного солнца на старте каждого уровня!", 250, PlantType.SUNFLOWER),
        new ShopItem("golden_shovel", "ЗОЛОТАЯ ЛОПАТА (75%)",
            "Выкапывание растения возвращает 75% его стоимости (вместо 50%)!", 200, PlantType.WALL_NUT),
        new ShopItem("garden_rake", "САДОВЫЕ ГРАБЛИ",
            "Автоматическая ловушка на газоне мгновенно сокрушает первого зомби!", 150, PlantType.SQUASH),
        new ShopItem("turbo_mowers", "ТУРБО-ГАЗОНОКОСИЛКИ",
            "Ускоренные косилки + бонус +25 солнца за каждого сбитого зомби!", 250, PlantType.TORCHWOOD)
    );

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
                if (screen == Screen.BATTLE && world != null && !paused
                        && world.outcome == BattleWorld.Outcome.PLAYING) {
                    // Magnetic hover pickup for Sun, Coins, and Plant Food!
                    world.tryCollectOrbAt(mouseX, mouseY, 44.0);
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                updateLogicalMouse(e.getX(), e.getY());
                if (screen == Screen.BATTLE && world != null && !paused
                        && world.outcome == BattleWorld.Outcome.PLAYING) {
                    world.tryCollectOrbAt(mouseX, mouseY, 50.0);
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
        if (screen == Screen.SEED_CHOOSER && pendingLevel == null) {
            prepareLevel(LevelConfig.ADVENTURE_LEVELS.get(0));
        }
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

    private static String difficultyDetail(GameProfile.Difficulty d) {
        return switch (d) {
            case EASY -> "Лёгкая (+40% солнца, меньше и медленнее зомби)";
            case NORMAL -> "Нормальная (честный сбалансированный темп)";
            case HARD -> "Хардкор (+28% волн и ускоренные зомби)";
        };
    }

    private void rebuildButtons() {
        activeButtons.clear();
        switch (screen) {
            case MAIN_MENU -> {
                int bx = 638;
                int bw = 486;

                // Difficulty selector pills right above main campaign button!
                GameProfile.Difficulty curDiff = profile.getDifficulty();
                GameProfile.Difficulty[] diffs = GameProfile.Difficulty.values();
                for (int i = 0; i < diffs.length; i++) {
                    GameProfile.Difficulty d = diffs[i];
                    boolean sel = (d == curDiff);
                    Color c = sel ? new Color(72, 168, 52) : new Color(78, 58, 38);
                    activeButtons.add(new UiButton("diff_" + d.name(), bx + i * 165, 148, 156, 38,
                        (sel ? "★ " : "") + d.labelRu, null, c));
                }

                activeButtons.add(new UiButton("menu_adventure", bx, 198, bw, 76,
                    "ПРИКЛЮЧЕНИЕ (КАМПАНИЯ v2.0)",
                    "Открыто этапов: " + profile.getUnlockedAdventureLevel() + " из " + Constants.TOTAL_ADVENTURE_LEVELS
                        + "  •  Режим: " + curDiff.labelRu,
                    new Color(62, 158, 46)));

                activeButtons.add(new UiButton("menu_shop", bx, 284, bw, 70,
                    "МАГАЗИН БЕЗУМНОГО ДЭЙВА  ($" + profile.getCoins() + ")",
                    "9-й слот семян, Солнечный аккумулятор, Золотая лопата, Грабли!",
                    new Color(192, 128, 28)));

                activeButtons.add(new UiButton("menu_conveyor", bx, 364, 238, 72,
                    "КОНВЕЙЕР-ШТУРМ",
                    "Бесплатный поток!",
                    new Color(52, 128, 178)));

                activeButtons.add(new UiButton("menu_bowling", bx + 248, 364, 238, 72,
                    "БОУЛИНГ ОРЕХАМИ",
                    "Рикошеты и взрывы!",
                    new Color(168, 56, 52)));

                activeButtons.add(new UiButton("menu_endless", bx, 446, 238, 72,
                    "ВЫЖИВАНИЕ",
                    "Рекорд волн: " + profile.getBestEndlessWave(),
                    new Color(172, 92, 34)));

                activeButtons.add(new UiButton("menu_almanac", bx + 248, 446, 238, 72,
                    "АЛЬМАНАХ 2.0",
                    "16 растений и 9 зомби",
                    new Color(108, 74, 152)));

                activeButtons.add(new UiButton("toggle_sfx", 30, 668, 142, 44,
                    profile.isSoundEnabled() ? "Звук: ВКЛ" : "Звук: ВЫКЛ", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("toggle_music", 180, 668, 156, 44,
                    profile.isMusicEnabled() ? "Музыка: ВКЛ" : "Музыка: ВЫКЛ", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("toggle_autosun", 344, 668, 198, 44,
                    profile.isAutoCollectSun() ? "Авто-сбор: ВКЛ" : "Авто-сбор: ВЫКЛ", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("toggle_hpbars", 550, 668, 178, 44,
                    profile.isShowHpBars() ? "Полоски HP: ВКЛ" : "Полоски HP: ВЫКЛ", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("menu_exit", 1020, 668, 128, 44,
                    "Выход", null, new Color(138, 44, 42)));
            }

            case LEVEL_SELECT -> {
                activeButtons.add(new UiButton("back_menu", 28, 22, 160, 46,
                    "← В меню", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("open_shop", 726, 22, 206, 46,
                    "Магазин ($" + profile.getCoins() + ")", null, new Color(188, 126, 26)));
                if (profile.getUnlockedAdventureLevel() < Constants.TOTAL_ADVENTURE_LEVELS) {
                    activeButtons.add(new UiButton("unlock_all", 942, 22, 210, 46,
                        "Открыть все 10 ур.", null, new Color(158, 96, 36)));
                }
                for (int i = 0; i < LevelConfig.ADVENTURE_LEVELS.size(); i++) {
                    LevelConfig lv = LevelConfig.ADVENTURE_LEVELS.get(i);
                    int col = i % 5;
                    int row = i / 5;
                    int cx = 30 + col * 226;
                    int cy = 96 + row * 250;
                    boolean unlocked = lv.id <= profile.getUnlockedAdventureLevel();
                    Color colBg = switch (lv.theme) {
                        case DAY -> new Color(64, 148, 50);
                        case NIGHT -> new Color(56, 62, 118);
                        case DUSK -> new Color(164, 82, 52);
                    };
                    if (!unlocked) colBg = new Color(76, 76, 82);
                    activeButtons.add(new UiButton("level_" + lv.id, cx, cy, 212, 232,
                        "Ур. " + lv.code, lv.titleRu, colBg));
                }

                // Bottom quick-launch mini-games strip
                activeButtons.add(new UiButton("menu_conveyor", 30, 616, 358, 94,
                    "МИНИ-ИГРА: КОНВЕЙЕРНЫЙ ШТУРМ",
                    "Древофакел + Трёхстрел + Арбузопульта бесплатно!",
                    new Color(52, 128, 178)));
                activeButtons.add(new UiButton("menu_bowling", 410, 616, 358, 94,
                    "МИНИ-ИГРА: БОУЛИНГ ОРЕХАМИ",
                    "Сбивай волны зомби рикошетами и взрыв-орехами!",
                    new Color(168, 56, 52)));
                activeButtons.add(new UiButton("menu_endless", 790, 616, 360, 94,
                    "БЕСКОНЕЧНОЕ ВЫЖИВАНИЕ",
                    "Проверь свой билд! Рекорд волн: " + profile.getBestEndlessWave(),
                    new Color(172, 92, 34)));
            }

            case SHOP -> {
                activeButtons.add(new UiButton("back_menu", 30, 24, 165, 48,
                    "← В меню", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("shop_free_bonus", 900, 24, 250, 48,
                    "Бонус от Дэйва (+$150)", null, new Color(76, 152, 54)));

                for (int i = 0; i < SHOP_ITEMS.size(); i++) {
                    ShopItem item = SHOP_ITEMS.get(i);
                    int cy = 128 + i * 96;
                    boolean owned = profile.hasShopUpgrade(item.id());
                    boolean canAfford = profile.getCoins() >= item.price();
                    String btnLabel = owned ? "КУПЛЕНО ✓" : ("КУПИТЬ  $" + item.price());
                    Color c = owned ? new Color(74, 118, 72)
                        : (canAfford ? new Color(64, 168, 48) : new Color(112, 78, 62));
                    activeButtons.add(new UiButton("buy_" + item.id(), 902, cy + 16, 220, 54, btnLabel, null, c));
                }
            }

            case SEED_CHOOSER -> {
                activeButtons.add(new UiButton("back_menu", 26, 668, 158, 48,
                    "← Назад", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("auto_deck", 198, 668, 228, 48,
                    "Рекомендуемый набор", null, new Color(76, 118, 172)));
                activeButtons.add(new UiButton("clear_deck", 440, 668, 150, 48,
                    "Очистить", null, new Color(138, 76, 52)));
                activeButtons.add(new UiButton("start_battle", 606, 660, 280, 58,
                    "В БОЙ! (САЖАТЬ!)", null, new Color(62, 172, 46)));
            }

            case ALMANAC -> {
                activeButtons.add(new UiButton("back_menu", 30, 22, 158, 46,
                    "← В меню", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("alm_plants", 640, 22, 248, 46,
                    "РАСТЕНИЯ (16)", null,
                    !almanacShowZombies ? new Color(68, 164, 48) : Constants.WOOD_MID));
                activeButtons.add(new UiButton("alm_zombies", 904, 22, 248, 46,
                    "ЗОМБИ (9)", null,
                    almanacShowZombies ? new Color(164, 62, 58) : Constants.WOOD_MID));
            }

            case BATTLE -> {
                // HUD interactive controls handled directly in handleBattleClick
            }
        }
    }

    private void prepareLevel(LevelConfig level) {
        this.pendingLevel = level;
        if (level.usesConveyor()) {
            this.world = new BattleWorld(level, List.of(), profile);
            this.paused = false;
            this.fastForward = false;
            this.screen = Screen.BATTLE;
            rebuildButtons();
            SoundEngine.play(SoundEngine.Sfx.SIREN);
            return;
        }

        int unlockedStage = level.mode == LevelConfig.Mode.ENDLESS
            ? Constants.TOTAL_ADVENTURE_LEVELS
            : Math.max(level.id, profile.getUnlockedAdventureLevel());
        List<PlantType> available = PlantType.unlockedUpTo(unlockedStage);
        int maxSlots = profile.getMaxSeedSlots();

        if (available.size() <= maxSlots && level.id <= 2) {
            this.world = new BattleWorld(level, available, profile);
            this.paused = false;
            this.fastForward = false;
            this.screen = Screen.BATTLE;
            rebuildButtons();
            SoundEngine.play(SoundEngine.Sfx.SIREN);
            return;
        }

        fillRecommendedDeck(level, available);
        this.screen = Screen.SEED_CHOOSER;
        rebuildButtons();
    }

    private void fillRecommendedDeck(LevelConfig level, List<PlantType> available) {
        chosenSeeds.clear();
        int maxSlots = profile.getMaxSeedSlots();
        boolean night = (level.theme == LevelConfig.Theme.NIGHT);

        PlantType[] priority = night
            ? new PlantType[]{
                PlantType.SUN_SHROOM, PlantType.PUFF_SHROOM, PlantType.SUNFLOWER,
                PlantType.PEASHOOTER, PlantType.SNOW_PEA, PlantType.WALL_NUT,
                PlantType.SQUASH, PlantType.CHERRY_BOMB, PlantType.REPEATER,
                PlantType.TORCHWOOD, PlantType.JALAPENO
            }
            : new PlantType[]{
                PlantType.SUNFLOWER, PlantType.TWIN_SUNFLOWER, PlantType.PEASHOOTER,
                PlantType.SNOW_PEA, PlantType.WALL_NUT, PlantType.POTATO_MINE,
                PlantType.SQUASH, PlantType.CHERRY_BOMB, PlantType.REPEATER,
                PlantType.TORCHWOOD, PlantType.THREEPEATER, PlantType.MELON_PULT
            };

        for (PlantType pt : priority) {
            if (chosenSeeds.size() >= maxSlots) break;
            if (available.contains(pt) && !chosenSeeds.contains(pt)) {
                chosenSeeds.add(pt);
            }
        }
        for (PlantType pt : available) {
            if (chosenSeeds.size() >= maxSlots) break;
            if (!chosenSeeds.contains(pt)) {
                chosenSeeds.add(pt);
            }
        }
    }

    private void handleKeyPress(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_M) {
            profile.setMusicEnabled(!profile.isMusicEnabled());
            profile.setSoundEnabled(profile.isMusicEnabled());
            SoundEngine.setMusicEnabled(profile.isMusicEnabled());
            SoundEngine.setSfxEnabled(profile.isSoundEnabled());
            rebuildButtons();
            return;
        }

        if (screen != Screen.BATTLE || world == null) {
            if (code == KeyEvent.VK_ESCAPE && screen != Screen.MAIN_MENU) {
                screen = Screen.MAIN_MENU;
                rebuildButtons();
            }
            return;
        }

        if (code == KeyEvent.VK_ESCAPE || code == KeyEvent.VK_P || code == KeyEvent.VK_SPACE) {
            if (world.outcome == BattleWorld.Outcome.PLAYING) {
                paused = !paused;
                SoundEngine.play(SoundEngine.Sfx.CLICK);
            }
            return;
        }

        if (paused || world.outcome != BattleWorld.Outcome.PLAYING) return;

        if (code >= KeyEvent.VK_1 && code <= KeyEvent.VK_9) {
            int idx = code - KeyEvent.VK_1;
            selectSeedSlot(idx);
        } else if (code == KeyEvent.VK_S && !world.level.usesConveyor()) {
            world.shovelSelected = !world.shovelSelected;
            world.plantFoodSelected = false;
            world.selectedSlotIndex = -1;
            SoundEngine.play(SoundEngine.Sfx.CLICK);
        } else if (code == KeyEvent.VK_Q && world.plantFoodCount > 0 && world.level.mode != LevelConfig.Mode.BOWLING) {
            world.plantFoodSelected = !world.plantFoodSelected;
            world.shovelSelected = false;
            world.selectedSlotIndex = -1;
            SoundEngine.play(SoundEngine.Sfx.CLICK);
        } else if (code == KeyEvent.VK_F) {
            fastForward = !fastForward;
            SoundEngine.play(SoundEngine.Sfx.CLICK);
        } else if (code == KeyEvent.VK_H) {
            profile.setShowHpBars(!profile.isShowHpBars());
            SoundEngine.play(SoundEngine.Sfx.CLICK);
        }
    }

    private void selectSeedSlot(int idx) {
        if (world == null || idx < 0 || idx >= world.seedSlots.size()) return;
        BattleWorld.SeedSlot slot = world.seedSlots.get(idx);
        boolean freeMode = world.level.usesConveyor();
        if ((!freeMode && !slot.isReady(world.sun)) || (freeMode && slot.cooldown > 0.001)) {
            SoundEngine.play(SoundEngine.Sfx.CLICK);
            return;
        }
        world.shovelSelected = false;
        world.plantFoodSelected = false;
        world.selectedSlotIndex = (world.selectedSlotIndex == idx) ? -1 : idx;
        SoundEngine.play(SoundEngine.Sfx.CLICK);
    }

    private void handleMousePress(MouseEvent e) {
        if (screen == Screen.BATTLE) {
            handleBattleClick(e);
            return;
        }

        for (UiButton btn : new ArrayList<>(activeButtons)) {
            if (btn.rect.contains(mouseX, mouseY)) {
                handleButtonAction(btn.id);
                return;
            }
        }

        if (screen == Screen.SEED_CHOOSER && pendingLevel != null) {
            handleSeedChooserClick();
        } else if (screen == Screen.ALMANAC) {
            handleAlmanacGridClick();
        }
    }

    private void handleButtonAction(String id) {
        if (id.startsWith("diff_")) {
            GameProfile.Difficulty d = GameProfile.Difficulty.valueOf(id.substring(5));
            profile.setDifficulty(d);
            SoundEngine.play(SoundEngine.Sfx.CLICK);
            rebuildButtons();
            return;
        }
        if (id.startsWith("buy_")) {
            String shopId = id.substring(4);
            for (ShopItem item : SHOP_ITEMS) {
                if (item.id().equals(shopId)) {
                    if (profile.buyShopUpgrade(shopId, item.price())) {
                        SoundEngine.play(SoundEngine.Sfx.POWERUP);
                        rebuildButtons();
                    } else {
                        SoundEngine.play(SoundEngine.Sfx.CLICK);
                    }
                    return;
                }
            }
        }
        if (id.startsWith("level_")) {
            int lvId = Integer.parseInt(id.substring(6));
            if (lvId <= profile.getUnlockedAdventureLevel()) {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                prepareLevel(LevelConfig.ADVENTURE_LEVELS.get(lvId - 1));
            } else {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
            }
            return;
        }

        switch (id) {
            case "menu_adventure" -> {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                screen = Screen.LEVEL_SELECT;
                rebuildButtons();
            }
            case "menu_shop", "open_shop" -> {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                screen = Screen.SHOP;
                rebuildButtons();
            }
            case "shop_free_bonus" -> {
                profile.addCoins(150);
                profile.save();
                SoundEngine.play(SoundEngine.Sfx.COIN);
                rebuildButtons();
            }
            case "menu_conveyor" -> {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                prepareLevel(LevelConfig.createConveyorBlitz());
            }
            case "menu_bowling" -> {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                prepareLevel(LevelConfig.createBowling());
            }
            case "menu_endless" -> {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                prepareLevel(LevelConfig.createEndless());
            }
            case "menu_almanac" -> {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                screen = Screen.ALMANAC;
                rebuildButtons();
            }
            case "alm_plants" -> {
                almanacShowZombies = false;
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                rebuildButtons();
            }
            case "alm_zombies" -> {
                almanacShowZombies = true;
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                rebuildButtons();
            }
            case "back_menu" -> {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                screen = Screen.MAIN_MENU;
                rebuildButtons();
            }
            case "unlock_all" -> {
                profile.unlockAllLevels();
                SoundEngine.play(SoundEngine.Sfx.POWERUP);
                rebuildButtons();
            }
            case "auto_deck" -> {
                int st = pendingLevel.mode == LevelConfig.Mode.ENDLESS
                    ? Constants.TOTAL_ADVENTURE_LEVELS
                    : Math.max(pendingLevel.id, profile.getUnlockedAdventureLevel());
                fillRecommendedDeck(pendingLevel, PlantType.unlockedUpTo(st));
                SoundEngine.play(SoundEngine.Sfx.CLICK);
            }
            case "clear_deck" -> {
                chosenSeeds.clear();
                SoundEngine.play(SoundEngine.Sfx.CLICK);
            }
            case "start_battle" -> {
                if (chosenSeeds.isEmpty()) {
                    SoundEngine.play(SoundEngine.Sfx.CLICK);
                    return;
                }
                world = new BattleWorld(pendingLevel, chosenSeeds, profile);
                paused = false;
                fastForward = false;
                screen = Screen.BATTLE;
                rebuildButtons();
                SoundEngine.play(SoundEngine.Sfx.SIREN);
            }
            case "toggle_sfx" -> {
                profile.setSoundEnabled(!profile.isSoundEnabled());
                SoundEngine.setSfxEnabled(profile.isSoundEnabled());
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                rebuildButtons();
            }
            case "toggle_music" -> {
                profile.setMusicEnabled(!profile.isMusicEnabled());
                SoundEngine.setMusicEnabled(profile.isMusicEnabled());
                rebuildButtons();
            }
            case "toggle_autosun" -> {
                profile.setAutoCollectSun(!profile.isAutoCollectSun());
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                rebuildButtons();
            }
            case "toggle_hpbars" -> {
                profile.setShowHpBars(!profile.isShowHpBars());
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                rebuildButtons();
            }
            case "menu_exit" -> System.exit(0);
        }
    }

    private void handleSeedChooserClick() {
        int maxSlots = profile.getMaxSeedSlots();
        for (int i = 0; i < chosenSeeds.size(); i++) {
            int sx = 132 + i * 67;
            if (new Rectangle(sx, 12, 62, 86).contains(mouseX, mouseY)) {
                chosenSeeds.remove(i);
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                return;
            }
        }

        int unlockedStage = pendingLevel.mode == LevelConfig.Mode.ENDLESS
            ? Constants.TOTAL_ADVENTURE_LEVELS
            : Math.max(pendingLevel.id, profile.getUnlockedAdventureLevel());
        List<PlantType> pool = PlantType.unlockedUpTo(unlockedStage);
        for (int i = 0; i < pool.size(); i++) {
            PlantType pt = pool.get(i);
            int col = i % 6;
            int row = i / 6;
            int cx = 44 + col * 114;
            int cy = 194 + row * 144;
            if (new Rectangle(cx, cy, 104, 130).contains(mouseX, mouseY)) {
                if (chosenSeeds.contains(pt)) {
                    chosenSeeds.remove(pt);
                    SoundEngine.play(SoundEngine.Sfx.CLICK);
                } else if (chosenSeeds.size() < maxSlots) {
                    chosenSeeds.add(pt);
                    SoundEngine.play(SoundEngine.Sfx.PLANT);
                } else {
                    SoundEngine.play(SoundEngine.Sfx.CLICK);
                }
                return;
            }
        }
    }

    private void handleAlmanacGridClick() {
        if (!almanacShowZombies) {
            List<PlantType> list = PlantType.regularPlants();
            for (int i = 0; i < list.size(); i++) {
                int col = i % 4;
                int row = i / 4;
                int cx = 42 + col * 138;
                int cy = 114 + row * 144;
                if (new Rectangle(cx, cy, 126, 130).contains(mouseX, mouseY)) {
                    selectedAlmanacPlant = list.get(i);
                    SoundEngine.play(SoundEngine.Sfx.CLICK);
                    return;
                }
            }
        } else {
            ZombieType[] zList = ZombieType.values();
            for (int i = 0; i < zList.length; i++) {
                int col = i % 3;
                int row = i / 3;
                int cx = 44 + col * 184;
                int cy = 122 + row * 184;
                if (new Rectangle(cx, cy, 170, 168).contains(mouseX, mouseY)) {
                    selectedAlmanacZombie = zList[i];
                    SoundEngine.play(SoundEngine.Sfx.CLICK);
                    return;
                }
            }
        }
    }

    private void handleBattleClick(MouseEvent e) {
        if (world == null) return;

        // Right-click cancels selection or toggles Shovel!
        if (e.getButton() == MouseEvent.BUTTON3) {
            if (world.selectedSlotIndex >= 0 || world.shovelSelected || world.plantFoodSelected) {
                world.clearToolsSelection();
            } else if (!world.level.usesConveyor()) {
                world.shovelSelected = true;
            }
            SoundEngine.play(SoundEngine.Sfx.CLICK);
            return;
        }

        // Victory / Defeat modal buttons
        if (world.outcome != BattleWorld.Outcome.PLAYING) {
            Rectangle leftBtn = new Rectangle(Constants.WIDTH / 2 - 220, 498, 210, 56);
            Rectangle rightBtn = new Rectangle(Constants.WIDTH / 2 + 10, 498, 210, 56);
            if (leftBtn.contains(mouseX, mouseY)) {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                if (world.outcome == BattleWorld.Outcome.VICTORY
                        && world.level.mode == LevelConfig.Mode.ADVENTURE
                        && world.level.id < LevelConfig.ADVENTURE_LEVELS.size()) {
                    prepareLevel(LevelConfig.ADVENTURE_LEVELS.get(world.level.id));
                } else {
                    prepareLevel(world.level);
                }
            } else if (rightBtn.contains(mouseX, mouseY)) {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                screen = Screen.MAIN_MENU;
                rebuildButtons();
            }
            return;
        }

        // Top-right HUD control buttons: HP [H], Speed [F], Pause [P]
        if (new Rectangle(1022, 60, 46, 36).contains(mouseX, mouseY)) {
            profile.setShowHpBars(!profile.isShowHpBars());
            SoundEngine.play(SoundEngine.Sfx.CLICK);
            return;
        }
        if (new Rectangle(1072, 60, 46, 36).contains(mouseX, mouseY)) {
            fastForward = !fastForward;
            SoundEngine.play(SoundEngine.Sfx.CLICK);
            return;
        }
        if (new Rectangle(1122, 60, 44, 36).contains(mouseX, mouseY)) {
            paused = !paused;
            SoundEngine.play(SoundEngine.Sfx.CLICK);
            return;
        }

        // Pause overlay buttons
        if (paused) {
            int cx = Constants.WIDTH / 2 - 140;
            if (new Rectangle(cx, 286, 280, 54).contains(mouseX, mouseY)) {
                paused = false;
                SoundEngine.play(SoundEngine.Sfx.CLICK);
            } else if (new Rectangle(cx, 356, 280, 54).contains(mouseX, mouseY)) {
                paused = false;
                prepareLevel(world.level);
            } else if (new Rectangle(cx, 426, 280, 54).contains(mouseX, mouseY)) {
                paused = false;
                screen = Screen.MAIN_MENU;
                rebuildButtons();
                SoundEngine.play(SoundEngine.Sfx.CLICK);
            }
            return;
        }

        if (world.daveTimer > 0 && new Rectangle(28, 636, 660, 86).contains(mouseX, mouseY)) {
            world.daveTimer = 0;
            return;
        }

        // Priority 1: Orbs (Sun, Coins, Plant Food)
        if (world.tryCollectOrbAt(mouseX, mouseY, 44.0)) {
            return;
        }

        // Priority 2: Seed packet slots
        for (int i = 0; i < world.seedSlots.size(); i++) {
            BattleWorld.SeedSlot slot = world.seedSlots.get(i);
            int sx = world.level.usesConveyor() ? (int) slot.beltX : (132 + i * 67);
            Rectangle card = new Rectangle(sx, 12, 62, 86);
            if (card.contains(mouseX, mouseY)) {
                selectSeedSlot(i);
                return;
            }
        }

        // Priority 3: Shovel & Plant Food buttons!
        if (!world.level.usesConveyor()) {
            if (new Rectangle(738, 14, 58, 82).contains(mouseX, mouseY)) {
                world.shovelSelected = !world.shovelSelected;
                world.plantFoodSelected = false;
                world.selectedSlotIndex = -1;
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                return;
            }
        }
        if (world.level.mode != LevelConfig.Mode.BOWLING
                && new Rectangle(802, 14, 88, 82).contains(mouseX, mouseY)) {
            if (world.plantFoodCount > 0) {
                world.plantFoodSelected = !world.plantFoodSelected;
                world.shovelSelected = false;
                world.selectedSlotIndex = -1;
                SoundEngine.play(SoundEngine.Sfx.CLICK);
            } else {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
            }
            return;
        }

        // Priority 4: Lawn grid cell! (Shift+Click also triggers Plant Food if available!)
        int col = Constants.screenToCol(mouseX);
        int row = Constants.screenToRow(mouseY);
        if (row >= 0 && col >= 0) {
            if (e.isShiftDown() && world.plantFoodCount > 0 && world.plants[row][col] != null) {
                world.plantFoodSelected = true;
                world.shovelSelected = false;
                world.selectedSlotIndex = -1;
            }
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
            case SHOP -> drawShop(g);
            case SEED_CHOOSER -> drawSeedChooser(g);
            case ALMANAC -> drawAlmanac(g);
            case BATTLE -> drawBattle(g);
        }

        g.dispose();
    }

    private void drawMainMenu(Graphics2D g) {
        g.drawImage(SpriteRenderer.getLawnBackground(LevelConfig.Theme.DAY), 0, 0, null);

        // Live showcase diorama with v2.0 plants (Twin Sunflower, Torchwood, Threepeater, Squash!)
        SpriteRenderer.drawPlantIcon(g, PlantType.TWIN_SUNFLOWER, Constants.cellCenterX(0), Constants.cellCenterY(1), 1.05, uiAnimTime);
        SpriteRenderer.drawPlantIcon(g, PlantType.SUNFLOWER, Constants.cellCenterX(0), Constants.cellCenterY(3), 1.05, uiAnimTime + 1.2);
        SpriteRenderer.drawPlantIcon(g, PlantType.THREEPEATER, Constants.cellCenterX(1), Constants.cellCenterY(1), 1.08, uiAnimTime + 0.5);
        SpriteRenderer.drawPlantIcon(g, PlantType.SNOW_PEA, Constants.cellCenterX(1), Constants.cellCenterY(2), 1.08, uiAnimTime + 1.8);
        SpriteRenderer.drawPlantIcon(g, PlantType.MELON_PULT, Constants.cellCenterX(1), Constants.cellCenterY(3), 1.08, uiAnimTime + 0.9);
        SpriteRenderer.drawPlantIcon(g, PlantType.TORCHWOOD, Constants.cellCenterX(2), Constants.cellCenterY(1), 1.05, uiAnimTime);
        SpriteRenderer.drawPlantIcon(g, PlantType.WALL_NUT, Constants.cellCenterX(2), Constants.cellCenterY(2), 1.05, uiAnimTime);
        SpriteRenderer.drawPlantIcon(g, PlantType.SQUASH, Constants.cellCenterX(2), Constants.cellCenterY(4), 1.05, uiAnimTime + 2.1);

        SpriteRenderer.drawZombiePreview(g, ZombieType.FLAG, 540, Constants.cellCenterY(2), 1.02, uiAnimTime);
        SpriteRenderer.drawZombiePreview(g, ZombieType.CONEHEAD, 582, Constants.cellCenterY(1), 0.98, uiAnimTime + 1.1);
        SpriteRenderer.drawZombiePreview(g, ZombieType.BUCKETHEAD, 575, Constants.cellCenterY(3), 0.98, uiAnimTime + 2.3);

        g.setPaint(new GradientPaint(540, 0, new Color(12, 18, 12, 35), 740, 0, new Color(14, 22, 14, 225)));
        g.fillRect(525, 0, Constants.WIDTH - 525, Constants.HEIGHT);

        // Title Signboard
        drawWoodPanel(g, 26, 22, 592, 142);
        SpriteRenderer.drawSunIcon(g, 84, 92, 34, uiAnimTime * 0.4);
        g.setFont(Constants.fontBold(34));
        drawShadowText(g, "PLANTS vs. ZOMBIES 2.0", 134, 72, new Color(124, 238, 72));
        g.setFont(Constants.fontBold(15));
        drawShadowText(g, "РАСТЕНИЯ ПРОТИВ ЗОМБИ  •  ОБНОВЛЕНИЕ 2.0!", 136, 102, new Color(255, 226, 98));
        g.setFont(Constants.fontPlain(12));
        g.setColor(new Color(235, 226, 202));
        g.drawString("Баланс солнца +45% • Удобрение [Q] • Магазин Дэйва • 16 растений", 136, 128);
        g.setColor(new Color(255, 224, 92));
        g.drawString("Монеты: $" + profile.getCoins() + "   •   Побеждено зомби: " + profile.getTotalZombiesKilled(), 136, 150);

        // Top-right badge
        drawWoodPanel(g, 638, 22, 486, 116);
        if (profile.hasGoldenTrophy()) {
            SpriteRenderer.drawGoldenTrophy(g, 692, 82, 1.25);
            g.setFont(Constants.fontBold(19));
            drawShadowText(g, "ЗОЛОТОЙ ПОДСОЛНУХ ЗАВОЁВАН!", 740, 68, new Color(255, 226, 74));
            g.setFont(Constants.fontPlain(12));
            g.setColor(Constants.PARCHMENT);
            g.drawString("Все 10 этапов пройдены! Испытайте Хардкор и Выживание!", 740, 96);
        } else {
            SpriteRenderer.drawPlantFoodLeaf(g, 682, 80, 1.30);
            g.setFont(Constants.fontBold(17));
            drawShadowText(g, "ЧТО НОВОГО В ВЕРСИИ 2.0:", 720, 52, new Color(152, 248, 118));
            g.setFont(Constants.fontPlain(12));
            g.setColor(Constants.PARCHMENT);
            g.drawString("• Много солнца + плавный темп волн + 3 сложности!", 720, 76);
            g.drawString("• Кабачок, Двойной подсолнух, Древофакел, Трёхстрел!", 720, 97);
            g.drawString("• Удобрение [Q], возврат солнца лопатой и Магазин!", 720, 118);
        }

        SpriteRenderer.drawCrazyDave(g, 28, 552,
            "Сосед! Теперь солнца хватает с запасом, лопата возвращает 50–75% солнца, а за монеты у меня в Магазине есть 9-й слот и Грабли!");

        drawButtons(g);
    }

    private void drawLevelSelect(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, new Color(28, 48, 32), 0, Constants.HEIGHT, new Color(16, 24, 18)));
        g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);

        g.setFont(Constants.fontBold(28));
        drawShadowText(g, "КАРТА ПРИКЛЮЧЕНИЯ (10 ЭТАПОВ)", 206, 52, new Color(255, 232, 110));
        g.setFont(Constants.fontPlain(13));
        g.setColor(new Color(210, 228, 205));
        g.drawString("Сложность: " + difficultyDetail(profile.getDifficulty()), 206, 76);

        for (UiButton btn : activeButtons) {
            if (!btn.id.startsWith("level_")) continue;
            int lvId = Integer.parseInt(btn.id.substring(6));
            LevelConfig lv = LevelConfig.ADVENTURE_LEVELS.get(lvId - 1);
            boolean unlocked = lv.id <= profile.getUnlockedAdventureLevel();
            boolean completed = lv.id < profile.getUnlockedAdventureLevel() || profile.hasGoldenTrophy();
            boolean hover = unlocked && btn.rect.contains(mouseX, mouseY);

            Rectangle r = btn.rect;
            g.setColor(new Color(0, 0, 0, 95));
            g.fillRoundRect(r.x + 4, r.y + 6, r.width, r.height, 18, 18);

            Color bg = hover ? btn.baseColor.brighter() : btn.baseColor;
            g.setColor(bg);
            g.fillRoundRect(r.x, r.y, r.width, r.height, 18, 18);
            g.setColor(unlocked ? new Color(245, 222, 142) : new Color(120, 120, 128));
            g.setStroke(new BasicStroke(hover ? 3.2f : 2.0f));
            g.drawRoundRect(r.x, r.y, r.width, r.height, 18, 18);

            g.setFont(Constants.fontBold(18));
            drawShadowText(g, btn.label + (completed ? "  ✓" : ""), r.x + 14, r.y + 29, Color.WHITE);
            g.setFont(Constants.fontBold(13));
            g.setColor(new Color(255, 238, 158));
            g.drawString(fitStringToWidth(g, lv.titleRu, r.width - 24), r.x + 14, r.y + 50);

            g.setFont(Constants.fontPlain(12));
            g.setColor(new Color(236, 236, 236));
            g.drawString(lv.theme.titleRu + " • Волн: " + lv.totalWaves, r.x + 14, r.y + 70);

            ZombieType showcaseZ = lv.zombiePool.get(lv.zombiePool.size() - 1);
            double zScale = showcaseZ == ZombieType.GARGANTUAR ? 0.72 : 0.86;
            SpriteRenderer.drawZombiePreview(g, showcaseZ, r.x + 154, r.y + 158, zScale, uiAnimTime + lv.id);

            if (lv.rewardPlant != null) {
                SpriteRenderer.drawPlantIcon(g, lv.rewardPlant, r.x + 54, r.y + 154, 0.88, uiAnimTime);
                g.setFont(Constants.fontPlain(11));
                g.setColor(new Color(220, 255, 200));
                g.drawString("Награда: " + fitStringToWidth(g, lv.rewardPlant.nameRu, 132), r.x + 12, r.y + 216);
            } else if (lv.id == Constants.TOTAL_ADVENTURE_LEVELS) {
                SpriteRenderer.drawGoldenTrophy(g, r.x + 54, r.y + 154, 0.98);
                g.setFont(Constants.fontBold(11));
                g.setColor(new Color(255, 232, 92));
                g.drawString("Трофей: Золотой Подсолнух!", r.x + 12, r.y + 216);
            }

            if (!unlocked) {
                g.setColor(new Color(12, 12, 16, 160));
                g.fillRoundRect(r.x, r.y, r.width, r.height, 18, 18);
                g.setFont(Constants.fontBold(17));
                drawShadowText(g, "ЗАКРЫТО", r.x + 60, r.y + 122, new Color(220, 220, 226));
            }
        }

        for (UiButton btn : activeButtons) {
            if (!btn.id.startsWith("level_")) {
                drawSingleButton(g, btn);
            }
        }
    }

    private void drawShop(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, new Color(46, 34, 22), 0, Constants.HEIGHT, new Color(22, 16, 12)));
        g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);

        g.setFont(Constants.fontBold(26));
        drawShadowText(g, "МАГАЗИН БЕЗУМНОГО ДЭЙВА", 214, 55, new Color(255, 228, 88));

        // Coin balance pill
        drawWoodPanel(g, 30, 82, 420, 38);
        SpriteRenderer.drawCoinIcon(g, 56, 101, 13, true, uiAnimTime * 3.0);
        g.setFont(Constants.fontBold(17));
        drawShadowText(g, "ВАШ КОШЕЛЁК:  $" + profile.getCoins(), 80, 107, new Color(255, 232, 96));

        for (int i = 0; i < SHOP_ITEMS.size(); i++) {
            ShopItem item = SHOP_ITEMS.get(i);
            int cy = 128 + i * 96;
            boolean owned = profile.hasShopUpgrade(item.id());

            drawWoodPanel(g, 30, cy, 1120, 84);
            g.setColor(owned ? new Color(214, 240, 206) : Constants.PARCHMENT);
            g.fillRoundRect(42, cy + 8, 840, 68, 14, 14);

            SpriteRenderer.drawPlantIcon(g, item.iconPlant(), 88, cy + 44, 0.82, uiAnimTime + i);
            g.setFont(Constants.fontBold(19));
            g.setColor(new Color(52, 34, 16));
            g.drawString(item.title(), 138, cy + 34);
            g.setFont(Constants.fontPlain(14));
            g.setColor(new Color(74, 56, 36));
            g.drawString(item.desc(), 138, cy + 60);
        }

        SpriteRenderer.drawCrazyDave(g, 30, 622,
            "Монеты выпадают из поверженных зомби и за победу на уровнях! Купленные улучшения работают НАВСЕГДА во всех режимах!");

        drawButtons(g);
    }

    private void drawSeedChooser(Graphics2D g) {
        g.drawImage(SpriteRenderer.getLawnBackground(pendingLevel.theme), 0, 0, null);
        g.setColor(new Color(10, 14, 18, 150));
        g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);

        int maxSlots = profile.getMaxSeedSlots();
        int startSun = (((int) Math.round(pendingLevel.startingSun * profile.getDifficulty().sunMultiplier) + 12) / 25) * 25
            + (profile.hasShopSunBattery() ? 50 : 0);

        // Top Seed Bank bar showing currently chosen plants (8 or 9 slots!)
        drawWoodPanel(g, 14, 6, 730, 100);
        drawSunCounterBox(g, startSun, 0);
        for (int i = 0; i < maxSlots; i++) {
            int sx = 132 + i * 67;
            if (i < chosenSeeds.size()) {
                drawSeedPacketCard(g, chosenSeeds.get(i), sx, 12, true, false, 0.0, i + 1, false);
            } else {
                g.setColor(new Color(42, 26, 14));
                g.fillRoundRect(sx, 12, 62, 86, 10, 10);
                g.setColor(new Color(92, 62, 36));
                g.drawRoundRect(sx, 12, 62, 86, 10, 10);
            }
        }

        // Main Seed Chooser tray (supports up to 18 plants in a 6x3 grid!)
        drawWoodPanel(g, 24, 118, 732, 530);
        g.setFont(Constants.fontBold(22));
        drawShadowText(g, "ВЫБЕРИТЕ СВОИ РАСТЕНИЯ! (" + chosenSeeds.size() + " / " + maxSlots + ")",
            44, 156, new Color(255, 228, 102));
        g.setFont(Constants.fontPlain(13));
        g.setColor(Constants.PARCHMENT);
        g.drawString("Уровень " + pendingLevel.code + ": " + pendingLevel.titleRu
            + "  •  Стартовое солнце: " + startSun + "  •  Сложность: " + profile.getDifficulty().labelRu, 44, 178);

        int unlockedStage = pendingLevel.mode == LevelConfig.Mode.ENDLESS
            ? Constants.TOTAL_ADVENTURE_LEVELS
            : Math.max(pendingLevel.id, profile.getUnlockedAdventureLevel());
        List<PlantType> pool = PlantType.unlockedUpTo(unlockedStage);
        for (int i = 0; i < pool.size(); i++) {
            PlantType pt = pool.get(i);
            int col = i % 6;
            int row = i / 6;
            int cx = 44 + col * 114;
            int cy = 194 + row * 144;
            boolean picked = chosenSeeds.contains(pt);
            boolean hover = new Rectangle(cx, cy, 104, 130).contains(mouseX, mouseY);

            g.setColor(picked ? new Color(64, 92, 58) : new Color(238, 226, 192));
            g.fillRoundRect(cx, cy, 104, 130, 12, 12);
            g.setColor(picked ? new Color(138, 232, 92) : (hover ? new Color(255, 214, 68) : Constants.WOOD_BORDER));
            g.setStroke(new BasicStroke(picked || hover ? 3f : 2f));
            g.drawRoundRect(cx, cy, 104, 130, 12, 12);

            SpriteRenderer.drawPlantIcon(g, pt, cx + 52, cy + 56, 0.88, uiAnimTime);
            g.setFont(Constants.fontBold(11));
            g.setColor(picked ? new Color(210, 240, 198) : new Color(42, 32, 20));
            g.drawString(fitStringToWidth(g, pt.nameRu, 92), cx + 6, cy + 102);
            SpriteRenderer.drawSunIcon(g, cx + 16, cy + 117, 7.5, 0.0);
            g.setFont(Constants.fontBold(13));
            g.setColor(picked ? new Color(255, 232, 110) : new Color(168, 96, 12));
            g.drawString(String.valueOf(pt.sunCost), cx + 28, cy + 122);
        }

        // Right panel: Zombie Crowd Preview
        drawWoodPanel(g, 772, 118, 382, 530);
        g.setFont(Constants.fontBold(19));
        drawShadowText(g, "РАЗВЕДКА: ЗОМБИ НА УЛИЦЕ", 794, 156, new Color(255, 198, 98));
        for (int i = 0; i < pendingLevel.zombiePool.size(); i++) {
            ZombieType zt = pendingLevel.zombiePool.get(i);
            int col = i % 2;
            int row = i / 2;
            int zx = 856 + col * 170;
            int zy = 236 + row * 112;
            double sc = zt == ZombieType.GARGANTUAR ? 0.70 : 0.86;
            SpriteRenderer.drawZombiePreview(g, zt, zx, zy, sc, uiAnimTime + i * 0.8);
            g.setFont(Constants.fontBold(12));
            drawShadowText(g, zt.nameRu, zx - 58, zy + 40, Constants.PARCHMENT);
        }

        drawButtons(g);
    }

    private void drawAlmanac(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, new Color(56, 38, 22), 0, Constants.HEIGHT, new Color(32, 20, 12)));
        g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);

        g.setFont(Constants.fontBold(26));
        drawShadowText(g, "АЛЬМАНАХ ПРИГОРОДА 2.0", 204, 53, new Color(255, 228, 96));

        drawWoodPanel(g, 28, 92, 580, 616);
        drawWoodPanel(g, 626, 92, 526, 616);

        if (!almanacShowZombies) {
            List<PlantType> list = PlantType.regularPlants();
            for (int i = 0; i < list.size(); i++) {
                PlantType pt = list.get(i);
                int col = i % 4;
                int row = i / 4;
                int cx = 42 + col * 138;
                int cy = 114 + row * 144;
                boolean sel = (pt == selectedAlmanacPlant);
                boolean hover = new Rectangle(cx, cy, 126, 130).contains(mouseX, mouseY);

                g.setColor(sel ? new Color(255, 244, 192) : Constants.PARCHMENT);
                g.fillRoundRect(cx, cy, 126, 130, 14, 14);
                g.setColor(sel ? new Color(92, 206, 52) : (hover ? new Color(255, 204, 58) : Constants.WOOD_BORDER));
                g.setStroke(new BasicStroke(sel ? 3.8f : 2f));
                g.drawRoundRect(cx, cy, 126, 130, 14, 14);

                SpriteRenderer.drawPlantIcon(g, pt, cx + 63, cy + 56, 0.96, uiAnimTime);
                g.setFont(Constants.fontBold(12));
                g.setColor(new Color(44, 32, 18));
                g.drawString(fitStringToWidth(g, pt.nameRu, 112), cx + 8, cy + 102);
                SpriteRenderer.drawSunIcon(g, cx + 15, cy + 118, 6.8, 0.0);
                g.setFont(Constants.fontBold(12));
                g.setColor(new Color(172, 102, 12));
                g.drawString(String.valueOf(pt.sunCost), cx + 26, cy + 123);
            }

            PlantType pt = selectedAlmanacPlant;
            g.setColor(Constants.PARCHMENT);
            g.fillRoundRect(648, 114, 482, 572, 18, 18);
            g.setColor(new Color(142, 198, 118));
            g.fillRoundRect(668, 134, 442, 204, 16, 16);
            SpriteRenderer.drawPlantIcon(g, pt, 889, 250, 2.05, uiAnimTime);

            g.setFont(Constants.fontBold(24));
            g.setColor(new Color(44, 84, 28));
            g.drawString(fitStringToWidth(g, pt.nameRu + " (" + pt.nameEn + ")", 440), 668, 376);

            SpriteRenderer.drawSunIcon(g, 678, 405, 7.5, 0.0);
            g.setFont(Constants.fontBold(13));
            g.setColor(new Color(148, 86, 16));
            g.drawString("Цена: " + pt.sunCost + "  •  Перезарядка: " + pt.cooldownSec + " с  •  Прочность: " + pt.maxHp,
                692, 410);

            g.setFont(Constants.fontPlain(15));
            g.setColor(new Color(42, 34, 24));
            SpriteRenderer.drawWrappedString(g, pt.description, 668, 446, 440, 22);

            g.setColor(new Color(224, 246, 214));
            g.fillRoundRect(668, 534, 442, 82, 12, 12);
            SpriteRenderer.drawPlantFoodLeaf(g, 694, 574, 0.92);
            g.setFont(Constants.fontBold(13));
            g.setColor(new Color(28, 112, 34));
            g.drawString("СУПЕР-УДОБРЕНИЕ [Q]:", 722, 556);
            g.setFont(Constants.fontPlain(12));
            SpriteRenderer.drawWrappedString(g, plantFoodDescription(pt), 722, 578, 376, 17);

            g.setFont(Constants.fontBold(13));
            g.setColor(new Color(98, 72, 42));
            g.drawString("Открывается на этапе кампании: " + Math.max(1, pt.unlockLevel), 668, 650);
        } else {
            ZombieType[] zList = ZombieType.values();
            for (int i = 0; i < zList.length; i++) {
                ZombieType zt = zList[i];
                int col = i % 3;
                int row = i / 3;
                int cx = 44 + col * 184;
                int cy = 122 + row * 184;
                boolean sel = (zt == selectedAlmanacZombie);
                boolean hover = new Rectangle(cx, cy, 170, 168).contains(mouseX, mouseY);

                g.setColor(sel ? new Color(246, 232, 208) : Constants.PARCHMENT);
                g.fillRoundRect(cx, cy, 170, 168, 14, 14);
                g.setColor(sel ? new Color(206, 62, 52) : (hover ? new Color(255, 198, 68) : Constants.WOOD_BORDER));
                g.setStroke(new BasicStroke(sel ? 3.8f : 2f));
                g.drawRoundRect(cx, cy, 170, 168, 14, 14);

                double sc = zt == ZombieType.GARGANTUAR ? 0.80 : 0.98;
                SpriteRenderer.drawZombiePreview(g, zt, cx + 85, cy + 98, sc, uiAnimTime + i);
                g.setFont(Constants.fontBold(12));
                g.setColor(new Color(44, 32, 18));
                g.drawString(fitStringToWidth(g, zt.nameRu, 152), cx + 10, cy + 154);
            }

            ZombieType zt = selectedAlmanacZombie;
            g.setColor(Constants.PARCHMENT);
            g.fillRoundRect(648, 114, 482, 572, 18, 18);
            g.setColor(new Color(74, 82, 108));
            g.fillRoundRect(668, 134, 442, 232, 16, 16);
            double zSc = zt == ZombieType.GARGANTUAR ? 1.38 : 1.75;
            SpriteRenderer.drawZombiePreview(g, zt, 889, 286, zSc, uiAnimTime);

            g.setFont(Constants.fontBold(25));
            g.setColor(new Color(96, 32, 28));
            g.drawString(zt.nameRu, 668, 404);

            g.setFont(Constants.fontBold(15));
            g.setColor(new Color(128, 68, 22));
            String armorTxt = zt.armorHp > 0 ? (" + Броня: " + zt.armorHp) : "";
            g.drawString("Здоровье: " + zt.baseHp + armorTxt + "   •   Скорость: " + (int) zt.speedPxPerSec,
                668, 438);

            g.setFont(Constants.fontPlain(16));
            g.setColor(new Color(42, 34, 24));
            SpriteRenderer.drawWrappedString(g, zt.description + " " + zt.loreQuote, 668, 482, 440, 24);
        }

        drawButtons(g);
    }

    private String plantFoodDescription(PlantType pt) {
        return switch (pt) {
            case SUNFLOWER, TWIN_SUNFLOWER, SUN_SHROOM -> "Мгновенный фонтан из +150..+200 солнца!";
            case WALL_NUT -> "Стальная рыцарская броня на 7 000 единиц прочности!";
            case TORCHWOOD -> "Синее плазменное пламя НАВСЕГДА (урон гороха x3.0)!";
            case MELON_PULT -> "Ковровый арбузный обстрел по ВСЕМ зомби на экране!";
            case POTATO_MINE -> "Мгновенный взвод + 2 дополнительные мины на линии!";
            case CHOMPER -> "Мгновенно проглатывает до двух зомби на линии!";
            case CHERRY_BOMB, JALAPENO, SQUASH -> "Мгновенное взрывное растение (Удобрение не требуется).";
            default -> "Пулемётный шквал горошин на высокой скорости!";
        };
    }

    private void drawBattle(Graphics2D g) {
        if (world == null) return;

        AffineTransform preShake = g.getTransform();
        if (world.shakeTimer > 0.01) {
            double sx = Math.sin(uiAnimTime * 55.0) * world.shakeMagnitude;
            double sy = Math.cos(uiAnimTime * 48.0) * world.shakeMagnitude * 0.7;
            g.translate(sx, sy);
        }

        g.drawImage(SpriteRenderer.getLawnBackground(world.level.theme), 0, 0, null);

        // Red bowling crease line in Bowling mode!
        if (world.level.mode == LevelConfig.Mode.BOWLING) {
            int lineX = Constants.LAWN_X + 3 * Constants.CELL_W;
            g.setColor(new Color(232, 42, 38, 195));
            g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                10f, new float[]{12f, 10f}, 0f));
            g.drawLine(lineX, Constants.LAWN_Y + 4, lineX, Constants.LAWN_Y + Constants.LAWN_H - 4);
        }

        // Placement hover preview on lawn grid!
        drawGridHoverPreview(g);

        // Garden Rake trap!
        if (world.rakeActive && world.rakeRow >= 0) {
            SpriteRenderer.drawGardenRake(g, world.rakeX, Constants.cellCenterY(world.rakeRow));
        }

        boolean hpBars = profile.isShowHpBars();

        // Draw row by row for clean depth sorting!
        for (int r = 0; r < Constants.ROWS; r++) {
            for (int c = 0; c < Constants.COLS; c++) {
                Grave gr = world.graves[r][c];
                if (gr != null) SpriteRenderer.drawGrave(g, gr);
            }
            for (int c = 0; c < Constants.COLS; c++) {
                Plant p = world.plants[r][c];
                if (p != null) SpriteRenderer.drawPlant(g, p, hpBars);
            }
            if (world.mowers[r] != null) {
                SpriteRenderer.drawLawnmower(g, world.mowers[r]);
            }

            List<Zombie> rowZombies = new ArrayList<>();
            for (Zombie z : world.zombies) {
                if (z.row == r) rowZombies.add(z);
            }
            rowZombies.sort(Comparator.comparingDouble(z -> z.x));
            for (Zombie z : rowZombies) {
                SpriteRenderer.drawZombie(g, z, hpBars);
            }
        }

        for (Projectile pr : world.projectiles) {
            SpriteRenderer.drawProjectile(g, pr);
        }

        for (Particle pt : world.particles) {
            SpriteRenderer.drawParticle(g, pt);
        }

        for (SunOrb s : world.suns) {
            SpriteRenderer.drawSunOrb(g, s);
        }

        g.setTransform(preShake);

        // Top HUD
        drawTopHud(g);

        // Cursor attachment when holding Seed / Shovel / Plant Food
        drawCursorAttachment(g);

        // Banner announcement
        if (world.bannerTimer > 0 && !world.bannerText.isEmpty()) {
            g.setFont(Constants.fontBold(34));
            FontMetrics fm = g.getFontMetrics();
            int bx = (Constants.WIDTH - fm.stringWidth(world.bannerText)) / 2;
            drawShadowText(g, world.bannerText, bx, 390, world.bannerColor);
        }

        // Crazy Dave tip at start of level
        if (world.daveTimer > 0 && world.outcome == BattleWorld.Outcome.PLAYING) {
            SpriteRenderer.drawCrazyDave(g, 28, 636, world.level.daveQuote);
        }

        if (paused && world.outcome == BattleWorld.Outcome.PLAYING) {
            drawPauseModal(g);
        }

        if (world.outcome != BattleWorld.Outcome.PLAYING) {
            drawEndMatchModal(g);
        }
    }

    private void drawGridHoverPreview(Graphics2D g) {
        if (paused || world.outcome != BattleWorld.Outcome.PLAYING) return;
        int col = Constants.screenToCol(mouseX);
        int row = Constants.screenToRow(mouseY);
        if (row < 0 || col < 0) return;

        int rx = Constants.LAWN_X + col * Constants.CELL_W;
        int ry = Constants.LAWN_Y + row * Constants.CELL_H;

        if (world.shovelSelected) {
            Plant target = world.plants[row][col];
            g.setColor(new Color(255, 86, 68, 95));
            g.fillRoundRect(rx + 4, ry + 4, Constants.CELL_W - 8, Constants.CELL_H - 8, 12, 12);
            if (target != null) {
                int refund = ((int) Math.round(target.type.sunCost * profile.getShovelRefundRatio()) / 5) * 5;
                if (refund > 0) {
                    g.setFont(Constants.fontBold(13));
                    drawShadowText(g, "+" + refund + " солнца", rx + 8, ry + 24, new Color(255, 238, 92));
                }
            }
            return;
        }

        if (world.plantFoodSelected) {
            Plant target = world.plants[row][col];
            g.setColor(target != null ? new Color(92, 255, 108, 115) : new Color(255, 72, 62, 75));
            g.fillRoundRect(rx + 4, ry + 4, Constants.CELL_W - 8, Constants.CELL_H - 8, 12, 12);
            return;
        }

        if (world.selectedSlotIndex >= 0 && world.selectedSlotIndex < world.seedSlots.size()) {
            PlantType pt = world.seedSlots.get(world.selectedSlotIndex).type;
            boolean valid = world.canPlaceAt(row, col);

            g.setColor(valid ? new Color(130, 255, 120, 75) : new Color(255, 70, 60, 85));
            g.fillRoundRect(rx + 4, ry + 4, Constants.CELL_W - 8, Constants.CELL_H - 8, 12, 12);
            if (valid) {
                Composite old = g.getComposite();
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.55f));
                SpriteRenderer.drawPlantIcon(g, pt, Constants.cellCenterX(col), Constants.cellCenterY(row), 0.95, uiAnimTime);
                g.setComposite(old);
            }
        }
    }

    private void drawTopHud(Graphics2D g) {
        if (world.level.usesConveyor()) {
            drawWoodPanel(g, 14, 6, 782, 100);
            g.setColor(new Color(44, 48, 56));
            g.fillRoundRect(126, 14, 658, 82, 12, 12);
            g.setColor(new Color(88, 96, 110));
            for (int rx = 140; rx < 775; rx += 36) {
                int shift = (int) ((uiAnimTime * 42) % 36);
                g.drawLine(rx - shift, 16, rx - shift, 94);
            }
            SpriteRenderer.drawPlantIcon(g,
                world.level.mode == LevelConfig.Mode.BOWLING ? PlantType.BOWLING_NUT : PlantType.THREEPEATER,
                70, 56, 0.92, uiAnimTime);

            Graphics2D beltG = (Graphics2D) g.create();
            beltG.clipRect(128, 10, 654, 92);
            for (int i = 0; i < world.seedSlots.size(); i++) {
                BattleWorld.SeedSlot slot = world.seedSlots.get(i);
                drawSeedPacketCard(beltG, slot.type, (int) slot.beltX, 12,
                    true, world.selectedSlotIndex == i, 0.0, i + 1, true);
            }
            beltG.dispose();
        } else {
            drawWoodPanel(g, 14, 6, 786, 100);
            drawSunCounterBox(g, world.sun, world.sunBankPulse);

            int maxSlots = profile.getMaxSeedSlots();
            for (int i = 0; i < maxSlots; i++) {
                int sx = 132 + i * 67;
                if (i < world.seedSlots.size()) {
                    BattleWorld.SeedSlot slot = world.seedSlots.get(i);
                    drawSeedPacketCard(g, slot.type, sx, 12,
                        slot.isReady(world.sun),
                        world.selectedSlotIndex == i,
                        slot.cooldownFraction(),
                        i + 1,
                        false);
                } else {
                    g.setColor(new Color(44, 28, 16));
                    g.fillRoundRect(sx, 12, 62, 86, 9, 9);
                }
            }

            // Shovel box (shows 50% or Golden 75% refund!)
            boolean shSel = world.shovelSelected;
            boolean goldShovel = profile.hasShopGoldenShovel();
            g.setColor(shSel ? new Color(255, 226, 118) : new Color(64, 42, 24));
            g.fillRoundRect(738, 14, 56, 82, 12, 12);
            g.setColor(shSel ? new Color(255, 248, 180) : Constants.WOOD_LIGHT);
            g.setStroke(new BasicStroke(2.2f));
            g.drawRoundRect(738, 14, 56, 82, 12, 12);
            drawShovelIcon(g, 766, 48, goldShovel);
            g.setFont(Constants.fontBold(10));
            g.setColor(shSel ? new Color(62, 36, 12) : new Color(255, 232, 128));
            g.drawString(goldShovel ? "[S] 75%" : "[S] 50%", 745, 90);
        }

        // Plant Food Super-Boost Box [Q]!
        if (world.level.mode != LevelConfig.Mode.BOWLING) {
            boolean pfSel = world.plantFoodSelected;
            drawWoodPanel(g, 802, 6, 90, 100);
            g.setColor(pfSel ? new Color(92, 212, 68) : new Color(34, 56, 32));
            g.fillRoundRect(808, 12, 78, 86, 12, 12);
            g.setColor(world.plantFoodCount > 0 ? new Color(138, 255, 118) : new Color(82, 104, 80));
            g.setStroke(new BasicStroke(pfSel ? 3f : 1.8f));
            g.drawRoundRect(808, 12, 78, 86, 12, 12);

            SpriteRenderer.drawPlantFoodLeaf(g, 847, 44, 0.85);
            for (int p = 0; p < Constants.MAX_PLANT_FOOD; p++) {
                g.setColor(p < world.plantFoodCount ? new Color(108, 255, 88) : new Color(22, 34, 22));
                g.fillOval(815 + p * 17, 66, 12, 12);
                g.setColor(new Color(210, 255, 195));
                g.drawOval(815 + p * 17, 66, 12, 12);
            }
            g.setFont(Constants.fontBold(10));
            g.setColor(new Color(225, 255, 210));
            g.drawString("[Q] УЛЬТА", 818, 92);
        }

        // Right HUD Panel: Wave Progress Bar + Coins + [H] / [2x] / [II]
        drawWoodPanel(g, 898, 6, 274, 100);

        g.setFont(Constants.fontBold(12));
        String title = world.level.mode == LevelConfig.Mode.ENDLESS
            ? ("ВЫЖИВАНИЕ • ВОЛНА " + Math.max(1, world.currentWave))
            : ("УР. " + world.level.code + "  •  ВОЛНА " + Math.min(world.currentWave, world.level.totalWaves) + "/" + world.level.totalWaves);
        drawShadowText(g, fitStringToWidth(g, title, 254), 910, 27, new Color(255, 232, 126));

        // Progress bar
        int barX = 910;
        int barY = 35;
        int barW = 248;
        g.setColor(new Color(28, 34, 24));
        g.fillRoundRect(barX, barY, barW, 16, 8, 8);
        double prog = world.waveProgressFraction();
        int fillW = (int) (barW * prog);
        g.setColor(new Color(122, 228, 68));
        g.fillRoundRect(barX + (barW - fillW), barY + 2, fillW, 12, 6, 6);
        g.setColor(new Color(188, 164, 118));
        g.setStroke(new BasicStroke(1.5f));
        g.drawRoundRect(barX, barY, barW, 16, 8, 8);

        // Coins counter on bottom-left of right HUD panel!
        SpriteRenderer.drawCoinIcon(g, 922, 78, 10, true, uiAnimTime * 2.5);
        g.setFont(Constants.fontBold(14));
        drawShadowText(g, "$" + profile.getCoins(), 938, 83, new Color(255, 228, 88));

        // 3 compact utility buttons: [H] HP, [F] 1x/2x, [P] Pause
        drawHudMiniButton(g, 1022, 60, 46, 36, "HP", profile.isShowHpBars());
        drawHudMiniButton(g, 1072, 60, 46, 36, fastForward ? "2x" : "1x", fastForward);
        drawHudMiniButton(g, 1122, 60, 44, 36, "II", paused);
    }

    private void drawHudMiniButton(Graphics2D g, int x, int y, int w, int h, String label, boolean active) {
        g.setColor(active ? new Color(76, 174, 52) : new Color(92, 62, 36));
        g.fillRoundRect(x, y, w, h, 9, 9);
        g.setColor(new Color(235, 210, 152));
        g.setStroke(new BasicStroke(1.6f));
        g.drawRoundRect(x, y, w, h, 9, 9);
        g.setFont(Constants.fontBold(13));
        FontMetrics fm = g.getFontMetrics();
        drawShadowText(g, label, x + (w - fm.stringWidth(label)) / 2, y + 23, Color.WHITE);
    }

    private void drawSunCounterBox(Graphics2D g, int sunAmount, double pulse) {
        g.setColor(pulse > 0.2 ? new Color(84, 124, 36) : new Color(56, 36, 20));
        g.fillRoundRect(22, 12, 102, 86, 12, 12);
        g.setColor(Constants.WOOD_LIGHT);
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(22, 12, 102, 86, 12, 12);

        SpriteRenderer.drawSunIcon(g, 73, 43, 21 * (1.0 + pulse * 0.12), uiAnimTime * 0.45);

        g.setColor(new Color(246, 236, 198));
        g.fillRoundRect(28, 68, 90, 24, 8, 8);
        g.setFont(Constants.fontBold(16));
        String s = String.valueOf(sunAmount);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(42, 28, 12));
        g.drawString(s, 73 - fm.stringWidth(s) / 2, 86);
    }

    private void drawSeedPacketCard(Graphics2D g, PlantType pt, int x, int y,
                                    boolean usable, boolean selected, double cdProgress,
                                    int hotkeyNum, boolean hideCost) {
        int w = 62;
        int h = 86;
        g.setColor(usable ? new Color(236, 224, 186) : new Color(142, 134, 118));
        g.fillRoundRect(x, y, w, h, 9, 9);

        g.setColor(usable ? new Color(168, 212, 140) : new Color(106, 118, 102));
        g.fillRoundRect(x + 4, y + 14, w - 8, 48, 6, 6);

        SpriteRenderer.drawPlantIcon(g, pt, x + w / 2.0, y + 42, 0.68, 0.0);

        if (!hideCost) {
            g.setFont(Constants.fontBold(12));
            g.setColor(usable ? new Color(42, 28, 12) : new Color(82, 34, 28));
            String costStr = String.valueOf(pt.sunCost);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(costStr, x + w - fm.stringWidth(costStr) - 6, y + 80);
            SpriteRenderer.drawSunIcon(g, x + 13, y + 75, 6.2, 0.0);
        } else {
            g.setFont(Constants.fontBold(10));
            g.setColor(new Color(38, 82, 28));
            g.drawString("БЕСПЛ.", x + 10, y + 80);
        }

        if (hotkeyNum >= 1 && hotkeyNum <= 9) {
            g.setFont(Constants.fontBold(10));
            g.setColor(new Color(74, 56, 36));
            g.drawString(String.valueOf(hotkeyNum), x + 5, y + 12);
        }

        if (cdProgress > 0.001) {
            int ch = (int) (h * cdProgress);
            g.setColor(new Color(14, 16, 20, 155));
            g.fillRoundRect(x, y, w, ch, 9, 9);
        }

        g.setColor(selected ? new Color(118, 255, 88) : new Color(78, 52, 28));
        g.setStroke(new BasicStroke(selected ? 3.2f : 1.8f));
        g.drawRoundRect(x, y, w, h, 9, 9);
    }

    private void drawShovelIcon(Graphics2D g, int cx, int cy, boolean golden) {
        AffineTransform old = g.getTransform();
        g.translate(cx, cy);
        g.rotate(-0.55);
        g.setColor(golden ? new Color(218, 156, 36) : new Color(168, 114, 58));
        g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(0, -18, 0, 8);
        g.drawLine(-7, -18, 7, -18);
        g.setColor(golden ? new Color(255, 224, 62) : new Color(188, 198, 210));
        g.fillRoundRect(-10, 4, 20, 20, 8, 12);
        g.setColor(golden ? new Color(156, 98, 12) : new Color(86, 94, 104));
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(-10, 4, 20, 20, 8, 12);
        g.setTransform(old);
    }

    private void drawCursorAttachment(Graphics2D g) {
        if (paused || world.outcome != BattleWorld.Outcome.PLAYING) return;
        if (world.shovelSelected) {
            drawShovelIcon(g, (int) mouseX + 12, (int) mouseY - 8, profile.hasShopGoldenShovel());
        } else if (world.plantFoodSelected) {
            SpriteRenderer.drawPlantFoodLeaf(g, mouseX + 12, mouseY - 10, 1.0);
        } else if (world.selectedSlotIndex >= 0 && world.selectedSlotIndex < world.seedSlots.size()) {
            PlantType pt = world.seedSlots.get(world.selectedSlotIndex).type;
            SpriteRenderer.drawPlantIcon(g, pt, mouseX, mouseY, 0.85, uiAnimTime);
        }
    }

    private void drawPauseModal(Graphics2D g) {
        g.setColor(new Color(8, 12, 10, 175));
        g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);

        drawWoodPanel(g, Constants.WIDTH / 2 - 210, 184, 420, 340);
        g.setFont(Constants.fontBold(32));
        drawShadowText(g, "ПАУЗА", Constants.WIDTH / 2 - 60, 244, new Color(255, 232, 106));

        int cx = Constants.WIDTH / 2 - 140;
        drawModalButton(g, cx, 286, 280, 54, "Продолжить бой", new Color(64, 166, 48));
        drawModalButton(g, cx, 356, 280, 54, "Начать заново", new Color(178, 112, 36));
        drawModalButton(g, cx, 426, 280, 54, "Выйти в меню", new Color(148, 48, 44));
    }

    private void drawEndMatchModal(Graphics2D g) {
        g.setColor(new Color(8, 12, 10, 185));
        g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);

        drawWoodPanel(g, Constants.WIDTH / 2 - 280, 152, 560, 430);

        if (world.outcome == BattleWorld.Outcome.VICTORY) {
            g.setFont(Constants.fontBold(32));
            drawShadowText(g, "УРОВЕНЬ ПРОЙДЕН! (+" + world.level.rewardCoins + "$)",
                Constants.WIDTH / 2 - 215, 214, new Color(136, 246, 92));

            PlantType reward = world.level.rewardPlant;
            if (reward != null) {
                g.setFont(Constants.fontBold(18));
                drawShadowText(g, "ОТКРЫТО НОВОЕ РАСТЕНИЕ:", Constants.WIDTH / 2 - 142, 254, new Color(255, 232, 118));
                g.setColor(Constants.PARCHMENT);
                g.fillRoundRect(Constants.WIDTH / 2 - 220, 272, 440, 196, 16, 16);
                SpriteRenderer.drawPlantIcon(g, reward, Constants.WIDTH / 2.0 - 138, 368, 1.55, uiAnimTime);
                g.setFont(Constants.fontBold(21));
                g.setColor(new Color(44, 88, 28));
                g.drawString(reward.nameRu + " (" + reward.sunCost + " солнца)", Constants.WIDTH / 2 - 68, 316);
                g.setFont(Constants.fontPlain(14));
                g.setColor(new Color(42, 32, 22));
                SpriteRenderer.drawWrappedString(g, reward.description, Constants.WIDTH / 2 - 68, 348, 272, 20);
            } else if (world.level.id == Constants.TOTAL_ADVENTURE_LEVELS) {
                SpriteRenderer.drawGoldenTrophy(g, Constants.WIDTH / 2.0, 326, 2.0);
                g.setFont(Constants.fontBold(21));
                drawShadowText(g, "ВЫ ЗАВОЕВАЛИ ЗОЛОТОЙ ПОДСОЛНУХ!", Constants.WIDTH / 2 - 216, 428, new Color(255, 226, 72));
            } else {
                SpriteRenderer.drawPlantIcon(g, PlantType.TWIN_SUNFLOWER, Constants.WIDTH / 2.0, 342, 1.85, uiAnimTime);
                g.setFont(Constants.fontBold(19));
                drawShadowText(g, "Блестящая победа! Уничтожено зомби: " + world.zombiesKilledThisMatch,
                    Constants.WIDTH / 2 - 212, 434, Constants.PARCHMENT);
            }

            String nextLabel = (world.level.mode == LevelConfig.Mode.ADVENTURE
                && world.level.id < LevelConfig.ADVENTURE_LEVELS.size())
                ? "Следующий уровень →" : "Сыграть ещё раз";
            drawModalButton(g, Constants.WIDTH / 2 - 220, 498, 210, 56, nextLabel, new Color(66, 168, 48));
            drawModalButton(g, Constants.WIDTH / 2 + 10, 498, 210, 56, "В главное меню", Constants.WOOD_MID);
        } else {
            g.setFont(Constants.fontBold(32));
            drawShadowText(g, "ЗОМБИ СЪЕЛИ ВАШИ МОЗГИ!", Constants.WIDTH / 2 - 238, 222, new Color(128, 236, 98));
            SpriteRenderer.drawZombiePreview(g, ZombieType.CONEHEAD, Constants.WIDTH / 2.0, 368, 1.70, uiAnimTime);
            g.setFont(Constants.fontPlain(14));
            g.setColor(Constants.PARCHMENT);
            g.drawString("Волна: " + world.currentWave + "  •  Побеждено: " + world.zombiesKilledThisMatch
                + "  •  Совет: в меню можно включить «Лёгкую» сложность!",
                Constants.WIDTH / 2 - 258, 458);

            drawModalButton(g, Constants.WIDTH / 2 - 220, 498, 210, 56, "Попробовать снова", new Color(66, 162, 48));
            drawModalButton(g, Constants.WIDTH / 2 + 10, 498, 210, 56, "В главное меню", Constants.WOOD_MID);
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
            g.setFont(Constants.fontBold(r.height >= 46 ? 15 : 13));
            FontMetrics fm = g.getFontMetrics();
            int tx = r.x + (r.width - fm.stringWidth(btn.label)) / 2;
            int ty = r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2;
            drawShadowText(g, btn.label, tx, ty, Color.WHITE);
        } else {
            g.setFont(Constants.fontBold(r.width < 260 ? 16 : 19));
            drawShadowText(g, fitStringToWidth(g, btn.label, r.width - 28), r.x + 16, r.y + 30, Color.WHITE);
            g.setFont(Constants.fontPlain(r.width < 260 ? 12 : 13));
            g.setColor(new Color(248, 240, 212));
            g.drawString(fitStringToWidth(g, btn.subLabel, r.width - 28), r.x + 16, r.y + 53);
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
