package sandmaw.entity;

/** The worm's body layout in model pixels, shared by the model and the hitboxes. */
public final class WormShape {
    public static final int SEGMENTS = 10, PARTS = SEGMENTS + 2;
    public static final float SINK = 30;

    public static int size(int segment) { return 38 - segment * 3; }

    /** Turn of one segment relative to the one before it. */
    public static float bend(float time, int segment) { return (float) Math.sin(time - segment * 0.7f) * 0.09f; }

    public static float time(long gameTime, float partial) { return ((gameTime % 100000) + partial) * 0.07f; }
}
