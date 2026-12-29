package sandmaw.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import sandmaw.Content;

/** One invisible hitbox along a worm. Anything done to it is done to the worm. */
public class WormPart extends Entity {
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(WormPart.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> INDEX = SynchedEntityData.defineId(WormPart.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> WIDTH = SynchedEntityData.defineId(WormPart.class, EntityDataSerializers.FLOAT);

    public WormPart(EntityType<? extends WormPart> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER, -1);
        builder.define(INDEX, 0);
        builder.define(WIDTH, 1f);
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (WIDTH.equals(accessor)) refreshDimensions();
    }

    @Override public EntityDimensions getDimensions(Pose pose) {
        float w = entityData.get(WIDTH);
        return EntityDimensions.fixed(w, w);
    }

    public int index() { return entityData.get(INDEX); }
    public Entity owner() { return level().getEntity(entityData.get(OWNER)); }

    /** Creates any missing parts for a worm or a body. Server side, once a tick. */
    static void keep(Mob owner, WormPart[] parts) {
        if (!(owner.level() instanceof ServerLevel level)) return;
        for (int i = 0; i < parts.length; i++) {
            if (parts[i] != null && !parts[i].isRemoved()) continue;
            WormPart part = new WormPart(Content.PART, level);
            part.entityData.set(OWNER, owner.getId());
            part.entityData.set(INDEX, i);
            part.follow(owner);
            level.addFreshEntity(part);
            parts[i] = part;
        }
    }

    /** Sits where the matching piece of the model is drawn (see WormModel). */
    void follow(Entity owner) {
        boolean dead = owner instanceof Corpse;
        boolean resting = dead || owner instanceof SandWorm w && w.isResting();
        float scale = owner instanceof Mob m ? m.getScale() : 1;
        double px = scale / 16.0;
        double yaw = Math.toRadians(owner instanceof Mob m ? m.yBodyRot : owner.getYRot());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        float headY = resting ? 4 : 2;
        int i = index();
        double x, y, z, width;
        if (i < 2) {
            width = (i == 0 ? 40 : 30) * px;
            double ahead = (i == 0 ? 20 : 42) * px;
            x = owner.getX() + fx * ahead;
            z = owner.getZ() + fz * ahead;
            y = owner.getY() + (24 - headY) * px - width / 2;
        } else {
            float time = WormShape.time(level().getGameTime(), 0);
            double pivotX = owner.getX() + fx * 8 * px, pivotZ = owner.getZ() + fz * 8 * px, heading = yaw;
            x = pivotX;
            z = pivotZ;
            for (int s = 0; s <= i - 2; s++) {
                heading += dead ? 0.08 : WormShape.bend(time, s);
                x = pivotX + Math.sin(heading) * 8 * px;
                z = pivotZ - Math.cos(heading) * 8 * px;
                pivotX += Math.sin(heading) * 15 * px;
                pivotZ -= Math.cos(heading) * 15 * px;
            }
            width = WormShape.size(i - 2) * px;
            y = owner.getY() + px;
        }
        entityData.set(WIDTH, (float) width);
        setPos(x, y, z);
    }

    @Override public void tick() {
        super.tick();
        Entity owner = owner();
        if (owner == null || owner.isRemoved()) {
            if (!level().isClientSide()) discard();
        } else {
            follow(owner);
        }
    }

    @Override public boolean isPickable() {
        Entity owner = owner();
        // not while ridden, so the rider's own worm never gets in the way
        return owner != null && !owner.isVehicle() && !(owner instanceof SandWorm w && w.isBurrowed());
    }

    @Override public boolean skipAttackInteraction(Entity attacker) {
        Entity owner = owner();
        if (level().isClientSide() || owner == null || !(attacker instanceof Player player)) return false;
        if (player.getVehicle() != owner) player.attack(owner);   // the full attack, on the worm itself
        return true;
    }

    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        Entity owner = owner();
        return owner != null && source.getEntity() != null && owner.hurtServer(level, source, amount);
    }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        Entity owner = owner();
        return owner == null || player.getVehicle() == owner ? InteractionResult.PASS : owner.interact(player, hand);
    }

    @Override protected void readAdditionalSaveData(ValueInput in) {}
    @Override protected void addAdditionalSaveData(ValueOutput out) {}
}
