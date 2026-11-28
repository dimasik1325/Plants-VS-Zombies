package pvz.ui;

import pvz.core.AssetLoader;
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
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class GamePanel extends JPanel {
    private static final long serialVersionUID = 1L;

    public enum Screen {
        MAIN_MENU,
        LEVEL_SELECT,
        SHOP,
        ZEN_GARDEN,
        ACHIEVEMENTS,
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
    private PlantType selectedAlmanacPlant = PlantType.CATTAIL;
    private ZombieType selectedAlmanacZombie = ZombieType.DR_ZOMBOSS;

    // Zen Garden interactive state (tool: 1 = Watering Can, 2 = Fertilizer, 3 = Phonograph)
    private int zenSelectedTool = 1;
    private String zenToast = "Ухаживайте за растениями Лейкой, Удобрением и Граммофоном — получайте золотые монеты!";
    private double zenToastTimer = 0.0;
    private final List<Particle> zenParticles = new ArrayList<>();
    private final Random uiRng = new Random();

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

    public void setScreenForPreview(Screen screen) {
        this.screen = screen;
        if (screen == Screen.SEED_CHOOSER && pendingLevel == null) {
            prepareLevel(LevelConfig.ADVENTURE_LEVELS.get(7));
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
        if (zenToastTimer > 0) zenToastTimer = Math.max(0.0, zenToastTimer - Constants.DT);
        zenParticles.removeIf(p -> !p.update(Constants.DT));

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
                int bx = 640;
                int bw = 504;

                GameProfile.Difficulty curDiff = profile.getDifficulty();
                GameProfile.Difficulty[] diffs = GameProfile.Difficulty.values();
                for (int i = 0; i < diffs.length; i++) {
                    GameProfile.Difficulty d = diffs[i];
                    boolean sel = (d == curDiff);
                    Color c = sel ? new Color(72, 168, 52) : new Color(78, 58, 38);
                    activeButtons.add(new UiButton("diff_" + d.name(), bx + i * 170, 114, 162, 34,
                        (sel ? "★ " : "") + d.labelRu, null, c));
                }

                activeButtons.add(new UiButton("menu_adventure", bx, 156, bw, 68,
                    "ПРИКЛЮЧЕНИЕ 3.0 (15 ЭТАПОВ • 4 МИРА)",
                    "Этап " + profile.getUnlockedAdventureLevel() + "/" + Constants.TOTAL_ADVENTURE_LEVELS
                        + "  •  День, Ночь, Бассейн и Крыша!",
                    new Color(56, 158, 44)));

                activeButtons.add(new UiButton("menu_boss", bx, 232, bw, 62,
                    "БОСС: МЕСТЬ ДОКТОРА ЗОМБОССА!",
                    "Битва с гигантским Меха-Роботом на Крыше!",
                    new Color(156, 52, 132)));

                activeButtons.add(new UiButton("menu_zen", bx, 302, 246, 66,
                    "САД ДЗЕН (" + profile.countPlantedZenPots() + "/8)",
                    "Ростков: " + profile.getZenSprouts() + " • Оранжерея",
                    new Color(44, 148, 108)));

                activeButtons.add(new UiButton("menu_shop", bx + 258, 302, 246, 66,
                    "МАГАЗИН ($" + profile.getCoins() + ")",
                    "9-й слот, Лопата, Грабли!",
                    new Color(192, 128, 28)));

                activeButtons.add(new UiButton("menu_conveyor", bx, 376, 246, 64,
                    "КОНВЕЙЕР-БАССЕЙН",
                    "Камыш и Ледяной арбуз!",
                    new Color(42, 128, 184)));

                activeButtons.add(new UiButton("menu_bowling", bx + 258, 376, 246, 64,
                    "БОУЛИНГ ОРЕХАМИ",
                    "Рикошеты и страйки!",
                    new Color(168, 56, 52)));

                activeButtons.add(new UiButton("menu_endless", bx, 448, 246, 64,
                    "ВЫЖИВАНИЕ",
                    "Рекорд волн: " + profile.getBestEndlessWave(),
                    new Color(172, 92, 34)));

                activeButtons.add(new UiButton("menu_almanac", bx + 258, 448, 246, 64,
                    "АЛЬМАНАХ 3.0",
                    "22 растения и 13 зомби",
                    new Color(104, 72, 156)));

                activeButtons.add(new UiButton("menu_achievements", bx, 520, bw, 58,
                    "ЗАЛ ДОСТИЖЕНИЙ  (" + profile.getUnlockedAchievementCount() + " / " + GameProfile.Achievement.values().length + ")",
                    "Медали, подвиги и денежные награды за мастерство!",
                    new Color(168, 124, 32)));

                activeButtons.add(new UiButton("toggle_sfx", 24, 676, 128, 42,
                    profile.isSoundEnabled() ? "Звук: ВКЛ" : "Звук: ВЫКЛ", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("toggle_music", 160, 676, 144, 42,
                    profile.isMusicEnabled() ? "Музыка: ВКЛ" : "Музыка: ВЫКЛ", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("toggle_autosun", 312, 676, 178, 42,
                    profile.isAutoCollectSun() ? "Авто-сбор: ВКЛ" : "Авто-сбор: ВЫКЛ", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("toggle_hpbars", 498, 676, 162, 42,
                    profile.isShowHpBars() ? "Полоски HP: ВКЛ" : "Полоски HP: ВЫКЛ", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("toggle_hd", 668, 676, 196, 42,
                    profile.isHdGraphics() ? "[G] HD-Арт: ВКЛ" : "[G] HD-Арт: ВЫКЛ", null,
                    profile.isHdGraphics() ? new Color(56, 138, 168) : Constants.WOOD_MID));
                activeButtons.add(new UiButton("menu_exit", 1024, 676, 120, 42,
                    "Выход", null, new Color(138, 44, 42)));
            }

            case LEVEL_SELECT -> {
                activeButtons.add(new UiButton("back_menu", 28, 18, 148, 44,
                    "← В меню", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("menu_zen", 598, 18, 174, 44,
                    "Сад Дзен (" + profile.countPlantedZenPots() + "/8)", null, new Color(44, 148, 108)));
                activeButtons.add(new UiButton("open_shop", 780, 18, 182, 44,
                    "Магазин ($" + profile.getCoins() + ")", null, new Color(188, 126, 26)));
                if (profile.getUnlockedAdventureLevel() < Constants.TOTAL_ADVENTURE_LEVELS) {
                    activeButtons.add(new UiButton("unlock_all", 970, 18, 184, 44,
                        "Открыть все 15 ур.", null, new Color(158, 96, 36)));
                }

                // 5x3 grid of 15 campaign stages!
                for (int i = 0; i < LevelConfig.ADVENTURE_LEVELS.size(); i++) {
                    LevelConfig lv = LevelConfig.ADVENTURE_LEVELS.get(i);
                    int col = i % 5;
                    int row = i / 5;
                    int cx = 28 + col * 226;
                    int cy = 80 + row * 172;
                    boolean unlocked = lv.id <= profile.getUnlockedAdventureLevel();
                    Color colBg = switch (lv.theme) {
                        case DAY -> new Color(58, 146, 48);
                        case NIGHT -> new Color(54, 58, 118);
                        case POOL -> new Color(28, 136, 178);
                        case ROOF -> lv.hasZombossBoss ? new Color(148, 46, 118) : new Color(168, 76, 46);
                    };
                    if (!unlocked) colBg = new Color(72, 74, 80);
                    activeButtons.add(new UiButton("level_" + lv.id, cx, cy, 214, 160,
                        "Ур. " + lv.code, lv.titleRu, colBg));
                }

                // 4 quick-launch mini-games along bottom!
                activeButtons.add(new UiButton("menu_conveyor", 28, 610, 272, 98,
                    "КОНВЕЙЕР-БАССЕЙН",
                    "Камыш и Арбузы бесплатно!",
                    new Color(44, 126, 178)));
                activeButtons.add(new UiButton("menu_bowling", 312, 610, 272, 98,
                    "БОУЛИНГ ОРЕХАМИ",
                    "Рикошеты и взрыв-орехи!",
                    new Color(168, 56, 52)));
                activeButtons.add(new UiButton("menu_endless", 596, 610, 272, 98,
                    "ВЫЖИВАНИЕ 3.0",
                    "Рекорд волн: " + profile.getBestEndlessWave(),
                    new Color(172, 92, 34)));
                activeButtons.add(new UiButton("menu_boss", 880, 610, 272, 98,
                    "БОСС: Д-Р ЗОМБОСС!",
                    "Схватка с гигантским Мехом!",
                    new Color(148, 48, 126)));
            }

            case SHOP -> {
                activeButtons.add(new UiButton("back_menu", 30, 24, 165, 48,
                    "← В меню", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("menu_zen", 690, 24, 198, 48,
                    "В Сад Дзен →", null, new Color(44, 148, 108)));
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

            case ZEN_GARDEN -> {
                activeButtons.add(new UiButton("back_menu", 26, 20, 154, 46,
                    "← В меню", null, Constants.WOOD_MID));
                activeButtons.add(new UiButton("zen_plant_free", 480, 20, 310, 46,
                    "Посадить росток (есть: " + profile.getZenSprouts() + ")", null,
                    profile.getZenSprouts() > 0 ? new Color(56, 164, 62) : new Color(92, 86, 78)));
                activeButtons.add(new UiButton("zen_buy_sprout", 802, 20, 350, 46,
                    "Купить таинственный росток ($120)", null,
                    profile.getCoins() >= 120 ? new Color(188, 126, 26) : new Color(108, 82, 68)));

                // 3 Care Tools!
                activeButtons.add(new UiButton("zen_tool_1", 26, 82, 236, 50,
                    (zenSelectedTool == 1 ? "★ " : "") + "[1] ЛЕЙКА (ПОЛИВ)", null,
                    zenSelectedTool == 1 ? new Color(42, 148, 206) : Constants.WOOD_MID));
                activeButtons.add(new UiButton("zen_tool_2", 274, 82, 256, 50,
                    (zenSelectedTool == 2 ? "★ " : "") + "[2] УДОБРЕНИЕ (РОСТ)", null,
                    zenSelectedTool == 2 ? new Color(68, 168, 52) : Constants.WOOD_MID));
                activeButtons.add(new UiButton("zen_tool_3", 542, 82, 276, 50,
                    (zenSelectedTool == 3 ? "★ " : "") + "[3] ГРАММОФОН (МУЗЫКА)", null,
                    zenSelectedTool == 3 ? new Color(168, 86, 184) : Constants.WOOD_MID));
                activeButtons.add(new UiButton("zen_refresh_needs", 832, 82, 320, 50,
                    "Новый день в Саду (обновить уход)", null, new Color(132, 94, 44)));
            }

            case ACHIEVEMENTS -> {
                activeButtons.add(new UiButton("back_menu", 28, 20, 160, 46,
                    "← В меню", null, Constants.WOOD_MID));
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
                activeButtons.add(new UiButton("alm_plants", 620, 22, 260, 46,
                    "РАСТЕНИЯ (22)", null,
                    !almanacShowZombies ? new Color(68, 164, 48) : Constants.WOOD_MID));
                activeButtons.add(new UiButton("alm_zombies", 894, 22, 258, 46,
                    "ЗОМБИ И БОСС (13)", null,
                    almanacShowZombies ? new Color(164, 62, 58) : Constants.WOOD_MID));
            }

            case BATTLE -> {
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

        PlantType[] priority;
        if (level.theme == LevelConfig.Theme.POOL) {
            priority = new PlantType[]{
                PlantType.LILY_PAD, PlantType.TWIN_SUNFLOWER, PlantType.SUNFLOWER,
                PlantType.CATTAIL, PlantType.WINTER_MELON, PlantType.TANGLE_KELP,
                PlantType.SPIKEWEED, PlantType.THREEPEATER, PlantType.TORCHWOOD,
                PlantType.PEASHOOTER, PlantType.SNOW_PEA, PlantType.WALL_NUT
            };
        } else if (level.hasZombossBoss || level.theme == LevelConfig.Theme.ROOF) {
            priority = new PlantType[]{
                PlantType.TWIN_SUNFLOWER, PlantType.SUNFLOWER, PlantType.WINTER_MELON,
                PlantType.MELON_PULT, PlantType.JALAPENO, PlantType.SNOW_PEA,
                PlantType.SPIKEWEED, PlantType.DOOM_SHROOM, PlantType.THREEPEATER,
                PlantType.TORCHWOOD, PlantType.WALL_NUT
            };
        } else if (level.theme == LevelConfig.Theme.NIGHT) {
            priority = new PlantType[]{
                PlantType.SUN_SHROOM, PlantType.PUFF_SHROOM, PlantType.SUNFLOWER,
                PlantType.PEASHOOTER, PlantType.SNOW_PEA, PlantType.WALL_NUT,
                PlantType.SQUASH, PlantType.CHERRY_BOMB, PlantType.REPEATER,
                PlantType.TORCHWOOD
            };
        } else {
            priority = new PlantType[]{
                PlantType.SUNFLOWER, PlantType.TWIN_SUNFLOWER, PlantType.PEASHOOTER,
                PlantType.SNOW_PEA, PlantType.WALL_NUT, PlantType.POTATO_MINE,
                PlantType.SQUASH, PlantType.CHERRY_BOMB, PlantType.REPEATER
            };
        }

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
        if (code == KeyEvent.VK_G) {
            profile.setHdGraphics(!profile.isHdGraphics());
            SoundEngine.play(SoundEngine.Sfx.CLICK);
            rebuildButtons();
            return;
        }

        if (screen == Screen.ZEN_GARDEN) {
            if (code == KeyEvent.VK_1) { zenSelectedTool = 1; rebuildButtons(); return; }
            if (code == KeyEvent.VK_2) { zenSelectedTool = 2; rebuildButtons(); return; }
            if (code == KeyEvent.VK_3) { zenSelectedTool = 3; rebuildButtons(); return; }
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
            selectSeedSlot(code - KeyEvent.VK_1);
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
        } else if (screen == Screen.ZEN_GARDEN) {
            handleZenGardenPotClick();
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
            case "menu_boss" -> {
                SoundEngine.play(SoundEngine.Sfx.SIREN);
                prepareLevel(LevelConfig.createZombossRevenge());
            }
            case "menu_zen" -> {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                screen = Screen.ZEN_GARDEN;
                rebuildButtons();
            }
            case "menu_achievements" -> {
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                screen = Screen.ACHIEVEMENTS;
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
            case "zen_plant_free" -> {
                plantRandomSproutInZen(false);
            }
            case "zen_buy_sprout" -> {
                if (profile.findEmptyZenPot() >= 0 && profile.trySpendCoins(120)) {
                    profile.addZenSprout();
                    plantRandomSproutInZen(true);
                } else {
                    zenToast = profile.findEmptyZenPot() < 0
                        ? "Все 8 горшков в Оранжерее уже заняты цветущими растениями!"
                        : "Нужно $120 монет для покупки таинственного ростка!";
                    zenToastTimer = 3.5;
                    SoundEngine.play(SoundEngine.Sfx.CLICK);
                }
            }
            case "zen_tool_1" -> { zenSelectedTool = 1; SoundEngine.play(SoundEngine.Sfx.CLICK); rebuildButtons(); }
            case "zen_tool_2" -> { zenSelectedTool = 2; SoundEngine.play(SoundEngine.Sfx.CLICK); rebuildButtons(); }
            case "zen_tool_3" -> { zenSelectedTool = 3; SoundEngine.play(SoundEngine.Sfx.CLICK); rebuildButtons(); }
            case "zen_refresh_needs" -> {
                profile.refreshZenNeeds();
                zenToast = "Наступил новый солнечный день — растения снова ждут полива и музыки!";
                zenToastTimer = 3.5;
                SoundEngine.play(SoundEngine.Sfx.POWERUP);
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
            case "toggle_hd" -> {
                profile.setHdGraphics(!profile.isHdGraphics());
                SoundEngine.play(SoundEngine.Sfx.CLICK);
                rebuildButtons();
            }
            case "menu_exit" -> System.exit(0);
        }
    }

    private void plantRandomSproutInZen(boolean purchased) {
        int slot = profile.findEmptyZenPot();
        if (slot < 0) {
            zenToast = "Все 8 горшков уже засажены! Ухаживайте за ними ради монет!";
            zenToastTimer = 3.5;
            SoundEngine.play(SoundEngine.Sfx.CLICK);
            return;
        }
        List<PlantType> reg = PlantType.regularPlants();
        PlantType pick = reg.get(uiRng.nextInt(reg.size()));
        if (profile.plantZenSprout(slot, pick.name())) {
            SoundEngine.play(SoundEngine.Sfx.PLANT);
            zenToast = "Посажен новый питомец в горшок #" + (slot + 1) + ": " + pick.nameRu + "!";
            zenToastTimer = 3.5;
            rebuildButtons();
        } else if (!purchased) {
            zenToast = "Ростков пока нет — выбивайте их в бою или купите таинственный росток за $120!";
            zenToastTimer = 3.5;
            SoundEngine.play(SoundEngine.Sfx.CLICK);
        }
    }

    private void handleZenGardenPotClick() {
        for (int i = 0; i < Constants.ZEN_POTS; i++) {
            int col = i % 4;
            int row = i / 4;
            int px = 56 + col * 276;
            int py = 166 + row * 242;
            Rectangle potRect = new Rectangle(px, py, 240, 214);
            if (potRect.contains(mouseX, mouseY)) {
                String pName = profile.getZenPlantName(i);
                if (pName == null || pName.isEmpty()) {
                    plantRandomSproutInZen(false);
                    return;
                }
                int reward = profile.careZenPot(i, zenSelectedTool);
                if (reward > 0) {
                    SoundEngine.play(zenSelectedTool == 1 ? SoundEngine.Sfx.SPLASH : SoundEngine.Sfx.COIN);
                    zenParticles.add(Particle.textPopup(px + 120, py + 54,
                        "+$" + reward + " МОНЕТ!", new Color(255, 234, 72), 20));
                    for (int k = 0; k < 10; k++) {
                        double ang = uiRng.nextDouble() * Math.PI * 2;
                        zenParticles.add(new Particle(Particle.Kind.SPARKLE, px + 120, py + 95,
                            Math.cos(ang) * 75, Math.sin(ang) * 75 - 20, 60, 7, 0.65,
                            new Color(255, 238, 98), null));
                    }
                    zenToast = "Растение расцветает и дарит вам +$" + reward + " золотых монет!";
                    zenToastTimer = 3.5;
                    rebuildButtons();
                } else {
                    int need = profile.getZenNeed(i);
                    String needLabel = switch (need) {
                        case 1 -> "Лейку [1]";
                        case 2 -> "Удобрение [2]";
                        case 3 -> "Граммофон [3]";
                        default -> "новый день («Новый день в Саду»)";
                    };
                    zenToast = need == 0
                        ? "Это растение уже полностью счастливо! Нажмите «Новый день в Саду» для нового цикла."
                        : "Этому растению сейчас хочется: " + needLabel + "!";
                    zenToastTimer = 3.2;
                    SoundEngine.play(SoundEngine.Sfx.CLICK);
                }
                return;
            }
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
        // 8x3 compact seed grid supporting up to 24 plants!
        for (int i = 0; i < pool.size(); i++) {
            PlantType pt = pool.get(i);
            int col = i % 8;
            int row = i / 8;
            int cx = 36 + col * 90;
            int cy = 192 + row * 144;
            if (new Rectangle(cx, cy, 84, 132).contains(mouseX, mouseY)) {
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
            // 6x4 grid for 22 regular plants!
            for (int i = 0; i < list.size(); i++) {
                int col = i % 6;
                int row = i / 6;
                int cx = 38 + col * 93;
                int cy = 108 + row * 144;
                if (new Rectangle(cx, cy, 86, 134).contains(mouseX, mouseY)) {
                    selectedAlmanacPlant = list.get(i);
                    SoundEngine.play(SoundEngine.Sfx.CLICK);
                    return;
                }
            }
        } else {
            ZombieType[] zList = ZombieType.values();
            // 4x4 grid for 13 zombies!
            for (int i = 0; i < zList.length; i++) {
                int col = i % 4;
                int row = i / 4;
                int cx = 38 + col * 140;
                int cy = 108 + row * 144;
                if (new Rectangle(cx, cy, 132, 134).contains(mouseX, mouseY)) {
                    selectedAlmanacZombie = zList[i];
                    SoundEngine.play(SoundEngine.Sfx.CLICK);
                    return;
                }
            }
        }
    }

    private void handleBattleClick(MouseEvent e) {
        if (world == null) return;

        if (e.getButton() == MouseEvent.BUTTON3) {
            if (world.selectedSlotIndex >= 0 || world.shovelSelected || world.plantFoodSelected) {
                world.clearToolsSelection();
            } else if (!world.level.usesConveyor()) {
                world.shovelSelected = true;
            }
            SoundEngine.play(SoundEngine.Sfx.CLICK);
            return;
        }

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

        // Top-right HUD control buttons: HD [G], HP [H], Speed [F], Pause [P]
        if (new Rectangle(976, 60, 42, 36).contains(mouseX, mouseY)) {
            profile.setHdGraphics(!profile.isHdGraphics());
            SoundEngine.play(SoundEngine.Sfx.CLICK);
            return;
        }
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

        if (world.daveTimer > 0 && new Rectangle(28, 632, 680, 92).contains(mouseX, mouseY)) {
            world.daveTimer = 0;
            return;
        }

        if (world.tryCollectOrbAt(mouseX, mouseY, 44.0)) {
            return;
        }

        for (int i = 0; i < world.seedSlots.size(); i++) {
            BattleWorld.SeedSlot slot = world.seedSlots.get(i);
            int sx = world.level.usesConveyor() ? (int) slot.beltX : (132 + i * 67);
            if (new Rectangle(sx, 12, 62, 86).contains(mouseX, mouseY)) {
                selectSeedSlot(i);
                return;
            }
        }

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
            case ZEN_GARDEN -> drawZenGarden(g);
            case ACHIEVEMENTS -> drawAchievements(g);
            case SEED_CHOOSER -> drawSeedChooser(g);
            case ALMANAC -> drawAlmanac(g);
            case BATTLE -> drawBattle(g);
        }

        g.dispose();
    }

    private void drawMainMenu(Graphics2D g) {
        BufferedImage hero = profile.isHdGraphics() ? AssetLoader.get("menu_hero.jpg") : null;
        if (hero != null) {
            g.drawImage(hero, 0, 0, Constants.WIDTH, Constants.HEIGHT, null);
        } else {
            g.drawImage(SpriteRenderer.getLawnBackground(LevelConfig.Theme.POOL), 0, 0, null);
            SpriteRenderer.drawAnimatedPoolRipples(g, uiAnimTime, true);
            SpriteRenderer.drawLilyPad(g, Constants.cellCenterX(1), Constants.cellCenterY(1), uiAnimTime);
            SpriteRenderer.drawPlantIcon(g, PlantType.CATTAIL, Constants.cellCenterX(1), Constants.cellCenterY(1), 1.08, uiAnimTime);
            SpriteRenderer.drawPlantIcon(g, PlantType.WINTER_MELON, Constants.cellCenterX(0), Constants.cellCenterY(3), 1.08, uiAnimTime);
            SpriteRenderer.drawZombiePreview(g, ZombieType.ZOMBONI, 520, Constants.cellCenterY(3), 0.96, uiAnimTime);
        }

        // Smooth dark right-side gradient so buttons gleam cleanly over the HD illustration!
        g.setPaint(new GradientPaint(520, 0, new Color(10, 16, 12, 30), 720, 0, new Color(12, 18, 14, 222)));
        g.fillRect(500, 0, Constants.WIDTH - 500, Constants.HEIGHT);

        // Title Signboard
        drawWoodPanel(g, 24, 18, 594, 144);
        SpriteRenderer.drawSunIcon(g, 82, 88, 34, uiAnimTime * 0.4);
        g.setFont(Constants.fontBold(32));
        drawShadowText(g, "PLANTS vs. ZOMBIES 3.0", 132, 66, new Color(132, 246, 78));
        g.setFont(Constants.fontBold(13));
        drawShadowText(g, "DELUXE ILLUSTRATED  •  БАССЕЙН, КРЫША И БОСС!", 134, 94, new Color(255, 228, 96));
        g.setFont(Constants.fontPlain(12));
        g.setColor(new Color(238, 230, 206));
        g.drawString("HD-Арт [G] • 22 растения • 13 зомби • Сад Дзен • 12 Достижений", 134, 120);
        g.setColor(new Color(255, 226, 88));
        g.drawString("Монеты: $" + profile.getCoins()
            + "   •   Ростки Дзен: " + profile.getZenSprouts()
            + "   •   Достижения: " + profile.getUnlockedAchievementCount() + "/12", 134, 144);

        // Top-right badge
        drawWoodPanel(g, 640, 18, 504, 86);
        BufferedImage zombossBadge = AssetLoader.get("dr_zomboss.png");
        if (profile.hasGoldenTrophy()) {
            SpriteRenderer.drawGoldenTrophy(g, 686, 62, 1.15);
            g.setFont(Constants.fontBold(17));
            drawShadowText(g, "ЗОЛОТОЙ ПОДСОЛНУХ 3.0 ЗАВОЁВАН!", 726, 54, new Color(255, 226, 74));
            g.setFont(Constants.fontPlain(12));
            g.setColor(Constants.PARCHMENT);
            g.drawString("Зомбосс повержен! Выращивайте Сад Дзен и бейте рекорды!", 726, 78);
        } else {
            if (zombossBadge != null) {
                g.drawImage(zombossBadge, 650, 25, 70, 70, null);
            } else {
                SpriteRenderer.drawPlantFoodLeaf(g, 682, 60, 1.2);
            }
            g.setFont(Constants.fontBold(16));
            drawShadowText(g, "МАСШТАБНОЕ ОБНОВЛЕНИЕ 3.0:", 730, 46, new Color(152, 248, 118));
            g.setFont(Constants.fontPlain(12));
            g.setColor(Constants.PARCHMENT);
            g.drawString("• 4 Мира (Бассейн с водой + Крыша) и Босс Доктор Зомбосс!", 730, 68);
            g.drawString("• Кувшинка, Кошка-камыш, Гриб Судьбы, Ледяной Арбуз + Сад Дзен!", 730, 88);
        }

        // Compact Crazy Dave card on bottom-left (above toggle buttons!)
        drawWoodPanel(g, 24, 560, 594, 98);
        BufferedImage daveImg = AssetLoader.get("crazy_dave.png");
        if (daveImg != null) {
            g.drawImage(daveImg, 34, 569, 80, 80, null);
        } else {
            SpriteRenderer.drawPlantIcon(g, PlantType.SUNFLOWER, 72, 610, 0.95, uiAnimTime);
        }
        g.setFont(Constants.fontBold(14));
        drawShadowText(g, "Безумный Дэйв:", 124, 586, new Color(255, 224, 96));
        g.setFont(Constants.fontPlain(13));
        g.setColor(Constants.PARCHMENT);
        SpriteRenderer.drawWrappedString(g,
            "Ваби-вабо! Я украсил игру фирменными картинками, открыл Бассейн, Оранжерею Дзен и заселил на Крышу самого Доктора Зомбосса!",
            124, 607, 480, 18);

        drawButtons(g);
    }

    private void drawLevelSelect(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, new Color(26, 44, 34), 0, Constants.HEIGHT, new Color(14, 22, 18)));
        g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);

        g.setFont(Constants.fontBold(22));
        drawShadowText(g, "КАРТА КАМПАНИИ 3.0", 188, 44, new Color(255, 232, 110));
        g.setFont(Constants.fontPlain(11));
        g.setColor(new Color(205, 228, 205));
        g.drawString("15 этапов • День, Ночь, Бассейн и Крыша!", 188, 63);

        for (UiButton btn : activeButtons) {
            if (!btn.id.startsWith("level_")) continue;
            int lvId = Integer.parseInt(btn.id.substring(6));
            LevelConfig lv = LevelConfig.ADVENTURE_LEVELS.get(lvId - 1);
            boolean unlocked = lv.id <= profile.getUnlockedAdventureLevel();
            boolean completed = lv.id < profile.getUnlockedAdventureLevel() || profile.hasGoldenTrophy();
            boolean hover = unlocked && btn.rect.contains(mouseX, mouseY);

            Rectangle r = btn.rect;
            g.setColor(new Color(0, 0, 0, 95));
            g.fillRoundRect(r.x + 3, r.y + 5, r.width, r.height, 16, 16);

            g.setColor(hover ? btn.baseColor.brighter() : btn.baseColor);
            g.fillRoundRect(r.x, r.y, r.width, r.height, 16, 16);
            g.setColor(unlocked ? new Color(245, 222, 142) : new Color(120, 120, 128));
            g.setStroke(new BasicStroke(hover ? 3.0f : 1.8f));
            g.drawRoundRect(r.x, r.y, r.width, r.height, 16, 16);

            g.setFont(Constants.fontBold(16));
            drawShadowText(g, btn.label + (completed ? " ✓" : ""), r.x + 12, r.y + 24, Color.WHITE);
            g.setFont(Constants.fontBold(12));
            g.setColor(new Color(255, 238, 158));
            g.drawString(fitStringToWidth(g, lv.titleRu, r.width - 20), r.x + 12, r.y + 42);

            g.setFont(Constants.fontPlain(11));
            g.setColor(new Color(234, 240, 242));
            g.drawString(fitStringToWidth(g, lv.theme.titleRu, r.width - 20), r.x + 12, r.y + 58);

            if (lv.hasZombossBoss) {
                BufferedImage zb = AssetLoader.get("dr_zomboss.png");
                if (zb != null) {
                    g.drawImage(zb, r.x + 132, r.y + 68, 68, 68, null);
                } else {
                    SpriteRenderer.drawZombiePreview(g, ZombieType.DR_ZOMBOSS, r.x + 160, r.y + 124, 0.42, uiAnimTime);
                }
            } else {
                ZombieType showcaseZ = lv.zombiePool.get(lv.zombiePool.size() - 1);
                double zScale = showcaseZ == ZombieType.GARGANTUAR ? 0.58 : (showcaseZ == ZombieType.ZOMBONI ? 0.62 : 0.72);
                SpriteRenderer.drawZombiePreview(g, showcaseZ, r.x + 158, r.y + 114, zScale, uiAnimTime + lv.id);
            }

            if (lv.rewardPlant != null) {
                SpriteRenderer.drawPlantIcon(g, lv.rewardPlant, r.x + 48, r.y + 108, 0.76, uiAnimTime);
                g.setFont(Constants.fontPlain(11));
                g.setColor(new Color(220, 255, 200));
                g.drawString("Награда: " + fitStringToWidth(g, lv.rewardPlant.nameRu, 136), r.x + 10, r.y + 149);
            } else {
                SpriteRenderer.drawGoldenTrophy(g, r.x + 48, r.y + 108, 0.85);
                g.setFont(Constants.fontBold(11));
                g.setColor(new Color(255, 232, 92));
                g.drawString("ФИНАЛ: Золотой Трофей!", r.x + 10, r.y + 149);
            }

            if (!unlocked) {
                g.setColor(new Color(12, 12, 16, 160));
                g.fillRoundRect(r.x, r.y, r.width, r.height, 16, 16);
                g.setFont(Constants.fontBold(16));
                drawShadowText(g, "ЗАКРЫТО", r.x + 62, r.y + 92, new Color(220, 220, 226));
            }
        }

        for (UiButton btn : activeButtons) {
            if (!btn.id.startsWith("level_")) {
                drawSingleButton(g, btn);
            }
        }
    }

    private void drawZenGarden(Graphics2D g) {
        BufferedImage zenBg = profile.isHdGraphics() ? AssetLoader.get("zen_garden.jpg") : null;
        if (zenBg != null) {
            g.drawImage(zenBg, 0, 0, Constants.WIDTH, Constants.HEIGHT, null);
            g.setColor(new Color(12, 24, 16, 108));
            g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);
        } else {
            g.setPaint(new GradientPaint(0, 0, new Color(38, 92, 68), 0, Constants.HEIGHT, new Color(20, 48, 34)));
            g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);
        }

        drawWoodPanel(g, 192, 20, 276, 46);
        SpriteRenderer.drawCoinIcon(g, 218, 43, 12, true, uiAnimTime * 2.5);
        g.setFont(Constants.fontBold(15));
        drawShadowText(g, "САД ДЗЕН  •  $" + profile.getCoins(), 238, 49, new Color(255, 234, 96));

        // 8 Conservatory Pots (4x2 grid)!
        for (int i = 0; i < Constants.ZEN_POTS; i++) {
            int col = i % 4;
            int row = i / 4;
            int px = 56 + col * 276;
            int py = 166 + row * 242;
            boolean hover = new Rectangle(px, py, 240, 214).contains(mouseX, mouseY);

            g.setColor(new Color(16, 28, 20, 175));
            g.fillRoundRect(px, py, 240, 214, 20, 20);
            g.setColor(hover ? new Color(255, 234, 118) : new Color(196, 168, 112));
            g.setStroke(new BasicStroke(hover ? 3.0f : 1.8f));
            g.drawRoundRect(px, py, 240, 214, 20, 20);

            // Terracotta pot pedestal
            int cx = px + 120;
            int potY = py + 146;
            g.setColor(new Color(198, 98, 48));
            g.fillPolygon(new int[]{cx - 42, cx + 42, cx + 32, cx - 32},
                new int[]{potY, potY, potY + 46, potY + 46}, 4);
            g.setColor(new Color(224, 122, 66));
            g.fillRoundRect(cx - 48, potY - 8, 96, 14, 8, 8);
            g.setColor(new Color(112, 52, 22));
            g.drawRoundRect(cx - 48, potY - 8, 96, 14, 8, 8);

            String pName = profile.getZenPlantName(i);
            if (pName == null || pName.isEmpty()) {
                g.setFont(Constants.fontBold(14));
                drawShadowText(g, "Пустой горшок #" + (i + 1), px + 52, py + 84, new Color(210, 228, 210));
                g.setFont(Constants.fontPlain(12));
                g.setColor(new Color(186, 214, 186));
                g.drawString("Нажмите, чтобы посадить!", px + 42, py + 108);
            } else {
                PlantType pt;
                try { pt = PlantType.valueOf(pName); } catch (Exception ex) { pt = PlantType.SUNFLOWER; }
                int stage = profile.getZenStage(i);
                int need = profile.getZenNeed(i);
                double plantScale = switch (stage) {
                    case 1 -> 0.65;
                    case 2 -> 0.92;
                    default -> 1.22;
                };

                // Golden aura when fully grown & happy!
                if (stage >= 3 && need == 0) {
                    g.setColor(new Color(255, 238, 98, 70));
                    g.fillOval(cx - 56, potY - 96, 112, 98);
                }

                SpriteRenderer.drawPlantIcon(g, pt, cx, potY - 34, plantScale, uiAnimTime + i * 0.7);

                // Speech bubble showing current care need!
                String needTxt = switch (need) {
                    case 1 -> "Ждёт: Полив [1]";
                    case 2 -> "Ждёт: Удобрение [2]";
                    case 3 -> "Ждёт: Музыку [3]";
                    default -> "Счастлив! ★";
                };
                Color badgeCol = switch (need) {
                    case 1 -> new Color(56, 168, 232);
                    case 2 -> new Color(78, 188, 64);
                    case 3 -> new Color(188, 96, 212);
                    default -> new Color(238, 188, 38);
                };
                g.setColor(badgeCol);
                g.fillRoundRect(px + 14, py + 12, 212, 28, 12, 12);
                g.setFont(Constants.fontBold(12));
                drawShadowText(g, needTxt, px + 26, py + 31, Color.WHITE);

                String stLabel = switch (stage) {
                    case 1 -> "Росток (1/3)";
                    case 2 -> "Бутон (2/3)";
                    default -> "Цветение (3/3 ★)";
                };
                g.setFont(Constants.fontBold(12));
                drawShadowText(g, fitStringToWidth(g, pt.nameRu + " • " + stLabel, 216),
                    px + 14, py + 206, new Color(245, 238, 206));
            }
        }

        for (Particle p : zenParticles) {
            SpriteRenderer.drawParticle(g, p);
        }

        // Bottom info toast bar
        drawWoodPanel(g, 56, 662, 1068, 56);
        g.setFont(Constants.fontBold(14));
        drawShadowText(g, zenToast, 82, 695, new Color(255, 236, 128));

        drawButtons(g);
    }

    private void drawAchievements(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, new Color(48, 34, 20), 0, Constants.HEIGHT, new Color(22, 16, 12)));
        g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);

        g.setFont(Constants.fontBold(27));
        drawShadowText(g, "ЗАЛ СЛАВЫ И ДОСТИЖЕНИЙ  (" + profile.getUnlockedAchievementCount()
            + " / " + GameProfile.Achievement.values().length + ")", 208, 52, new Color(255, 228, 88));

        GameProfile.Achievement[] all = GameProfile.Achievement.values();
        for (int i = 0; i < all.length; i++) {
            GameProfile.Achievement a = all[i];
            boolean unlocked = profile.hasAchievement(a);
            int col = i % 3;
            int row = i / 3;
            int cx = 28 + col * 380;
            int cy = 92 + row * 154;

            drawWoodPanel(g, cx, cy, 364, 140);
            g.setColor(unlocked ? new Color(248, 238, 198) : new Color(96, 88, 78));
            g.fillRoundRect(cx + 10, cy + 10, 344, 120, 14, 14);

            // Medal emblem
            g.setColor(unlocked ? new Color(255, 206, 38) : new Color(128, 124, 118));
            g.fillOval(cx + 22, cy + 36, 54, 54);
            g.setColor(unlocked ? new Color(168, 104, 12) : new Color(72, 70, 68));
            g.setStroke(new BasicStroke(2.5f));
            g.drawOval(cx + 22, cy + 36, 54, 54);
            g.setFont(Constants.fontBold(22));
            g.drawString(unlocked ? "★" : "?", cx + 41, cy + 71);

            g.setFont(Constants.fontBold(15));
            g.setColor(unlocked ? new Color(56, 36, 14) : new Color(224, 218, 208));
            g.drawString(fitStringToWidth(g, a.titleRu, 258), cx + 88, cy + 38);

            g.setFont(Constants.fontPlain(12));
            g.setColor(unlocked ? new Color(72, 54, 32) : new Color(204, 198, 188));
            SpriteRenderer.drawWrappedString(g, a.descRu, cx + 88, cy + 60, 254, 17);

            g.setFont(Constants.fontBold(12));
            g.setColor(unlocked ? new Color(36, 136, 42) : new Color(255, 218, 92));
            g.drawString(unlocked ? ("ОТКРЫТО ✓  (+$" + a.rewardCoins + ")") : ("Награда: +$" + a.rewardCoins),
                cx + 88, cy + 116);
        }

        drawButtons(g);
    }

    private void drawShop(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, new Color(46, 34, 22), 0, Constants.HEIGHT, new Color(22, 16, 12)));
        g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);

        g.setFont(Constants.fontBold(26));
        drawShadowText(g, "МАГАЗИН БЕЗУМНОГО ДЭЙВА", 214, 55, new Color(255, 228, 88));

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

        SpriteRenderer.drawCrazyDave(g, 30, 620,
            "Монеты выпадают из зомби, за медали и в Саду Дзен! Все улучшения работают НАВСЕГДА!");

        drawButtons(g);
    }

    private void drawSeedChooser(Graphics2D g) {
        SpriteRenderer.drawYardBackground(g, pendingLevel.theme, uiAnimTime, profile.isHdGraphics());
        g.setColor(new Color(10, 14, 18, 150));
        g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);

        int maxSlots = profile.getMaxSeedSlots();
        int startSun = (((int) Math.round(pendingLevel.startingSun * profile.getDifficulty().sunMultiplier) + 12) / 25) * 25
            + (profile.hasShopSunBattery() ? 50 : 0);

        drawWoodPanel(g, 14, 6, 748, 100);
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

        // Main Seed Chooser tray (8x3 grid supporting all 22 regular plants!)
        drawWoodPanel(g, 20, 116, 746, 532);
        g.setFont(Constants.fontBold(21));
        drawShadowText(g, "ВЫБЕРИТЕ РАСТЕНИЯ В БОЙ! (" + chosenSeeds.size() + " / " + maxSlots + ")",
            38, 152, new Color(255, 228, 102));
        g.setFont(Constants.fontPlain(13));
        g.setColor(Constants.PARCHMENT);
        g.drawString("Этап " + pendingLevel.code + ": " + pendingLevel.titleRu
            + " (" + pendingLevel.theme.titleRu + ")  •  Солнце: " + startSun, 38, 176);

        int unlockedStage = pendingLevel.mode == LevelConfig.Mode.ENDLESS
            ? Constants.TOTAL_ADVENTURE_LEVELS
            : Math.max(pendingLevel.id, profile.getUnlockedAdventureLevel());
        List<PlantType> pool = PlantType.unlockedUpTo(unlockedStage);
        for (int i = 0; i < pool.size(); i++) {
            PlantType pt = pool.get(i);
            int col = i % 8;
            int row = i / 8;
            int cx = 36 + col * 90;
            int cy = 192 + row * 144;
            boolean picked = chosenSeeds.contains(pt);
            boolean hover = new Rectangle(cx, cy, 84, 132).contains(mouseX, mouseY);

            g.setColor(picked ? new Color(64, 92, 58) : new Color(238, 226, 192));
            g.fillRoundRect(cx, cy, 84, 132, 12, 12);
            g.setColor(picked ? new Color(138, 232, 92) : (hover ? new Color(255, 214, 68) : Constants.WOOD_BORDER));
            g.setStroke(new BasicStroke(picked || hover ? 2.8f : 1.8f));
            g.drawRoundRect(cx, cy, 84, 132, 12, 12);

            SpriteRenderer.drawPlantIcon(g, pt, cx + 42, cy + 54, 0.78, uiAnimTime);
            g.setFont(Constants.fontBold(10));
            g.setColor(picked ? new Color(210, 240, 198) : new Color(42, 32, 20));
            g.drawString(fitStringToWidth(g, pt.nameRu, 74), cx + 5, cy + 102);
            SpriteRenderer.drawSunIcon(g, cx + 14, cy + 118, 6.8, 0.0);
            g.setFont(Constants.fontBold(12));
            g.setColor(picked ? new Color(255, 232, 110) : new Color(168, 96, 12));
            g.drawString(String.valueOf(pt.sunCost), cx + 25, cy + 123);
        }

        // Right panel: Zombie & Boss Recon
        drawWoodPanel(g, 780, 116, 376, 532);
        g.setFont(Constants.fontBold(18));
        drawShadowText(g, "РАЗВЕДКА: ВРАГИ НА УРОВНЕ", 800, 152, new Color(255, 198, 98));
        List<ZombieType> recon = new ArrayList<>(pendingLevel.zombiePool);
        if (pendingLevel.hasZombossBoss && !recon.contains(ZombieType.DR_ZOMBOSS)) {
            recon.add(0, ZombieType.DR_ZOMBOSS);
        }
        for (int i = 0; i < Math.min(8, recon.size()); i++) {
            ZombieType zt = recon.get(i);
            int col = i % 2;
            int row = i / 2;
            int zx = 868 + col * 168;
            int zy = 236 + row * 112;
            double sc = zt == ZombieType.DR_ZOMBOSS ? 0.44
                : (zt == ZombieType.GARGANTUAR || zt == ZombieType.ZOMBONI ? 0.65 : 0.80);
            SpriteRenderer.drawZombiePreview(g, zt, zx, zy, sc, uiAnimTime + i * 0.8);
            g.setFont(Constants.fontBold(11));
            drawShadowText(g, fitStringToWidth(g, zt.nameRu, 150), zx - 62, zy + 38, Constants.PARCHMENT);
        }

        drawButtons(g);
    }

    private void drawAlmanac(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, new Color(56, 38, 22), 0, Constants.HEIGHT, new Color(32, 20, 12)));
        g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);

        g.setFont(Constants.fontBold(24));
        drawShadowText(g, "АЛЬМАНАХ ПРИГОРОДА 3.0", 202, 52, new Color(255, 228, 96));

        drawWoodPanel(g, 24, 88, 588, 622);
        drawWoodPanel(g, 626, 88, 528, 622);

        if (!almanacShowZombies) {
            List<PlantType> list = PlantType.regularPlants();
            for (int i = 0; i < list.size(); i++) {
                PlantType pt = list.get(i);
                int col = i % 6;
                int row = i / 6;
                int cx = 38 + col * 93;
                int cy = 108 + row * 144;
                boolean sel = (pt == selectedAlmanacPlant);
                boolean hover = new Rectangle(cx, cy, 86, 134).contains(mouseX, mouseY);

                g.setColor(sel ? new Color(255, 244, 192) : Constants.PARCHMENT);
                g.fillRoundRect(cx, cy, 86, 134, 12, 12);
                g.setColor(sel ? new Color(92, 206, 52) : (hover ? new Color(255, 204, 58) : Constants.WOOD_BORDER));
                g.setStroke(new BasicStroke(sel ? 3.2f : 1.8f));
                g.drawRoundRect(cx, cy, 86, 134, 12, 12);

                SpriteRenderer.drawPlantIcon(g, pt, cx + 43, cy + 54, 0.78, uiAnimTime);
                g.setFont(Constants.fontBold(10));
                g.setColor(new Color(44, 32, 18));
                g.drawString(fitStringToWidth(g, pt.nameRu, 76), cx + 5, cy + 102);
                SpriteRenderer.drawSunIcon(g, cx + 14, cy + 119, 6.2, 0.0);
                g.setFont(Constants.fontBold(11));
                g.setColor(new Color(172, 102, 12));
                g.drawString(String.valueOf(pt.sunCost), cx + 24, cy + 124);
            }

            PlantType pt = selectedAlmanacPlant;
            g.setColor(Constants.PARCHMENT);
            g.fillRoundRect(648, 110, 484, 578, 18, 18);
            g.setColor(pt.isAquaticPlant() ? new Color(76, 188, 224) : new Color(142, 198, 118));
            g.fillRoundRect(668, 130, 444, 204, 16, 16);
            if (pt == PlantType.CATTAIL) {
                SpriteRenderer.drawLilyPad(g, 890, 260, uiAnimTime);
            }
            SpriteRenderer.drawPlantIcon(g, pt, 890, 246, 2.0, uiAnimTime);

            g.setFont(Constants.fontBold(23));
            g.setColor(new Color(44, 84, 28));
            g.drawString(fitStringToWidth(g, pt.nameRu + " (" + pt.nameEn + ")", 440), 668, 370);

            SpriteRenderer.drawSunIcon(g, 678, 400, 7.5, 0.0);
            g.setFont(Constants.fontBold(13));
            g.setColor(new Color(148, 86, 16));
            g.drawString("Цена: " + pt.sunCost + "  •  Перезарядка: " + pt.cooldownSec + " с  •  Прочность: " + pt.maxHp,
                692, 405);

            g.setFont(Constants.fontPlain(14));
            g.setColor(new Color(42, 34, 24));
            SpriteRenderer.drawWrappedString(g, pt.description + " " + pt.loreQuote, 668, 438, 440, 20);

            g.setColor(new Color(224, 246, 214));
            g.fillRoundRect(668, 548, 444, 84, 12, 12);
            SpriteRenderer.drawPlantFoodLeaf(g, 694, 588, 0.92);
            g.setFont(Constants.fontBold(13));
            g.setColor(new Color(28, 112, 34));
            g.drawString("СУПЕР-УДОБРЕНИЕ [Q]:", 722, 570);
            g.setFont(Constants.fontPlain(12));
            SpriteRenderer.drawWrappedString(g, plantFoodDescription(pt), 722, 592, 376, 17);

            g.setFont(Constants.fontBold(12));
            g.setColor(new Color(98, 72, 42));
            g.drawString("Открывается на этапе кампании: " + Math.max(1, pt.unlockLevel), 668, 662);
        } else {
            ZombieType[] zList = ZombieType.values();
            for (int i = 0; i < zList.length; i++) {
                ZombieType zt = zList[i];
                int col = i % 4;
                int row = i / 4;
                int cx = 38 + col * 140;
                int cy = 108 + row * 144;
                boolean sel = (zt == selectedAlmanacZombie);
                boolean hover = new Rectangle(cx, cy, 132, 134).contains(mouseX, mouseY);

                g.setColor(sel ? new Color(246, 232, 208) : Constants.PARCHMENT);
                g.fillRoundRect(cx, cy, 132, 134, 14, 14);
                g.setColor(sel ? new Color(206, 62, 52) : (hover ? new Color(255, 198, 68) : Constants.WOOD_BORDER));
                g.setStroke(new BasicStroke(sel ? 3.4f : 1.8f));
                g.drawRoundRect(cx, cy, 132, 134, 14, 14);

                double sc = zt == ZombieType.DR_ZOMBOSS ? 0.44
                    : (zt == ZombieType.GARGANTUAR || zt == ZombieType.ZOMBONI ? 0.64 : 0.78);
                SpriteRenderer.drawZombiePreview(g, zt, cx + 66, cy + 84, sc, uiAnimTime + i);
                g.setFont(Constants.fontBold(11));
                g.setColor(new Color(44, 32, 18));
                g.drawString(fitStringToWidth(g, zt.nameRu, 118), cx + 7, cy + 125);
            }

            ZombieType zt = selectedAlmanacZombie;
            g.setColor(Constants.PARCHMENT);
            g.fillRoundRect(648, 110, 484, 578, 18, 18);
            g.setColor(new Color(74, 82, 108));
            g.fillRoundRect(668, 130, 444, 236, 16, 16);
            double zSc = zt == ZombieType.DR_ZOMBOSS ? 0.96
                : (zt == ZombieType.GARGANTUAR || zt == ZombieType.ZOMBONI ? 1.28 : 1.68);
            SpriteRenderer.drawZombiePreview(g, zt, 890, 294, zSc, uiAnimTime);
            if (zt == ZombieType.DR_ZOMBOSS) {
                BufferedImage zb = AssetLoader.get("dr_zomboss.png");
                if (zb != null) g.drawImage(zb, 678, 140, 84, 84, null);
            }

            g.setFont(Constants.fontBold(24));
            g.setColor(new Color(96, 32, 28));
            g.drawString(fitStringToWidth(g, zt.nameRu, 440), 668, 402);

            g.setFont(Constants.fontBold(14));
            g.setColor(new Color(128, 68, 22));
            String armorTxt = zt.armorHp > 0 ? (" + Броня: " + zt.armorHp) : "";
            g.drawString("Здоровье: " + zt.baseHp + armorTxt + "   •   Скорость: " + (int) zt.speedPxPerSec,
                668, 434);

            g.setFont(Constants.fontPlain(15));
            g.setColor(new Color(42, 34, 24));
            SpriteRenderer.drawWrappedString(g, zt.description + " " + zt.loreQuote, 668, 474, 440, 23);
        }

        drawButtons(g);
    }

    private String plantFoodDescription(PlantType pt) {
        return switch (pt) {
            case SUNFLOWER, TWIN_SUNFLOWER, SUN_SHROOM -> "Мгновенный фонтан из +150..+200 солнца!";
            case WALL_NUT -> "Стальная рыцарская броня на 7 000 единиц прочности!";
            case TORCHWOOD -> "Синее плазменное пламя НАВСЕГДА (урон гороха x3.0)!";
            case MELON_PULT -> "Ковровый арбузный обстрел по ВСЕМ зомби на экране!";
            case WINTER_MELON -> "Ледяной шторм: обрушивает морозные арбузы на всех врагов!";
            case CATTAIL -> "Выпускает смертоносный самонаводящийся рой из 24 шипов!";
            case LILY_PAD -> "Мгновенно создаёт новые Кувшинки на соседних водных клетках!";
            case SPIKEWEED -> "Пронзает шипами всех врагов вдоль всей дорожки!";
            case POTATO_MINE -> "Мгновенный взвод + 2 дополнительные мины на линии!";
            case CHOMPER -> "Мгновенно проглатывает до двух зомби на линии!";
            case CHERRY_BOMB, JALAPENO, SQUASH, DOOM_SHROOM, TANGLE_KELP -> "Мгновенное тактическое оружие.";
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

        SpriteRenderer.drawYardBackground(g, world.level.theme, uiAnimTime, profile.isHdGraphics());

        if (world.level.mode == LevelConfig.Mode.BOWLING) {
            int lineX = Constants.LAWN_X + 3 * Constants.CELL_W;
            g.setColor(new Color(232, 42, 38, 195));
            g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                10f, new float[]{12f, 10f}, 0f));
            g.drawLine(lineX, Constants.LAWN_Y + 4, lineX, Constants.LAWN_Y + Constants.LAWN_H - 4);
        }

        drawGridHoverPreview(g);

        if (world.rakeActive && world.rakeRow >= 0) {
            SpriteRenderer.drawGardenRake(g, world.rakeX, Constants.cellCenterY(world.rakeRow));
        }

        boolean hpBars = profile.isShowHpBars();

        for (int r = 0; r < Constants.ROWS; r++) {
            for (int c = 0; c < Constants.COLS; c++) {
                if (world.lilyPads[r][c]) {
                    SpriteRenderer.drawLilyPad(g, Constants.cellCenterX(c), Constants.cellCenterY(r), uiAnimTime);
                }
            }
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

        if (world.doomFlashTimer > 0) {
            float alpha = (float) Math.min(0.55, world.doomFlashTimer);
            Composite old = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            g.setColor(new Color(214, 118, 255));
            g.fillRect(0, 0, Constants.WIDTH, Constants.HEIGHT);
            g.setComposite(old);
        }

        g.setTransform(preShake);

        drawTopHud(g);
        if (world.level.hasZombossBoss && world.zomboss != null && !world.zomboss.dead) {
            drawZombossBossBar(g, world.zomboss);
        }

        drawCursorAttachment(g);

        if (world.bannerTimer > 0 && !world.bannerText.isEmpty()) {
            g.setFont(Constants.fontBold(30));
            FontMetrics fm = g.getFontMetrics();
            int bx = (Constants.WIDTH - fm.stringWidth(world.bannerText)) / 2;
            drawShadowText(g, world.bannerText, Math.max(24, bx), 392, world.bannerColor);
        }

        if (world.daveTimer > 0 && world.outcome == BattleWorld.Outcome.PLAYING) {
            SpriteRenderer.drawCrazyDave(g, 28, 632, world.level.daveQuote);
        }

        if (paused && world.outcome == BattleWorld.Outcome.PLAYING) {
            drawPauseModal(g);
        }

        if (world.outcome != BattleWorld.Outcome.PLAYING) {
            drawEndMatchModal(g);
        }
    }

    private void drawZombossBossBar(Graphics2D g, Zombie boss) {
        int bx = 370;
        int by = 110;
        int bw = 490;
        g.setColor(new Color(18, 12, 26, 215));
        g.fillRoundRect(bx, by, bw, 38, 14, 14);
        g.setColor(new Color(208, 112, 255));
        g.setStroke(new BasicStroke(2.2f));
        g.drawRoundRect(bx, by, bw, 38, 14, 14);

        BufferedImage zb = AssetLoader.get("dr_zomboss.png");
        if (zb != null) {
            g.drawImage(zb, bx + 6, by - 6, 48, 48, null);
        }

        double ratio = Math.max(0.0, Math.min(1.0, boss.hp / boss.maxHp));
        int barX = bx + 62;
        int barW = bw - 76;
        g.setColor(new Color(44, 24, 48));
        g.fillRoundRect(barX, by + 18, barW, 13, 7, 7);
        g.setPaint(new GradientPaint(barX, by, new Color(238, 56, 78), barX + barW, by, new Color(188, 68, 248)));
        g.fillRoundRect(barX, by + 18, (int) (barW * ratio), 13, 7, 7);

        g.setFont(Constants.fontBold(12));
        drawShadowText(g, "ДОКТОР ЗОМБОСС (МЕХА-РОБОТ):  " + (int) Math.ceil(boss.hp) + " / " + (int) boss.maxHp + " HP",
            barX, by + 14, new Color(255, 232, 118));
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
            boolean ok = world.plants[row][col] != null || world.lilyPads[row][col];
            g.setColor(ok ? new Color(92, 255, 108, 115) : new Color(255, 72, 62, 75));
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
                world.level.mode == LevelConfig.Mode.BOWLING ? PlantType.BOWLING_NUT : PlantType.WINTER_MELON,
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

        drawWoodPanel(g, 898, 6, 274, 100);

        g.setFont(Constants.fontBold(12));
        String title = world.level.hasZombossBoss ? "ФИНАЛ: Д-Р ЗОМБОСС!"
            : (world.level.mode == LevelConfig.Mode.ENDLESS
                ? ("ВЫЖИВАНИЕ • ВОЛНА " + Math.max(1, world.currentWave))
                : ("УР. " + world.level.code + "  •  ВОЛНА " + Math.min(world.currentWave, world.level.totalWaves) + "/" + world.level.totalWaves));
        drawShadowText(g, fitStringToWidth(g, title, 254), 910, 27, new Color(255, 232, 126));

        int barX = 910;
        int barY = 35;
        int barW = 248;
        g.setColor(new Color(28, 34, 24));
        g.fillRoundRect(barX, barY, barW, 16, 8, 8);
        double prog = world.waveProgressFraction();
        int fillW = (int) (barW * prog);
        g.setColor(world.level.hasZombossBoss ? new Color(204, 88, 255) : new Color(122, 228, 68));
        g.fillRoundRect(barX + (barW - fillW), barY + 2, fillW, 12, 6, 6);
        g.setColor(new Color(188, 164, 118));
        g.setStroke(new BasicStroke(1.5f));
        g.drawRoundRect(barX, barY, barW, 16, 8, 8);

        SpriteRenderer.drawCoinIcon(g, 916, 78, 9, true, uiAnimTime * 2.5);
        g.setFont(Constants.fontBold(12));
        drawShadowText(g, "$" + profile.getCoins(), 929, 83, new Color(255, 228, 88));

        drawHudMiniButton(g, 976, 60, 42, 36, "HD", profile.isHdGraphics());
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
        g.setFont(Constants.fontBold(12));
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

        g.setColor(usable
            ? (pt.isAquaticPlant() ? new Color(128, 206, 232) : new Color(168, 212, 140))
            : new Color(106, 118, 102));
        g.fillRoundRect(x + 4, y + 14, w - 8, 48, 6, 6);

        SpriteRenderer.drawPlantIcon(g, pt, x + w / 2.0, y + 42, 0.66, 0.0);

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
            g.setFont(Constants.fontBold(30));
            drawShadowText(g, "ПОБЕДА! (+" + world.level.rewardCoins + "$ МОНЕТ)",
                Constants.WIDTH / 2 - 210, 214, new Color(136, 246, 92));

            PlantType reward = world.level.rewardPlant;
            if (reward != null) {
                g.setFont(Constants.fontBold(18));
                drawShadowText(g, "ОТКРЫТО НОВОЕ РАСТЕНИЕ:", Constants.WIDTH / 2 - 142, 254, new Color(255, 232, 118));
                g.setColor(Constants.PARCHMENT);
                g.fillRoundRect(Constants.WIDTH / 2 - 220, 272, 440, 196, 16, 16);
                SpriteRenderer.drawPlantIcon(g, reward, Constants.WIDTH / 2.0 - 138, 368, 1.55, uiAnimTime);
                g.setFont(Constants.fontBold(20));
                g.setColor(new Color(44, 88, 28));
                g.drawString(reward.nameRu + " (" + reward.sunCost + " солнца)", Constants.WIDTH / 2 - 68, 316);
                g.setFont(Constants.fontPlain(14));
                g.setColor(new Color(42, 32, 22));
                SpriteRenderer.drawWrappedString(g, reward.description, Constants.WIDTH / 2 - 68, 348, 272, 20);
            } else if (world.level.hasZombossBoss) {
                SpriteRenderer.drawGoldenTrophy(g, Constants.WIDTH / 2.0, 326, 2.0);
                g.setFont(Constants.fontBold(20));
                drawShadowText(g, "ДОКТОР ЗОМБОСС ПОВЕРЖЕН! ТРОФЕЙ ВАШ!", Constants.WIDTH / 2 - 235, 430, new Color(255, 226, 72));
            } else {
                SpriteRenderer.drawPlantIcon(g, PlantType.CATTAIL, Constants.WIDTH / 2.0, 342, 1.85, uiAnimTime);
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
                + "  •  Совет: в меню доступна «Лёгкая» сложность!",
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
            g.setFont(Constants.fontBold(r.height >= 46 ? 14 : 12));
            FontMetrics fm = g.getFontMetrics();
            int tx = r.x + (r.width - fm.stringWidth(btn.label)) / 2;
            int ty = r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2;
            drawShadowText(g, btn.label, tx, ty, Color.WHITE);
        } else {
            g.setFont(Constants.fontBold(r.width < 260 ? 15 : 18));
            drawShadowText(g, fitStringToWidth(g, btn.label, r.width - 24), r.x + 14, r.y + 26, Color.WHITE);
            g.setFont(Constants.fontPlain(r.width < 260 ? 11 : 12));
            g.setColor(new Color(248, 240, 212));
            g.drawString(fitStringToWidth(g, btn.subLabel, r.width - 24), r.x + 14, r.y + 47);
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
