package pvz.model;

import pvz.core.Constants;

import java.util.HashSet;
import java.util.Set;

public class Projectile {
    public enum Kind {
        PEA,
        SNOW_PEA,
        FIREBALL,
        SPORE,
        MELON,
        WINTER_MELON,
        SPIKE,
        ZOMBOSS_FIREBALL,
        ZOMBOSS_ICEBALL,
        BOWLING_NORMAL,
        BOWLING_EXPLODE
    }

    public Kind kind;
    public int row;
    public double x;
    public double y;
    public double targetLaneY;
    public double groundY;
    public double vx;
    public double vy;
    public int damage;
    public final double maxRange;
    public double traveled = 0.0;
    public double rotation = 0.0;
    public boolean dead = false;
    public int lastTorchCol = -1;

    // Homing spike target (CATTAIL)
    public Zombie homingTarget = null;

    // Zomboss rolling elemental sphere HP
    public double sphereHp = 240.0;

    // Parabolic lob fields (MELON / WINTER_MELON)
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
        this.targetLaneY = y;
        this.vx = vx;
        this.vy = 0.0;
        this.damage = damage;
        this.maxRange = maxRange;
    }

    public static Projectile pea(int row, double x, double startY, boolean snow) {
        Projectile p = new Projectile(snow ? Kind.SNOW_PEA : Kind.PEA, row, x, startY, 370.0, 22, 1400.0);
        p.targetLaneY = Constants.cellCenterY(row) - 16.0;
        return p;
    }

    public static Projectile spore(int row, double x, double y) {
        return new Projectile(Kind.SPORE, row, x, y, 340.0, 20, Constants.CELL_W * 4.0);
    }

    public static Projectile melon(int row, double startX, double startY, double targetX) {
        return createLobMelon(Kind.MELON, row, startX, startY, targetX, 86);
    }

    public static Projectile winterMelon(int row, double startX, double startY, double targetX) {
        return createLobMelon(Kind.WINTER_MELON, row, startX, startY, targetX, 94);
    }

    private static Projectile createLobMelon(Kind kind, int row, double startX, double startY, double targetX, int dmg) {
        Projectile p = new Projectile(kind, row, startX, startY, 0.0, dmg, 1500.0);
        p.startX = startX;
        p.startY = startY;
        p.targetX = Math.max(startX + 50.0, targetX);
        p.groundY = Constants.cellCenterY(row) + 6.0;
        double dist = Math.abs(p.targetX - startX);
        p.flightDuration = Math.max(0.46, Math.min(0.84, dist / 530.0));
        p.arcHeight = 95.0 + dist * 0.11;
        return p;
    }

    public static Projectile homingSpike(int row, double x, double y, Zombie target) {
        Projectile p = new Projectile(Kind.SPIKE, row, x, y, 390.0, 26, 2200.0);
        p.homingTarget = target;
        return p;
    }

    public static Projectile zombossSphere(int row, double x, boolean fire) {
        Projectile p = new Projectile(fire ? Kind.ZOMBOSS_FIREBALL : Kind.ZOMBOSS_ICEBALL,
            row, x, Constants.cellCenterY(row) - 4.0, -112.0, 9999, 1800.0);
        p.sphereHp = 220.0;
        return p;
    }

    public static Projectile bowlingNut(int row, double x, boolean explosive) {
        double y = Constants.cellCenterY(row) + 4.0;
        return new Projectile(explosive ? Kind.BOWLING_EXPLODE : Kind.BOWLING_NORMAL,
            row, x, y, 265.0, explosive ? 1800 : 580, 2000.0);
    }

    public boolean isZombossSphere() {
        return kind == Kind.ZOMBOSS_FIREBALL || kind == Kind.ZOMBOSS_ICEBALL;
    }

    public void igniteViaTorchwood(int torchCol, boolean bluePlasma) {
        if (lastTorchCol == torchCol) return;
        lastTorchCol = torchCol;
        if (kind == Kind.SNOW_PEA) {
            kind = Kind.PEA;
            damage = 22;
        } else if (kind == Kind.PEA || kind == Kind.FIREBALL) {
            kind = Kind.FIREBALL;
            damage = bluePlasma ? 66 : 44;
        }
    }

    /** Returns true if a lobbed projectile just impacted the ground this frame. */
    public boolean update(double dt) {
        if (kind == Kind.MELON || kind == Kind.WINTER_MELON) {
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

        if (kind == Kind.SPIKE) {
            double speed = 420.0;
            if (homingTarget != null && !homingTarget.dead && !homingTarget.charred) {
                double ty = homingTarget.hasBalloon ? (homingTarget.y - 38.0) : (homingTarget.y - 16.0);
                double dx = homingTarget.x - x;
                double dy = ty - y;
                double dist = Math.max(1.0, Math.hypot(dx, dy));
                vx = (dx / dist) * speed;
                vy = (dy / dist) * speed;
                rotation = Math.atan2(vy, vx);
                int tr = Constants.screenToRow(homingTarget.baseGroundY);
                if (tr >= 0 && tr < Constants.ROWS) row = tr;
            }
            x += vx * dt;
            y += vy * dt;
            traveled += speed * dt;
            if (traveled >= maxRange || x < -60 || x > Constants.WIDTH + 90 || y < -60 || y > Constants.HEIGHT + 60) {
                dead = true;
            }
            return false;
        }

        if (isZombossSphere()) {
            x += vx * dt;
            rotation -= 6.2 * dt;
            if (x < Constants.LAWN_X - 40) {
                dead = true;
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

        // Straight / Threepeater converging pea / Fireball / Spore
        x += vx * dt;
        traveled += Math.abs(vx) * dt;
        if (Math.abs(y - targetLaneY) > 0.5) {
            double diff = targetLaneY - y;
            double step = Math.signum(diff) * Math.min(Math.abs(diff), 310.0 * dt);
            y += step;
        }
        if (traveled >= maxRange || x > Constants.WIDTH + 60) {
            dead = true;
        }
        return false;
    }
}
