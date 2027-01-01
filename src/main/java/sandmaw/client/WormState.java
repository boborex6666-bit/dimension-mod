package sandmaw.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class WormState extends LivingEntityRenderState {
    float sink, pitch;
    /** Each body joint in model pixels: x, y, z. */
    final float[] joints = new float[sandmaw.entity.Spine.JOINTS * 3];
    boolean corpse, resting, harness, trail;
    String skin = "dune";
}
