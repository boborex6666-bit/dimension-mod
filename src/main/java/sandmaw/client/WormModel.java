package sandmaw.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;

/**
 * A long segmented body with a reared head and four hooked jaws.
 * y = 24 is the ground, negative z is forward. Texture regions match tools/art.py.
 */
public class WormModel extends EntityModel<WormState> {
    private static final int SEGMENTS = 10;
    private final ModelPart head, harness;
    private final ModelPart[] jaws = new ModelPart[4];
    private final ModelPart[] body = new ModelPart[SEGMENTS];

    public WormModel(ModelPart root) {
        super(root);
        head = root.getChild("head");
        harness = head.getChild("harness");
        for (int i = 0; i < 4; i++) jaws[i] = head.getChild("jaw" + i);
        ModelPart at = root.getChild("seg0");
        for (int i = 0; i < SEGMENTS; i++) {
            body[i] = at;
            if (i < SEGMENTS - 1) at = at.getChild("seg" + (i + 1));
        }
    }

    private static CubeListBuilder box(int u, int v, float x, float y, float z, int w, int h, int d) {
        return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d);
    }

    public static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // head: a thick ringed neck with a dark throat
        PartDefinition head = root.addOrReplaceChild("head", box(0, 0, -20, -20, -16, 40, 40, 20), PartPose.offset(0, 0, -12));
        head.addOrReplaceChild("throat", box(0, 176, -14, -14, -17, 28, 28, 1), PartPose.ZERO);
        head.addOrReplaceChild("harness", box(0, 208, -12, -23, -12, 24, 3, 14), PartPose.ZERO);
        // ring of teeth
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            head.addOrReplaceChild("tooth" + i, box(124, 0, -2, -2, -7, 4, 4, 8),
                    PartPose.offset((float) Math.cos(a) * 14, (float) Math.sin(a) * 14, -17));
        }
        // four hooked jaws: top, right, bottom, left
        float[][] at = {{0, -18}, {18, 0}, {0, 18}, {-18, 0}};
        for (int i = 0; i < 4; i++) {
            boolean flat = i % 2 == 0;
            PartDefinition jaw = head.addOrReplaceChild("jaw" + i,
                    flat ? box(152, 0, -8, -3, -18, 16, 6, 18) : box(152, 28, -3, -8, -18, 6, 16, 18),
                    PartPose.offset(at[i][0], at[i][1], -16));
            jaw.addOrReplaceChild("hook", box(124, 14, -2, -2, -10, 4, 4, 10),
                    PartPose.offset(-at[i][0] / 6, -at[i][1] / 6, -17));
        }
        PartDefinition previous = root;
        for (int i = 0; i < SEGMENTS; i++) {
            int size = 38 - i * 3;
            CubeListBuilder cube = box(0, 64, -size / 2f, -size / 2f, 0, size, size, 16);
            previous = previous.addOrReplaceChild("seg" + i, cube, PartPose.offset(0, 0, i == 0 ? -8 : 15));
            previous.addOrReplaceChild("ridge", box(112, 64, -4, -size / 2f - 3, 3, 8, 3, 9), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override public void setupAnim(WormState s) {
        super.setupAnim(s);
        float t = s.corpse ? 0 : s.ageInTicks * 0.06f + s.walkAnimationPos * 0.25f;
        harness.visible = s.harness;
        // the body lies on the ground and the head rears up slightly
        float headY = s.corpse || s.exhausted ? 4 : -8 + (float) Math.sin(t) * 2;
        head.y = headY + s.sink;
        head.xRot = s.corpse ? 0 : s.xRot * (float) Math.PI / 720;
        body[0].y = (headY + 4) / 2 + 2 + s.sink;
        for (int i = 0; i < SEGMENTS; i++) {
            body[i].yRot = s.corpse ? 0.08f : (float) Math.sin(t - i * 0.9f) * 0.17f;
            if (i > 0) body[i].y = i < 4 ? 1.8f : 1.3f;
        }
        float open = s.corpse ? 0.7f : 0.32f + (float) Math.sin(t * 1.7f) * 0.2f;
        jaws[0].xRot = -open;
        jaws[1].yRot = -open;
        jaws[2].xRot = open;
        jaws[3].yRot = open;
    }
}
