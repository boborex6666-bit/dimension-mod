package sandmaw.client;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import sandmaw.Sandmaw;
import sandmaw.entity.Corpse;
import sandmaw.entity.SandWorm;
import sandmaw.entity.WormShape;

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
        state.sink = 0;
        state.corpse = state.resting = state.harness = false;
        state.wiggle = WormShape.time(entity.level().getGameTime(), partial);
        if (entity instanceof SandWorm worm) {
            state.sink = worm.isBurrowed() ? WormShape.SINK : 0;
            state.resting = worm.isResting();
            state.harness = worm.isHarnessed();
        } else if (entity instanceof Corpse corpse) {
            state.corpse = true;
            state.skin = corpse.kind().name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    @Override public Identifier getTextureLocation(WormState state) {
        return Sandmaw.id("textures/entity/" + state.skin + (state.corpse ? "_dead" : "") + ".png");
    }

    // the body trails far behind the hitbox, so cull generously
    @Override protected AABB getBoundingBoxForCulling(T entity) {
        return super.getBoundingBoxForCulling(entity).inflate(8 * entity.getScale());
    }
}
