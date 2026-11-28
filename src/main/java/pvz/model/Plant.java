package pvz.model;

import pvz.core.Constants;

public class Plant {
    public final PlantType type;
    public final int row;
    public final int col;
    public final double x;
    public final double y;

    public double hp;
    public final double maxHp;

    public double age = 0.0;
    public double swayPhase;
    public double actionTimer = 0.0;
    public boolean burstQueued = false;
    public double burstTimer = 0.0;

    // Potato mine
    public boolean armed = false;

    // Sun-shroom
    public boolean grown = false;

    // Chomper
    public double chewTimer = 0.0;
    public double lungeAnim = 0.0;

    // Visual feedback
    public double shootAnim = 0.0;
    public double hurtFlash = 0.0;
    public boolean dead = false;

    public Plant(PlantType type, int row, int col) {
        this.type = type;
        this.row = row;
        this.col = col;
        this.x = Constants.cellCenterX(col);
        this.y = Constants.cellCenterY(row);
        this.maxHp = type.maxHp;
        this.hp = maxHp;
        this.swayPhase = Math.random() * Math.PI * 2;

        if (type == PlantType.SUNFLOWER || type == PlantType.SUN_SHROOM) {
            // First sun comes quickly (5.5..7.5 sec), then every ~20 sec
            this.actionTimer = 5.5 + Math.random() * 2.0;
        } else if (type == PlantType.MELON_PULT) {
            this.actionTimer = 1.1 + Math.random() * 0.4;
        } else {
            this.actionTimer = 0.55 + Math.random() * 0.35;
        }
    }

    public void takeDamage(double dmg) {
        hp -= dmg;
        hurtFlash = 0.14;
        if (hp <= 0) {
            hp = 0;
            dead = true;
        }
    }

    public double fuseProgress() {
        if (type == PlantType.CHERRY_BOMB) {
            return Math.min(1.0, age / 1.05);
        }
        if (type == PlantType.JALAPENO) {
            return Math.min(1.0, age / 0.92);
        }
        return 0.0;
    }
}
