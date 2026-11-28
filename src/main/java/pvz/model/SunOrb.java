package pvz.model;

public class SunOrb {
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
    public double groundLife = 11.5; // disappears if ignored too long
    public double phase;

    public static final double BANK_X = 72.0;
    public static final double BANK_Y = 54.0;

    public SunOrb(double x, double y, double targetY, int value, boolean fromSky, double vx, double vy) {
        this.x = x;
        this.y = y;
        this.targetY = targetY;
        this.value = value;
        this.fromSky = fromSky;
        this.vx = vx;
        this.vy = vy;
        this.phase = Math.random() * Math.PI * 2;
    }

    public static SunOrb skySun(double x, double targetY) {
        return new SunOrb(x, 96.0, targetY, 25, true, 0.0, 56.0);
    }

    public static SunOrb plantSun(double x, double y, int value, double offsetDir) {
        return new SunOrb(x, y - 18.0, y + 18.0, value, false, offsetDir * 32.0, -135.0);
    }

    public boolean contains(double mx, double my) {
        if (collecting || dead) return false;
        double r = value >= 25 ? 32.0 : 24.0;
        double dx = mx - x;
        double dy = my - y;
        return dx * dx + dy * dy <= r * r;
    }

    public void collect() {
        if (!collecting && !dead) {
            collecting = true;
        }
    }

    /** Returns sun value if orb just arrived at the Sun Bank on this tick, else 0. */
    public int update(double dt, boolean autoCollect) {
        age += dt;
        phase += dt * 4.2;

        if (autoCollect && !collecting && age > 0.32) {
            collect();
        }

        if (collecting) {
            double dx = BANK_X - x;
            double dy = BANK_Y - y;
            double dist = Math.hypot(dx, dy);
            double speed = Math.max(580.0, dist * 8.5);
            if (dist <= speed * dt + 10.0) {
                dead = true;
                return value;
            }
            x += (dx / dist) * speed * dt;
            y += (dy / dist) * speed * dt;
            return 0;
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
                vy += 360.0 * dt;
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
        return 0;
    }
}
