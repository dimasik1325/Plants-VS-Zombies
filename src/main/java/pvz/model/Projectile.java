package pvz.model;

import pvz.core.Constants;

import java.util.HashSet;
import java.util.Set;

public class Projectile {
    public enum Kind {
        PEA,
        SNOW_PEA,
        SPORE,
        MELON,
        BOWLING_NORMAL,
        BOWLING_EXPLODE
    }

    public final Kind kind;
    public int row;
    public double x;
    public double y;
    public double groundY;
    public double vx;
    public double vy;
    public final int damage;
    public final double maxRange;
    public double traveled = 0.0;
    public double rotation = 0.0;
    public boolean dead = false;

    // Parabolic lob fields (MELON)
    public double startX;
    public double startY;
    public double targetX;
    public double flightElapsed = 0.0;
    public double flightDuration = 0.74;
    public double arcHeight = 135.0;

    // Bowling ricochet state
    public final Set<Integer> hitZombieIds = new HashSet<>();
    public int bounceCount = 0;

    public Projectile(Kind kind, int row, double x, double y, double vx, int damage, double maxRange) {
        this.kind = kind;
        this.row = row;
        this.x = x;
        this.y = y;
        this.groundY = Constants.cellCenterY(row);
        this.vx = vx;
        this.vy = 0.0;
        this.damage = damage;
        this.maxRange = maxRange;
    }

    public static Projectile pea(int row, double x, double y, boolean snow) {
        return new Projectile(snow ? Kind.SNOW_PEA : Kind.PEA, row, x, y, 360.0, 20, 1400.0);
    }

    public static Projectile spore(int row, double x, double y) {
        return new Projectile(Kind.SPORE, row, x, y, 330.0, 20, Constants.CELL_W * 3.55);
    }

    public static Projectile melon(int row, double startX, double startY, double targetX) {
        Projectile p = new Projectile(Kind.MELON, row, startX, startY, 0.0, 80, 1500.0);
        p.startX = startX;
        p.startY = startY;
        p.targetX = Math.max(startX + 60.0, targetX);
        p.groundY = Constants.cellCenterY(row) + 6.0;
        double dist = Math.abs(p.targetX - startX);
        p.flightDuration = Math.max(0.48, Math.min(0.86, dist / 520.0));
        p.arcHeight = 95.0 + dist * 0.11;
        return p;
    }

    public static Projectile bowlingNut(int row, double x, boolean explosive) {
        double y = Constants.cellCenterY(row) + 4.0;
        return new Projectile(explosive ? Kind.BOWLING_EXPLODE : Kind.BOWLING_NORMAL,
            row, x, y, 255.0, explosive ? 1800 : 560, 2000.0);
    }

    /** Returns true if a lobbed projectile just impacted the ground this frame. */
    public boolean update(double dt) {
        if (kind == Kind.MELON) {
            flightElapsed += dt;
            rotation += 7.5 * dt;
            double t = Math.min(1.0, flightElapsed / flightDuration);
            x = startX + (targetX - startX) * t;
            double baseLineY = startY + (groundY - startY) * t;
            y = baseLineY - 4.0 * arcHeight * t * (1.0 - t);
            if (t >= 1.0) {
                dead = true;
                return true;
            }
            return false;
        }

        if (kind == Kind.BOWLING_NORMAL || kind == Kind.BOWLING_EXPLODE) {
            x += vx * dt;
            y += vy * dt;
            rotation += 9.5 * dt;
            double topBound = Constants.cellCenterY(0) - 6.0;
            double botBound = Constants.cellCenterY(Constants.ROWS - 1) + 10.0;
            if (y < topBound && vy < 0) {
                y = topBound;
                vy = -vy;
            } else if (y > botBound && vy > 0) {
                y = botBound;
                vy = -vy;
            }
            int newRow = Constants.screenToRow(y);
            if (newRow >= 0 && newRow < Constants.ROWS) {
                row = newRow;
            }
            if (x > Constants.WIDTH + 70) {
                dead = true;
            }
            return false;
        }

        double step = vx * dt;
        x += step;
        traveled += Math.abs(step);
        if (traveled >= maxRange || x > Constants.WIDTH + 60) {
            dead = true;
        }
        return false;
    }
}
