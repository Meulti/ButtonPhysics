package fr.meulti.buttonphysics.client.engine;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class PhysicsEngine {
    private final List<PhysicsBody> bodies = new ArrayList<>();

    private static final int COLLISION_ITERATIONS = 16;

    private static final double FIXED_TIMESTEP_SECONDS = 1.0 / 60.0;
    private static final int MAX_STEPS_PER_FRAME = 5;

    private long lastUpdateNanos = 0L;
    private double accumulatorSeconds = 0.0;

    public enum ReleaseResult {
        NOT_TRACKED,
        WAS_CLICK,
        WAS_DRAG
    }

    public void reset() {
        bodies.clear();
        lastUpdateNanos = 0L;
        accumulatorSeconds = 0.0;
    }

    public void registerWidget(AbstractWidget widget) {
        bodies.add(new PhysicsBody(widget));
    }

    public void update(int screenWidth, int screenHeight, double mouseX, double mouseY) {
        long now = System.nanoTime();
        if (lastUpdateNanos == 0L) {
            lastUpdateNanos = now;
        }

        double elapsedSeconds = (now - lastUpdateNanos) / 1_000_000_000.0;
        lastUpdateNanos = now;

        elapsedSeconds = Math.min(elapsedSeconds, FIXED_TIMESTEP_SECONDS * MAX_STEPS_PER_FRAME);
        accumulatorSeconds += elapsedSeconds;

        int steps = 0;
        while (accumulatorSeconds >= FIXED_TIMESTEP_SECONDS && steps < MAX_STEPS_PER_FRAME) {
            step(screenWidth, screenHeight, mouseX, mouseY);
            accumulatorSeconds -= FIXED_TIMESTEP_SECONDS;
            steps++;
        }
    }

    private void step(int screenWidth, int screenHeight, double mouseX, double mouseY) {
        for (PhysicsBody body : bodies) {
            if (body.isPressed && !body.isDragged) {
                double dx = mouseX - body.pressStartX;
                double dy = mouseY - body.pressStartY;
                if (dx * dx + dy * dy > PhysicsBody.DRAG_START_THRESHOLD * PhysicsBody.DRAG_START_THRESHOLD) {
                    body.isDragged = true;
                }
            }
        }

        if (!isLeftMouseButtonDown()) {
            for (PhysicsBody body : bodies) {
                body.isPressed = false;
                body.isDragged = false;
            }
        }

        for (PhysicsBody body : bodies) {
            body.updateVelocity(mouseX, mouseY);
        }

        for (PhysicsBody body : bodies) {
            body.integratePosition();
        }

        for (PhysicsBody body : bodies) {
            body.onGround = false;
        }

        for (int iteration = 0; iteration < COLLISION_ITERATIONS; iteration++) {
            for (PhysicsBody body : bodies) {
                body.resolveWallCollisions(screenWidth, screenHeight);
            }

            if (iteration % 2 == 0) {
                for (int i = 0; i < bodies.size(); i++) {
                    for (int j = i + 1; j < bodies.size(); j++) {
                        resolveBodyCollision(bodies.get(i), bodies.get(j));
                    }
                }
            } else {
                for (int i = bodies.size() - 1; i >= 0; i--) {
                    for (int j = i - 1; j >= 0; j--) {
                        resolveBodyCollision(bodies.get(i), bodies.get(j));
                    }
                }
            }

            for (PhysicsBody body : bodies) {
                body.clampLinearVelocity();
            }
        }

        for (PhysicsBody body : bodies) {
            if (body.onGround && !body.isDragged) {
                if (Math.abs(body.vx) < PhysicsBody.SLEEP_LINEAR_THRESHOLD) body.vx = 0;
                if (Math.abs(body.vy) < PhysicsBody.SLEEP_LINEAR_THRESHOLD) body.vy = 0;
                if (Math.abs(body.angularVelocity) < PhysicsBody.SLEEP_ANGULAR_THRESHOLD) body.angularVelocity = 0;
            }
        }

        for (PhysicsBody body : bodies) {
            body.syncToWidget();
        }
    }

    public boolean onMouseClick(AbstractWidget widget, double mouseX, double mouseY, int button) {
        if (button != 0) {
            return false;
        }
        PhysicsBody body = findBody(widget);
        if (body != null && body.isMouseOver(mouseX, mouseY)) {
            body.isPressed = true;
            body.pressStartX = mouseX;
            body.pressStartY = mouseY;
            body.beginGrab(mouseX, mouseY);
            return true;
        }
        return false;
    }

    public ReleaseResult onMouseRelease(AbstractWidget widget, double mouseX, double mouseY, int button) {
        if (button != 0) {
            return ReleaseResult.NOT_TRACKED;
        }
        PhysicsBody body = findBody(widget);
        if (body == null || (!body.isPressed && !body.isDragged)) {
            return ReleaseResult.NOT_TRACKED;
        }

        boolean wasDragged = body.isDragged;
        body.isPressed = false;
        body.isDragged = false;

        return wasDragged ? ReleaseResult.WAS_DRAG : ReleaseResult.WAS_CLICK;
    }

    public double getAngle(AbstractWidget widget) {
        PhysicsBody body = findBody(widget);
        return body != null ? body.angle : 0.0;
    }

    private PhysicsBody findBody(AbstractWidget widget) {
        for (PhysicsBody body : bodies) {
            if (body.widget == widget) {
                return body;
            }
        }
        return null;
    }

    private boolean isLeftMouseButtonDown() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getWindow() == null) {
            return false;
        }
        return GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
    }

    private void resolveBodyCollision(PhysicsBody a, PhysicsBody b) {
        double[] axes = {
                a.axisXx(), a.axisXy(),
                a.axisYx(), a.axisYy(),
                b.axisXx(), b.axisXy(),
                b.axisYx(), b.axisYy()
        };

        double dx = b.cx - a.cx;
        double dy = b.cy - a.cy;

        double minOverlap = Double.MAX_VALUE;
        double normalX = 0, normalY = 0;

        for (int i = 0; i < 4; i++) {
            double axisX = axes[i * 2];
            double axisY = axes[i * 2 + 1];

            double radiusA = a.halfWidth * Math.abs(a.axisXx() * axisX + a.axisXy() * axisY)
                    + a.halfHeight * Math.abs(a.axisYx() * axisX + a.axisYy() * axisY);
            double radiusB = b.halfWidth * Math.abs(b.axisXx() * axisX + b.axisXy() * axisY)
                    + b.halfHeight * Math.abs(b.axisYx() * axisX + b.axisYy() * axisY);

            double centerDist = Math.abs(dx * axisX + dy * axisY);

            double overlap = radiusA + radiusB - centerDist;
            if (overlap <= 0) {
                return;
            }

            if (overlap < minOverlap) {
                minOverlap = overlap;
                normalX = axisX;
                normalY = axisY;
                if (dx * normalX + dy * normalY < 0) {
                    normalX = -normalX;
                    normalY = -normalY;
                }
            }
        }

        double[] cornersB = b.getWorldCorners();
        double bestDot = Double.MAX_VALUE;
        double contactX = b.cx, contactY = b.cy;
        for (int i = 0; i < 4; i++) {
            double vx2 = cornersB[i * 2] - a.cx;
            double vy2 = cornersB[i * 2 + 1] - a.cy;
            double dot = vx2 * normalX + vy2 * normalY;
            if (dot < bestDot) {
                bestDot = dot;
                contactX = cornersB[i * 2];
                contactY = cornersB[i * 2 + 1];
            }
        }

        applyBodyImpulse(a, b, normalX, normalY, minOverlap, contactX, contactY);
    }

    private void applyBodyImpulse(PhysicsBody a, PhysicsBody b, double nx, double ny,
                                  double penetration, double contactX, double contactY) {
        if (a.isDragged && b.isDragged) {
            return;
        }

        double raX = contactX - a.cx;
        double raY = contactY - a.cy;
        double rbX = contactX - b.cx;
        double rbY = contactY - b.cy;

        double pvAx = a.vx - a.angularVelocity * raY;
        double pvAy = a.vy + a.angularVelocity * raX;
        double pvBx = b.vx - b.angularVelocity * rbY;
        double pvBy = b.vy + b.angularVelocity * rbX;

        double relVx = pvBx - pvAx;
        double relVy = pvBy - pvAy;

        double relVelAlongNormal = relVx * nx + relVy * ny;

        double invMassA = a.isDragged ? 0.0 : 1.0;
        double invMassB = b.isDragged ? 0.0 : 1.0;

        double effectiveRestitution =
                Math.abs(relVelAlongNormal) > PhysicsBody.RESTING_VELOCITY_THRESHOLD
                        ? PhysicsBody.RESTITUTION_BODY : 0.0;

        if (relVelAlongNormal < 0) {
            double raCrossN = raX * ny - raY * nx;
            double rbCrossN = rbX * ny - rbY * nx;

            double denom = invMassA + invMassB
                    + (invMassA > 0 ? (raCrossN * raCrossN) / a.momentOfInertia : 0)
                    + (invMassB > 0 ? (rbCrossN * rbCrossN) / b.momentOfInertia : 0);

            double j = -(1 + effectiveRestitution) * relVelAlongNormal / denom;

            double jx = j * nx;
            double jy = j * ny;

            if (invMassA > 0) {
                a.vx -= jx * invMassA;
                a.vy -= jy * invMassA;
                a.angularVelocity -= (raX * jy - raY * jx) / a.momentOfInertia;
            }
            if (invMassB > 0) {
                b.vx += jx * invMassB;
                b.vy += jy * invMassB;
                b.angularVelocity += (rbX * jy - rbY * jx) / b.momentOfInertia;
            }
        }

        if (Math.abs(ny) > 0.5) {
            if (ny > 0) {
                a.onGround = true;
            } else {
                b.onGround = true;
            }
        }

        double correction = Math.max(penetration - PhysicsBody.PENETRATION_SLOP, 0.0)
                * PhysicsBody.POSITION_CORRECTION_PERCENT;

        if (a.isDragged) {
            b.cx += nx * correction;
            b.cy += ny * correction;
        } else if (b.isDragged) {
            a.cx -= nx * correction;
            a.cy -= ny * correction;
        } else {
            a.cx -= nx * correction * 0.5;
            a.cy -= ny * correction * 0.5;
            b.cx += nx * correction * 0.5;
            b.cy += ny * correction * 0.5;
        }
    }
}