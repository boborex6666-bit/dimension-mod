package sandmaw.mixin;

import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import sandmaw.client.WormEffects;

/** Trembles the view while something huge is moving close by. */
@Mixin(Camera.class)
public abstract class CameraShakeMixin {
    @Shadow private float xRot;
    @Shadow private float yRot;

    @Shadow protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "setup", at = @At("TAIL"))
    private void sandmaw$shake(CallbackInfo ci) {
        float shake = WormEffects.shake();
        if (shake <= 0) return;
        double now = System.nanoTime() / 1.0e9;
        setRotation(yRot + shake * (float) (Math.sin(now * 53) + Math.sin(now * 31)) * 0.5f,
                xRot + shake * (float) (Math.sin(now * 47) + Math.sin(now * 71)) * 0.5f);
    }
}
