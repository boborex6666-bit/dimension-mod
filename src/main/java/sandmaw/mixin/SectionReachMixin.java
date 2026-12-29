package sandmaw.mixin;

import net.minecraft.world.level.entity.EntitySectionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Vanilla only looks 2 blocks past a search box for entities, so hits on very wide
 * hitboxes are missed depending on where you stand. Worm segments are up to 15 wide.
 */
@Mixin(EntitySectionStorage.class)
public class SectionReachMixin {
    @ModifyConstant(method = "forEachAccessibleNonEmptySection", constant = @Constant(doubleValue = 2.0))
    private double sandmaw$sideways(double margin) { return 9.0; }

    @ModifyConstant(method = "forEachAccessibleNonEmptySection", constant = @Constant(doubleValue = 4.0))
    private double sandmaw$below(double margin) { return 16.0; }
}
