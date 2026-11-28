package pvz.model;

import pvz.core.Constants;

public class Lawnmower {
    public enum State {
        IDLE,
        ACTIVE,
        SPENT
    }

    public final int row;
    public double x;
    public final double y;
    public State state = State.IDLE;
    public double wheelAngle = 0.0;
    public double smokeTimer = 0.0;

    public Lawnmower(int row) {
        this.row = row;
        this.x = Constants.MOWER_X;
        this.y = Constants.cellCenterY(row) + 10.0;
    }

    public void trigger() {
        if (state == State.IDLE) {
            state = State.ACTIVE;
        }
    }

    public void update(double dt) {
        if (state == State.ACTIVE) {
            x += 430.0 * dt;
            wheelAngle += 18.0 * dt;
            smokeTimer += dt;
            if (x > Constants.WIDTH + 90) {
                state = State.SPENT;
            }
        }
    }
}
