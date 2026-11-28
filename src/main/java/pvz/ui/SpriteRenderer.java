package pvz.ui;

import pvz.core.AssetLoader;
import pvz.core.Constants;
import pvz.model.Grave;
import pvz.model.Lawnmower;
import pvz.model.LevelConfig;
import pvz.model.Particle;
import pvz.model.Plant;
import pvz.model.PlantType;
import pvz.model.Projectile;
import pvz.model.SunOrb;
import pvz.model.Zombie;
import pvz.model.ZombieType;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

public final class SpriteRenderer {
    private static final Map<LevelConfig.Theme, BufferedImage> BG_CACHE = new EnumMap<>(LevelConfig.Theme.class);

    private SpriteRenderer() {}

    public static void enableQuality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    public static void drawYardBackground(Graphics2D g, LevelConfig.Theme theme, double animTime, boolean hdArt) {
        String assetName = switch (theme) {
            case DAY -> "lawn_day.jpg";
            case NIGHT -> "lawn_night.jpg";
            case POOL -> "lawn_pool.jpg";
            case ROOF -> "lawn_roof.jpg";
        };
        BufferedImage hdImg = hdArt ? AssetLoader.get(assetName) : null;
        if (hdImg != null) {
            g.drawImage(hdImg, 0, 0, Constants.WIDTH, Constants.HEIGHT, null);
            drawHybridTacticalGrid(g, theme, animTime);
        } else {
            g.drawImage(getLawnBackground(theme), 0, 0, null);
            if (theme == LevelConfig.Theme.POOL) {
                drawAnimatedPoolRipples(g, animTime, false);
            }
        }
    }

    private static void drawHybridTacticalGrid(Graphics2D g, LevelConfig.Theme theme, double animTime) {
        boolean night = (theme == LevelConfig.Theme.NIGHT);
        boolean pool = (theme == LevelConfig.Theme.POOL);
        boolean roof = (theme == LevelConfig.Theme.ROOF);

        // Soft porch strip on left for Lawnmowers so they stand out cleanly against painted art!
        g.setColor(night ? new Color(26, 24, 42, 118) : new Color(64, 44, 26, 96));
        int mx0 = (int) Constants.MOWER_X - 34;
        g.fillRoundRect(mx0, Constants.LAWN_Y - 4,
            Constants.LAWN_X - mx0, Constants.LAWN_H + 8, 12, 12);

        for (int r = 0; r < Constants.ROWS; r++) {
            boolean waterRow = pool && (r == 1 || r == 2);
            for (int c = 0; c < Constants.COLS; c++) {
                int cx = Constants.LAWN_X + c * Constants.CELL_W;
                int cy = Constants.LAWN_Y + r * Constants.CELL_H;
                boolean even = ((r + c) % 2 == 0);

                if (waterRow) {
                    g.setColor(even ? new Color(18, 168, 224, 158) : new Color(12, 142, 204, 168));
                } else if (roof) {
                    g.setColor(even ? new Color(188, 92, 54, 108) : new Color(152, 68, 38, 118));
                } else if (night) {
                    g.setColor(even ? new Color(36, 98, 82, 112) : new Color(24, 72, 62, 124));
                } else {
                    g.setColor(even ? new Color(96, 198, 56, 96) : new Color(68, 158, 38, 108));
                }
                g.fillRect(cx, cy, Constants.CELL_W, Constants.CELL_H);

                g.setColor(new Color(255, 255, 255, waterRow ? 42 : 24));
                g.setStroke(new BasicStroke(1f));
                g.drawRect(cx, cy, Constants.CELL_W, Constants.CELL_H);
            }
        }

        if (pool) {
            drawAnimatedPoolRipples(g, animTime, true);
        }

        g.setColor(new Color(0, 0, 0, 95));
        g.setStroke(new BasicStroke(3f));
        g.drawRect(Constants.LAWN_X, Constants.LAWN_Y, Constants.LAWN_W, Constants.LAWN_H);
    }

    public static void drawAnimatedPoolRipples(Graphics2D g, double animTime, boolean copingBorder) {
        int poolY = Constants.LAWN_Y + Constants.CELL_H;
        int poolH = Constants.CELL_H * 2;

        if (copingBorder) {
            g.setColor(new Color(235, 238, 242, 195));
            g.setStroke(new BasicStroke(4f));
            g.drawRect(Constants.LAWN_X, poolY, Constants.LAWN_W, poolH);
        }

        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(195, 248, 255, 115));
        for (int row = 1; row <= 2; row++) {
            int baseY = Constants.LAWN_Y + row * Constants.CELL_H;
            for (int i = 0; i < 11; i++) {
                double shift = Math.sin(animTime * 2.4 + i * 0.9 + row) * 14.0;
                int rx = Constants.LAWN_X + 26 + i * 74 + (int) shift;
                int ry = baseY + 28 + (i % 3) * 22;
                if (rx + 36 < Constants.LAWN_X + Constants.LAWN_W) {
                    g.drawArc(rx, ry, 34, 9, 15, 150);
                }
            }
        }
    }

    public static void drawLilyPad(Graphics2D g, double cx, double cy, double animTime) {
        AffineTransform old = g.getTransform();
        double bob = Math.sin(animTime * 2.8 + cx * 0.03) * 2.2;
        g.translate(cx, cy + 12 + bob);

        // Water ripple halo
        g.setColor(new Color(185, 248, 255, 110));
        g.setStroke(new BasicStroke(1.8f));
        g.drawOval(-36, -12, 72, 28);

        // Floating green pad with classic notch
        g.setColor(new Color(52, 156, 66));
        g.fillArc(-32, -11, 64, 26, 22, 326);
        g.setColor(new Color(98, 208, 96));
        g.fillArc(-27, -8, 54, 20, 26, 318);
        g.setColor(new Color(24, 94, 34));
        g.setStroke(new BasicStroke(2.2f));
        g.drawArc(-32, -11, 64, 26, 22, 326);

        // Center vein lines & tiny pink water-lily bud at rim!
        g.setColor(new Color(156, 236, 138, 160));
        g.drawLine(0, 2, -20, -4);
        g.drawLine(0, 2, -18, 6);
        g.drawLine(0, 2, 16, -5);
        g.setColor(new Color(255, 168, 204));
        g.fillOval(-28, -9, 10, 7);
        g.setTransform(old);
    }

    public static synchronized BufferedImage getLawnBackground(LevelConfig.Theme theme) {
        BufferedImage cached = BG_CACHE.get(theme);
        if (cached != null) return cached;

        BufferedImage img = new BufferedImage(Constants.WIDTH, Constants.HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        enableQuality(g);

        boolean night = (theme == LevelConfig.Theme.NIGHT);
        boolean dusk = (theme == LevelConfig.Theme.ROOF);
        boolean pool = (theme == LevelConfig.Theme.POOL);

        // Sky backdrop along top
        Color skyTop = night ? new Color(18, 22, 52) : (dusk ? new Color(122, 54, 78) : new Color(115, 198, 250));
        Color skyBot = night ? new Color(36, 44, 88) : (dusk ? new Color(238, 136, 74) : new Color(186, 232, 255));
        g.setPaint(new GradientPaint(0, 0, skyTop, 0, Constants.LAWN_Y + 30, skyBot));
        g.fillRect(0, 0, Constants.WIDTH, Constants.LAWN_Y + 30);

        // Stars / Moon at night
        Random rng = new Random(1325L);
        if (night) {
            g.setColor(new Color(255, 255, 230, 190));
            for (int i = 0; i < 36; i++) {
                int sx = rng.nextInt(Constants.WIDTH);
                int sy = rng.nextInt(Constants.LAWN_Y - 15);
                g.fillOval(sx, sy, 3, 3);
            }
            g.setColor(new Color(245, 246, 210, 220));
            g.fillOval(1040, 18, 44, 44);
            g.setColor(skyTop);
            g.fillOval(1054, 14, 38, 38);
        }

        // Ground surround (garden earth / backyard trim)
        Color yardBg = night ? new Color(28, 52, 46) : (dusk ? new Color(64, 92, 44) : new Color(72, 134, 48));
        g.setColor(yardBg);
        g.fillRect(0, Constants.LAWN_Y - 12, Constants.WIDTH, Constants.HEIGHT - Constants.LAWN_Y + 12);

        // Wooden garden fence along top edge of lawn
        Color fenceFill = night ? new Color(82, 78, 102) : (dusk ? new Color(156, 112, 84) : new Color(214, 192, 158));
        Color fenceLine = night ? new Color(44, 40, 62) : new Color(112, 84, 58);
        g.setColor(fenceFill);
        g.fillRect(Constants.LAWN_X - 18, Constants.LAWN_Y - 36, Constants.LAWN_W + 44, 10);
        g.fillRect(Constants.LAWN_X - 18, Constants.LAWN_Y - 18, Constants.LAWN_W + 44, 10);
        for (int fx = Constants.LAWN_X - 12; fx < Constants.LAWN_X + Constants.LAWN_W + 25; fx += 28) {
            Polygon picket = new Polygon(
                new int[]{fx, fx + 9, fx + 18, fx + 18, fx},
                new int[]{Constants.LAWN_Y - 38, Constants.LAWN_Y - 48, Constants.LAWN_Y - 38, Constants.LAWN_Y + 2, Constants.LAWN_Y + 2},
                5
            );
            g.setColor(fenceFill);
            g.fill(picket);
            g.setColor(fenceLine);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(picket);
        }

        // Decorative bushes along top & bottom lawn borders
        Color bushDark = night ? new Color(24, 62, 54) : (dusk ? new Color(48, 96, 42) : new Color(44, 122, 42));
        Color bushLight = night ? new Color(38, 88, 74) : (dusk ? new Color(76, 132, 52) : new Color(68, 162, 56));
        for (int bx = 220; bx < 1090; bx += 54) {
            int bh = 28 + rng.nextInt(14);
            g.setColor(bushDark);
            g.fillOval(bx, Constants.LAWN_Y - bh / 2 - 4, 68, bh);
            g.setColor(bushLight);
            g.fillOval(bx + 6, Constants.LAWN_Y - bh / 2 - 2, 52, bh - 6);

            g.setColor(bushDark);
            g.fillOval(bx - 10, Constants.LAWN_Y + Constants.LAWN_H - 10, 74, 38);
            g.setColor(bushLight);
            g.fillOval(bx - 2, Constants.LAWN_Y + Constants.LAWN_H - 6, 56, 28);
        }

        // Left side: House wall, wooden porch, steps & "HOME" welcome mat!
        Color houseWall = night ? new Color(68, 66, 92) : (dusk ? new Color(188, 146, 118) : new Color(228, 212, 184));
        g.setColor(houseWall);
        g.fillRect(0, Constants.LAWN_Y - 30, 168, Constants.LAWN_H + 60);
        // Siding lines
        g.setColor(new Color(0, 0, 0, 26));
        for (int sy = Constants.LAWN_Y - 20; sy < Constants.LAWN_Y + Constants.LAWN_H + 40; sy += 22) {
            g.drawLine(0, sy, 168, sy);
        }
        // House roof overhang shadow
        g.setColor(night ? new Color(42, 32, 48) : new Color(138, 62, 48));
        g.fillRect(0, Constants.LAWN_Y - 40, 178, 22);

        // Warm lit house window
        g.setColor(new Color(74, 48, 32));
        g.fillRoundRect(24, Constants.LAWN_Y + 60, 86, 120, 10, 10);
        g.setPaint(new GradientPaint(24, Constants.LAWN_Y + 60, new Color(255, 228, 132),
            24, Constants.LAWN_Y + 180, new Color(245, 178, 72)));
        g.fillRoundRect(32, Constants.LAWN_Y + 68, 70, 104, 6, 6);
        g.setColor(new Color(74, 48, 32));
        g.setStroke(new BasicStroke(4f));
        g.drawLine(67, Constants.LAWN_Y + 68, 67, Constants.LAWN_Y + 172);
        g.drawLine(32, Constants.LAWN_Y + 120, 102, Constants.LAWN_Y + 120);

        // Porch wood deck & stone path (x = 168 .. LAWN_X)
        g.setColor(night ? new Color(66, 52, 44) : new Color(156, 112, 72));
        g.fillRect(160, Constants.LAWN_Y - 6, Constants.LAWN_X - 160, Constants.LAWN_H + 12);
        g.setColor(new Color(0, 0, 0, 42));
        for (int py = Constants.LAWN_Y; py < Constants.LAWN_Y + Constants.LAWN_H; py += 26) {
            g.drawLine(160, py, Constants.LAWN_X, py);
        }
        // Welcome mat in center lane
        int matY = (int) Constants.cellCenterY(2) - 34;
        g.setColor(new Color(172, 92, 48));
        g.fillRoundRect(168, matY, 64, 68, 8, 8);
        g.setColor(new Color(108, 52, 24));
        g.setStroke(new BasicStroke(2.5f));
        g.drawRoundRect(168, matY, 64, 68, 8, 8);

        // Right side: Street & sidewalk curb (x = LAWN_X + LAWN_W .. WIDTH)
        int streetX = Constants.LAWN_X + Constants.LAWN_W;
        g.setColor(night ? new Color(64, 68, 82) : new Color(172, 170, 164));
        g.fillRect(streetX, Constants.LAWN_Y - 12, 24, Constants.LAWN_H + 24);
        g.setColor(night ? new Color(42, 45, 56) : new Color(96, 98, 104));
        g.fillRect(streetX + 24, Constants.LAWN_Y - 12, Constants.WIDTH - streetX - 24, Constants.LAWN_H + 24);
        // Sidewalk joints
        g.setColor(new Color(0, 0, 0, 45));
        for (int sy = Constants.LAWN_Y; sy < Constants.LAWN_Y + Constants.LAWN_H; sy += 52) {
            g.drawLine(streetX, sy, streetX + 24, sy);
        }

        // 5x9 Checkerboard Grass Lawn!
        for (int r = 0; r < Constants.ROWS; r++) {
            for (int c = 0; c < Constants.COLS; c++) {
                int cx = Constants.LAWN_X + c * Constants.CELL_W;
                int cy = Constants.LAWN_Y + r * Constants.CELL_H;
                boolean even = ((r + c) % 2 == 0);
                Color grass;
                if (pool && (r == 1 || r == 2)) {
                    grass = even ? new Color(26, 178, 232) : new Color(18, 154, 212);
                } else if (night) {
                    grass = even ? new Color(42, 96, 78) : new Color(34, 82, 68);
                } else if (dusk) {
                    grass = even ? new Color(186, 94, 58) : new Color(162, 76, 44);
                } else {
                    grass = even ? new Color(104, 196, 62) : new Color(84, 174, 48);
                }
                g.setColor(grass);
                g.fillRect(cx, cy, Constants.CELL_W, Constants.CELL_H);

                // Subtle grass blade tufts
                g.setColor(new Color(255, 255, 255, night ? 14 : 24));
                for (int t = 0; t < 3; t++) {
                    int gx = cx + 14 + rng.nextInt(Constants.CELL_W - 28);
                    int gy = cy + 18 + rng.nextInt(Constants.CELL_H - 30);
                    g.drawLine(gx, gy, gx - 3, gy - 7);
                    g.drawLine(gx, gy, gx + 3, gy - 6);
                }
            }
        }

        // Crisp lawn outer frame shadow
        g.setColor(new Color(0, 0, 0, 55));
        g.setStroke(new BasicStroke(3f));
        g.drawRect(Constants.LAWN_X, Constants.LAWN_Y, Constants.LAWN_W, Constants.LAWN_H);

        // Bottom soil trim bar
        g.setPaint(new GradientPaint(0, Constants.LAWN_Y + Constants.LAWN_H + 16,
            new Color(44, 30, 18), 0, Constants.HEIGHT, new Color(26, 18, 11)));
        g.fillRect(0, Constants.LAWN_Y + Constants.LAWN_H + 18, Constants.WIDTH,
            Constants.HEIGHT - (Constants.LAWN_Y + Constants.LAWN_H + 18));

        g.dispose();
        BG_CACHE.put(theme, img);
        return img;
    }

    public static void drawBowlingLine(Graphics2D g) {
        int lineX = Constants.LAWN_X + (Constants.BOWLING_MAX_COL + 1) * Constants.CELL_W;
        Stroke old = g.getStroke();
        g.setColor(new Color(230, 42, 42, 210));
        g.setStroke(new BasicStroke(5f));
        g.drawLine(lineX, Constants.LAWN_Y, lineX, Constants.LAWN_Y + Constants.LAWN_H);
        g.setColor(new Color(255, 220, 220, 160));
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
            10f, new float[]{10f, 8f}, 0f));
        g.drawLine(lineX + 4, Constants.LAWN_Y, lineX + 4, Constants.LAWN_Y + Constants.LAWN_H);
        g.setStroke(old);
    }

    public static void drawGrave(Graphics2D g, Grave grave) {
        AffineTransform old = g.getTransform();
        double shakeX = grave.shakeTimer > 0 ? Math.sin(grave.shakeTimer * 48.0) * 3.5 : 0;
        g.translate(grave.x + shakeX, grave.y + (1.0 - grave.spawnRise) * 28.0);

        // Ground dirt mound
        g.setColor(new Color(74, 54, 36));
        g.fillOval(-34, 16, 68, 20);

        // Stone slab
        g.setColor(new Color(96, 102, 114));
        g.fillRoundRect(-25, -34, 50, 56, 22, 22);
        g.setColor(new Color(128, 134, 148));
        g.fillRoundRect(-21, -30, 42, 48, 18, 18);
        g.setColor(new Color(52, 56, 66));
        g.setStroke(new BasicStroke(2.2f));
        g.drawRoundRect(-25, -34, 50, 56, 22, 22);

        // RIP engraving / cross
        g.setColor(new Color(64, 68, 78));
        if (grave.style == 0) {
            g.setFont(Constants.fontSerifBold(13));
            g.drawString("R.I.P.", -16, -6);
        } else {
            g.fillRect(-3, -20, 6, 24);
            g.fillRect(-11, -13, 22, 6);
        }
        // Re-cover bottom edge with fresh soil clods
        g.setColor(new Color(98, 72, 46));
        g.fillOval(-30, 14, 24, 12);
        g.fillOval(-8, 16, 26, 12);
        g.fillOval(10, 14, 22, 12);

        g.setTransform(old);
    }

    public static void drawLawnmower(Graphics2D g, Lawnmower m) {
        if (m.state == Lawnmower.State.SPENT) return;
        AffineTransform old = g.getTransform();
        double rumbleY = m.state == Lawnmower.State.ACTIVE ? Math.sin(m.wheelAngle * 2.5) * 1.8 : 0;
        g.translate(m.x, m.y + rumbleY);

        // Shadow
        g.setColor(new Color(0, 0, 0, 65));
        g.fillOval(-30, 12, 60, 14);

        // Push handle
        g.setColor(new Color(185, 194, 204));
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(-16, -4, -34, -34);
        g.setColor(new Color(45, 48, 52));
        g.drawLine(-38, -36, -28, -32);

        // Red mower chassis
        g.setColor(new Color(214, 42, 38));
        g.fillRoundRect(-24, -14, 50, 26, 12, 12);
        g.setColor(new Color(246, 86, 76));
        g.fillRoundRect(-20, -11, 40, 10, 8, 8);
        g.setColor(new Color(118, 18, 16));
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(-24, -14, 50, 26, 12, 12);

        // Engine block on top
        g.setColor(new Color(74, 80, 88));
        g.fillRoundRect(-9, -24, 20, 13, 5, 5);
        g.setColor(new Color(220, 224, 230));
        g.fillRect(-5, -27, 12, 4);

        // Front bumper blade guard
        g.setColor(new Color(210, 215, 222));
        g.fillRoundRect(20, -4, 9, 14, 4, 4);

        // Wheels
        drawWheel(g, -14, 12, 10, m.wheelAngle);
        drawWheel(g, 14, 13, 9, m.wheelAngle);

        g.setTransform(old);
    }

    private static void drawWheel(Graphics2D g, int wx, int wy, int r, double angle) {
        g.setColor(new Color(34, 36, 40));
        g.fillOval(wx - r, wy - r, r * 2, r * 2);
        g.setColor(new Color(218, 222, 228));
        g.fillOval(wx - r / 2, wy - r / 2, r, r);
        g.setColor(new Color(90, 95, 102));
        int sx = (int) (Math.cos(angle) * (r - 2));
        int sy = (int) (Math.sin(angle) * (r - 2));
        g.drawLine(wx - sx, wy - sy, wx + sx, wy + sy);
    }

    public static void drawPlant(Graphics2D g, Plant p, boolean showHpBar) {
        AffineTransform old = g.getTransform();
        double sway = Math.sin(p.swayPhase) * 2.5;
        double scaleX = 1.0 + (p.shootAnim > 0 ? 0.14 * (p.shootAnim / 0.24) : 0.0);
        double scaleY = 1.0 - (p.shootAnim > 0 ? 0.08 * (p.shootAnim / 0.24) : 0.0);

        double fuse = p.fuseProgress();
        if (fuse > 0) {
            double swell = 1.0 + fuse * 0.28 + Math.sin(p.age * 38.0) * 0.05;
            scaleX *= swell;
            scaleY *= swell;
        }

        // Ground shadow stays at baseGroundY even when Squash leaps!
        g.setColor(new Color(0, 0, 0, 58));
        g.fillOval((int) p.x - 28, (int) p.baseGroundY + 18, 56, 16);

        g.translate(p.x, p.y);
        if (p.plantFoodTimer > 0) {
            g.setColor(new Color(120, 255, 110, 115));
            g.fillOval(-36, -42, 72, 72);
        }

        g.scale(scaleX, scaleY);
        drawPlantSprite(g, p.type, sway, p);

        if (p.hurtFlash > 0) {
            Composite cOld = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.28f));
            g.setColor(Color.WHITE);
            g.fillOval(-28, -36, 56, 62);
            g.setComposite(cOld);
        }

        g.setTransform(old);

        if (showHpBar && p.hp < p.maxHp && p.maxHp < 9000) {
            drawMiniHpBar(g, p.x, p.baseGroundY - 46, 44, p.hp / p.maxHp, new Color(98, 226, 72));
        }
    }

    public static void drawPlantIcon(Graphics2D g, PlantType type, double cx, double cy, double scale, double animTime) {
        AffineTransform old = g.getTransform();
        g.translate(cx, cy);
        g.scale(scale, scale);
        drawPlantSprite(g, type, Math.sin(animTime * 2.5) * 1.6, null);
        g.setTransform(old);
    }

    private static void drawPlantSprite(Graphics2D g, PlantType type, double sway, Plant livePlant) {
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (type) {
            case PEASHOOTER, SNOW_PEA, REPEATER -> {
                boolean snow = (type == PlantType.SNOW_PEA);
                boolean repeater = (type == PlantType.REPEATER);
                Color bodyMain = snow ? new Color(92, 198, 245) : (repeater ? new Color(68, 178, 48) : new Color(96, 206, 58));
                Color bodyDark = snow ? new Color(42, 128, 182) : new Color(36, 112, 28);
                Color stemCol = snow ? new Color(68, 162, 148) : new Color(58, 152, 42);

                // Base leaves
                drawLeafBase(g, snow ? new Color(76, 178, 168) : new Color(68, 172, 48), bodyDark);

                // Curved stem
                Path2D stem = new Path2D.Double();
                stem.moveTo(0, 20);
                stem.quadTo(-6 + sway * 0.5, 2, sway, -12);
                g.setColor(stemCol);
                g.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(stem);
                g.setStroke(new BasicStroke(2.2f));

                int hx = (int) sway;
                int hy = -18;

                // Back crest (ice crystals for Snow Pea, extra leaves for Repeater, single leaf for Peashooter)
                if (snow) {
                    g.setColor(new Color(188, 242, 255));
                    Polygon p1 = new Polygon(new int[]{hx - 14, hx - 32, hx - 18}, new int[]{hy - 12, hy - 20, hy - 2}, 3);
                    Polygon p2 = new Polygon(new int[]{hx - 16, hx - 34, hx - 16}, new int[]{hy - 2, hy - 4, hy + 8}, 3);
                    g.fill(p1); g.fill(p2);
                    g.setColor(bodyDark);
                    g.draw(p1); g.draw(p2);
                } else {
                    g.setColor(new Color(62, 164, 44));
                    g.fillOval(hx - 29, hy - 14, 18, 11);
                    g.setColor(bodyDark);
                    g.drawOval(hx - 29, hy - 14, 18, 11);
                    if (repeater) {
                        g.setColor(new Color(52, 148, 38));
                        g.fillOval(hx - 27, hy - 4, 17, 10);
                        g.setColor(bodyDark);
                        g.drawOval(hx - 27, hy - 4, 17, 10);
                    }
                }

                // Snout tube
                g.setColor(bodyMain);
                g.fillRoundRect(hx + 8, hy - 11, 23, 17, 10, 10);
                g.setColor(bodyDark);
                g.drawRoundRect(hx + 8, hy - 11, 23, 17, 10, 10);
                g.fillOval(hx + 24, hy - 9, 7, 13);

                // Round head
                g.setColor(bodyMain);
                g.fillOval(hx - 20, hy - 20, 36, 33);
                // Highlight
                g.setColor(new Color(255, 255, 255, 90));
                g.fillOval(hx - 13, hy - 16, 14, 9);
                g.setColor(bodyDark);
                g.drawOval(hx - 20, hy - 20, 36, 33);

                // Eyes
                g.setColor(new Color(22, 24, 28));
                g.fillOval(hx - 2, hy - 11, 7, 9);
                g.setColor(Color.WHITE);
                g.fillOval(hx, hy - 10, 3, 3);

                if (repeater) {
                    // Fierce leafy brow
                    g.setColor(new Color(38, 118, 28));
                    g.setStroke(new BasicStroke(3.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.drawLine(hx - 8, hy - 14, hx + 8, hy - 10);
                    g.setStroke(new BasicStroke(2.2f));
                }
            }

            case SUNFLOWER -> {
                drawLeafBase(g, new Color(76, 178, 48), new Color(36, 108, 24));
                g.setColor(new Color(66, 158, 42));
                g.setStroke(new BasicStroke(7.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine(0, 20, (int) sway, -12);
                g.setStroke(new BasicStroke(2f));

                int hx = (int) sway;
                int hy = -15;

                // Warm glow when sun is almost ready
                if (livePlant != null && livePlant.actionTimer < 2.2) {
                    g.setColor(new Color(255, 235, 80, 95));
                    g.fillOval(hx - 34, hy - 34, 68, 68);
                }

                // 12 golden petals
                for (int i = 0; i < 12; i++) {
                    double ang = i * (Math.PI * 2 / 12.0);
                    AffineTransform pOld = g.getTransform();
                    g.translate(hx, hy);
                    g.rotate(ang);
                    g.setColor(i % 2 == 0 ? new Color(255, 214, 34) : new Color(248, 184, 22));
                    g.fillOval(11, -7, 16, 14);
                    g.setColor(new Color(184, 112, 12));
                    g.drawOval(11, -7, 16, 14);
                    g.setTransform(pOld);
                }

                // Brown seed face
                g.setColor(new Color(116, 68, 30));
                g.fillOval(hx - 18, hy - 18, 36, 36);
                g.setColor(new Color(142, 86, 40));
                g.fillOval(hx - 14, hy - 15, 28, 28);
                g.setColor(new Color(68, 38, 16));
                g.drawOval(hx - 18, hy - 18, 36, 36);

                // Happy eyes & smile
                g.setColor(new Color(24, 18, 14));
                g.fillOval(hx - 9, hy - 7, 5, 7);
                g.fillOval(hx + 4, hy - 7, 5, 7);
                g.setColor(Color.WHITE);
                g.fillOval(hx - 8, hy - 6, 2, 2);
                g.fillOval(hx + 5, hy - 6, 2, 2);
                g.setColor(new Color(24, 18, 14));
                g.drawArc(hx - 8, hy - 2, 16, 11, 195, 150);
            }

            case WALL_NUT, BOWLING_NUT, EXPLODE_O_NUT -> {
                boolean red = (type == PlantType.EXPLODE_O_NUT);
                boolean knight = (livePlant != null && livePlant.knightArmor);
                double hpRatio = livePlant != null ? (livePlant.hp / livePlant.maxHp) : 1.0;

                Color shell = red ? new Color(218, 52, 46) : new Color(186, 134, 72);
                Color shellLight = red ? new Color(248, 96, 84) : new Color(214, 164, 98);
                Color shellBorder = red ? new Color(118, 20, 18) : new Color(98, 64, 28);

                int wx = (int) (sway * 0.4);
                g.setColor(shell);
                g.fillRoundRect(wx - 24, -30, 48, 54, 28, 28);
                g.setColor(shellLight);
                g.fillRoundRect(wx - 18, -26, 32, 42, 22, 22);
                g.setColor(shellBorder);
                g.setStroke(new BasicStroke(2.6f));
                g.drawRoundRect(wx - 24, -30, 48, 54, 28, 28);

                if (knight) {
                    // Gleaming Knight Steel Armor!
                    g.setColor(new Color(184, 198, 214));
                    g.fillRoundRect(wx - 26, -33, 52, 24, 18, 18);
                    g.fillRect(wx - 25, 10, 50, 14);
                    g.setColor(new Color(72, 84, 98));
                    g.drawRoundRect(wx - 26, -33, 52, 24, 18, 18);
                    g.drawRect(wx - 25, 10, 50, 14);
                    // Red knight plume on top!
                    g.setColor(new Color(224, 48, 42));
                    g.fillOval(wx - 8, -42, 16, 11);
                }

                // Damage cracks if hurt
                if (hpRatio < 0.66) {
                    g.setColor(shellBorder);
                    g.drawLine(wx - 18, -18, wx - 9, -10);
                    g.drawLine(wx - 9, -10, wx - 14, -2);
                }
                if (hpRatio < 0.33) {
                    g.drawLine(wx + 18, -14, wx + 8, -4);
                    g.drawLine(wx + 8, -4, wx + 13, 6);
                    g.setColor(new Color(110, 210, 255));
                    g.fillOval(wx + 12, -2, 5, 8);
                }

                // Eyes
                g.setColor(Color.WHITE);
                g.fillOval(wx - 13, -12, 11, 13);
                g.fillOval(wx + 2, -12, 11, 13);
                g.setColor(shellBorder);
                g.drawOval(wx - 13, -12, 11, 13);
                g.drawOval(wx + 2, -12, 11, 13);
                g.setColor(new Color(24, 24, 24));
                g.fillOval(wx - 8, -8, 5, 6);
                g.fillOval(wx + 6, -8, 5, 6);

                // Mouth expression
                if (hpRatio >= 0.66) {
                    g.drawArc(wx - 7, 3, 14, 8, 190, 160);
                } else if (hpRatio >= 0.33) {
                    g.drawLine(wx - 6, 9, wx + 6, 9);
                } else {
                    g.drawArc(wx - 7, 6, 14, 8, 15, 150);
                }
            }

            case POTATO_MINE -> {
                boolean armed = (livePlant == null) || livePlant.armed;
                // Dirt mound
                g.setColor(new Color(108, 76, 46));
                g.fillOval(-28, 8, 56, 20);

                if (!armed) {
                    // Buried antenna sticking out!
                    g.setColor(new Color(142, 108, 68));
                    g.setStroke(new BasicStroke(3f));
                    g.drawLine(0, 12, 0, -10);
                    boolean blink = ((int) (livePlant.age * 4) % 2 == 0);
                    g.setColor(blink ? new Color(255, 64, 54) : new Color(165, 38, 32));
                    g.fillOval(-7, -20, 14, 14);
                    g.setColor(new Color(72, 24, 20));
                    g.drawOval(-7, -20, 14, 14);
                } else {
                    // Popped-up chubby potato with buck tooth & glowing red beacon!
                    g.setColor(new Color(198, 156, 96));
                    g.fillOval(-24, -14, 48, 34);
                    g.setColor(new Color(114, 82, 42));
                    g.drawOval(-24, -14, 48, 34);
                    // Antenna
                    g.drawLine(0, -14, 0, -27);
                    g.setColor(new Color(255, 48, 42));
                    g.fillOval(-7, -36, 14, 14);
                    g.setColor(new Color(255, 190, 180));
                    g.fillOval(-3, -33, 4, 4);
                    // Eyes & cute buck teeth
                    g.setColor(Color.WHITE);
                    g.fillOval(-13, -6, 10, 10);
                    g.fillOval(3, -6, 10, 10);
                    g.setColor(Color.BLACK);
                    g.fillOval(-9, -3, 4, 5);
                    g.fillOval(6, -3, 4, 5);
                    g.setColor(Color.WHITE);
                    g.fillRect(-5, 7, 10, 6);
                    g.setColor(new Color(90, 62, 34));
                    g.drawRect(-5, 7, 10, 6);
                    g.drawLine(0, 7, 0, 13);
                }
            }

            case CHERRY_BOMB -> {
                // Twin stems meeting at top leaf
                g.setColor(new Color(62, 158, 42));
                g.setStroke(new BasicStroke(3.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine(-14, 2, -2, -26);
                g.drawLine(15, 4, -2, -26);
                g.fillOval(-2, -31, 16, 9);
                g.setStroke(new BasicStroke(2.2f));

                drawCherryHead(g, -16, 6, 19);
                drawCherryHead(g, 15, 8, 17);
            }

            case CHOMPER -> {
                boolean chewing = livePlant != null && livePlant.chewTimer > 0;
                double lungeX = livePlant != null && livePlant.lungeAnim > 0 ? 18.0 * (livePlant.lungeAnim / 0.36) : 0;

                drawLeafBase(g, new Color(64, 162, 44), new Color(30, 96, 22));
                g.setColor(new Color(74, 148, 48));
                g.setStroke(new BasicStroke(7.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine(0, 20, (int) (sway + lungeX * 0.6), -8);
                g.setStroke(new BasicStroke(2.2f));

                int hx = (int) (sway + lungeX);
                int hy = -16;

                // Spiked green collar
                g.setColor(new Color(76, 184, 52));
                g.fillOval(hx - 14, hy + 4, 24, 12);

                // Big purple bulb head
                g.setColor(new Color(138, 64, 192));
                g.fillOval(hx - 22, hy - 22, 46, 38);
                g.setColor(new Color(92, 34, 136));
                g.fillOval(hx - 15, hy - 14, 8, 8);
                g.fillOval(hx - 6, hy - 4, 6, 6);
                g.setColor(new Color(62, 20, 96));
                g.drawOval(hx - 22, hy - 22, 46, 38);

                if (!chewing) {
                    // Wide open toothed mouth!
                    g.setColor(new Color(72, 16, 48));
                    g.fillArc(hx - 4, hy - 16, 28, 28, -45, 95);
                    g.setColor(Color.WHITE);
                    for (int t = 0; t < 3; t++) {
                        int tx = hx + 6 + t * 6;
                        g.fillPolygon(new int[]{tx, tx + 3, tx + 6}, new int[]{hy - 11, hy - 4, hy - 10}, 3);
                        g.fillPolygon(new int[]{tx, tx + 3, tx + 6}, new int[]{hy + 7, hy + 1, hy + 6}, 3);
                    }
                } else {
                    // Puffed cheeks chewing!
                    int puff = (int) (Math.sin(livePlant.age * 10.0) * 3);
                    g.setColor(new Color(164, 88, 216));
                    g.fillOval(hx + 2, hy - 8 - puff, 18, 16 + puff);
                    g.setColor(new Color(62, 20, 96));
                    g.drawLine(hx + 6, hy, hx + 20, hy);
                }
            }

            case PUFF_SHROOM -> {
                // Cute short cream stalk
                g.setColor(new Color(244, 234, 210));
                g.fillRoundRect(-12, 2, 24, 20, 10, 10);
                g.setColor(new Color(128, 112, 92));
                g.drawRoundRect(-12, 2, 24, 20, 10, 10);
                // Spore snout
                g.setColor(new Color(244, 234, 210));
                g.fillOval(8, 6, 10, 9);
                g.setColor(new Color(92, 54, 122));
                g.fillOval(13, 8, 4, 5);
                // Big eyes
                g.setColor(new Color(26, 22, 32));
                g.fillOval(-4, 6, 5, 6);
                g.fillOval(3, 6, 5, 6);

                // Spotted purple cap
                int cx = (int) (sway * 0.6);
                g.setColor(new Color(166, 92, 220));
                g.fillArc(cx - 22, -16, 44, 34, 0, 180);
                g.setColor(new Color(214, 162, 250));
                g.fillOval(cx - 12, -11, 8, 6);
                g.fillOval(cx + 4, -9, 7, 5);
                g.setColor(new Color(88, 38, 132));
                g.drawArc(cx - 22, -16, 44, 34, 0, 180);
                g.drawLine(cx - 22, 1, cx + 22, 1);
            }

            case SUN_SHROOM -> {
                boolean grown = livePlant != null && livePlant.grown;
                double sc = grown ? 1.24 : 0.86;
                AffineTransform sOld = g.getTransform();
                g.translate(0, grown ? 0 : 6);
                g.scale(sc, sc);

                g.setColor(new Color(248, 238, 198));
                g.fillRoundRect(-13, 0, 26, 22, 10, 10);
                g.setColor(new Color(142, 116, 56));
                g.drawRoundRect(-13, 0, 26, 22, 10, 10);

                g.setColor(new Color(32, 26, 18));
                g.fillOval(-6, 6, 4, 6);
                g.fillOval(3, 6, 4, 6);
                g.drawArc(-4, 11, 9, 5, 190, 160);

                int cx = (int) (sway * 0.5);
                g.setColor(new Color(255, 218, 52));
                g.fillArc(cx - 24, -20, 48, 38, 0, 180);
                g.setColor(new Color(255, 245, 148));
                g.fillOval(cx - 13, -14, 9, 7);
                g.fillOval(cx + 4, -12, 8, 6);
                g.setColor(new Color(172, 122, 18));
                g.drawArc(cx - 24, -20, 48, 38, 0, 180);
                g.drawLine(cx - 24, -1, cx + 24, -1);

                g.setTransform(sOld);
            }

            case JALAPENO -> {
                int jx = (int) (sway * 0.5);
                // Curved glossy red chili body
                Path2D chili = new Path2D.Double();
                chili.moveTo(jx - 10, -26);
                chili.quadTo(jx + 16, -24, jx + 14, 4);
                chili.quadTo(jx + 12, 24, jx - 12, 24);
                chili.quadTo(jx - 22, 18, jx - 16, -4);
                chili.quadTo(jx - 16, -22, jx - 10, -26);
                chili.closePath();

                g.setColor(new Color(228, 38, 26));
                g.fill(chili);
                g.setColor(new Color(255, 112, 92, 150));
                g.fillOval(jx - 12, -16, 8, 22);
                g.setColor(new Color(122, 16, 12));
                g.draw(chili);

                // Green pepper stem cap
                g.setColor(new Color(62, 158, 42));
                g.fillRoundRect(jx - 11, -33, 18, 9, 6, 6);
                g.drawLine(jx - 2, -33, jx + 3, -40);

                // Intense bulging eyes & gritted teeth!
                g.setColor(new Color(255, 248, 198));
                g.fillOval(jx - 13, -12, 11, 12);
                g.fillOval(jx - 1, -12, 11, 12);
                g.setColor(Color.BLACK);
                g.fillOval(jx - 8, -8, 4, 5);
                g.fillOval(jx + 3, -8, 4, 5);
                g.setStroke(new BasicStroke(2.8f));
                g.drawLine(jx - 13, -14, jx - 2, -10);
                g.drawLine(jx + 10, -14, jx, -10);
                g.setStroke(new BasicStroke(2.0f));
                g.setColor(Color.WHITE);
                g.fillRect(jx - 10, 4, 18, 7);
                g.setColor(Color.BLACK);
                g.drawRect(jx - 10, 4, 18, 7);
                g.drawLine(jx - 4, 4, jx - 4, 11);
                g.drawLine(jx + 2, 4, jx + 2, 11);
            }

            case MELON_PULT -> {
                // Leafy catapult basket body
                drawLeafBase(g, new Color(64, 158, 52), new Color(28, 92, 24));
                g.setColor(new Color(74, 174, 68));
                g.fillOval(-22, -12, 44, 34);
                g.setColor(new Color(34, 102, 32));
                g.setStroke(new BasicStroke(2.4f));
                g.drawOval(-22, -12, 44, 34);
                // Stripes
                g.drawArc(-14, -10, 28, 30, 60, 120);
                g.drawArc(-8, -10, 28, 30, -60, 120);

                // Determined eyes
                g.setColor(new Color(20, 24, 20));
                g.fillOval(-3, -3, 6, 7);
                g.fillOval(7, -3, 6, 7);
                g.setColor(Color.WHITE);
                g.fillOval(-1, -2, 2, 2);
                g.fillOval(9, -2, 2, 2);

                // Catapult vine arm & striped melon overhead!
                double armAng = livePlant != null && livePlant.shootAnim > 0 ? 0.55 : -0.25;
                AffineTransform cOld = g.getTransform();
                g.translate(-6, -8);
                g.rotate(armAng);
                g.setColor(new Color(92, 168, 54));
                g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine(0, 0, -18, -22);
                g.setStroke(new BasicStroke(2f));
                drawMelonBall(g, -20, -26, 12);
                g.setTransform(cOld);
            }

            case SQUASH -> {
                int sx = (int) (sway * 0.5);
                // Pear-shaped grumpy Squash!
                Path2D body = new Path2D.Double();
                body.moveTo(sx - 14, -28);
                body.quadTo(sx, -34, sx + 14, -28);
                body.quadTo(sx + 28, -4, sx + 26, 16);
                body.quadTo(sx, 28, sx - 26, 16);
                body.quadTo(sx - 28, -4, sx - 14, -28);
                body.closePath();

                g.setColor(new Color(118, 188, 72));
                g.fill(body);
                g.setColor(new Color(156, 218, 102));
                g.fillOval(sx - 16, -22, 18, 32);
                g.setColor(new Color(48, 96, 28));
                g.setStroke(new BasicStroke(2.4f));
                g.draw(body);

                // Curly green stem on top
                g.setColor(new Color(72, 132, 38));
                g.fillRoundRect(sx - 4, -38, 8, 10, 4, 4);

                // Heavy stern eyebrows & fierce eyes!
                g.setColor(Color.WHITE);
                g.fillOval(sx - 13, -12, 11, 11);
                g.fillOval(sx + 2, -12, 11, 11);
                g.setColor(Color.BLACK);
                g.fillOval(sx - 7, -8, 5, 5);
                g.fillOval(sx + 6, -8, 5, 5);
                g.setColor(new Color(42, 82, 24));
                g.setStroke(new BasicStroke(3.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine(sx - 16, -15, sx - 1, -10);
                g.drawLine(sx + 16, -15, sx + 1, -10);
                // Grumpy jaw line
                g.setStroke(new BasicStroke(2.4f));
                g.drawArc(sx - 12, 6, 24, 9, 15, 150);
            }

            case TWIN_SUNFLOWER -> {
                drawLeafBase(g, new Color(76, 178, 48), new Color(36, 108, 24));
                g.setColor(new Color(66, 158, 42));
                g.setStroke(new BasicStroke(6.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine(0, 20, (int) (-14 + sway * 0.7), -12);
                g.drawLine(0, 20, (int) (14 + sway), -15);
                g.setStroke(new BasicStroke(2f));

                drawMiniSunflowerHead(g, (int) (-15 + sway * 0.7), -13, 0.76);
                drawMiniSunflowerHead(g, (int) (15 + sway), -16, 0.80);
            }

            case TORCHWOOD -> {
                boolean blue = livePlant != null && livePlant.bluePlasmaFlame;
                int tx = (int) (sway * 0.35);

                //Flaming aura crown at top of stump!
                Color fOuter = blue ? new Color(38, 146, 255) : new Color(255, 96, 18);
                Color fMid = blue ? new Color(110, 218, 255) : new Color(255, 178, 28);
                Color fCore = blue ? new Color(224, 252, 255) : new Color(255, 244, 138);
                int flick = (int) (Math.sin((livePlant != null ? livePlant.age : 0.4) * 16.0) * 4);

                g.setColor(fOuter);
                g.fillOval(tx - 26, -42 - flick, 52, 36 + flick);
                g.fillPolygon(new int[]{tx - 22, tx - 10, tx}, new int[]{-26, -50 - flick, -24}, 3);
                g.fillPolygon(new int[]{tx - 6, tx + 6, tx + 18}, new int[]{-26, -54 + flick, -24}, 3);
                g.setColor(fMid);
                g.fillOval(tx - 19, -36 - flick / 2, 38, 26);
                g.setColor(fCore);
                g.fillOval(tx - 11, -30, 22, 16);

                // Rugged wooden tree trunk + roots!
                g.setColor(new Color(128, 78, 38));
                g.fillRoundRect(tx - 22, -16, 44, 40, 12, 12);
                g.fillOval(tx - 28, 14, 18, 11);
                g.fillOval(tx + 10, 14, 18, 11);
                g.setColor(new Color(74, 42, 18));
                g.setStroke(new BasicStroke(2.4f));
                g.drawRoundRect(tx - 22, -16, 44, 40, 12, 12);
                // Bark lines
                g.drawLine(tx - 12, -10, tx - 12, 18);
                g.drawLine(tx + 12, -8, tx + 12, 18);

                // Glowing fiery eyes & jagged flame mouth!
                g.setColor(fCore);
                g.fillOval(tx - 13, -7, 10, 9);
                g.fillOval(tx + 3, -7, 10, 9);
                g.setColor(fOuter);
                g.drawLine(tx - 14, -9, tx - 3, -5);
                g.drawLine(tx + 14, -9, tx + 3, -5);
                g.setColor(fMid);
                g.fillRoundRect(tx - 10, 6, 20, 8, 4, 4);
            }

            case THREEPEATER -> {
                drawLeafBase(g, new Color(68, 172, 48), new Color(36, 112, 28));
                g.setColor(new Color(58, 152, 42));
                g.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine(0, 20, (int) (-12 + sway * 0.7), -22);
                g.drawLine(0, 20, (int) (10 + sway), -8);
                g.drawLine(0, 20, (int) (-6 + sway * 0.5), 4);
                g.setStroke(new BasicStroke(2f));

                drawMiniPeaHead(g, (int) (-12 + sway * 0.7), -25, 0.72);
                drawMiniPeaHead(g, (int) (11 + sway), -11, 0.78);
                drawMiniPeaHead(g, (int) (-4 + sway * 0.5), 3, 0.72);
            }

            case LILY_PAD -> {
                g.setColor(new Color(48, 154, 64));
                g.fillArc(-28, -4, 56, 26, 22, 326);
                g.setColor(new Color(98, 212, 96));
                g.fillArc(-23, -1, 46, 20, 26, 318);
                g.setColor(new Color(22, 92, 32));
                g.setStroke(new BasicStroke(2.2f));
                g.drawArc(-28, -4, 56, 26, 22, 326);
                // Happy eyes & lotus bud
                g.setColor(new Color(18, 52, 22));
                g.fillOval(-7, 4, 4, 5);
                g.fillOval(3, 4, 4, 5);
                g.setColor(new Color(255, 162, 204));
                g.fillOval(-24, -4, 11, 8);
            }

            case TANGLE_KELP -> {
                // Water ripple base + coiled dark kelp tentacles + glowing yellow eyes!
                g.setColor(new Color(148, 238, 255, 120));
                g.drawOval(-28, 8, 56, 16);
                g.setColor(new Color(38, 108, 72));
                g.setStroke(new BasicStroke(6.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawArc(-22, -16, 26, 32, 40, 230);
                g.drawArc(-4, -18, 26, 34, -60, 230);
                g.setColor(new Color(62, 148, 96));
                g.fillRoundRect(-18, -10, 36, 26, 16, 16);
                g.setColor(new Color(24, 72, 48));
                g.setStroke(new BasicStroke(2.2f));
                g.drawRoundRect(-18, -10, 36, 26, 16, 16);
                // Eerie glowing yellow eyes!
                g.setColor(new Color(255, 238, 68));
                g.fillOval(-11, -3, 9, 8);
                g.fillOval(2, -3, 9, 8);
                g.setColor(new Color(218, 54, 38));
                g.fillOval(-7, -1, 4, 4);
                g.fillOval(5, -1, 4, 4);
            }

            case SPIKEWEED -> {
                // Low thorny vine mat + gleaming ivory spikes!
                g.setColor(new Color(74, 126, 58));
                g.fillOval(-30, 8, 60, 18);
                g.setColor(new Color(38, 76, 28));
                g.setStroke(new BasicStroke(2.2f));
                g.drawOval(-30, 8, 60, 18);
                int jab = (livePlant != null && livePlant.shootAnim > 0) ? 5 : 0;
                int[] sxArr = {-22, -11, 0, 11, 22};
                for (int sx : sxArr) {
                    Polygon spike = new Polygon(
                        new int[]{sx - 5, sx, sx + 5},
                        new int[]{16, -2 - jab, 16},
                        3
                    );
                    g.setColor(new Color(238, 236, 220));
                    g.fill(spike);
                    g.setColor(new Color(98, 92, 78));
                    g.draw(spike);
                }
                g.setColor(new Color(255, 238, 98));
                g.fillOval(-8, 12, 5, 5);
                g.fillOval(3, 12, 5, 5);
            }

            case CATTAIL -> {
                // Cute aquatic Cattail with brown spiky tail cannon & cat-ear beanie!
                int cx = (int) (sway * 0.5);
                // Spiky cattail reed curving over head!
                g.setColor(new Color(72, 152, 54));
                g.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawArc(cx - 28, -36, 36, 48, 70, 180);
                g.setColor(new Color(128, 76, 38));
                g.fillRoundRect(cx - 18, -40, 24, 12, 8, 8);
                g.setColor(new Color(238, 72, 72));
                g.fillPolygon(new int[]{cx + 6, cx + 16, cx + 6}, new int[]{-39, -34, -29}, 3);

                // Round cat head + cat-ear green beanie!
                g.setColor(new Color(224, 212, 188));
                g.fillOval(cx - 18, -14, 36, 30);
                g.setColor(new Color(88, 178, 68));
                g.fillArc(cx - 19, -18, 38, 24, 0, 180);
                // Pointy cat ears!
                g.fillPolygon(new int[]{cx - 17, cx - 11, cx - 4}, new int[]{-10, -25, -12}, 3);
                g.fillPolygon(new int[]{cx + 4, cx + 11, cx + 17}, new int[]{-12, -25, -10}, 3);
                g.setColor(new Color(248, 158, 178));
                g.fillPolygon(new int[]{cx - 14, cx - 11, cx - 7}, new int[]{-11, -20, -12}, 3);
                g.fillPolygon(new int[]{cx + 7, cx + 11, cx + 14}, new int[]{-12, -20, -11}, 3);

                // Whiskers & cute eyes
                g.setColor(new Color(28, 28, 28));
                g.setStroke(new BasicStroke(1.8f));
                g.fillOval(cx - 8, -3, 5, 6);
                g.fillOval(cx + 3, -3, 5, 6);
                g.setColor(new Color(238, 118, 138));
                g.fillOval(cx - 2, 3, 5, 4);
                g.setColor(new Color(92, 84, 76));
                g.drawLine(cx - 12, 4, cx - 22, 2);
                g.drawLine(cx + 12, 4, cx + 22, 2);
            }

            case DOOM_SHROOM -> {
                double fuse = livePlant != null ? livePlant.fuseProgress() : 0.0;
                double sc = 1.0 + fuse * 0.25;
                AffineTransform dOld = g.getTransform();
                g.scale(sc, sc);
                // Dark stem
                g.setColor(new Color(72, 62, 88));
                g.fillRoundRect(-13, -4, 26, 26, 10, 10);
                // Menacing atomic mushroom cap!
                Color capCol = fuse > 0.5 ? new Color(148, 56, 208) : new Color(58, 42, 82);
                g.setColor(capCol);
                g.fillOval(-29, -36, 58, 40);
                g.setColor(new Color(28, 18, 42));
                g.setStroke(new BasicStroke(2.6f));
                g.drawOval(-29, -36, 58, 40);
                // Glowing crimson eyes!
                g.setColor(new Color(255, 48, 58));
                g.fillPolygon(new int[]{-18, -4, -6}, new int[]{-20, -14, -8}, 3);
                g.fillPolygon(new int[]{18, 4, 6}, new int[]{-20, -14, -8}, 3);
                g.setColor(new Color(255, 210, 210));
                g.fillOval(-11, -15, 4, 4);
                g.fillOval(7, -15, 4, 4);
                g.setTransform(dOld);
            }

            case WINTER_MELON -> {
                drawLeafBase(g, new Color(64, 158, 196), new Color(28, 86, 124));
                g.setColor(new Color(78, 186, 242));
                g.fillOval(-22, -12, 44, 34);
                g.setColor(new Color(28, 96, 152));
                g.setStroke(new BasicStroke(2.4f));
                g.drawOval(-22, -12, 44, 34);
                g.setColor(new Color(196, 244, 255));
                g.drawArc(-14, -10, 28, 30, 60, 120);
                g.drawArc(-8, -10, 28, 30, -60, 120);

                g.setColor(new Color(18, 32, 48));
                g.fillOval(-3, -3, 6, 7);
                g.fillOval(7, -3, 6, 7);
                g.setColor(Color.WHITE);
                g.fillOval(-1, -2, 2, 2);
                g.fillOval(9, -2, 2, 2);

                double armAng = livePlant != null && livePlant.shootAnim > 0 ? 0.55 : -0.25;
                AffineTransform cOld = g.getTransform();
                g.translate(-6, -8);
                g.rotate(armAng);
                g.setColor(new Color(98, 198, 244));
                g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine(0, 0, -18, -22);
                g.setStroke(new BasicStroke(2f));
                drawWinterMelonBall(g, -20, -26, 12);
                g.setTransform(cOld);
            }
        }
    }

    private static void drawMiniSunflowerHead(Graphics2D g, int hx, int hy, double sc) {
        AffineTransform old = g.getTransform();
        g.translate(hx, hy);
        g.scale(sc, sc);
        for (int i = 0; i < 10; i++) {
            AffineTransform pOld = g.getTransform();
            g.rotate(i * Math.PI * 2 / 10.0);
            g.setColor(i % 2 == 0 ? new Color(255, 214, 34) : new Color(248, 184, 22));
            g.fillOval(10, -6, 14, 12);
            g.setColor(new Color(184, 112, 12));
            g.drawOval(10, -6, 14, 12);
            g.setTransform(pOld);
        }
        g.setColor(new Color(122, 72, 32));
        g.fillOval(-16, -16, 32, 32);
        g.setColor(new Color(68, 38, 16));
        g.drawOval(-16, -16, 32, 32);
        g.setColor(Color.BLACK);
        g.fillOval(-8, -6, 4, 6);
        g.fillOval(4, -6, 4, 6);
        g.drawArc(-7, -1, 14, 9, 195, 150);
        g.setTransform(old);
    }

    private static void drawMiniPeaHead(Graphics2D g, int hx, int hy, double sc) {
        AffineTransform old = g.getTransform();
        g.translate(hx, hy);
        g.scale(sc, sc);
        Color main = new Color(96, 206, 58);
        Color dark = new Color(36, 112, 28);
        g.setColor(main);
        g.fillRoundRect(8, -10, 22, 16, 9, 9);
        g.setColor(dark);
        g.drawRoundRect(8, -10, 22, 16, 9, 9);
        g.fillOval(23, -8, 6, 12);
        g.setColor(main);
        g.fillOval(-18, -18, 34, 31);
        g.setColor(dark);
        g.drawOval(-18, -18, 34, 31);
        g.setColor(Color.BLACK);
        g.fillOval(-2, -10, 6, 8);
        g.setColor(Color.WHITE);
        g.fillOval(0, -9, 2, 2);
        g.setTransform(old);
    }

    private static void drawLeafBase(Graphics2D g, Color fill, Color border) {
        g.setColor(fill);
        g.fillOval(-26, 12, 26, 13);
        g.fillOval(0, 12, 26, 13);
        g.fillOval(-16, 15, 32, 12);
        g.setColor(border);
        g.drawOval(-26, 12, 26, 13);
        g.drawOval(0, 12, 26, 13);
    }

    private static void drawCherryHead(Graphics2D g, int cx, int cy, int r) {
        g.setColor(new Color(218, 34, 46));
        g.fillOval(cx - r, cy - r, r * 2, r * 2);
        g.setColor(new Color(255, 110, 118, 150));
        g.fillOval(cx - r + 5, cy - r + 4, r - 4, r - 6);
        g.setColor(new Color(112, 14, 22));
        g.drawOval(cx - r, cy - r, r * 2, r * 2);

        // Angry eyes & grin
        g.setColor(new Color(255, 248, 195));
        g.fillOval(cx - 10, cy - 6, 8, 8);
        g.fillOval(cx + 1, cy - 6, 8, 8);
        g.setColor(Color.BLACK);
        g.fillOval(cx - 7, cy - 3, 4, 4);
        g.fillOval(cx + 3, cy - 3, 4, 4);
        g.drawLine(cx - 11, cy - 8, cx - 2, cy - 4);
        g.drawLine(cx + 10, cy - 8, cx + 1, cy - 4);
        g.drawArc(cx - 8, cy + 2, 16, 9, 190, 160);
    }

    private static void drawMelonBall(Graphics2D g, int cx, int cy, int r) {
        g.setColor(new Color(58, 158, 54));
        g.fillOval(cx - r, cy - r, r * 2, r * 2);
        g.setColor(new Color(128, 218, 104));
        g.setStroke(new BasicStroke(2f));
        g.drawArc(cx - r + 3, cy - r + 2, r * 2 - 6, r * 2 - 4, 45, 140);
        g.setColor(new Color(26, 86, 26));
        g.drawOval(cx - r, cy - r, r * 2, r * 2);
    }

    private static void drawWinterMelonBall(Graphics2D g, int cx, int cy, int r) {
        g.setColor(new Color(62, 174, 238));
        g.fillOval(cx - r, cy - r, r * 2, r * 2);
        g.setColor(new Color(206, 248, 255));
        g.setStroke(new BasicStroke(2f));
        g.drawArc(cx - r + 3, cy - r + 2, r * 2 - 6, r * 2 - 4, 45, 140);
        g.setColor(new Color(22, 88, 146));
        g.drawOval(cx - r, cy - r, r * 2, r * 2);
    }

    public static void drawZombiePreview(Graphics2D g, ZombieType type, double cx, double cy, double scale, double animTime) {
        Zombie dummy = new Zombie(type, 0, cx);
        dummy.walkPhase = animTime * 3.2;
        AffineTransform old = g.getTransform();
        g.translate(cx, cy);
        g.scale(scale, scale);
        drawZombieInternal(g, dummy);
        g.setTransform(old);
    }

    public static void drawZombie(Graphics2D g, Zombie z, boolean showHpBar) {
        AffineTransform old = g.getTransform();
        g.setColor(new Color(0, 0, 0, 62));
        int sw = z.type == ZombieType.DR_ZOMBOSS ? 130
            : (z.type == ZombieType.ZOMBONI ? 92 : (z.type == ZombieType.GARGANTUAR ? 74 : (z.type == ZombieType.IMP ? 34 : 48)));
        g.fillOval((int) z.x - sw / 2, (int) z.baseGroundY + 18, sw, 14);

        double drawY = z.hasBalloon ? (z.y - 34.0 + Math.sin(z.walkPhase * 0.7) * 4.0) : z.y;
        g.translate(z.x, drawY);
        if (z.carriesPlantFood && !z.charred) {
            g.setColor(new Color(98, 255, 112, 92));
            g.fillOval(-30, -68, 60, 96);
        }
        drawZombieInternal(g, z);
        g.setTransform(old);

        if (showHpBar && !z.charred && z.type != ZombieType.DR_ZOMBOSS && z.totalCurrentHp() < z.totalMaxHp()) {
            int topOffset = z.type == ZombieType.GARGANTUAR ? 102 : (z.hasBalloon ? 114 : 76);
            Color col = z.armorHp > 0 ? new Color(255, 184, 52) : new Color(238, 72, 62);
            drawMiniHpBar(g, z.x, z.y - topOffset, z.type == ZombieType.GARGANTUAR ? 64 : 42,
                z.totalCurrentHp() / z.totalMaxHp(), col);
        }
    }

    public static void drawMiniHpBar(Graphics2D g, double cx, double cy, int w, double ratio, Color fill) {
        double r = Math.max(0.0, Math.min(1.0, ratio));
        int x = (int) cx - w / 2;
        int y = (int) cy;
        g.setColor(new Color(18, 20, 18, 185));
        g.fillRoundRect(x - 1, y - 1, w + 2, 7, 4, 4);
        g.setColor(fill);
        g.fillRoundRect(x, y, Math.max(2, (int) (w * r)), 5, 3, 3);
    }

    private static void drawZombieInternal(Graphics2D g, Zombie z) {
        if (z.charred) {
            // Iconic pitch-black charred silhouette with blinking white eyes!
            g.setColor(new Color(28, 26, 26));
            g.fillRoundRect(-13, -24, 26, 34, 10, 10);
            g.fillOval(-15, -50, 30, 28);
            g.fillRect(-10, 8, 7, 16);
            g.fillRect(3, 8, 7, 16);
            boolean blink = ((int) (z.charredTimer * 8) % 2 == 0);
            if (blink) {
                g.setColor(Color.WHITE);
                g.fillOval(-9, -40, 6, 7);
                g.fillOval(1, -40, 6, 7);
            }
            return;
        }

        if (z.type == ZombieType.DR_ZOMBOSS) {
            drawDrZombossMech(g, z);
            return;
        }
        if (z.type == ZombieType.ZOMBONI) {
            drawZomboniMachine(g, z);
            return;
        }
        if (z.isSubmergedSnorkel()) {
            // Submerged Snorkel Zombie: shimmering water ripples + goggles crown + orange snorkel tube!
            g.setColor(new Color(148, 238, 255, 155));
            g.setStroke(new BasicStroke(2.2f));
            g.drawOval(-26, 2, 52, 16);
            g.setColor(new Color(118, 168, 108));
            g.fillArc(-14, -6, 28, 18, 0, 180);
            g.setColor(new Color(52, 186, 238));
            g.fillRoundRect(-13, -2, 14, 7, 3, 3);
            g.setColor(new Color(248, 128, 28));
            g.setStroke(new BasicStroke(4.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(4, 2, 10, -24);
            g.setColor(new Color(255, 224, 58));
            g.fillOval(7, -28, 7, 6);
            return;
        }
        if (z.type == ZombieType.GARGANTUAR) {
            drawGargantuar(g, z);
            return;
        }
        if (z.type == ZombieType.IMP) {
            AffineTransform impOld = g.getTransform();
            g.translate(0, 8);
            g.scale(0.68, 0.68);
            drawHumanoidZombie(g, z);
            g.setTransform(impOld);
            return;
        }

        drawHumanoidZombie(g, z);

        // Pool Ducky Tube lifebuoy around swimming zombies!
        if (z.inWater) {
            g.setColor(new Color(255, 214, 34));
            g.fillOval(-24, -4, 48, 20);
            g.setColor(new Color(212, 138, 12));
            g.setStroke(new BasicStroke(2f));
            g.drawOval(-24, -4, 48, 20);
            // Cute ducky head at front!
            g.setColor(new Color(255, 222, 44));
            g.fillOval(-30, -16, 16, 15);
            g.setColor(new Color(248, 124, 24));
            g.fillOval(-36, -11, 9, 6);
            g.setColor(Color.BLACK);
            g.fillOval(-26, -13, 3, 3);
            // Water splash ring
            g.setColor(new Color(185, 248, 255, 160));
            g.drawArc(-28, 8, 56, 14, 180, 180);
        }

        // Helium Red Balloon above Balloon Zombie!
        if (z.hasBalloon) {
            g.setColor(new Color(235, 235, 235));
            g.setStroke(new BasicStroke(1.6f));
            g.drawLine(0, -48, 4, -76);
            g.setColor(new Color(236, 44, 52));
            g.fillOval(-14, -112, 34, 38);
            g.setColor(new Color(255, 168, 174, 180));
            g.fillOval(-8, -106, 10, 14);
            g.setColor(new Color(138, 18, 24));
            g.drawOval(-14, -112, 34, 38);
        }
    }

    private static void drawHumanoidZombie(Graphics2D g, Zombie z) {
        double stride = Math.sin(z.walkPhase) * (z.eating ? 2.5 : 7.5);
        double bodyBob = Math.abs(Math.cos(z.walkPhase)) * 2.5;
        boolean chilled = z.chillTimer > 0;

        Color skin = chilled ? new Color(118, 188, 224) : new Color(138, 178, 122);
        Color skinDark = chilled ? new Color(62, 114, 152) : new Color(76, 108, 64);

        Color coat = switch (z.type) {
            case FOOTBALL -> new Color(204, 38, 38);
            case POLE_VAULTER -> new Color(196, 52, 48);
            case NEWSPAPER -> new Color(112, 102, 118);
            case IMP -> new Color(86, 108, 156);
            default -> new Color(108, 78, 54);
        };
        Color pants = (z.type == ZombieType.FOOTBALL || z.type == ZombieType.POLE_VAULTER)
            ? new Color(235, 232, 226) : new Color(64, 78, 104);

        // Legs
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(pants);
        g.fillRoundRect((int) (-10 + stride * 0.6), 4, 9, 20, 4, 4);
        g.fillRoundRect((int) (1 - stride * 0.6), 4, 9, 20, 4, 4);
        // Shoes
        g.setColor(new Color(44, 36, 32));
        g.fillOval((int) (-15 + stride * 0.6), 20, 14, 7);
        g.fillOval((int) (-4 - stride * 0.6), 20, 14, 7);

        int by = (int) -bodyBob;

        // Torso coat
        g.setColor(coat);
        g.fillRoundRect(-14, by - 25, 28, 32, 10, 10);
        g.setColor(new Color(38, 28, 22));
        g.drawRoundRect(-14, by - 25, 28, 32, 10, 10);

        // White shirt V & red tie
        if (z.type != ZombieType.FOOTBALL && z.type != ZombieType.POLE_VAULTER) {
            g.setColor(new Color(236, 234, 224));
            g.fillPolygon(new int[]{-6, 4, -2}, new int[]{by - 24, by - 24, by - 12}, 3);
            g.setColor(new Color(196, 38, 36));
            g.fillPolygon(new int[]{-3, 1, 0, -4}, new int[]{by - 22, by - 22, by - 4, by - 4}, 4);
        } else if (z.type == ZombieType.FOOTBALL) {
            // Football shoulder pads
            g.setColor(new Color(224, 48, 44));
            g.fillRoundRect(-20, by - 27, 40, 14, 10, 10);
            g.setColor(Color.WHITE);
            g.fillRect(-16, by - 24, 6, 9);
            g.fillRect(10, by - 24, 6, 9);
        }

        // Flag Zombie's brain flag!
        if (z.type == ZombieType.FLAG) {
            g.setColor(new Color(128, 92, 52));
            g.setStroke(new BasicStroke(3f));
            g.drawLine(-14, by - 6, -18, by - 68);
            g.setColor(new Color(214, 46, 46));
            Polygon flag = new Polygon(
                new int[]{-18, -54, -48, -56, -18},
                new int[]{by - 66, by - 62, by - 52, by - 42, by - 44},
                5
            );
            g.fill(flag);
            g.setColor(new Color(252, 168, 186));
            g.fillOval(-42, by - 59, 12, 9);
            g.setStroke(new BasicStroke(2f));
        }

        // Pole Vaulter's pole!
        if (z.type == ZombieType.POLE_VAULTER && z.hasPole) {
            g.setColor(new Color(238, 214, 152));
            g.setStroke(new BasicStroke(3.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(-38, by + 2, 34, by - 24);
            g.setStroke(new BasicStroke(2f));
        }

        // Arms (outstretched zombie arms!)
        double chompArm = z.eating ? Math.sin(z.walkPhase * 2.0) * 6.0 : 0.0;
        g.setColor(coat);
        g.fillRoundRect(-26, (int) (by - 20 + chompArm), 18, 7, 5, 5);
        g.setColor(skin);
        g.fillOval(-31, (int) (by - 20 + chompArm), 8, 7);
        if (!z.armLost) {
            g.setColor(coat);
            g.fillRoundRect(-24, (int) (by - 12 - chompArm), 20, 8, 5, 5);
            g.setColor(skin);
            g.fillOval(-29, (int) (by - 12 - chompArm), 8, 8);
        }

        // Newspaper shield if intact!
        if (z.type == ZombieType.NEWSPAPER && z.armorHp > 0) {
            g.setColor(new Color(242, 238, 224));
            g.fillRoundRect(-34, by - 28, 20, 28, 4, 4);
            g.setColor(new Color(90, 90, 90));
            g.drawRoundRect(-34, by - 28, 20, 28, 4, 4);
            g.drawLine(-31, by - 22, -18, by - 22);
            g.drawLine(-31, by - 16, -18, by - 16);
            g.drawLine(-31, by - 10, -20, by - 10);
        }

        // Head
        int hx = -3;
        int hy = by - 46;
        g.setColor(skin);
        g.fillOval(hx - 15, hy, 30, 28);
        g.setColor(skinDark);
        g.drawOval(hx - 15, hy, 30, 28);

        // Open chomping jaw
        int jawOpen = z.eating ? (int) (3 + Math.abs(Math.sin(z.walkPhase * 2.0)) * 5) : 3;
        g.setColor(new Color(92, 32, 42));
        g.fillRoundRect(hx - 12, hy + 18, 14, 4 + jawOpen, 4, 4);
        g.setColor(new Color(242, 238, 210));
        g.fillRect(hx - 10, hy + 18, 4, 3);
        g.fillRect(hx - 4, hy + 18, 4, 3);

        // Big comical uneven PvZ eyes (red when Newspaper Zombie is enraged!)
        boolean redEyes = (z.type == ZombieType.NEWSPAPER && z.enraged);
        g.setColor(redEyes ? new Color(255, 64, 52) : new Color(255, 252, 214));
        g.fillOval(hx - 13, hy + 6, 10, 10);
        g.fillOval(hx - 2, hy + 7, 8, 8);
        g.setColor(new Color(24, 24, 24));
        g.drawOval(hx - 13, hy + 6, 10, 10);
        g.drawOval(hx - 2, hy + 7, 8, 8);
        g.fillOval(hx - 10, hy + 9, 4, 4);
        g.fillOval(hx, hy + 9, 3, 3);

        if (z.type == ZombieType.NEWSPAPER) {
            // Reading glasses
            g.setColor(new Color(40, 40, 45));
            g.drawOval(hx - 14, hy + 6, 11, 9);
            g.drawOval(hx - 2, hy + 6, 9, 9);
        }

        // Headgear!
        if (z.type == ZombieType.CONEHEAD && z.armorHp > 0) {
            double ratio = z.armorHp / z.maxArmorHp;
            g.setColor(new Color(242, 118, 24));
            Polygon cone = new Polygon(
                new int[]{hx - 18, hx, hx + 18},
                new int[]{hy + 4, hy - 26, hy + 4},
                3
            );
            g.fill(cone);
            g.setColor(new Color(255, 232, 210));
            g.fillPolygon(new int[]{hx - 11, hx - 6, hx + 6, hx + 11},
                new int[]{hy - 7, hy - 14, hy - 14, hy - 7}, 4);
            g.setColor(new Color(142, 58, 8));
            g.draw(cone);
            if (ratio < 0.55) {
                g.drawLine(hx - 4, hy - 18, hx + 3, hy - 6);
            }
        } else if (z.type == ZombieType.BUCKETHEAD && z.armorHp > 0) {
            double ratio = z.armorHp / z.maxArmorHp;
            Polygon bucket = new Polygon(
                new int[]{hx - 17, hx - 13, hx + 14, hx + 17},
                new int[]{hy + 6, hy - 20, hy - 20, hy + 6},
                4
            );
            g.setColor(new Color(172, 182, 194));
            g.fill(bucket);
            g.setColor(new Color(214, 222, 232));
            g.fillRect(hx - 8, hy - 18, 6, 22);
            // Iconic red paint streak on bucket!
            g.setColor(new Color(208, 44, 42));
            g.fillOval(hx + 2, hy - 16, 7, 12);
            g.setColor(new Color(74, 82, 92));
            g.draw(bucket);
            if (ratio < 0.5) {
                g.drawLine(hx - 10, hy - 12, hx + 2, hy - 3);
            }
        } else if (z.type == ZombieType.FOOTBALL && z.armorHp > 0) {
            g.setColor(new Color(212, 34, 34));
            g.fillArc(hx - 17, hy - 4, 34, 28, -20, 220);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2.5f));
            g.drawArc(hx - 14, hy - 3, 28, 12, 40, 100);
            // Faceguard bars
            g.setColor(new Color(224, 228, 234));
            g.drawLine(hx - 16, hy + 11, hx - 4, hy + 11);
            g.drawLine(hx - 16, hy + 16, hx - 4, hy + 16);
            g.setStroke(new BasicStroke(2f));
        } else if (z.type == ZombieType.SNORKEL) {
            // Snorkel mask + orange breathing tube!
            g.setColor(new Color(48, 186, 238, 195));
            g.fillRoundRect(hx - 15, hy + 5, 18, 10, 4, 4);
            g.setColor(new Color(22, 88, 128));
            g.drawRoundRect(hx - 15, hy + 5, 18, 10, 4, 4);
            g.setColor(new Color(248, 126, 28));
            g.setStroke(new BasicStroke(3.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(hx + 8, hy + 14, hx + 14, hy - 14);
            g.setStroke(new BasicStroke(2f));
        } else if (z.type == ZombieType.BALLOON) {
            // Red & white striped propeller beanie!
            g.setColor(new Color(224, 48, 48));
            g.fillArc(hx - 15, hy - 6, 30, 18, 0, 180);
            g.setColor(new Color(255, 224, 58));
            g.fillRect(hx - 10, hy - 9, 20, 4);
        } else {
            // Wispy zombie hair strands
            g.setColor(new Color(52, 46, 42));
            g.drawLine(hx - 4, hy, hx - 8, hy - 6);
            g.drawLine(hx + 2, hy, hx + 4, hy - 7);
        }

        if (z.hurtFlash > 0) {
            Composite cOld = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.28f));
            g.setColor(Color.WHITE);
            g.fillOval(-24, by - 50, 46, 76);
            g.setComposite(cOld);
        }
    }

    private static void drawZomboniMachine(Graphics2D g, Zombie z) {
        int shakeY = (int) (Math.sin(z.walkPhase * 4.0) * 1.5);
        // Trailing ice gleam behind machine
        g.setColor(new Color(205, 244, 255, 115));
        g.fillRoundRect(16, 8, 36, 14, 6, 6);

        // Red & steel armored Ice Resurfacer chassis!
        g.setColor(new Color(204, 38, 38));
        g.fillRoundRect(-42, -32 + shakeY, 80, 38, 12, 12);
        g.setColor(new Color(238, 240, 245));
        g.fillRect(-40, -16 + shakeY, 76, 10);
        g.setColor(new Color(62, 20, 20));
        g.setStroke(new BasicStroke(2.4f));
        g.drawRoundRect(-42, -32 + shakeY, 80, 38, 12, 12);

        // Front chrome grille & headlight
        g.setColor(new Color(172, 184, 198));
        g.fillRoundRect(-45, -26 + shakeY, 10, 24, 4, 4);
        g.setColor(new Color(255, 242, 128));
        g.fillOval(-47, -24 + shakeY, 7, 9);

        // Zombie driver in blue knit beanie at the wheel!
        g.setColor(new Color(132, 174, 116));
        g.fillOval(-6, -54 + shakeY, 24, 24);
        g.setColor(new Color(46, 108, 196));
        g.fillArc(-7, -58 + shakeY, 26, 16, 0, 180);
        g.setColor(Color.WHITE);
        g.fillOval(-3, -46 + shakeY, 7, 7);
        g.setColor(Color.BLACK);
        g.fillOval(-1, -44 + shakeY, 3, 3);
        // Steering wheel
        g.setColor(new Color(48, 52, 58));
        g.setStroke(new BasicStroke(3f));
        g.drawLine(-14, -32 + shakeY, -6, -42 + shakeY);

        // Heavy studded rubber tires!
        int[] wheelX = {-26, 16};
        for (int wx : wheelX) {
            g.setColor(new Color(34, 36, 40));
            g.fillOval(wx - 14, -2, 28, 28);
            g.setColor(new Color(176, 186, 198));
            g.fillOval(wx - 7, 5, 14, 14);
            g.setColor(new Color(18, 20, 22));
            g.setStroke(new BasicStroke(2f));
            g.drawOval(wx - 14, -2, 28, 28);
        }

        if (z.hurtFlash > 0) {
            Composite cOld = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.28f));
            g.setColor(Color.WHITE);
            g.fillRoundRect(-45, -56, 86, 82, 14, 14);
            g.setComposite(cOld);
        }
    }

    private static void drawDrZombossMech(Graphics2D g, Zombie z) {
        int bob = (int) (Math.sin(z.walkPhase * 1.6) * 3.5);
        int headDrop = z.bossHeadLowTimer > 0 ? 22 : 0;

        // Colossal titanium legs spanning multiple rows!
        g.setColor(new Color(78, 86, 104));
        g.fillRoundRect(-32, -26, 26, 54, 10, 10);
        g.fillRoundRect(10, -26, 26, 54, 10, 10);
        g.setColor(new Color(44, 48, 62));
        g.setStroke(new BasicStroke(3f));
        g.drawRoundRect(-32, -26, 26, 54, 10, 10);
        g.drawRoundRect(10, -26, 26, 54, 10, 10);
        // Giant steel feet
        g.setColor(new Color(108, 118, 138));
        g.fillRoundRect(-44, 16, 40, 16, 8, 8);
        g.fillRoundRect(0, 16, 40, 16, 8, 8);

        // Hulking Zombot armored torso & glowing elemental core!
        g.setColor(new Color(94, 104, 126));
        g.fillRoundRect(-52, -104 + bob + headDrop / 2, 100, 84, 24, 24);
        g.setColor(new Color(42, 46, 58));
        g.drawRoundRect(-52, -104 + bob + headDrop / 2, 100, 84, 24, 24);

        // Glowing reactor core (orange when charging fire, ice-blue when charging ice!)
        Color coreGlow = z.nextSphereIsFire ? new Color(255, 128, 34) : new Color(84, 214, 255);
        g.setColor(coreGlow);
        g.fillOval(-22, -76 + bob + headDrop / 2, 34, 34);
        g.setColor(Color.WHITE);
        g.fillOval(-12, -66 + bob + headDrop / 2, 14, 14);

        // Mechanical claw arm
        g.setColor(new Color(118, 128, 148));
        g.fillRoundRect(-74, -68 + bob + headDrop, 32, 20, 8, 8);
        g.setColor(new Color(214, 58, 52));
        g.fillPolygon(new int[]{-74, -90, -74}, new int[]{-68 + bob + headDrop, -62 + bob + headDrop, -56 + bob + headDrop}, 3);

        // Zombot Skull Head & Glass Cockpit Dome with Dr. Zomboss inside!
        int hy = -148 + bob + headDrop;
        // Translucent purple-cyan glass dome
        g.setColor(new Color(138, 224, 255, 145));
        g.fillArc(-38, hy - 18, 76, 68, 0, 180);
        g.setColor(new Color(56, 84, 118));
        g.setStroke(new BasicStroke(2.8f));
        g.drawArc(-38, hy - 18, 76, 68, 0, 180);

        // Dr. Zomboss inside cockpit (giant brain cranium + white lab coat!)
        g.setColor(Color.WHITE);
        g.fillRoundRect(-16, hy + 4, 32, 16, 6, 6);
        g.setColor(new Color(132, 174, 122));
        g.fillOval(-14, hy - 8, 28, 20);
        g.setColor(new Color(238, 136, 168));
        g.fillOval(-18, hy - 22, 36, 20); // Giant pink brain!
        g.setColor(new Color(168, 68, 98));
        g.drawArc(-14, hy - 18, 14, 10, 20, 150);
        g.drawArc(0, hy - 18, 14, 10, 20, 150);

        // Giant glowing Zombot robot eyes & jaw cannon!
        g.setColor(new Color(126, 136, 158));
        g.fillRoundRect(-44, hy + 12, 84, 38, 14, 14);
        g.setColor(new Color(38, 42, 54));
        g.drawRoundRect(-44, hy + 12, 84, 38, 14, 14);
        g.setColor(new Color(255, 232, 64));
        g.fillOval(-36, hy + 18, 20, 18);
        g.fillOval(-8, hy + 20, 16, 15);
        g.setColor(new Color(224, 36, 36));
        g.fillOval(-30, hy + 23, 8, 8);
        g.fillOval(-3, hy + 24, 7, 7);

        if (z.hurtFlash > 0) {
            Composite cOld = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.30f));
            g.setColor(Color.WHITE);
            g.fillRoundRect(-60, hy - 20, 114, 168, 24, 24);
            g.setComposite(cOld);
        }
    }

    private static void drawGargantuar(Graphics2D g, Zombie z) {
        boolean chilled = z.chillTimer > 0;
        double stride = Math.sin(z.walkPhase) * 6.0;
        Color skin = chilled ? new Color(112, 186, 224) : new Color(128, 168, 114);
        Color skinDark = chilled ? new Color(56, 106, 146) : new Color(66, 96, 54);

        // Imp basket on back (with Imp peeking out if not yet thrown!)
        g.setColor(new Color(142, 98, 56));
        g.fillRoundRect(12, -68, 24, 28, 6, 6);
        g.setColor(new Color(78, 50, 26));
        g.drawRoundRect(12, -68, 24, 28, 6, 6);
        if (!z.impThrown) {
            g.setColor(skin);
            g.fillOval(16, -82, 16, 16);
            g.setColor(Color.WHITE);
            g.fillOval(17, -77, 5, 5);
            g.setColor(Color.BLACK);
            g.fillOval(18, -76, 2, 2);
        }

        // Giant legs
        g.setColor(new Color(58, 72, 98));
        g.fillRoundRect((int) (-18 + stride * 0.5), -6, 16, 28, 6, 6);
        g.fillRoundRect((int) (2 - stride * 0.5), -6, 16, 28, 6, 6);

        // Massive hunched torso
        g.setColor(new Color(88, 66, 48));
        g.fillRoundRect(-30, -64, 56, 62, 22, 22);
        g.setColor(new Color(44, 32, 22));
        g.setStroke(new BasicStroke(2.6f));
        g.drawRoundRect(-30, -64, 56, 62, 22, 22);

        // Crossed belt straps
        g.setColor(new Color(52, 38, 28));
        g.setStroke(new BasicStroke(5f));
        g.drawLine(-24, -58, 18, -8);
        g.setStroke(new BasicStroke(2.2f));

        // Head tucked into hulking shoulders
        g.setColor(skin);
        g.fillOval(-28, -82, 32, 30);
        g.setColor(skinDark);
        g.drawOval(-28, -82, 32, 30);
        g.setColor(new Color(255, 236, 120));
        g.fillOval(-24, -73, 9, 9);
        g.fillOval(-13, -72, 7, 7);
        g.setColor(Color.RED);
        g.fillOval(-21, -70, 4, 4);
        g.fillOval(-11, -70, 3, 3);

        // Telephone pole weapon!
        AffineTransform pOld = g.getTransform();
        double poleAngle;
        if (z.smashTimer > 0.25) {
            poleAngle = 0.85; // Raised high to smash!
        } else if (z.smashTimer > 0) {
            poleAngle = -0.95; // Slammed into ground!
        } else {
            poleAngle = 0.25 + Math.sin(z.walkPhase) * 0.06;
        }
        g.translate(-14, -38);
        g.rotate(poleAngle);
        // Muscular arm
        g.setColor(skin);
        g.fillRoundRect(-22, -10, 28, 18, 10, 10);
        // Wooden telephone pole + crossbars + transformer!
        g.setColor(new Color(118, 78, 44));
        g.fillRoundRect(-66, -12, 72, 12, 4, 4);
        g.setColor(new Color(68, 42, 22));
        g.drawRoundRect(-66, -12, 72, 12, 4, 4);
        g.fillRect(-56, -22, 6, 32);
        g.setColor(new Color(98, 112, 126));
        g.fillRoundRect(-46, -21, 12, 10, 3, 3);
        g.setTransform(pOld);

        if (z.hurtFlash > 0) {
            Composite cOld = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.25f));
            g.setColor(Color.WHITE);
            g.fillOval(-34, -84, 68, 108);
            g.setComposite(cOld);
        }
    }

    public static void drawProjectile(Graphics2D g, Projectile p) {
        switch (p.kind) {
            case PEA -> {
                g.setColor(new Color(0, 0, 0, 45));
                g.fillOval((int) p.x - 8, (int) p.groundY + 18, 16, 6);
                g.setColor(new Color(116, 232, 68));
                g.fillOval((int) p.x - 10, (int) p.y - 10, 20, 20);
                g.setColor(new Color(210, 255, 175));
                g.fillOval((int) p.x - 6, (int) p.y - 7, 7, 7);
                g.setColor(new Color(38, 118, 24));
                g.setStroke(new BasicStroke(2f));
                g.drawOval((int) p.x - 10, (int) p.y - 10, 20, 20);
            }
            case SNOW_PEA -> {
                g.setColor(new Color(156, 232, 255, 120));
                g.fillOval((int) p.x - 20, (int) p.y - 7, 16, 14);
                g.setColor(new Color(98, 208, 255));
                g.fillOval((int) p.x - 10, (int) p.y - 10, 20, 20);
                g.setColor(Color.WHITE);
                g.fillOval((int) p.x - 6, (int) p.y - 7, 7, 7);
                g.setColor(new Color(32, 108, 168));
                g.setStroke(new BasicStroke(2f));
                g.drawOval((int) p.x - 10, (int) p.y - 10, 20, 20);
            }
            case FIREBALL -> {
                boolean blue = p.damage > 50;
                Color tail = blue ? new Color(46, 152, 255, 195) : new Color(255, 98, 18, 210);
                Color outer = blue ? new Color(110, 218, 255) : new Color(255, 162, 24);
                Color core = blue ? new Color(235, 252, 255) : new Color(255, 246, 156);

                g.setColor(tail);
                g.fillPolygon(
                    new int[]{(int) p.x - 32, (int) p.x - 4, (int) p.x - 4},
                    new int[]{(int) p.y, (int) p.y - 12, (int) p.y + 12}, 3
                );
                g.setColor(outer);
                g.fillOval((int) p.x - 13, (int) p.y - 12, 26, 24);
                g.setColor(core);
                g.fillOval((int) p.x - 7, (int) p.y - 7, 15, 14);
            }
            case SPORE -> {
                g.setColor(new Color(204, 128, 255, 110));
                g.fillOval((int) p.x - 13, (int) p.y - 11, 22, 22);
                g.setColor(new Color(188, 96, 248));
                g.fillOval((int) p.x - 8, (int) p.y - 8, 16, 16);
                g.setColor(new Color(245, 215, 255));
                g.fillOval((int) p.x - 4, (int) p.y - 5, 6, 6);
            }
            case MELON -> {
                g.setColor(new Color(0, 0, 0, 58));
                g.fillOval((int) p.x - 15, (int) p.groundY + 14, 30, 10);

                AffineTransform old = g.getTransform();
                g.translate(p.x, p.y);
                g.rotate(p.rotation);
                drawMelonBall(g, 0, 0, 16);
                g.setTransform(old);
            }
            case WINTER_MELON -> {
                g.setColor(new Color(98, 214, 255, 95));
                g.fillOval((int) p.x - 22, (int) p.y - 20, 44, 40);
                g.setColor(new Color(0, 0, 0, 58));
                g.fillOval((int) p.x - 15, (int) p.groundY + 14, 30, 10);

                AffineTransform old = g.getTransform();
                g.translate(p.x, p.y);
                g.rotate(p.rotation);
                drawWinterMelonBall(g, 0, 0, 17);
                g.setTransform(old);
            }
            case SPIKE -> {
                AffineTransform old = g.getTransform();
                g.translate(p.x, p.y);
                g.rotate(p.rotation);
                g.setColor(new Color(238, 232, 210));
                g.fillPolygon(new int[]{-11, 13, -11}, new int[]{-5, 0, 5}, 3);
                g.setColor(new Color(228, 48, 56));
                g.fillPolygon(new int[]{2, 13, 2}, new int[]{-3, 0, 3}, 3);
                g.setColor(new Color(96, 52, 36));
                g.setStroke(new BasicStroke(1.6f));
                g.drawPolygon(new int[]{-11, 13, -11}, new int[]{-5, 0, 5}, 3);
                g.setTransform(old);
            }
            case ZOMBOSS_FIREBALL -> {
                g.setColor(new Color(255, 86, 18, 150));
                g.fillOval((int) p.x - 36, (int) p.y - 38, 76, 76);
                g.setColor(new Color(238, 62, 18));
                g.fillOval((int) p.x - 30, (int) p.y - 30, 60, 60);
                g.setColor(new Color(255, 196, 38));
                g.fillOval((int) p.x - 21, (int) p.y - 21, 42, 42);
                g.setColor(new Color(255, 250, 182));
                g.fillOval((int) p.x - 11, (int) p.y - 11, 22, 22);
            }
            case ZOMBOSS_ICEBALL -> {
                g.setColor(new Color(98, 214, 255, 150));
                g.fillOval((int) p.x - 36, (int) p.y - 38, 76, 76);
                g.setColor(new Color(58, 168, 238));
                g.fillOval((int) p.x - 30, (int) p.y - 30, 60, 60);
                g.setColor(new Color(196, 244, 255));
                g.fillOval((int) p.x - 21, (int) p.y - 21, 42, 42);
                g.setColor(Color.WHITE);
                g.fillOval((int) p.x - 11, (int) p.y - 11, 22, 22);
            }
            case BOWLING_NORMAL, BOWLING_EXPLODE -> {
                g.setColor(new Color(0, 0, 0, 58));
                g.fillOval((int) p.x - 22, (int) p.y + 18, 44, 12);
                AffineTransform old = g.getTransform();
                g.translate(p.x, p.y);
                g.rotate(p.rotation);
                PlantType pt = p.kind == Projectile.Kind.BOWLING_EXPLODE
                    ? PlantType.EXPLODE_O_NUT : PlantType.BOWLING_NUT;
                drawPlantSprite(g, pt, 0, null);
                g.setTransform(old);
            }
        }
    }

    public static void drawSunOrb(Graphics2D g, SunOrb s) {
        float alpha = (s.grounded && s.groundLife < 2.2)
            ? (float) Math.max(0.2, 0.4 + 0.6 * Math.abs(Math.sin(s.groundLife * 9.0))) : 1.0f;

        Composite oldComp = g.getComposite();
        if (alpha < 0.99f) {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        }

        switch (s.kind) {
            case SUN -> {
                double scale = (s.value >= 25 ? 1.0 : 0.74) * (1.0 + Math.sin(s.phase) * 0.05);
                drawSunIcon(g, s.x, s.y, 26.0 * scale, s.phase * 0.35);
            }
            case COIN_SILVER -> drawCoinIcon(g, s.x, s.y, 14.0, false, s.phase);
            case COIN_GOLD -> drawCoinIcon(g, s.x, s.y, 16.5, true, s.phase);
            case PLANT_FOOD -> drawPlantFoodLeaf(g, s.x, s.y, 1.05 + Math.sin(s.phase * 1.4) * 0.08);
            case ZEN_SPROUT -> drawZenSproutIcon(g, s.x, s.y, 1.0 + Math.sin(s.phase * 1.5) * 0.07);
        }

        g.setComposite(oldComp);
    }

    public static void drawCoinIcon(Graphics2D g, double cx, double cy, double r, boolean gold, double phase) {
        AffineTransform old = g.getTransform();
        g.translate(cx, cy);
        double spinW = 0.58 + 0.42 * Math.abs(Math.cos(phase * 1.1));
        int rx = Math.max(5, (int) (r * spinW));
        int ry = (int) r;

        g.setColor(new Color(0, 0, 0, 55));
        g.fillOval(-rx, ry - 2, rx * 2, 6);

        Color main = gold ? new Color(255, 214, 38) : new Color(210, 220, 232);
        Color rim = gold ? new Color(188, 124, 12) : new Color(116, 128, 144);
        Color shine = gold ? new Color(255, 248, 168) : Color.WHITE;

        g.setColor(main);
        g.fillOval(-rx, -ry, rx * 2, ry * 2);
        g.setColor(shine);
        g.fillOval(-rx / 2, -ry + 3, Math.max(3, rx), ry / 2);
        g.setColor(rim);
        g.setStroke(new BasicStroke(2.2f));
        g.drawOval(-rx, -ry, rx * 2, ry * 2);
        if (rx > 7) {
            g.setFont(Constants.fontBold(gold ? 13 : 11));
            g.drawString("$", -4, 5);
        }
        g.setTransform(old);
    }

    public static void drawPlantFoodLeaf(Graphics2D g, double cx, double cy, double scale) {
        AffineTransform old = g.getTransform();
        g.translate(cx, cy);
        g.scale(scale, scale);

        // Radiant emerald glow
        g.setColor(new Color(98, 255, 110, 115));
        g.fillOval(-22, -22, 44, 44);

        Path2D leaf = new Path2D.Double();
        leaf.moveTo(-12, 12);
        leaf.quadTo(-16, -8, 13, -15);
        leaf.quadTo(16, 10, -12, 12);
        leaf.closePath();

        g.setColor(new Color(82, 238, 68));
        g.fill(leaf);
        g.setColor(new Color(210, 255, 175));
        g.setStroke(new BasicStroke(2.2f));
        g.drawLine(-10, 10, 9, -11);
        g.setColor(new Color(22, 118, 28));
        g.draw(leaf);

        g.setTransform(old);
    }

    public static void drawGardenRake(Graphics2D g, double x, double y) {
        AffineTransform old = g.getTransform();
        g.translate(x, y + 10);
        g.setColor(new Color(0, 0, 0, 55));
        g.fillOval(-26, 8, 52, 10);
        // Wooden handle lying ready on the grass
        g.setColor(new Color(168, 116, 62));
        g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(-24, 6, 16, -2);
        // Steel rake head with sharp upward prongs!
        g.setColor(new Color(188, 198, 212));
        g.setStroke(new BasicStroke(3.2f));
        g.drawLine(14, -9, 18, 5);
        for (int i = -2; i <= 2; i++) {
            g.drawLine(16, -2 + i * 3, 25, -8 + i * 3);
        }
        g.setTransform(old);
    }

    public static void drawSunIcon(Graphics2D g, double cx, double cy, double r, double rot) {
        AffineTransform old = g.getTransform();
        g.translate(cx, cy);

        // Soft outer radiance
        Point2D center = new Point2D.Float(0, 0);
        float rad = (float) Math.max(6, r * 1.45);
        RadialGradientPaint glow = new RadialGradientPaint(center, rad,
            new float[]{0f, 0.65f, 1f},
            new Color[]{new Color(255, 244, 130, 210), new Color(255, 200, 38, 110), new Color(255, 180, 0, 0)});
        g.setPaint(glow);
        g.fill(new Ellipse2D.Double(-rad, -rad, rad * 2, rad * 2));

        // Rotating sun rays
        g.rotate(rot);
        int rays = 12;
        for (int i = 0; i < rays; i++) {
            g.rotate(Math.PI * 2 / rays);
            Polygon ray = new Polygon(
                new int[]{(int) (r * 0.62), (int) (r * 1.18), (int) (r * 0.62)},
                new int[]{-5, 0, 5},
                3
            );
            g.setColor(i % 2 == 0 ? new Color(255, 212, 34) : new Color(250, 172, 18));
            g.fill(ray);
        }

        // Core sun sphere
        int cr = (int) (r * 0.72);
        g.setColor(new Color(255, 238, 76));
        g.fillOval(-cr, -cr, cr * 2, cr * 2);
        g.setColor(new Color(255, 252, 190));
        g.fillOval(-cr / 2, -cr + 3, cr - 2, cr / 2);
        g.setColor(new Color(218, 136, 12));
        g.setStroke(new BasicStroke(1.8f));
        g.drawOval(-cr, -cr, cr * 2, cr * 2);

        g.setTransform(old);
    }

    public static void drawParticle(Graphics2D g, Particle p) {
        double prog = p.progress();
        float alpha = (float) Math.max(0.05, Math.min(1.0, 1.0 - prog * prog));
        Composite oldComp = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));

        switch (p.kind) {
            case DOT, SMOKE -> {
                double r = p.size * (p.kind == Particle.Kind.SMOKE ? (1.0 + prog * 0.8) : 1.0);
                g.setColor(p.color);
                g.fillOval((int) (p.x - r * 0.5), (int) (p.y - r * 0.5), (int) r, (int) r);
            }
            case SPARKLE -> {
                g.setColor(p.color);
                int r = (int) p.size;
                g.setStroke(new BasicStroke(2.2f));
                g.drawLine((int) p.x - r, (int) p.y, (int) p.x + r, (int) p.y);
                g.drawLine((int) p.x, (int) p.y - r, (int) p.x, (int) p.y + r);
            }
            case SHOCKWAVE -> {
                double rad = p.size * (0.25 + 0.75 * prog);
                g.setColor(p.color);
                g.setStroke(new BasicStroke((float) (6.0 * (1.0 - prog) + 1.5)));
                g.drawOval((int) (p.x - rad), (int) (p.y - rad * 0.75), (int) (rad * 2), (int) (rad * 1.5));
            }
            case LANE_FIRE -> {
                int y = (int) p.y;
                for (int fx = Constants.LAWN_X + 14; fx < Constants.LAWN_X + Constants.LAWN_W; fx += 28) {
                    int fh = (int) ((36 + (fx % 19)) * (1.0 - prog * 0.5));
                    g.setColor(new Color(255, 92, 18));
                    g.fillOval(fx - 14, y + 18 - fh, 28, fh);
                    g.setColor(new Color(255, 224, 64));
                    g.fillOval(fx - 8, y + 22 - (int) (fh * 0.7), 16, (int) (fh * 0.7));
                }
            }
            case LIMB_HEAD -> {
                AffineTransform tOld = g.getTransform();
                g.translate(p.x, p.y);
                g.rotate(p.rotation);
                int r = (int) p.size;
                g.setColor(p.color);
                g.fillOval(-r / 2, -r / 2, r, r);
                g.setColor(new Color(52, 74, 44));
                g.drawOval(-r / 2, -r / 2, r, r);
                g.setColor(Color.WHITE);
                g.fillOval(-r / 4, -r / 5, 5, 5);
                g.setTransform(tOld);
            }
            case LIMB_ARM -> {
                AffineTransform tOld = g.getTransform();
                g.translate(p.x, p.y);
                g.rotate(p.rotation);
                g.setColor(new Color(108, 78, 54));
                g.fillRoundRect(-10, -4, 18, 7, 4, 4);
                g.setColor(p.color);
                g.fillOval(-14, -4, 7, 7);
                g.setTransform(tOld);
            }
            case HELMET_CONE -> {
                AffineTransform tOld = g.getTransform();
                g.translate(p.x, p.y);
                g.rotate(p.rotation);
                g.setColor(p.color);
                g.fillPolygon(new int[]{-12, 0, 12}, new int[]{8, -14, 8}, 3);
                g.setTransform(tOld);
            }
            case HELMET_BUCKET -> {
                AffineTransform tOld = g.getTransform();
                g.translate(p.x, p.y);
                g.rotate(p.rotation);
                g.setColor(p.color);
                g.fillRoundRect(-11, -11, 22, 20, 4, 4);
                g.setTransform(tOld);
            }
            case TEXT -> {
                g.setFont(Constants.fontBold((int) p.size));
                FontMetrics fm = g.getFontMetrics();
                int tx = (int) p.x - fm.stringWidth(p.text) / 2;
                int ty = (int) p.y;
                g.setColor(new Color(0, 0, 0, 185));
                g.drawString(p.text, tx + 2, ty + 2);
                g.setColor(p.color);
                g.drawString(p.text, tx, ty);
            }
        }

        g.setComposite(oldComp);
    }

    public static void drawZenSproutIcon(Graphics2D g, double cx, double cy, double scale) {
        AffineTransform old = g.getTransform();
        g.translate(cx, cy);
        g.scale(scale, scale);

        g.setColor(new Color(255, 232, 92, 130));
        g.fillOval(-22, -22, 44, 44);
        // Terracotta pot
        g.setColor(new Color(204, 106, 54));
        g.fillPolygon(new int[]{-12, 12, 9, -9}, new int[]{0, 0, 15, 15}, 4);
        g.setColor(new Color(224, 126, 68));
        g.fillRoundRect(-14, -4, 28, 6, 4, 4);
        // Bright green sprout leaves!
        g.setColor(new Color(82, 218, 68));
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(0, -4, 0, -15);
        g.fillOval(-12, -18, 12, 8);
        g.fillOval(0, -18, 12, 8);
        g.setTransform(old);
    }

    public static void drawCrazyDave(Graphics2D g, int x, int y, String quote) {
        g.setColor(new Color(20, 16, 12, 195));
        g.fillRoundRect(x, y, 680, 92, 20, 20);
        g.setColor(new Color(248, 238, 210));
        g.fillRoundRect(x + 4, y + 4, 672, 84, 16, 16);
        g.setColor(Constants.WOOD_MID);
        g.setStroke(new BasicStroke(3f));
        g.drawRoundRect(x + 4, y + 4, 672, 84, 16, 16);

        BufferedImage daveImg = AssetLoader.get("crazy_dave.png");
        if (daveImg != null) {
            g.drawImage(daveImg, x + 10, y + 8, 76, 76, null);
        } else {
            int dx = x + 48;
            int dy = y + 48;
            g.setColor(new Color(102, 158, 214));
            g.fillOval(dx - 32, dy - 30, 64, 60);
            g.setColor(new Color(242, 198, 158));
            g.fillOval(dx - 20, dy - 16, 40, 38);
            g.setColor(new Color(122, 74, 38));
            g.fillArc(dx - 21, dy - 4, 42, 30, 180, 180);
            g.setColor(Color.WHITE);
            g.fillOval(dx - 13, dy - 8, 11, 11);
            g.fillOval(dx + 2, dy - 7, 9, 9);
            g.setColor(Color.BLACK);
            g.fillOval(dx - 9, dy - 4, 4, 4);
            g.fillOval(dx + 5, dy - 4, 3, 3);
            g.setColor(new Color(176, 186, 198));
            g.fillRoundRect(dx - 22, dy - 32, 44, 20, 6, 6);
        }

        g.setColor(new Color(156, 76, 22));
        g.setFont(Constants.fontBold(14));
        g.drawString("Безумный Дэйв:", x + 96, y + 26);

        g.setColor(new Color(42, 32, 22));
        g.setFont(Constants.fontPlain(14));
        drawWrappedString(g, quote, x + 96, y + 47, 566, 19);
    }

    public static void drawGoldenTrophy(Graphics2D g, double cx, double cy, double scale) {
        AffineTransform old = g.getTransform();
        g.translate(cx, cy);
        g.scale(scale, scale);

        // Pedestal
        g.setColor(new Color(118, 74, 36));
        g.fillRoundRect(-22, 16, 44, 14, 6, 6);
        g.setColor(new Color(255, 212, 54));
        g.fillRect(-14, 19, 28, 6);

        // Golden stem & Sunflower head
        g.setColor(new Color(235, 178, 22));
        g.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(0, 16, 0, -10);
        g.setStroke(new BasicStroke(2f));
        for (int i = 0; i < 10; i++) {
            AffineTransform pOld = g.getTransform();
            g.translate(0, -14);
            g.rotate(i * Math.PI * 2 / 10.0);
            g.setColor(new Color(255, 224, 58));
            g.fillOval(8, -5, 12, 10);
            g.setTransform(pOld);
        }
        g.setColor(new Color(242, 182, 24));
        g.fillOval(-13, -27, 26, 26);
        g.setColor(new Color(128, 82, 10));
        g.fillOval(-6, -18, 3, 4);
        g.fillOval(3, -18, 3, 4);
        g.drawArc(-6, -15, 12, 8, 195, 150);

        g.setTransform(old);
    }

    public static void drawWrappedString(Graphics2D g, String text, int x, int y, int maxWidth, int lineHeight) {
        if (text == null || text.isEmpty()) return;
        FontMetrics fm = g.getFontMetrics();
        String[] words = text.split("\\s+");
        StringBuilder line = new StringBuilder();
        int curY = y;
        for (String w : words) {
            String candidate = line.isEmpty() ? w : line + " " + w;
            if (fm.stringWidth(candidate) > maxWidth && !line.isEmpty()) {
                g.drawString(line.toString(), x, curY);
                line = new StringBuilder(w);
                curY += lineHeight;
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (!line.isEmpty()) {
            g.drawString(line.toString(), x, curY);
        }
    }

    public static BufferedImage createAppIcon(int size) {
        BufferedImage icon = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = icon.createGraphics();
        enableQuality(g);

        g.setPaint(new GradientPaint(0, 0, new Color(56, 148, 42), 0, size, new Color(26, 82, 24)));
        int arc = Math.max(8, size / 4);
        g.fillRoundRect(1, 1, size - 2, size - 2, arc, arc);
        g.setColor(new Color(255, 214, 48));
        g.setStroke(new BasicStroke(Math.max(1.5f, size / 22f)));
        g.drawRoundRect(2, 2, size - 4, size - 4, arc, arc);

        drawSunIcon(g, size * 0.76, size * 0.24, size * 0.16, 0.2);
        drawPlantIcon(g, PlantType.PEASHOOTER, size * 0.45, size * 0.64, size / 68.0, 0.0);

        g.dispose();
        return icon;
    }
}
