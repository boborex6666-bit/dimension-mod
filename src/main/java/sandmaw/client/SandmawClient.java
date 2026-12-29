package sandmaw.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler;
import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.world.level.block.Block;
import sandmaw.Content;
import sandmaw.Sandmaw;

public class SandmawClient implements ClientModInitializer {
    private static final ModelLayerLocation WORM = new ModelLayerLocation(Sandmaw.id("worm"), "main");

    @Override
    public void onInitializeClient() {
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
