package amberreach.mixin;

import amberreach.AmberReach;
import amberreach.Shape;
import java.util.concurrent.CompletableFuture;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds the shapes during world generation, only for this mod's own generator instance. */
@Mixin(FlatLevelSource.class)
public class FlatLevelSourceMixin {
    @Inject(method = "fillFromNoise", at = @At("RETURN"))
    private void amberreach$shape(Blender blender, RandomState random, StructureManager structures,
                                  ChunkAccess chunk, CallbackInfoReturnable<CompletableFuture<ChunkAccess>> cir) {
        if ((Object) this == AmberReach.generator) Shape.fill(chunk);
    }
}
