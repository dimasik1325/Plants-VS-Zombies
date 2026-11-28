package pvz.core;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SoundEngine {
    public enum Sfx {
        CLICK,
        SUN,
        COIN,
        POWERUP,
        PLANT,
        SHOVEL,
        SHOOT,
        FIREBALL,
        SPLAT,
        METAL_HIT,
        FREEZE,
        CHOMP,
        BIG_CHOMP,
        SQUASH,
        SPLASH,
        POP,
        DOOM,
        ACHIEVEMENT,
        EXPLOSION,
        MOWER,
        SIREN,
        WIN,
        LOSE
    }

    private static final float SAMPLE_RATE = 22050f;
    private static final AudioFormat FORMAT = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);

    private static volatile boolean sfxEnabled = true;
    private static volatile boolean musicEnabled = true;
    private static volatile boolean audioAvailable = true;
    private static volatile boolean headlessMuted = false;

    private static final Map<Sfx, byte[]> CACHE = new EnumMap<>(Sfx.class);
    private static final Map<Sfx, Long> LAST_PLAYED = new EnumMap<>(Sfx.class);

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "pvz-sfx");
        t.setDaemon(true);
        return t;
    });

    private static Thread musicThread;

    static {
        synthesizeAll();
    }

    private SoundEngine() {}

    public static void setHeadlessMuted(boolean muted) {
        headlessMuted = muted;
    }

    public static void setSfxEnabled(boolean enabled) {
        sfxEnabled = enabled;
    }

    public static boolean isSfxEnabled() {
        return sfxEnabled;
    }

    public static void setMusicEnabled(boolean enabled) {
        musicEnabled = enabled;
        if (enabled) {
            ensureMusicThread();
        }
    }

    public static boolean isMusicEnabled() {
        return musicEnabled;
    }

    public static void startMusicIfEnabled() {
        if (musicEnabled && !headlessMuted) {
            ensureMusicThread();
        }
    }

    public static void play(Sfx sfx) {
        if (!sfxEnabled || !audioAvailable || headlessMuted) return;
        long now = System.currentTimeMillis();
        long minGap = switch (sfx) {
            case SHOOT, SPLAT, METAL_HIT, CHOMP -> 65L;
            case SUN, CLICK -> 40L;
            default -> 90L;
        };
        synchronized (LAST_PLAYED) {
            Long prev = LAST_PLAYED.get(sfx);
            if (prev != null && now - prev < minGap) return;
            LAST_PLAYED.put(sfx, now);
        }
        byte[] pcm = CACHE.get(sfx);
        if (pcm == null) return;
        POOL.submit(() -> playBytes(pcm));
    }

    private static void playBytes(byte[] pcm) {
        if (!audioAvailable || headlessMuted) return;
        DataLine.Info info = new DataLine.Info(SourceDataLine.class, FORMAT);
        if (!AudioSystem.isLineSupported(info)) {
            audioAvailable = false;
            return;
        }
        try (SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info)) {
            line.open(FORMAT, Math.max(2048, pcm.length));
            line.start();
            line.write(pcm, 0, pcm.length);
            line.drain();
        } catch (Throwable t) {
            audioAvailable = false;
        }
    }

    private static synchronized void ensureMusicThread() {
        if (musicThread != null && musicThread.isAlive()) return;
        musicThread = new Thread(SoundEngine::musicLoop, "pvz-music");
        musicThread.setDaemon(true);
        musicThread.start();
    }

    private static void musicLoop() {
        // Playful sneaky A-minor pizzicato + bassline loop inspired by PvZ lawn theme
        int[] melodyMidi = {
            69, 72, 76, 75,  76, 72, 69, 0,
            69, 72, 76, 79,  78, 76, 72, 0,
            65, 69, 72, 76,  74, 72, 69, 0,
            64, 68, 71, 74,  72, 71, 68, 64
        };
        int[] bassMidi = {
            45, 0, 52, 0,  45, 0, 52, 0,
            45, 0, 52, 0,  48, 0, 52, 0,
            41, 0, 48, 0,  43, 0, 50, 0,
            40, 0, 47, 0,  40, 0, 44, 47
        };
        double stepSec = 0.22;
        int stepSamples = (int) (SAMPLE_RATE * stepSec);
        byte[] stepBuf = new byte[stepSamples * 2];

        DataLine.Info info = new DataLine.Info(SourceDataLine.class, FORMAT);
        if (!AudioSystem.isLineSupported(info)) {
            audioAvailable = false;
            return;
        }

        int stepIdx = 0;
        SourceDataLine line = null;
        try {
            while (!Thread.currentThread().isInterrupted()) {
                if (!musicEnabled || !audioAvailable || headlessMuted) {
                    if (line != null) {
                        try { line.close(); } catch (Exception ignored) {}
                        line = null;
                    }
                    Thread.sleep(250);
                    continue;
                }
                if (line == null) {
                    line = (SourceDataLine) AudioSystem.getLine(info);
                    line.open(FORMAT, stepSamples * 4);
                    line.start();
                }

                int m = melodyMidi[stepIdx % melodyMidi.length];
                int b = bassMidi[stepIdx % bassMidi.length];
                double mf = m > 0 ? midiToHz(m) : 0;
                double bf = b > 0 ? midiToHz(b) : 0;

                for (int i = 0; i < stepSamples; i++) {
                    double t = i / SAMPLE_RATE;
                    double sig = 0.0;
                    if (mf > 0) {
                        double env = Math.exp(-t * 11.5);
                        sig += (Math.sin(2 * Math.PI * mf * t) + 0.35 * Math.sin(4 * Math.PI * mf * t)) * env * 0.14;
                    }
                    if (bf > 0) {
                        double env = Math.exp(-t * 7.5);
                        sig += (Math.sin(2 * Math.PI * bf * t) + 0.5 * Math.sin(2 * Math.PI * bf * 2 * t)) * env * 0.12;
                    }
                    writeSample(stepBuf, i, sig);
                }
                line.write(stepBuf, 0, stepBuf.length);
                stepIdx++;
            }
        } catch (Throwable t) {
            if (line != null) {
                try { line.close(); } catch (Exception ignored) {}
            }
        }
    }

    private static double midiToHz(int midi) {
        return 440.0 * Math.pow(2.0, (midi - 69) / 12.0);
    }

    private static void synthesizeAll() {
        Random rng = new Random(42L);

        CACHE.put(Sfx.CLICK, synth(0.055, (t, d) ->
            Math.sin(2 * Math.PI * (760 - 250 * (t / d)) * t) * Math.exp(-t * 45) * 0.32
        ));

        CACHE.put(Sfx.SUN, synth(0.28, (t, d) -> {
            double f = t < 0.09 ? 587.33 : (t < 0.18 ? 739.99 : 880.0);
            double localT = t < 0.09 ? t : (t < 0.18 ? t - 0.09 : t - 0.18);
            return (Math.sin(2 * Math.PI * f * t) + 0.3 * Math.sin(4 * Math.PI * f * t))
                * Math.exp(-localT * 14.0) * 0.30;
        }));

        CACHE.put(Sfx.COIN, synth(0.26, (t, d) -> {
            double f = t < 0.08 ? 987.77 : 1318.51;
            double lt = t < 0.08 ? t : t - 0.08;
            return (Math.sin(2 * Math.PI * f * t) + 0.4 * Math.sin(4 * Math.PI * f * t))
                * Math.exp(-lt * 12.0) * 0.28;
        }));

        CACHE.put(Sfx.POWERUP, synth(0.46, (t, d) -> {
            double f = 440.0 + 660.0 * (t / d);
            return (Math.sin(2 * Math.PI * f * t) + 0.35 * Math.sin(4 * Math.PI * f * t))
                * Math.exp(-t * 4.2) * 0.32;
        }));

        CACHE.put(Sfx.FIREBALL, synth(0.16, (t, d) -> {
            double noise = (rng.nextDouble() * 2 - 1) * Math.exp(-t * 18.0) * 0.26;
            double tone = Math.sin(2 * Math.PI * (340 - 150 * (t / d)) * t) * Math.exp(-t * 16.0) * 0.24;
            return noise + tone;
        }));

        CACHE.put(Sfx.SQUASH, synth(0.32, (t, d) -> {
            double thud = Math.sin(2 * Math.PI * (120 * Math.exp(-t * 6.0)) * t) * Math.exp(-t * 8.0) * 0.48;
            double noise = (rng.nextDouble() * 2 - 1) * Math.exp(-t * 16.0) * 0.28;
            return thud + noise;
        }));

        CACHE.put(Sfx.PLANT, synth(0.14, (t, d) -> {
            double f = 150 + 210 * (t / d);
            return Math.sin(2 * Math.PI * f * t) * Math.exp(-t * 22.0) * 0.38;
        }));

        CACHE.put(Sfx.SHOVEL, synth(0.15, (t, d) -> {
            double noise = (rng.nextDouble() * 2 - 1) * Math.exp(-t * 26.0) * 0.25;
            double tone = Math.sin(2 * Math.PI * (340 - 160 * (t / d)) * t) * Math.exp(-t * 20.0) * 0.25;
            return noise + tone;
        }));

        CACHE.put(Sfx.SHOOT, synth(0.10, (t, d) -> {
            double f = 520 - 260 * (t / d);
            return Math.sin(2 * Math.PI * f * t) * Math.exp(-t * 28.0) * 0.28;
        }));

        CACHE.put(Sfx.SPLAT, synth(0.10, (t, d) -> {
            double noise = (rng.nextDouble() * 2 - 1) * Math.exp(-t * 32.0) * 0.24;
            double low = Math.sin(2 * Math.PI * (190 - 90 * (t / d)) * t) * Math.exp(-t * 24.0) * 0.24;
            return noise + low;
        }));

        CACHE.put(Sfx.METAL_HIT, synth(0.18, (t, d) -> {
            double ring = (Math.sin(2 * Math.PI * 910 * t) + 0.7 * Math.sin(2 * Math.PI * 1385 * t)
                + 0.4 * Math.sin(2 * Math.PI * 2120 * t)) * Math.exp(-t * 20.0) * 0.22;
            return ring;
        }));

        CACHE.put(Sfx.FREEZE, synth(0.20, (t, d) ->
            (Math.sin(2 * Math.PI * 1320 * t) + 0.6 * Math.sin(2 * Math.PI * 1760 * t)) * Math.exp(-t * 16.0) * 0.22
        ));

        CACHE.put(Sfx.CHOMP, synth(0.12, (t, d) -> {
            double noise = (rng.nextDouble() * 2 - 1) * Math.exp(-t * 24.0) * 0.26;
            double low = Math.sin(2 * Math.PI * 125 * t) * Math.exp(-t * 22.0) * 0.22;
            return noise + low;
        }));

        CACHE.put(Sfx.BIG_CHOMP, synth(0.28, (t, d) -> {
            double f = 260 - 170 * (t / d);
            double noise = (rng.nextDouble() * 2 - 1) * Math.exp(-t * 14.0) * 0.25;
            return noise + Math.sin(2 * Math.PI * f * t) * Math.exp(-t * 10.0) * 0.35;
        }));

        CACHE.put(Sfx.EXPLOSION, synth(0.55, (t, d) -> {
            double rumble = Math.sin(2 * Math.PI * (95 * Math.exp(-t * 3.5)) * t) * Math.exp(-t * 4.8) * 0.52;
            double blast = (rng.nextDouble() * 2 - 1) * Math.exp(-t * 7.5) * 0.42;
            return rumble + blast;
        }));

        CACHE.put(Sfx.SPLASH, synth(0.28, (t, d) -> {
            double bubble = Math.sin(2 * Math.PI * (240 + 360 * t) * t) * Math.exp(-t * 12.0) * 0.25;
            double spray = (rng.nextDouble() * 2 - 1) * Math.exp(-t * 14.0) * 0.28;
            return bubble + spray;
        }));

        CACHE.put(Sfx.POP, synth(0.10, (t, d) ->
            Math.sin(2 * Math.PI * (780 - 520 * (t / d)) * t) * Math.exp(-t * 28.0) * 0.42
        ));

        CACHE.put(Sfx.DOOM, synth(0.92, (t, d) -> {
            double sub = Math.sin(2 * Math.PI * (64 * Math.exp(-t * 1.9)) * t) * Math.exp(-t * 2.6) * 0.65;
            double roar = (rng.nextDouble() * 2 - 1) * Math.exp(-t * 4.2) * 0.48;
            return sub + roar;
        }));

        CACHE.put(Sfx.ACHIEVEMENT, synth(0.65, (t, d) -> {
            double f = t < 0.16 ? 587.33 : (t < 0.32 ? 783.99 : 1174.66);
            double lt = t < 0.16 ? t : (t < 0.32 ? t - 0.16 : t - 0.32);
            return (Math.sin(2 * Math.PI * f * t) + 0.4 * Math.sin(4 * Math.PI * f * t))
                * Math.exp(-lt * 6.5) * 0.34;
        }));

        CACHE.put(Sfx.MOWER, synth(0.50, (t, d) -> {
            double f = 85 + 65 * (t / d);
            double saw = 2.0 * ((t * f) - Math.floor(0.5 + t * f));
            return saw * Math.exp(-t * 2.5) * 0.28;
        }));

        CACHE.put(Sfx.SIREN, synth(0.75, (t, d) -> {
            double f = t < 0.36 ? 310 + 90 * Math.sin(t * 18) : 235 + 60 * Math.sin(t * 14);
            double harm = Math.sin(2 * Math.PI * f * t) + 0.45 * Math.sin(4 * Math.PI * f * t);
            return harm * Math.exp(-t * 1.8) * 0.26;
        }));

        CACHE.put(Sfx.WIN, synth(0.95, (t, d) -> {
            double f;
            double lt;
            if (t < 0.18) { f = 523.25; lt = t; }
            else if (t < 0.36) { f = 659.25; lt = t - 0.18; }
            else if (t < 0.54) { f = 783.99; lt = t - 0.36; }
            else { f = 1046.50; lt = t - 0.54; }
            return (Math.sin(2 * Math.PI * f * t) + 0.35 * Math.sin(4 * Math.PI * f * t))
                * Math.exp(-lt * 5.0) * 0.32;
        }));

        CACHE.put(Sfx.LOSE, synth(1.05, (t, d) -> {
            double f;
            double lt;
            if (t < 0.25) { f = 311.13; lt = t; }
            else if (t < 0.50) { f = 293.66; lt = t - 0.25; }
            else if (t < 0.75) { f = 277.18; lt = t - 0.50; }
            else { f = 246.94 * (1.0 - 0.06 * Math.sin(t * 24)); lt = t - 0.75; }
            return (Math.sin(2 * Math.PI * f * t) + 0.5 * Math.sin(4 * Math.PI * f * t))
                * Math.exp(-lt * 3.8) * 0.32;
        }));
    }

    @FunctionalInterface
    private interface WaveFn {
        double sample(double t, double duration);
    }

    private static byte[] synth(double durationSec, WaveFn fn) {
        int samples = (int) (SAMPLE_RATE * durationSec);
        byte[] buf = new byte[samples * 2];
        for (int i = 0; i < samples; i++) {
            double t = i / SAMPLE_RATE;
            double v = fn.sample(t, durationSec);
            writeSample(buf, i, v);
        }
        return buf;
    }

    private static void writeSample(byte[] buf, int sampleIndex, double normalized) {
        double clamped = Math.max(-0.98, Math.min(0.98, normalized));
        short s = (short) (clamped * 32767);
        buf[sampleIndex * 2] = (byte) (s & 0xFF);
        buf[sampleIndex * 2 + 1] = (byte) ((s >> 8) & 0xFF);
    }
}
