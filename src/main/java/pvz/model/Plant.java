package pvz.model;

import pvz.core.Constants;

public class Plant {
    public final PlantType type;
    public final int row;
    public final int col;
    public double x;
    public double y;
    public final double baseGroundY;

    public double hp;
    public double maxHp;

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

    // Squash leap attack
    public boolean squashJumping = false;
    public double squashTimer = 0.0;
    public double squashStartX = 0.0;
    public double squashTargetX = 0.0;
    public static final double SQUASH_DURATION = 0.56;

    // Plant Food super-boost states!
    public double plantFoodTimer = 0.0;
    public double barrageCooldown = 0.0;
    public boolean knightArmor = false;     // Wall-nut permanent knight armor
    public boolean bluePlasmaFlame = false; // Torchwood permanent 3x blue fire

    // Visual feedback
    public double shootAnim = 0.0;
    public double hurtFlash = 0.0;
    public boolean dead = false;

    public Plant(PlantType type, int row, int col) {
        this.type = type;
        this.row = row;
        this.col = col;
        this.x = Constants.cellCenterX(col);
        this.baseGroundY = Constants.cellCenterY(row);
        this.y = baseGroundY;
        this.maxHp = type.maxHp;
        this.hp = maxHp;
        this.swayPhase = Math.random() * Math.PI * 2;

        if (type == PlantType.SUNFLOWER || type == PlantType.TWIN_SUNFLOWER || type == PlantType.SUN_SHROOM) {
            // Fast first sun (3.8..5.0 sec)!
            this.actionTimer = 3.8 + Math.random() * 1.2;
        } else if (type == PlantType.MELON_PULT || type == PlantType.WINTER_MELON) {
            this.actionTimer = 0.9 + Math.random() * 0.35;
        } else {
            this.actionTimer = 0.45 + Math.random() * 0.30;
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
            return Math.min(1.0, age / 0.95);
        }
        if (type == PlantType.JALAPENO) {
            return Math.min(1.0, age / 0.88);
        }
        if (type == PlantType.DOOM_SHROOM) {
            return Math.min(1.0, age / 1.02);
        }
        return 0.0;
    }
}
