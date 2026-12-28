package amberreach;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class Gadgets {
    static final class Key extends Item {
        Key(Properties p) { super(p); }
        @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer p) AmberReach.INSTANCE.begin(p);
            return InteractionResult.SUCCESS;
        }
    }

    /** Right click: dash where you look. */
    static final class Blade extends Item {
        Blade(Properties p) { super(p); }
        @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
            Vec3 look = player.getLookAngle();
            player.setDeltaMovement(look.x * 1.6, look.y * 0.8 + 0.35, look.z * 1.6);
            player.hurtMarked = true;
            player.getCooldowns().addCooldown(player.getItemInHand(hand), 50);
            effects(level, player);
            return InteractionResult.SUCCESS;
        }
    }

    /** Right click: launch upward and drift down. */
    static final class Charm extends Item {
        Charm(Properties p) { super(p); }
        @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
            player.setDeltaMovement(player.getDeltaMovement().add(0, 1.5, 0));
            player.hurtMarked = true;
            if (!level.isClientSide()) player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200));
            player.getCooldowns().addCooldown(player.getItemInHand(hand), 200);
            effects(level, player);
            return InteractionResult.SUCCESS;
        }
    }

    private static void effects(Level level, Player player) {
        if (!(level instanceof ServerLevel server)) return;
        server.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1, player.getZ(), 30, .4, .4, .4, .15);
        server.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 2f, 0.7f);
    }
}
