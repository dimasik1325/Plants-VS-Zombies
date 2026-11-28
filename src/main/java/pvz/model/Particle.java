package pvz.model;

import java.awt.Color;

public class Particle {
    public enum Kind {
        DOT,
        SPARKLE,
        SMOKE,
        SHOCKWAVE,
        LANE_FIRE,
        LIMB_HEAD,
        LIMB_ARM,
        HELMET_CONE,
        HELMET_BUCKET,
        TEXT
    }

    public final Kind kind;
    public double x;
    public double y;
    public double vx;
    public double vy;
    public double gravity;
    public double size;
    public double life;
    public final double maxLife;
    public double rotation = 0.0;
    public double rotSpeed = 0.0;
    public final Color color;
    public final String text;
    public double floorY = Double.MAX_VALUE;

    public Particle(Kind kind, double x, double y, double vx, double vy,
                    double gravity, double size, double maxLife, Color color, String text) {
        this.kind = kind;
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.gravity = gravity;
        this.size = size;
        this.life = maxLife;
        this.maxLife = maxLife;
        this.color = color;
        this.text = text;
    }

    public static Particle textPopup(double x, double y, String text, Color color, double size) {
        return new Particle(Kind.TEXT, x, y, 0.0, -34.0, 0.0, size, 1.15, color, text);
    }

    public static Particle shockwave(double x, double y, double maxRadius, Color color) {
        return new Particle(Kind.SHOCKWAVE, x, y, 0.0, 0.0, 0.0, maxRadius, 0.45, color, null);
    }

    public static Particle laneFire(int row, double y) {
        return new Particle(Kind.LANE_FIRE, 0, y, 0, 0, 0, row, 0.72, new Color(255, 110, 20), null);
    }

    public boolean update(double dt) {
        life -= dt;
        if (life <= 0) return false;
        x += vx * dt;
        vy += gravity * dt;
        y += vy * dt;
        rotation += rotSpeed * dt;
        if (y > floorY && vy > 0) {
            y = floorY;
            vy = -vy * 0.35;
            vx *= 0.65;
            rotSpeed *= 0.5;
        }
        return true;
    }

    public double progress() {
        return 1.0 - Math.max(0.0, life / maxLife);
    }
}
