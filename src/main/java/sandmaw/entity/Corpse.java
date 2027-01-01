package sandmaw.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import sandmaw.Content;

/** A dead worm. Stays until every piece has been cut from it. */
public class Corpse extends Mob {
    private static final EntityDataAccessor<Integer> KIND =
            SynchedEntityData.defineId(Corpse.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> SHAPE =
            SynchedEntityData.defineId(Corpse.class, EntityDataSerializers.STRING);
    public final Spine spine = new Spine();
    private boolean shaped;
    private int cuts = 10;
    private final WormPart[] parts = new WormPart[WormShape.PARTS];

    public Corpse(EntityType<? extends Corpse> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.SCALE, 1);
    }

    @Override public void tick() {
        super.tick();
        if (!shaped) {
            float[] offsets = decode(entityData.get(SHAPE));
            if (offsets != null) spine.shape(position(), offsets);
            shaped = offsets != null || tickCount > 2;
            if (!shaped) return;
        }
        spine.tick(level(), position(), yBodyRot, getScale(), false, false);
        if (isAlive()) WormPart.keep(this, parts);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(KIND, 0);
        builder.define(SHAPE, "");
    }

    /** Takes over the pose of the worm that just died. */
    void pose(Spine from) {
        StringBuilder out = new StringBuilder();
        for (float f : from.offsets(position())) out.append(Math.round(f * 100)).append(' ');
        entityData.set(SHAPE, out.toString().trim());
    }

    private static float[] decode(String text) {
        String[] bits = text.split(" ");
        if (bits.length != Spine.JOINTS * 2) return null;
        float[] out = new float[bits.length];
        for (int i = 0; i < bits.length; i++) out[i] = Integer.parseInt(bits[i]) / 100f;
        return out;
    }

    public SandWorm.Kind kind() { return SandWorm.Kind.values()[entityData.get(KIND)]; }

    public void setup(SandWorm.Kind kind) {
        entityData.set(KIND, kind.ordinal());
        cuts = kind == SandWorm.Kind.GRANDFATHER ? 30 : 10;
        getAttribute(Attributes.SCALE).setBaseValue(kind.scale);
        refreshDimensions();
    }

    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof Player player) {
            harvest(level, player);
            return false;
        }
        return source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurtServer(level, source, amount);
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level() instanceof ServerLevel level) harvest(level, player);
        return InteractionResult.SUCCESS;
    }

    public void harvest(ServerLevel level, Player player) {
        if (cuts <= 0) return;
        boolean elder = kind() == SandWorm.Kind.GRANDFATHER;
        cuts--;
        ItemStack loot = cuts % 2 == 0 ? new ItemStack(Content.SKIN, elder ? 4 : 2)
                : new ItemStack(elder ? Content.ELDER_TOOTH : Content.TOOTH);
        ItemStack meat = new ItemStack(Content.RAW_MEAT, elder ? 3 : 1);
        // dropped at the harvester's feet, so nothing lands out of reach on top of the body
        for (ItemStack stack : new ItemStack[] {loot, meat})
            level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), stack));
        playSound(SoundEvents.SLIME_BLOCK_BREAK, 1.5f, 0.6f);
        level.sendParticles(ParticleTypes.CRIT, getX(), getY() + getBbHeight(), getZ(), 12, 0.6, 0.2, 0.6, 0.1);
        player.displayClientMessage(Component.literal("Harvested. Cuts left: " + cuts), true);
        if (cuts == 0) {
            level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 60, 1.5, 0.5, 1.5, 0.05);
            discard();
        }
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isPushable() { return false; }

    @Override protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putInt("Kind", entityData.get(KIND));
        out.putInt("Cuts", cuts);
        out.putString("Shape", entityData.get(SHAPE));
    }

    @Override protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        setup(SandWorm.Kind.values()[in.getIntOr("Kind", 0)]);
        cuts = in.getIntOr("Cuts", 10);
        entityData.set(SHAPE, in.getStringOr("Shape", ""));
    }
}
