package pvz.core;

import java.awt.Color;
import java.awt.Font;

public final class Constants {
    private Constants() {}

    public static final String GAME_TITLE = "Plants vs. Zombies 3.0 — Deluxe Illustrated Edition";
    public static final String VERSION = "3.0.0";

    // Logical canvas dimensions (scaled dynamically to window size)
    public static final int WIDTH = 1180;
    public static final int HEIGHT = 740;

    // Lawn grid geometry
    public static final int ROWS = 5;
    public static final int COLS = 9;
    public static final int LAWN_X = 246;
    public static final int LAWN_Y = 126;
    public static final int CELL_W = 92;
    public static final int CELL_H = 104;
    public static final int LAWN_W = COLS * CELL_W;  // 828
    public static final int LAWN_H = ROWS * CELL_H;  // 520

    // House breach threshold
    public static final double MOWER_X = 204.0;
    public static final double BREACH_X = 166.0;

    // Seed slots (8 base, 9 with Crazy Dave Shop upgrade)
    public static final int BASE_SEED_SLOTS = 8;
    public static final int MAX_SEED_SLOTS = 9;
    public static final int MAX_PLANT_FOOD = 4;

    // Campaign & Zen Garden size
    public static final int TOTAL_ADVENTURE_LEVELS = 15;
    public static final int ZEN_POTS = 8;

    // Bowling red line column (columns 0..2 allowed in bowling)
    public static final int BOWLING_MAX_COL = 2;

    // Simulation step (60 FPS)
    public static final int FPS = 60;
    public static final double DT = 1.0 / FPS;

    // UI Palette
    public static final Color WOOD_DARK = new Color(74, 45, 23);
    public static final Color WOOD_MID = new Color(112, 69, 36);
    public static final Color WOOD_LIGHT = new Color(149, 96, 52);
    public static final Color WOOD_BORDER = new Color(46, 27, 13);
    public static final Color PARCHMENT = new Color(246, 234, 203);
    public static final Color PARCHMENT_DARK = new Color(222, 203, 162);
    public static final Color SUN_GOLD = new Color(255, 224, 52);
    public static final Color SUN_ORANGE = new Color(245, 152, 18);
    public static final Color BTN_GREEN = new Color(68, 162, 54);
    public static final Color BTN_GREEN_HOVER = new Color(86, 192, 68);

    public static Font fontBold(int size) {
        return new Font(Font.SANS_SERIF, Font.BOLD, size);
    }

    public static Font fontPlain(int size) {
        return new Font(Font.SANS_SERIF, Font.PLAIN, size);
    }

    public static Font fontSerifBold(int size) {
        return new Font(Font.SERIF, Font.BOLD, size);
    }

    public static double cellCenterX(int col) {
        return LAWN_X + col * CELL_W + CELL_W * 0.5;
    }

    public static double cellCenterY(int row) {
        return LAWN_Y + row * CELL_H + CELL_H * 0.55;
    }

    public static int screenToCol(double x) {
        if (x < LAWN_X || x >= LAWN_X + LAWN_W) return -1;
        return (int) ((x - LAWN_X) / CELL_W);
    }

    public static int screenToRow(double y) {
        if (y < LAWN_Y || y >= LAWN_Y + LAWN_H) return -1;
        return (int) ((y - LAWN_Y) / CELL_H);
    }
}
