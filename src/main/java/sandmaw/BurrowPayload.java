package sandmaw;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The rider pressed the Burrow key. */
public record BurrowPayload() implements CustomPacketPayload {
    public static final Type<BurrowPayload> TYPE = new Type<>(Sandmaw.id("burrow"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BurrowPayload> CODEC = StreamCodec.unit(new BurrowPayload());

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
