package pvz.model;

import pvz.core.Constants;

public class Grave {
    public final int row;
    public final int col;
    public final double x;
    public final double y;
    public final int style; // 0..2 visual tombstone variants
    public double spawnRise = 0.0; // 0 -> 1 rising out of dirt
    public double shakeTimer = 0.0;

    public Grave(int row, int col, int style) {
        this.row = row;
        this.col = col;
        this.x = Constants.cellCenterX(col);
        this.y = Constants.cellCenterY(row);
        this.style = style;
    }

    public void update(double dt) {
        if (spawnRise < 1.0) {
            spawnRise = Math.min(1.0, spawnRise + dt * 2.2);
        }
        if (shakeTimer > 0) {
            shakeTimer = Math.max(0.0, shakeTimer - dt);
        }
    }
}
