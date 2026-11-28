package pvz.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;

public class GameProfile {
    public enum Difficulty {
        EASY("Лёгкая", 1.40, 0.78, 0.72),
        NORMAL("Нормальная", 1.00, 1.00, 1.00),
        HARD("Хардкор", 0.90, 1.18, 1.28);

        public final String labelRu;
        public final double sunMultiplier;
        public final double zombieSpeedMult;
        public final double waveBudgetMult;

        Difficulty(String labelRu, double sunMultiplier, double zombieSpeedMult, double waveBudgetMult) {
            this.labelRu = labelRu;
            this.sunMultiplier = sunMultiplier;
            this.zombieSpeedMult = zombieSpeedMult;
            this.waveBudgetMult = waveBudgetMult;
        }
    }

    public enum Achievement {
        FIRST_WIN("ach_first_win", "Защитник двора", "Пройдите свой первый уровень кампании!", 100),
        SUN_TYCOON("ach_sun_tycoon", "Солнечный магнат", "Накопите 1000+ солнца прямо во время боя!", 150),
        POOL_PARTY("ach_pool_party", "Вечеринка у бассейна", "Одержите победу на водном этапе Бассейна!", 150),
        PYROMANCER("ach_pyromancer", "Повелитель пламени", "Подожгите горошины через Древофакел!", 150),
        DOOM_DAY("ach_doom", "Ядерный гриб", "Активируйте сокрушительный Гриб Судьбы!", 150),
        PUNCTURE("ach_puncture", "Шиномонтаж", "Взорвите ледовую машину Зомбони об Шипокорень!", 200),
        AIR_DEFENSE("ach_balloon", "ПВО пригорода", "Сбейте Зомби на шарике в полёте!", 150),
        ZEN_MASTER("ach_zen_master", "Мастер Дзен-Сада", "Вырастите 3 цветущих растения в Дзен-Саду!", 200),
        SHOPAHOLIC("ach_shopaholic", "VIP-клиент Дэйва", "Приобретите 3 улучшения в Магазине Безумного Дэйва!", 200),
        CENTURION("ach_centurion", "Гроза нежити", "Уничтожьте 100 зомби суммарно во всех боях!", 200),
        MINIGAME_ACE("ach_minigame", "Мастер мини-игр", "Победите в Боулинге, Конвейере или Реванше Босса!", 200),
        ZOMBOSS_SLAYER("ach_zomboss", "Сокрушитель Зомбосса!", "Одолейте гигантского робота Доктора Зомбосса!", 500);

        public final String id;
        public final String titleRu;
        public final String descRu;
        public final int rewardCoins;

        Achievement(String id, String titleRu, String descRu, int rewardCoins) {
            this.id = id;
            this.titleRu = titleRu;
            this.descRu = descRu;
            this.rewardCoins = rewardCoins;
        }
    }

    private static final String SAVE_FILENAME = ".pvz_java_save.properties";

    private int unlockedAdventureLevel = 1; // 1..15
    private boolean goldenTrophy = false;
    private int bestEndlessWave = 0;
    private int totalZombiesKilled = 0;
    private int coins = 180; // Starter gift from Crazy Dave!

    private Difficulty difficulty = Difficulty.NORMAL;
    private boolean soundEnabled = true;
    private boolean musicEnabled = true;
    private boolean autoCollectSun = false;
    private boolean showHpBars = true;
    private boolean hdGraphics = true;

    // Crazy Dave's Shop permanent upgrades
    private boolean shopExtraSlot = false;     // $300 -> 9 seed slots instead of 8
    private boolean shopSunBattery = false;    // $250 -> +50 starting Sun on all levels
    private boolean shopGoldenShovel = false;  // $200 -> 75% Sun refund on dig (default 50%)
    private boolean shopGardenRake = false;    // $150 -> Automatic rake kills first zombie each level
    private boolean shopTurboMowers = false;   // $250 -> Faster mowers + +25 Sun per mowed zombie

    // Zen Garden persistent state (8 pots)
    private int zenSprouts = 2; // Starter sprouts!
    private final String[] zenPlantNames = new String[Constants.ZEN_POTS];
    private final int[] zenStage = new int[Constants.ZEN_POTS]; // 0=empty, 1=sprout, 2=budding, 3=full bloom
    private final int[] zenNeed = new int[Constants.ZEN_POTS];  // 0=happy, 1=water, 2=fertilizer, 3=music

    private final Set<String> achievements = new HashSet<>();
    private String latestAchievementBanner = null;

    public GameProfile() {
        // Seed pot 0 with a starter Sunflower sprout so Zen Garden is immediately alive!
        zenPlantNames[0] = "SUNFLOWER";
        zenStage[0] = 1;
        zenNeed[0] = 1;
        load();
    }

    private File getSaveFile() {
        String home = System.getProperty("user.home", ".");
        return new File(home, SAVE_FILENAME);
    }

    public void load() {
        File f = getSaveFile();
        if (!f.exists()) return;
        Properties p = new Properties();
        try (FileInputStream in = new FileInputStream(f)) {
            p.load(in);
            unlockedAdventureLevel = clamp(parseInt(p.getProperty("unlockedAdventureLevel"), 1),
                1, Constants.TOTAL_ADVENTURE_LEVELS);
            goldenTrophy = Boolean.parseBoolean(p.getProperty("goldenTrophy", "false"));
            bestEndlessWave = Math.max(0, parseInt(p.getProperty("bestEndlessWave"), 0));
            totalZombiesKilled = Math.max(0, parseInt(p.getProperty("totalZombiesKilled"), 0));
            coins = Math.max(0, parseInt(p.getProperty("coins"), 180));

            try {
                difficulty = Difficulty.valueOf(p.getProperty("difficulty", "NORMAL"));
            } catch (Exception e) {
                difficulty = Difficulty.NORMAL;
            }

            soundEnabled = Boolean.parseBoolean(p.getProperty("soundEnabled", "true"));
            musicEnabled = Boolean.parseBoolean(p.getProperty("musicEnabled", "true"));
            autoCollectSun = Boolean.parseBoolean(p.getProperty("autoCollectSun", "false"));
            showHpBars = Boolean.parseBoolean(p.getProperty("showHpBars", "true"));
            hdGraphics = Boolean.parseBoolean(p.getProperty("hdGraphics", "true"));

            shopExtraSlot = Boolean.parseBoolean(p.getProperty("shopExtraSlot", "false"));
            shopSunBattery = Boolean.parseBoolean(p.getProperty("shopSunBattery", "false"));
            shopGoldenShovel = Boolean.parseBoolean(p.getProperty("shopGoldenShovel", "false"));
            shopGardenRake = Boolean.parseBoolean(p.getProperty("shopGardenRake", "false"));
            shopTurboMowers = Boolean.parseBoolean(p.getProperty("shopTurboMowers", "false"));

            zenSprouts = Math.max(0, parseInt(p.getProperty("zenSprouts"), 2));
            for (int i = 0; i < Constants.ZEN_POTS; i++) {
                String pn = p.getProperty("zenPlant_" + i, i == 0 ? "SUNFLOWER" : "");
                zenPlantNames[i] = pn.isEmpty() ? null : pn;
                zenStage[i] = clamp(parseInt(p.getProperty("zenStage_" + i), i == 0 ? 1 : 0), 0, 3);
                zenNeed[i] = clamp(parseInt(p.getProperty("zenNeed_" + i), i == 0 ? 1 : 0), 0, 3);
                if (zenPlantNames[i] == null) zenStage[i] = 0;
            }

            achievements.clear();
            String achCsv = p.getProperty("achievements", "");
            if (!achCsv.isBlank()) {
                for (String token : achCsv.split(",")) {
                    if (!token.isBlank()) achievements.add(token.trim());
                }
            }
        } catch (Exception ignored) {
        }
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("unlockedAdventureLevel", String.valueOf(unlockedAdventureLevel));
        p.setProperty("goldenTrophy", String.valueOf(goldenTrophy));
        p.setProperty("bestEndlessWave", String.valueOf(bestEndlessWave));
        p.setProperty("totalZombiesKilled", String.valueOf(totalZombiesKilled));
        p.setProperty("coins", String.valueOf(coins));
        p.setProperty("difficulty", difficulty.name());
        p.setProperty("soundEnabled", String.valueOf(soundEnabled));
        p.setProperty("musicEnabled", String.valueOf(musicEnabled));
        p.setProperty("autoCollectSun", String.valueOf(autoCollectSun));
        p.setProperty("showHpBars", String.valueOf(showHpBars));
        p.setProperty("hdGraphics", String.valueOf(hdGraphics));

        p.setProperty("shopExtraSlot", String.valueOf(shopExtraSlot));
        p.setProperty("shopSunBattery", String.valueOf(shopSunBattery));
        p.setProperty("shopGoldenShovel", String.valueOf(shopGoldenShovel));
        p.setProperty("shopGardenRake", String.valueOf(shopGardenRake));
        p.setProperty("shopTurboMowers", String.valueOf(shopTurboMowers));

        p.setProperty("zenSprouts", String.valueOf(zenSprouts));
        for (int i = 0; i < Constants.ZEN_POTS; i++) {
            p.setProperty("zenPlant_" + i, zenPlantNames[i] == null ? "" : zenPlantNames[i]);
            p.setProperty("zenStage_" + i, String.valueOf(zenStage[i]));
            p.setProperty("zenNeed_" + i, String.valueOf(zenNeed[i]));
        }
        p.setProperty("achievements", String.join(",", achievements));

        try (FileOutputStream out = new FileOutputStream(getSaveFile())) {
            p.store(out, "Plants vs. Zombies Java Edition v3.0 Save");
        } catch (Exception ignored) {
        }
    }

    public boolean unlockAchievement(Achievement ach) {
        if (ach == null || achievements.contains(ach.id)) return false;
        achievements.add(ach.id);
        coins = Math.min(999990, coins + ach.rewardCoins);
        latestAchievementBanner = "ДОСТИЖЕНИЕ: " + ach.titleRu + " (+" + ach.rewardCoins + "$)!";
        SoundEngine.play(SoundEngine.Sfx.ACHIEVEMENT);
        save();
        return true;
    }

    public boolean hasAchievement(Achievement ach) {
        return achievements.contains(ach.id);
    }

    public int getUnlockedAchievementCount() {
        return achievements.size();
    }

    public String pollAchievementBanner() {
        String b = latestAchievementBanner;
        latestAchievementBanner = null;
        return b;
    }

    public int getMaxSeedSlots() {
        return shopExtraSlot ? Constants.MAX_SEED_SLOTS : Constants.BASE_SEED_SLOTS;
    }

    public double getShovelRefundRatio() {
        return shopGoldenShovel ? 0.75 : 0.50;
    }

    public void unlockAllLevels() {
        unlockedAdventureLevel = Constants.TOTAL_ADVENTURE_LEVELS;
        save();
    }

    public void recordLevelWin(int levelIndex, int rewardCoins) {
        coins += Math.max(0, rewardCoins);
        if (levelIndex >= 1 && levelIndex < Constants.TOTAL_ADVENTURE_LEVELS
                && unlockedAdventureLevel <= levelIndex) {
            unlockedAdventureLevel = levelIndex + 1;
        }
        if (levelIndex == Constants.TOTAL_ADVENTURE_LEVELS) {
            goldenTrophy = true;
            unlockedAdventureLevel = Constants.TOTAL_ADVENTURE_LEVELS;
            unlockAchievement(Achievement.ZOMBOSS_SLAYER);
        }
        unlockAchievement(Achievement.FIRST_WIN);
        save();
    }

    public void addCoins(int amount) {
        if (amount > 0) {
            coins = Math.min(999990, coins + amount);
        }
    }

    public boolean trySpendCoins(int cost) {
        if (coins < cost) return false;
        coins -= cost;
        save();
        return true;
    }

    public void recordEndlessWave(int wave) {
        if (wave > bestEndlessWave) {
            bestEndlessWave = wave;
            save();
        }
    }

    public void addZombieKill() {
        totalZombiesKilled++;
        if (totalZombiesKilled >= 100) {
            unlockAchievement(Achievement.CENTURION);
        }
    }

    // Zen Garden operations
    public int getZenSprouts() { return zenSprouts; }
    public void addZenSprout() { zenSprouts = Math.min(99, zenSprouts + 1); save(); }
    public String getZenPlantName(int pot) { return zenPlantNames[pot]; }
    public int getZenStage(int pot) { return zenStage[pot]; }
    public int getZenNeed(int pot) { return zenNeed[pot]; }

    public int countPlantedZenPots() {
        int c = 0;
        for (int i = 0; i < Constants.ZEN_POTS; i++) {
            if (zenStage[i] > 0 && zenPlantNames[i] != null && !zenPlantNames[i].isEmpty()) c++;
        }
        return c;
    }

    public int findEmptyZenPot() {
        for (int i = 0; i < Constants.ZEN_POTS; i++) {
            if (zenStage[i] <= 0 || zenPlantNames[i] == null || zenPlantNames[i].isEmpty()) return i;
        }
        return -1;
    }

    public void refreshZenNeeds() {
        for (int i = 0; i < Constants.ZEN_POTS; i++) {
            if (zenStage[i] > 0 && zenNeed[i] == 0) {
                zenNeed[i] = 1 + (i % 3);
            }
        }
        save();
    }

    public boolean plantZenSprout(int pot, String plantEnumName) {
        if (pot < 0 || pot >= Constants.ZEN_POTS || zenStage[pot] > 0 || zenSprouts <= 0) return false;
        zenSprouts--;
        zenPlantNames[pot] = plantEnumName;
        zenStage[pot] = 1;
        zenNeed[pot] = 1; // Wants water first!
        save();
        return true;
    }

    /** Returns coins rewarded (>0 if cared successfully, 0 otherwise). */
    public int careZenPot(int pot, int toolId) {
        if (pot < 0 || pot >= Constants.ZEN_POTS || zenStage[pot] <= 0) return 0;
        if (toolId == 4) {
            // Shovel/sell mature plant for $150 or clear pot
            int payout = zenStage[pot] >= 3 ? 160 : 40;
            zenPlantNames[pot] = null;
            zenStage[pot] = 0;
            zenNeed[pot] = 0;
            addCoins(payout);
            save();
            return payout;
        }
        int need = zenNeed[pot];
        if (need == 0) {
            // Already blooming & happy — gentle music/water still gives a small coin tip and refreshes need!
            zenNeed[pot] = 1 + (int) (Math.random() * 3);
            addCoins(25);
            save();
            return 25;
        }
        if (toolId != need) return 0;

        int reward;
        if (zenStage[pot] < 3) {
            zenStage[pot]++;
            reward = zenStage[pot] == 3 ? 100 : 50;
            zenNeed[pot] = zenStage[pot] == 3 ? 3 : 2;
        } else {
            reward = 75;
            zenNeed[pot] = 0; // Radiantly happy!
        }
        addCoins(reward);

        int blooming = 0;
        for (int s : zenStage) {
            if (s >= 3) blooming++;
        }
        if (blooming >= 3) {
            unlockAchievement(Achievement.ZEN_MASTER);
        }
        save();
        return reward;
    }

    public int getUnlockedAdventureLevel() { return unlockedAdventureLevel; }
    public boolean hasGoldenTrophy() { return goldenTrophy; }
    public int getBestEndlessWave() { return bestEndlessWave; }
    public int getTotalZombiesKilled() { return totalZombiesKilled; }
    public int getCoins() { return coins; }

    public Difficulty getDifficulty() { return difficulty; }
    public void setDifficulty(Difficulty difficulty) { this.difficulty = difficulty; save(); }

    public boolean isSoundEnabled() { return soundEnabled; }
    public void setSoundEnabled(boolean soundEnabled) { this.soundEnabled = soundEnabled; save(); }

    public boolean isMusicEnabled() { return musicEnabled; }
    public void setMusicEnabled(boolean musicEnabled) { this.musicEnabled = musicEnabled; save(); }

    public boolean isAutoCollectSun() { return autoCollectSun; }
    public void setAutoCollectSun(boolean autoCollectSun) { this.autoCollectSun = autoCollectSun; save(); }

    public boolean isShowHpBars() { return showHpBars; }
    public void setShowHpBars(boolean showHpBars) { this.showHpBars = showHpBars; save(); }

    public boolean isHdGraphics() { return hdGraphics; }
    public void setHdGraphics(boolean hdGraphics) { this.hdGraphics = hdGraphics; save(); }

    public boolean hasShopExtraSlot() { return shopExtraSlot; }
    public void setShopExtraSlot(boolean v) { this.shopExtraSlot = v; save(); }

    public boolean hasShopSunBattery() { return shopSunBattery; }
    public void setShopSunBattery(boolean v) { this.shopSunBattery = v; save(); }

    public boolean hasShopGoldenShovel() { return shopGoldenShovel; }
    public void setShopGoldenShovel(boolean v) { this.shopGoldenShovel = v; save(); }

    public boolean hasShopGardenRake() { return shopGardenRake; }
    public void setShopGardenRake(boolean v) { this.shopGardenRake = v; save(); }

    public boolean hasShopTurboMowers() { return shopTurboMowers; }
    public void setShopTurboMowers(boolean v) { this.shopTurboMowers = v; save(); }

    public boolean hasShopUpgrade(String id) {
        return switch (id) {
            case "extra_slot" -> shopExtraSlot;
            case "sun_battery" -> shopSunBattery;
            case "golden_shovel" -> shopGoldenShovel;
            case "garden_rake" -> shopGardenRake;
            case "turbo_mowers" -> shopTurboMowers;
            default -> false;
        };
    }

    public boolean buyShopUpgrade(String id, int cost) {
        if (hasShopUpgrade(id) || !trySpendCoins(cost)) return false;
        switch (id) {
            case "extra_slot" -> setShopExtraSlot(true);
            case "sun_battery" -> setShopSunBattery(true);
            case "golden_shovel" -> setShopGoldenShovel(true);
            case "garden_rake" -> setShopGardenRake(true);
            case "turbo_mowers" -> setShopTurboMowers(true);
        }
        int count = (shopExtraSlot ? 1 : 0) + (shopSunBattery ? 1 : 0)
            + (shopGoldenShovel ? 1 : 0) + (shopGardenRake ? 1 : 0) + (shopTurboMowers ? 1 : 0);
        if (count >= 3) {
            unlockAchievement(Achievement.SHOPAHOLIC);
        }
        return true;
    }

    private static int parseInt(String s, int def) {
        if (s == null) return def;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
