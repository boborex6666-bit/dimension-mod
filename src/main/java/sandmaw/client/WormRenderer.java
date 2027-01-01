package sandmaw.client;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import sandmaw.Sandmaw;
import sandmaw.entity.Corpse;
import sandmaw.entity.SandWorm;
import sandmaw.entity.Spine;

public class WormRenderer<T extends Mob> extends MobRenderer<T, WormState, WormModel> {
    private final String skin;

    WormRenderer(EntityRendererProvider.Context context, ModelPart root, String skin) {
        super(context, new WormModel(root), 1.4f);
        this.skin = skin;
    }

    @Override public WormState createRenderState() { return new WormState(); }

    @Override public void extractRenderState(T entity, WormState state, float partial) {
        super.extractRenderState(entity, state, partial);
        state.skin = skin;
        state.sink = state.pitch = 0;
        state.corpse = state.resting = state.harness = state.trail = false;
        Spine spine = null;
        if (entity instanceof SandWorm worm) {
            spine = worm.spine;
            state.resting = worm.isResting();
            state.harness = worm.isHarnessed();
        } else if (entity instanceof Corpse corpse) {
            spine = corpse.spine;
            state.corpse = true;
            state.skin = corpse.kind().name().toLowerCase(java.util.Locale.ROOT);
        }
        if (spine == null || !spine.ready()) return;
        state.trail = true;
        // world positions to model pixels: undo the body's turn and scale
        float scale = entity.getScale();
        double yaw = Math.toRadians(state.bodyRot), cos = Math.cos(yaw), sin = Math.sin(yaw);
        Vec3 origin = entity.getPosition(partial);
        for (int i = 0; i < Spine.JOINTS; i++) {
            Vec3 d = spine.at(i, partial).subtract(origin).scale(16 / scale);
            state.joints[i * 3] = (float) (d.x * cos + d.z * sin);
            state.joints[i * 3 + 1] = (float) (24 - d.y);
            state.joints[i * 3 + 2] = (float) (d.x * sin - d.z * cos);
        }
        state.sink = (float) (spine.depth(0) * 16 / scale);
        // the head looks where the neck is going: up out of a leap, down into a dive
        Vec3 neck = spine.at(0, partial).subtract(spine.at(2, partial));
        double rise = Math.atan2(neck.y, Math.hypot(neck.x, neck.z));
        state.pitch = (float) -Mth.clamp(rise * 0.8, -0.7, 0.7);
    }

    @Override public Identifier getTextureLocation(WormState state) {
        return Sandmaw.id("textures/entity/" + state.skin + (state.corpse ? "_dead" : "") + ".png");
    }

    // the body trails far behind the hitbox, so cull generously
    @Override protected AABB getBoundingBoxForCulling(T entity) {
        return super.getBoundingBoxForCulling(entity).inflate(13 * entity.getScale());
    }
}
