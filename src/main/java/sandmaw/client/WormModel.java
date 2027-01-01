package sandmaw.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import sandmaw.entity.WormShape;

/**
 * A long armoured body with a ringed maw and four hooked jaws.
 * y = 24 is the ground, negative z is forward. Texture regions match tools/art.py.
 */
public class WormModel extends EntityModel<WormState> {
    private static final int SEGMENTS = WormShape.SEGMENTS;
    private static final float EIGHTH = (float) (Math.PI / 4);
    private final ModelPart head, harness;
    private final ModelPart[] jaws = new ModelPart[4];
    private final ModelPart[] body = new ModelPart[SEGMENTS];
    private final ModelPart[] spines = new ModelPart[SEGMENTS];

    public WormModel(ModelPart root) {
        super(root);
        head = root.getChild("head");
        harness = head.getChild("harness");
        for (int i = 0; i < 4; i++) jaws[i] = head.getChild("jaw" + i);
        for (int i = 0; i < SEGMENTS; i++) {
            body[i] = root.getChild("seg" + i);
            spines[i] = body[i].getChild("spines");
        }
    }

    private static CubeListBuilder box(int u, int v, float x, float y, float z, int w, int h, int d, float grow) {
        return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d, new CubeDeformation(grow));
    }

    private static PartPose turned() { return PartPose.rotation(0, 0, EIGHTH); }

    public static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", box(0, 0, -20, -20, -14, 40, 40, 20, -1), PartPose.offset(0, 0, -12));
        head.addOrReplaceChild("round", box(0, 0, -20, -20, -14, 40, 40, 20, -4), turned());
        // the lip: its front face carries the painted maw
        head.addOrReplaceChild("lip", box(124, 0, -22, -22, -17, 44, 44, 5, -1), PartPose.ZERO);
        head.addOrReplaceChild("harness", box(0, 350, -12, -24, -10, 24, 4, 14, 0), PartPose.ZERO);
        for (int i = 0; i < 16; i++) {
            float a = (float) (i * Math.PI / 8), c = (float) Math.cos(a), s = (float) Math.sin(a);
            head.addOrReplaceChild("tooth" + i, box(286, 0, -2, -2, -8, 4, 4, 8, i % 2 == 0 ? 0 : -0.5f),
                    PartPose.offsetAndRotation(c * 16, s * 16, -15, -s * 0.45f, c * 0.45f, 0));
        }
        for (int i = 0; i < 8; i++) {
            float a = (float) (i * Math.PI / 4 + 0.2), c = (float) Math.cos(a), s = (float) Math.sin(a);
            head.addOrReplaceChild("fang" + i, box(286, 14, -1.5f, -1.5f, -6, 3, 3, 6, 0),
                    PartPose.offsetAndRotation(c * 9, s * 9, -15, -s * 0.3f, c * 0.3f, 0));
        }
        float[][] at = {{0, -20}, {20, 0}, {0, 20}, {-20, 0}};
        for (int i = 0; i < 4; i++) {
            boolean flat = i % 2 == 0;
            PartDefinition jaw = head.addOrReplaceChild("jaw" + i,
                    flat ? box(i == 0 ? 344 : 200, i == 0 ? 0 : 350, -8, -3, -18, 16, 6, 18, 0)
                         : box(i == 1 ? 416 : 280, i == 1 ? 0 : 350, -3, -8, -18, 6, 16, 18, 0),
                    PartPose.offset(at[i][0], at[i][1], -13));
            float inX = -Math.signum(at[i][0]), inY = -Math.signum(at[i][1]);
            jaw.addOrReplaceChild("hook", box(312, 0, -2, -2, -10, 4, 4, 10, 0),
                    PartPose.offsetAndRotation(inX * 1.5f, inY * 1.5f, -17, -inY * 0.55f, inX * 0.55f, 0));
        }
        for (int i = 0; i < SEGMENTS; i++) {
            int size = WormShape.size(i), u = (i % 4) * 112, v = 64 + (i / 4) * 56;
            float half = size / 2f, slim = -size * 0.035f;
            PartDefinition previous = root.addOrReplaceChild("seg" + i, box(u, v, -half, -half, 0, size, size, 16, slim),
                    PartPose.offset(0, 0, -8 + 15 * i));
            previous.addOrReplaceChild("round", box(u, v, -half, -half, 0, size, size, 16, -size * 0.095f), turned());
            // soft hide inside the joint, so a sharp bend never opens a gap
            previous.addOrReplaceChild("gusset", box(u, v, -half, -half, -8, size, size, 16, -size * 0.11f), PartPose.ZERO);
            // a raised ring where each segment overlaps the next
            int ru = (i % 5) * 96, rv = 240 + (i / 5) * 52;
            PartDefinition ring = previous.addOrReplaceChild("ring",
                    box(ru, rv, -half - 1, -half - 1, 1, size + 2, size + 2, 4, slim), PartPose.ZERO);
            ring.addOrReplaceChild("round", box(ru, rv, -half - 1, -half - 1, 1, size + 2, size + 2, 4, -size * 0.095f), turned());
            previous.addOrReplaceChild("plate", box(100, 350, -4, -half - 2, 4, 8, 4, 9, -0.2f), PartPose.ZERO);
            PartDefinition spines = previous.addOrReplaceChild("spines", CubeListBuilder.create(), PartPose.ZERO);
            for (int side = -1; side <= 1; side += 2)
                spines.addOrReplaceChild("spine" + (side + 1), box(150, 350, -2, -10, -2, 4, 10, 4, -i * 0.12f),
                        PartPose.offsetAndRotation(side * size * 0.28f, -half + 2, 8, -0.55f, 0, side * 0.45f));
        }
        return LayerDefinition.create(mesh, 512, 512);
    }

    @Override public void setupAnim(WormState s) {
        super.setupAnim(s);
        harness.visible = s.harness;
        for (ModelPart spine : spines) spine.visible = s.skin.equals("grandfather");
        float headY = s.corpse || s.resting ? 4 : 2;
        head.y = headY + s.sink;
        head.xRot = s.corpse || s.resting ? 0 : s.pitch;
        if (s.trail) for (int i = 0; i < SEGMENTS; i++) {
            float[] j = s.joints;
            ModelPart part = body[i];
            part.x = j[i * 3];
            part.y = j[i * 3 + 1];
            part.z = j[i * 3 + 2];
            // point the segment at the next joint
            float dx = j[i * 3 + 3] - part.x, dy = j[i * 3 + 4] - part.y, dz = j[i * 3 + 5] - part.z;
            float length = Math.max(0.001f, (float) Math.sqrt(dx * dx + dy * dy + dz * dz));
            part.yRot = (float) Math.atan2(dx, dz);
            part.xRot = (float) Math.asin(-dy / length);
        }
        float open = s.corpse ? 0.75f : s.resting ? 0.6f : 0.28f + (float) Math.sin(s.ageInTicks * 0.12f) * 0.18f;
        jaws[0].xRot = -open;
        jaws[1].yRot = -open;
        jaws[2].xRot = open;
        jaws[3].yRot = open;
    }
}
