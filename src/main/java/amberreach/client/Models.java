package amberreach.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;

/** Box layouts here must match the skin layouts in tools/art.py. */
final class Models {
    static final class Renderer<T extends Mob, M extends EntityModel<LivingEntityRenderState>>
            extends MobRenderer<T, LivingEntityRenderState, M> {
        private final Identifier texture;
        Renderer(EntityRendererProvider.Context c, M model, String name, float shadow) {
            super(c, model, shadow);
            texture = Identifier.fromNamespaceAndPath("amberreach", "textures/entity/" + name + ".png");
        }
        @Override public LivingEntityRenderState createRenderState() { return new LivingEntityRenderState(); }
        @Override public Identifier getTextureLocation(LivingEntityRenderState s) { return texture; }
    }

    private static CubeListBuilder box(int u, int v, float x, float y, float z, int w, int h, int d) {
        return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d);
    }

    // y = 24 is the ground; smaller y is higher up
    static LayerDefinition shardling() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("core", box(0, 0, -4, -4, -4, 8, 8, 8), PartPose.offset(0, 15, 0));
        PartDefinition orbit = root.addOrReplaceChild("orbit", CubeListBuilder.create(), PartPose.offset(0, 15, 0));
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2;
            orbit.addOrReplaceChild("shard" + i, box(32, 0, -1, -3, -1, 2, 6, 2),
                    PartPose.offset((float) Math.cos(a) * 8, 0, (float) Math.sin(a) * 8));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    static final class ShardlingModel extends EntityModel<LivingEntityRenderState> {
        private final ModelPart core, orbit;
        ShardlingModel(ModelPart root) { super(root); core = root.getChild("core"); orbit = root.getChild("orbit"); }
        @Override public void setupAnim(LivingEntityRenderState s) {
            super.setupAnim(s);
            orbit.yRot = s.ageInTicks * 0.15f;
            float bob = (float) Math.sin(s.ageInTicks * 0.12f) * 1.5f;
            core.y += bob;
            orbit.y -= bob;
            core.yRot = s.yRot * (float) Math.PI / 180;
        }
    }

    static LayerDefinition keeper() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("torso", box(0, 0, -7, -7, -4, 14, 14, 8), PartPose.offset(0, 1, 0));
        root.addOrReplaceChild("head", box(0, 22, -4, -8, -4, 8, 8, 8), PartPose.offset(0, -7, 0));
        root.addOrReplaceChild("right_arm", box(44, 0, -5, -2, -2.5f, 5, 18, 5), PartPose.offset(-8, -3, 0));
        root.addOrReplaceChild("left_arm", box(44, 0, 0, -2, -2.5f, 5, 18, 5), PartPose.offset(8, -3, 0));
        PartDefinition halo = root.addOrReplaceChild("halo", CubeListBuilder.create(), PartPose.offset(0, -7, 6));
        for (int i = 0; i < 8; i++) {
            float a = (float) (i * Math.PI / 4);
            halo.addOrReplaceChild("bar" + i, box(0, 40, -9, -18, -1, 18, 2, 2), PartPose.rotation(0, 0, a));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    static final class KeeperModel extends EntityModel<LivingEntityRenderState> {
        private final ModelPart head, right, left, halo;
        KeeperModel(ModelPart root) {
            super(root);
            head = root.getChild("head"); right = root.getChild("right_arm");
            left = root.getChild("left_arm"); halo = root.getChild("halo");
        }
        @Override public void setupAnim(LivingEntityRenderState s) {
            super.setupAnim(s);
            head.yRot = s.yRot * (float) Math.PI / 180;
            head.xRot = s.xRot * (float) Math.PI / 180;
            right.xRot = (float) Math.cos(s.walkAnimationPos * 0.6f) * s.walkAnimationSpeed;
            left.xRot = -right.xRot;
            right.zRot = 0.12f; left.zRot = -0.12f;
            halo.zRot = s.ageInTicks * 0.04f;
        }
    }

    static LayerDefinition strider() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", box(0, 0, -5, -4, -8, 10, 8, 16), PartPose.offset(0, 6, 0));
        PartDefinition neck = root.addOrReplaceChild("neck", box(0, 24, -2, -12, -2, 4, 12, 4), PartPose.offset(0, 4, -7));
        neck.addOrReplaceChild("head", box(16, 24, -3, -3, -5, 6, 5, 7), PartPose.offset(0, -12, 0));
        for (int i = 0; i < 4; i++)
            root.addOrReplaceChild("leg" + i, box(42, 24, -1.5f, 0, -1.5f, 3, 14, 3),
                    PartPose.offset(i % 2 == 0 ? -3.5f : 3.5f, 10, i < 2 ? -6 : 6));
        return LayerDefinition.create(mesh, 64, 64);
    }

    static final class StriderModel extends EntityModel<LivingEntityRenderState> {
        private final ModelPart neck;
        private final ModelPart[] legs = new ModelPart[4];
        StriderModel(ModelPart root) {
            super(root);
            neck = root.getChild("neck");
            for (int i = 0; i < 4; i++) legs[i] = root.getChild("leg" + i);
        }
        @Override public void setupAnim(LivingEntityRenderState s) {
            super.setupAnim(s);
            neck.xRot = 0.25f + (float) Math.sin(s.ageInTicks * 0.05f) * 0.08f;
            neck.yRot = s.yRot * (float) Math.PI / 360;
            float swing = (float) Math.cos(s.walkAnimationPos * 0.7f) * s.walkAnimationSpeed;
            legs[0].xRot = legs[3].xRot = swing;
            legs[1].xRot = legs[2].xRot = -swing;
        }
    }
}
