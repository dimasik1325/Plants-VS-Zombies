package pvz.model;

public class SunOrb {
    public enum OrbKind {
        SUN,
        COIN_SILVER,
        COIN_GOLD,
        PLANT_FOOD,
        ZEN_SPROUT
    }

    public final OrbKind kind;
    public double x;
    public double y;
    public double vx;
    public double vy;
    public double targetY;
    public final int value;
    public final boolean fromSky;

    public boolean grounded = false;
    public boolean collecting = false;
    public boolean dead = false;
    public double age = 0.0;
    public double groundLife = 20.0; // Generous 20s before fading!
    public double phase;

    public static final double SUN_BANK_X = 70.0;
    public static final double SUN_BANK_Y = 54.0;

    public static final double PF_BANK_X = 847.0;
    public static final double PF_BANK_Y = 44.0;

    public static final double COIN_BANK_X = 922.0;
    public static final double COIN_BANK_Y = 78.0;

    public SunOrb(OrbKind kind, double x, double y, double targetY, int value, boolean fromSky, double vx, double vy) {
        this.kind = kind;
        this.x = x;
        this.y = y;
        this.targetY = targetY;
        this.value = value;
        this.fromSky = fromSky;
        this.vx = vx;
        this.vy = vy;
        this.phase = Math.random() * Math.PI * 2;
    }

    public static SunOrb skySun(double x, double targetY, int sunValue) {
        return new SunOrb(OrbKind.SUN, x, 96.0, targetY, sunValue, true, 0.0, 58.0);
    }

    public static SunOrb plantSun(double x, double y, int value, double offsetDir) {
        return new SunOrb(OrbKind.SUN, x, y - 18.0, y + 18.0, value, false, offsetDir * 34.0, -135.0);
    }

    public static SunOrb coinDrop(double x, double y, boolean gold) {
        return new SunOrb(gold ? OrbKind.COIN_GOLD : OrbKind.COIN_SILVER,
            x, y - 16.0, y + 18.0, gold ? 50 : 10, false, (Math.random() - 0.5) * 56.0, -145.0);
    }

    public static SunOrb plantFoodDrop(double x, double y) {
        return new SunOrb(OrbKind.PLANT_FOOD,
            x, y - 22.0, y + 14.0, 1, false, (Math.random() - 0.5) * 44.0, -155.0);
    }

    public static SunOrb zenSproutDrop(double x, double y) {
        return new SunOrb(OrbKind.ZEN_SPROUT,
            x, y - 22.0, y + 16.0, 1, false, (Math.random() - 0.5) * 40.0, -160.0);
    }

    public boolean contains(double mx, double my, double radiusBonus) {
        if (collecting || dead) return false;
        double r = (kind == OrbKind.SUN && value >= 25 ? 36.0 : 30.0) + radiusBonus;
        double dx = mx - x;
        double dy = my - y;
        return dx * dx + dy * dy <= r * r;
    }

    public void collect() {
        if (!collecting && !dead) {
            collecting = true;
        }
    }

    /** Returns true if the orb just arrived at its HUD bank on this tick. */
    public boolean update(double dt, boolean autoCollect) {
        age += dt;
        phase += dt * 4.2;

        if (autoCollect && !collecting && age > 0.28) {
            collect();
        }

        if (collecting) {
            double destX = switch (kind) {
                case SUN -> SUN_BANK_X;
                case PLANT_FOOD -> PF_BANK_X;
                case COIN_SILVER, COIN_GOLD, ZEN_SPROUT -> COIN_BANK_X;
            };
            double destY = switch (kind) {
                case SUN -> SUN_BANK_Y;
                case PLANT_FOOD -> PF_BANK_Y;
                case COIN_SILVER, COIN_GOLD, ZEN_SPROUT -> COIN_BANK_Y;
            };
            double dx = destX - x;
            double dy = destY - y;
            double dist = Math.hypot(dx, dy);
            double speed = Math.max(620.0, dist * 9.0);
            if (dist <= speed * dt + 12.0) {
                dead = true;
                return true;
            }
            x += (dx / dist) * speed * dt;
            y += (dy / dist) * speed * dt;
            return false;
        }

        if (!grounded) {
            if (fromSky) {
                y += vy * dt;
                x += Math.sin(age * 2.5) * 10.0 * dt;
                if (y >= targetY) {
                    y = targetY;
                    grounded = true;
                }
            } else {
                x += vx * dt;
                vy += 380.0 * dt;
                y += vy * dt;
                if (vy > 0 && y >= targetY) {
                    y = targetY;
                    grounded = true;
                }
            }
        } else {
            groundLife -= dt;
            if (groundLife <= 0) {
                dead = true;
            }
        }
        return false;
    }
}
