package pvz.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Properties;

public class GameProfile {
    private static final String SAVE_FILENAME = ".pvz_java_save.properties";

    private int unlockedAdventureLevel = 1; // 1..8
    private boolean goldenTrophy = false;
    private int bestEndlessWave = 0;
    private int totalZombiesKilled = 0;
    private boolean soundEnabled = true;
    private boolean musicEnabled = true;
    private boolean autoCollectSun = false;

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
            unlockedAdventureLevel = clamp(parseInt(p.getProperty("unlockedAdventureLevel"), 1), 1, 8);
            goldenTrophy = Boolean.parseBoolean(p.getProperty("goldenTrophy", "false"));
            bestEndlessWave = Math.max(0, parseInt(p.getProperty("bestEndlessWave"), 0));
            totalZombiesKilled = Math.max(0, parseInt(p.getProperty("totalZombiesKilled"), 0));
            soundEnabled = Boolean.parseBoolean(p.getProperty("soundEnabled", "true"));
            musicEnabled = Boolean.parseBoolean(p.getProperty("musicEnabled", "true"));
            autoCollectSun = Boolean.parseBoolean(p.getProperty("autoCollectSun", "false"));
        } catch (Exception ignored) {
        }
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("unlockedAdventureLevel", String.valueOf(unlockedAdventureLevel));
        p.setProperty("goldenTrophy", String.valueOf(goldenTrophy));
        p.setProperty("bestEndlessWave", String.valueOf(bestEndlessWave));
        p.setProperty("totalZombiesKilled", String.valueOf(totalZombiesKilled));
        p.setProperty("soundEnabled", String.valueOf(soundEnabled));
        p.setProperty("musicEnabled", String.valueOf(musicEnabled));
        p.setProperty("autoCollectSun", String.valueOf(autoCollectSun));
        try (FileOutputStream out = new FileOutputStream(getSaveFile())) {
            p.store(out, "Plants vs. Zombies Java Edition Save");
        } catch (Exception ignored) {
        }
    }

    public void unlockAllLevels() {
        unlockedAdventureLevel = 8;
        save();
    }

    public void recordLevelWin(int levelIndex) {
        if (levelIndex >= 1 && levelIndex < 8 && unlockedAdventureLevel <= levelIndex) {
            unlockedAdventureLevel = levelIndex + 1;
        }
        if (levelIndex == 8) {
            goldenTrophy = true;
            unlockedAdventureLevel = 8;
        }
        save();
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

    public int getUnlockedAdventureLevel() {
        return unlockedAdventureLevel;
    }

    public boolean hasGoldenTrophy() {
        return goldenTrophy;
    }

    public int getBestEndlessWave() {
        return bestEndlessWave;
    }

    public int getTotalZombiesKilled() {
        return totalZombiesKilled;
    }

    public boolean isSoundEnabled() {
        return soundEnabled;
    }

    public void setSoundEnabled(boolean soundEnabled) {
        this.soundEnabled = soundEnabled;
        save();
    }

    public boolean isMusicEnabled() {
        return musicEnabled;
    }

    public void setMusicEnabled(boolean musicEnabled) {
        this.musicEnabled = musicEnabled;
        save();
    }

    public boolean isAutoCollectSun() {
        return autoCollectSun;
    }

    public void setAutoCollectSun(boolean autoCollectSun) {
        this.autoCollectSun = autoCollectSun;
        save();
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
