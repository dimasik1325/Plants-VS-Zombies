package pvz.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Properties;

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

        public Difficulty next() {
            return switch (this) {
                case EASY -> NORMAL;
                case NORMAL -> HARD;
                case HARD -> EASY;
            };
        }
    }

    private static final String SAVE_FILENAME = ".pvz_java_save.properties";

    private int unlockedAdventureLevel = 1; // 1..10
    private boolean goldenTrophy = false;
    private int bestEndlessWave = 0;
    private int totalZombiesKilled = 0;
    private int coins = 120; // Starter gift from Crazy Dave!

    private Difficulty difficulty = Difficulty.NORMAL;
    private boolean soundEnabled = true;
    private boolean musicEnabled = true;
    private boolean autoCollectSun = false;
    private boolean showHpBars = true;

    // Crazy Dave's Twiddydinkies Shop permanent upgrades
    private boolean shopExtraSlot = false;     // $300 -> 9 seed slots instead of 8
    private boolean shopSunBattery = false;    // $250 -> +50 starting Sun on all levels
    private boolean shopGoldenShovel = false;  // $200 -> 75% Sun refund on dig (default 50%)
    private boolean shopGardenRake = false;    // $150 -> Automatic rake kills first zombie each level
    private boolean shopTurboMowers = false;   // $250 -> Faster mowers + +25 Sun per mowed zombie

    public GameProfile() {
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
            coins = Math.max(0, parseInt(p.getProperty("coins"), 120));

            String diffStr = p.getProperty("difficulty", "NORMAL");
            try {
                difficulty = Difficulty.valueOf(diffStr);
            } catch (Exception e) {
                difficulty = Difficulty.NORMAL;
            }

            soundEnabled = Boolean.parseBoolean(p.getProperty("soundEnabled", "true"));
            musicEnabled = Boolean.parseBoolean(p.getProperty("musicEnabled", "true"));
            autoCollectSun = Boolean.parseBoolean(p.getProperty("autoCollectSun", "false"));
            showHpBars = Boolean.parseBoolean(p.getProperty("showHpBars", "true"));

            shopExtraSlot = Boolean.parseBoolean(p.getProperty("shopExtraSlot", "false"));
            shopSunBattery = Boolean.parseBoolean(p.getProperty("shopSunBattery", "false"));
            shopGoldenShovel = Boolean.parseBoolean(p.getProperty("shopGoldenShovel", "false"));
            shopGardenRake = Boolean.parseBoolean(p.getProperty("shopGardenRake", "false"));
            shopTurboMowers = Boolean.parseBoolean(p.getProperty("shopTurboMowers", "false"));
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

        p.setProperty("shopExtraSlot", String.valueOf(shopExtraSlot));
        p.setProperty("shopSunBattery", String.valueOf(shopSunBattery));
        p.setProperty("shopGoldenShovel", String.valueOf(shopGoldenShovel));
        p.setProperty("shopGardenRake", String.valueOf(shopGardenRake));
        p.setProperty("shopTurboMowers", String.valueOf(shopTurboMowers));
        try (FileOutputStream out = new FileOutputStream(getSaveFile())) {
            p.store(out, "Plants vs. Zombies Java Edition v2.0 Save");
        } catch (Exception ignored) {
        }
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
        }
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
