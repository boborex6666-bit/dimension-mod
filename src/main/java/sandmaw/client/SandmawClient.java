package sandmaw.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler;
import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.world.level.block.Block;
import sandmaw.BurrowPayload;
import sandmaw.Content;
import sandmaw.Sandmaw;
import sandmaw.entity.SandWorm;

public class SandmawClient implements ClientModInitializer {
    private static final ModelLayerLocation WORM = new ModelLayerLocation(Sandmaw.id("worm"), "main");

    public static final KeyMapping BURROW = new KeyMapping("key.sandmaw.burrow", InputConstants.Type.KEYSYM,
            InputConstants.KEY_R, KeyMapping.Category.GAMEPLAY);

    @Override
    public void onInitializeClient() {
        KeyBindingHelper.registerKeyBinding(BURROW);
        ClientTickEvents.END_CLIENT_TICK.register(WormEffects::tick);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (BURROW.consumeClick()) {
                if (mc.player != null && mc.player.getVehicle() instanceof SandWorm) ClientPlayNetworking.send(new BurrowPayload());
            }
        });
        for (Block b : new Block[] {Content.PALM_LEAVES, Content.DRY_SHRUB, Content.DESERT_BLOOM, Content.OASIS_REED,
                Content.SPINE_CACTUS, Content.BONE_SPIKE, Content.NECTAR_CRYSTAL})
            BlockRenderLayerMap.putBlock(b, ChunkSectionLayer.CUTOUT);
        BlockRenderLayerMap.putBlock(Content.SAND_GLASS, ChunkSectionLayer.TRANSLUCENT);
        FluidRenderHandlerRegistry.INSTANCE.register(Content.NECTAR, Content.FLOWING_NECTAR,
                new SimpleFluidRenderHandler(Sandmaw.id("block/nectar_still"), Sandmaw.id("block/nectar_flow")));
        EntityModelLayerRegistry.registerModelLayer(WORM, WormModel::layer);
        EntityRenderers.register(Content.DUNE_WORM, c -> new WormRenderer<>(c, c.bakeLayer(WORM), "dune"));
        EntityRenderers.register(Content.EMBER_WORM, c -> new WormRenderer<>(c, c.bakeLayer(WORM), "ember"));
        EntityRenderers.register(Content.SLATE_WORM, c -> new WormRenderer<>(c, c.bakeLayer(WORM), "slate"));
        EntityRenderers.register(Content.GRANDFATHER, c -> new WormRenderer<>(c, c.bakeLayer(WORM), "grandfather"));
        EntityRenderers.register(Content.CORPSE, c -> new WormRenderer<>(c, c.bakeLayer(WORM), "dune"));
        EntityRenderers.register(Content.PART, NoopRenderer::new);
    }
}
