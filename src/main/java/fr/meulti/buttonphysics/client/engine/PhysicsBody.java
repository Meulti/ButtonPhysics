package fr.meulti.buttonphysics.client.engine;

import net.minecraft.client.gui.components.AbstractWidget;

public class PhysicsBody {
    public final AbstractWidget widget;

    public double cx, cy;
    public double vx, vy;

    public double angle = 0.0;
    public double angularVelocity = 0.0;

    private double localGrabX = 0.0;
    private double localGrabY = 0.0;

    public boolean isPressed = false;
    public boolean isDragged = false;
    boolean onGround = false;

    public double pressStartX, pressStartY;

    public final double halfWidth;
    public final double halfHeight;
    public final double momentOfInertia;

    public static final double GRAVITY = 0.6d;
    public static final double MAX_FALL_SPEED = 16.0d;

    public static final double MAX_LINEAR_SPEED = 16.0d;

    public static final double RESTITUTION_WALL = 0.35d;
    public static final double RESTITUTION_BODY = 0.0d;
    public static final double GROUND_FRICTION = 0.80d;
    public static final double AIR_LINEAR_DRAG = 0.999d;

    public static final double DRAG_SPRING_STRENGTH = 0.6d;
    public static final double DRAG_DAMPING = 0.55d;

    public static final double AIR_ANGULAR_DAMPING = 0.985d;
    public static final double GROUND_ANGULAR_DAMPING = 0.90d;

    public static final double MAX_ANGULAR_VELOCITY = 0.5d;

    public static final double DRAG_START_THRESHOLD = 4.0d;

    public static final double RESTING_VELOCITY_THRESHOLD = 1.2d;

    public static final double PENETRATION_SLOP = 0.4d;
    public static final double POSITION_CORRECTION_PERCENT = 0.5d;

    public static final double SLEEP_LINEAR_THRESHOLD = 0.05d;
    public static final double SLEEP_ANGULAR_THRESHOLD = 0.01d;

    public PhysicsBody(AbstractWidget widget) {
        this.widget = widget;
        this.halfWidth = widget.getWidth() / 2.0;
        this.halfHeight = widget.getHeight() / 2.0;
        this.momentOfInertia = (widget.getWidth() * widget.getWidth()
                + widget.getHeight() * widget.getHeight()) / 12.0;

        this.cx = widget.getX() + halfWidth;
        this.cy = widget.getY() + halfHeight;

        this.vx = (Math.random() - 0.5) * 0.15;
        this.vy = 0.0;
    }

    public double axisXx() { return Math.cos(angle); }
    public double axisXy() { return Math.sin(angle); }
    public double axisYx() { return -Math.sin(angle); }
    public double axisYy() { return Math.cos(angle); }

    public double[] getWorldCorners() {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double[] lx = {-halfWidth, halfWidth, halfWidth, -halfWidth};
        double[] ly = {-halfHeight, -halfHeight, halfHeight, halfHeight};
        double[] result = new double[8];
        for (int i = 0; i < 4; i++) {
            double rx = lx[i] * cos - ly[i] * sin;
            double ry = lx[i] * sin + ly[i] * cos;
            result[i * 2] = cx + rx;
            result[i * 2 + 1] = cy + ry;
        }
        return result;
    }

    public void beginGrab(double mouseX, double mouseY) {
        double dx = mouseX - cx;
        double dy = mouseY - cy;

        double cos = Math.cos(angle);
        double sin = Math.sin(angle);

        this.localGrabX = dx * cos + dy * sin;
        this.localGrabY = -dx * sin + dy * cos;
    }

    public void updateVelocity(double mouseX, double mouseY) {
        double dragTorque = 0.0;

        if (isDragged) {
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);

            double offsetX = localGrabX * cos - localGrabY * sin;
            double offsetY = localGrabX * sin + localGrabY * cos;

            double grabX = cx + offsetX;
            double grabY = cy + offsetY;

            double fx = (mouseX - grabX) * DRAG_SPRING_STRENGTH - vx * DRAG_DAMPING;
            double fy = (mouseY - grabY) * DRAG_SPRING_STRENGTH - vy * DRAG_DAMPING;

            vx += fx;
            vy += fy;

            dragTorque = offsetX * fy - offsetY * fx;
        } else {
            vy += GRAVITY;
            if (vy > MAX_FALL_SPEED) vy = MAX_FALL_SPEED;

            if (onGround) {
                vx *= GROUND_FRICTION;
            } else {
                vx *= AIR_LINEAR_DRAG;
                vy *= AIR_LINEAR_DRAG;
            }
        }

        angularVelocity += dragTorque / momentOfInertia;
        angularVelocity *= onGround ? GROUND_ANGULAR_DAMPING : AIR_ANGULAR_DAMPING;

        if (angularVelocity > MAX_ANGULAR_VELOCITY) angularVelocity = MAX_ANGULAR_VELOCITY;
        else if (angularVelocity < -MAX_ANGULAR_VELOCITY) angularVelocity = -MAX_ANGULAR_VELOCITY;
    }

    public void integratePosition() {
        angle += angularVelocity;
        cx += vx;
        cy += vy;
    }

    public void clampLinearVelocity() {
        double speed = Math.sqrt(vx * vx + vy * vy);
        if (speed > MAX_LINEAR_SPEED) {
            double scale = MAX_LINEAR_SPEED / speed;
            vx *= scale;
            vy *= scale;
        }
    }

    public void resolveWallCollisions(int screenWidth, int screenHeight) {
        double[] corners = getWorldCorners();
        for (int i = 0; i < 4; i++) {
            double px = corners[i * 2];
            double py = corners[i * 2 + 1];

            double rx = px - cx;
            double ry = py - cy;

            if (py > screenHeight) {
                applyWallImpulse(rx, ry, 0, -1, py - screenHeight);
                onGround = true;
            } else if (py < 0) {
                applyWallImpulse(rx, ry, 0, 1, -py);
            }

            if (px > screenWidth) {
                applyWallImpulse(rx, ry, -1, 0, px - screenWidth);
            } else if (px < 0) {
                applyWallImpulse(rx, ry, 1, 0, -px);
            }
        }
    }

    private void applyWallImpulse(double rx, double ry, double nx, double ny, double penetration) {
        double pvx = vx - angularVelocity * ry;
        double pvy = vy + angularVelocity * rx;

        double relVelAlongNormal = pvx * nx + pvy * ny;

        double effectiveRestitution =
                Math.abs(relVelAlongNormal) > RESTING_VELOCITY_THRESHOLD ? RESTITUTION_WALL : 0.0;

        if (relVelAlongNormal < 0) {
            double rCrossN = rx * ny - ry * nx;
            double denom = 1.0 + (rCrossN * rCrossN) / momentOfInertia;

            double j = -(1 + effectiveRestitution) * relVelAlongNormal / denom;

            vx += j * nx;
            vy += j * ny;
            angularVelocity += (rx * (j * ny) - ry * (j * nx)) / momentOfInertia;
        }

        double correction = Math.max(penetration - PENETRATION_SLOP, 0.0) * POSITION_CORRECTION_PERCENT;
        cx += nx * correction;
        cy += ny * correction;
    }

    public void syncToWidget() {
        widget.setX((int) Math.round(cx - halfWidth));
        widget.setY((int) Math.round(cy - halfHeight));
    }

    public boolean isMouseOver(double mouseX, double mouseY) {
        double left = cx - halfWidth, right = cx + halfWidth;
        double top = cy - halfHeight, bottom = cy + halfHeight;
        return mouseX >= left && mouseX <= right && mouseY >= top && mouseY <= bottom;
    }
}