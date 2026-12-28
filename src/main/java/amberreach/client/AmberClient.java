package amberreach.client;

import amberreach.Content;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.resources.Identifier;

public class AmberClient implements ClientModInitializer {
    static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(Identifier.fromNamespaceAndPath("amberreach", name), "main");
    }

    @Override
    public void onInitializeClient() {
        BlockRenderLayerMap.putBlock(Content.GLASS, ChunkSectionLayer.TRANSLUCENT);
        BlockRenderLayerMap.putBlock(Content.SHARDS, ChunkSectionLayer.CUTOUT);
        EntityModelLayerRegistry.registerModelLayer(layer("shardling"), Models::shardling);
        EntityModelLayerRegistry.registerModelLayer(layer("keeper"), Models::keeper);
        EntityModelLayerRegistry.registerModelLayer(layer("strider"), Models::strider);
        EntityRenderers.register(Content.SHARDLING, c -> new Models.Renderer<>(c,
                new Models.ShardlingModel(c.bakeLayer(layer("shardling"))), "shardling", 0.4f));
        EntityRenderers.register(Content.KEEPER, c -> new Models.Renderer<>(c,
                new Models.KeeperModel(c.bakeLayer(layer("keeper"))), "keeper", 0.9f));
        EntityRenderers.register(Content.STRIDER, c -> new Models.Renderer<>(c,
                new Models.StriderModel(c.bakeLayer(layer("strider"))), "strider", 0.7f));
    }
}
