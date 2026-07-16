package fr.meulti.buttonphysics.client.engine;

public final class PhysicsEngineHolder {

    private static final PhysicsEngine ENGINE = new PhysicsEngine();

    private PhysicsEngineHolder() {}

    public static PhysicsEngine getEngine() {
        return ENGINE;
    }
}