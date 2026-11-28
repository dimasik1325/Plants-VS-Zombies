package pvz.model;

import pvz.core.Constants;

public class Zombie {
    private static int NEXT_ID = 1;

    public final int id;
    public final ZombieType type;
    public int row;
    public double x;
    public double y;
    public double baseGroundY;

    public double hp;
    public final double maxHp;
    public double armorHp;
    public final double maxArmorHp;

    public boolean carriesPlantFood = false;
    public double difficultySpeedMult = 1.0;

    public double walkPhase;
    public double chillTimer = 0.0;
    public double hurtFlash = 0.0;
    public boolean eating = false;
    public double chompSoundCooldown = 0.0;

    public boolean armorBrokenNotified = false;
    public boolean armLost = false;

    // Pool & Aerial mechanics (v3.0)
    public boolean inWater = false;
    public boolean hasBalloon = false;

    // Pole Vaulter
    public boolean hasPole;
    public double vaultTimer = 0.0;
    public double vaultStartX = 0.0;
    public double vaultEndX = 0.0;
    public static final double VAULT_DURATION = 0.62;

    // Newspaper Zombie
    public boolean enraged = false;
    public double rageStunTimer = 0.0;

    // Gargantuar
    public double smashTimer = 0.0;
    public Plant smashTarget = null;
    public boolean smashDealt = false;
    public boolean impThrown = false;

    // Dr. Zomboss (Zombot Mech Boss!)
    public double bossActionTimer = 4.5;
    public double bossHeadLowTimer = 0.0;
    public boolean nextSphereIsFire = true;

    // Imp airborne trajectory when thrown by Gargantuar
    public boolean airborne = false;
    public double airElapsed = 0.0;
    public double airDuration = 0.72;
    public double airStartX = 0.0;
    public double airTargetX = 0.0;

    // Explosive charred death animation
    public boolean charred = false;
    public double charredTimer = 0.0;
    public boolean dead = false;

    private final double speedVariance;

    public Zombie(ZombieType type, int row, double spawnX) {
        this.id = NEXT_ID++;
        this.type = type;
        this.row = row;
        this.x = spawnX;
        this.baseGroundY = Constants.cellCenterY(row);
        this.y = baseGroundY;
        this.maxHp = type.baseHp;
        this.hp = maxHp;
        this.maxArmorHp = type.armorHp;
        this.armorHp = maxArmorHp;
        this.hasPole = (type == ZombieType.POLE_VAULTER);
        this.hasBalloon = (type == ZombieType.BALLOON);
        this.walkPhase = Math.random() * Math.PI * 2;
        this.speedVariance = 0.94 + Math.random() * 0.12;
        if (maxArmorHp <= 0) {
            this.armorBrokenNotified = true;
        }
    }

    public static Zombie thrownImp(int row, double startX, double targetX, double diffSpeed) {
        Zombie imp = new Zombie(ZombieType.IMP, row, startX);
        imp.difficultySpeedMult = diffSpeed;
        imp.airborne = true;
        imp.airElapsed = 0.0;
        imp.airDuration = 0.75;
        imp.airStartX = startX;
        imp.airTargetX = targetX;
        return imp;
    }

    public boolean isTargetable() {
        return !dead && !charred && !airborne;
    }

    public boolean isSubmergedSnorkel() {
        return type == ZombieType.SNORKEL && inWater && !eating && !dead && !charred;
    }

    /** Dr. Zomboss's colossal Zombot mech spans 3 adjacent lanes (row-1 .. row+1)! */
    public boolean occupiesRow(int testRow) {
        if (type == ZombieType.DR_ZOMBOSS) {
            return Math.abs(testRow - row) <= 1;
        }
        return this.row == testRow;
    }

    public double totalCurrentHp() {
        return Math.max(0, hp + armorHp);
    }

    public double totalMaxHp() {
        return maxHp + maxArmorHp;
    }

    public void applyChill(double seconds) {
        if (type == ZombieType.ZOMBONI || type == ZombieType.DR_ZOMBOSS) return;
        chillTimer = Math.max(chillTimer, seconds);
    }

    public boolean takeDamage(double dmg, boolean explosive) {
        if (dead || charred) return false;
        hurtFlash = 0.11;
        boolean justBrokeArmor = false;

        if (armorHp > 0) {
            if (dmg <= armorHp) {
                armorHp -= dmg;
                dmg = 0;
            } else {
                dmg -= armorHp;
                armorHp = 0;
            }
            if (armorHp <= 0 && !armorBrokenNotified) {
                armorBrokenNotified = true;
                justBrokeArmor = true;
                if (type == ZombieType.NEWSPAPER && !enraged) {
                    enraged = true;
                    rageStunTimer = 0.58;
                }
            }
        }

        if (dmg > 0) {
            hp -= dmg;
            if (hp <= 0) {
                hp = 0;
                if (explosive && type != ZombieType.GARGANTUAR
                        && type != ZombieType.ZOMBONI && type != ZombieType.DR_ZOMBOSS) {
                    charred = true;
                    charredTimer = 0.92;
                } else {
                    dead = true;
                }
            }
        }
        return justBrokeArmor;
    }

    public double currentSpeed() {
        if (type == ZombieType.DR_ZOMBOSS) return 0.0;
        double spd = type.speedPxPerSec * speedVariance * difficultySpeedMult;
        if (type == ZombieType.POLE_VAULTER && !hasPole) {
            spd = 13.2 * speedVariance * difficultySpeedMult;
        } else if (type == ZombieType.BALLOON && !hasBalloon) {
            spd = 13.5 * speedVariance * difficultySpeedMult;
        } else if (type == ZombieType.NEWSPAPER && enraged) {
            spd = 28.5 * speedVariance * difficultySpeedMult;
        }
        if (chillTimer > 0) {
            spd *= 0.5;
        }
        return spd;
    }

    public double currentDps() {
        double d = type.dps;
        if (type == ZombieType.NEWSPAPER && enraged) {
            d *= 1.75;
        }
        if (chillTimer > 0) {
            d *= 0.5;
        }
        return d;
    }
}
