package sandmaw.entity;

/** The worm's body layout in model pixels, shared by the model and the hitboxes. */
public final class WormShape {
    public static final int SEGMENTS = 10, PARTS = SEGMENTS + 2;
    public static final float SINK = 40;

    public static int size(int segment) { return 38 - segment * 3; }

}
