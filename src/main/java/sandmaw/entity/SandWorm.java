package sandmaw.entity;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import sandmaw.Content;
import sandmaw.Goals;
import sandmaw.Sandmaw;
import sandmaw.WormBook;

public class SandWorm extends PathfinderMob {
    public enum Kind {
        DUNE(180, 11, 0.34, 6, 2.5),
        EMBER(160, 14, 0.42, 4, 2.2),
        SLATE(260, 12, 0.28, 10, 3.0),
        GRANDFATHER(600, 20, 0.40, 10, 6.0);

        final double health, damage, speed, armor, scale;
        Kind(double health, double damage, double speed, double armor, double scale) {
            this.health = health; this.damage = damage; this.speed = speed; this.armor = armor; this.scale = scale;
        }

        double toughness() { return name().equals("GRANDFATHER") ? 4 : 2; }
    }

    private static final int BABY = 1, BURROWED = 2, TAMED = 4, HARNESS = 8, EXHAUSTED = 16, WINDED = 32;
    public static final int MEALS_TO_GROW = 5;
    private static final EntityDataAccessor<Integer> FLAGS =
            SynchedEntityData.defineId(SandWorm.class, EntityDataSerializers.INT);

    public final Kind kind;
    private final ServerBossEvent bar;
    private String bookId = "";
    private String owner = "";
    private boolean sitting;
    private int exhaustedFor, burrowFor, burrowRest, leapRest, loveFor, breedRest, age, ability = 100, phase;
    private boolean leaping, sprintHeld;
    private int meals, effort, windedFor, lureFor;
    private BlockPos lure;
    private final WormPart[] parts = new WormPart[WormShape.PARTS];
    public final Spine spine = new Spine();
    private int breachTime, warnTime;
    private Vec3 breachAt;

    public SandWorm(EntityType<? extends SandWorm> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        this.bar = new ServerBossEvent(type.getDescription(),
                kind == Kind.GRANDFATHER ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.YELLOW,
                BossEvent.BossBarOverlay.NOTCHED_10);
        setPersistenceRequired();
        xpReward = kind == Kind.GRANDFATHER ? 3000 : 120;
        applySize();
    }

    public static AttributeSupplier.Builder attributes(Kind kind) {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, kind.health)
                .add(Attributes.ATTACK_DAMAGE, kind.damage)
                .add(Attributes.MOVEMENT_SPEED, kind.speed)
                .add(Attributes.ARMOR, kind.armor)
                .add(Attributes.ARMOR_TOUGHNESS, kind.toughness())
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.STEP_HEIGHT, Math.min(10, 1.5 * kind.scale))
                .add(Attributes.CAMERA_DISTANCE, 6 * kind.scale)
                .add(Attributes.FOLLOW_RANGE, 64)
                .add(Attributes.SCALE, kind.scale);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FLAGS, 0);
    }

    private boolean flag(int f) { return (entityData.get(FLAGS) & f) != 0; }
    private void setFlag(int f, boolean on) {
        int v = entityData.get(FLAGS);
        entityData.set(FLAGS, on ? v | f : v & ~f);
    }

    public boolean isBoss() { return kind == Kind.GRANDFATHER; }
    @Override public boolean isBaby() { return flag(BABY); }
    public boolean isBurrowed() { return flag(BURROWED); }
    public boolean isTamed() { return flag(TAMED); }
    public boolean isHarnessed() { return flag(HARNESS); }
    public boolean isExhausted() { return flag(EXHAUSTED); }

    public boolean isWinded() { return flag(WINDED); }
    /** Lying still: tired out, or worn down far enough to be tamed. */
    public boolean isResting() { return isExhausted() || isWinded(); }
    public int meals() { return meals; }

    public void setMeals(int count) {
        meals = count;
        applySize();
    }

    public void lure(BlockPos at, int ticks) {
        if (isTamed() || isBoss() || isBaby()) return;
        lure = at;
        lureFor = ticks;
        setTarget(null);
    }

    public void toggleWait() { sitting = !sitting; }
    public boolean isOwnedBy(Player player) { return isTamed() && owner.equals(player.getStringUUID()); }

    @Override public float getAgeScale() { return 1; }

    @Override public void tick() {
        super.tick();
        spine.tick(level(), position(), yBodyRot, getScale(), isBurrowed(), isAlive() && !isResting());
        if (isAlive()) WormPart.keep(this, parts);
    }

    public void setBurrowed(boolean on) { setFlag(BURROWED, on); }

    @Override public void setBaby(boolean baby) {
        if (isBoss()) return;
        setFlag(BABY, baby);
        applySize();
        setHealth(getMaxHealth());
    }

    private void applySize() {
        var scale = getAttribute(Attributes.SCALE);
        if (scale == null) return;
        boolean baby = entityData.get(FLAGS) != null && flag(BABY);
        scale.setBaseValue(baby ? 0.4 + 0.12 * meals : kind.scale);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(baby ? 24 : kind.health);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(kind.damage);
        getAttribute(Attributes.ARMOR).setBaseValue(kind.armor);
        getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(kind.toughness());
        refreshDimensions();
    }

    public void tame(Player player) {
        setFlag(TAMED, true);
        setFlag(EXHAUSTED, false);
        owner = player.getStringUUID();
        if (bookId.isEmpty()) bookId = UUID.randomUUID().toString().substring(0, 8);
        setTarget(null);
        setHealth(getMaxHealth());
        bar.removeAllPlayers();
        record();
        Goals.grant(player, "tame");
    }

    public void restore(WormBook.Entry e) {
        bookId = e.id();
        owner = e.owner();
        setFlag(TAMED, true);
        setFlag(HARNESS, e.harness());
        setBaby(e.baby());
    }

    private void record() {
        if (level() instanceof ServerLevel level && isTamed()) {
            WormBook.put(level.getServer(), new WormBook.Entry(bookId, owner, EntityType.getKey(getType()).getPath(),
                    getStringUUID(), isHarnessed(), isBaby()));
        }
    }

    @Override protected void registerGoals() {}

    private void play(net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        playSound(sound, volume, pitch * (isBaby() ? 1.6f : 1));
    }

    @Override protected net.minecraft.sounds.SoundEvent getAmbientSound() { return isResting() || isBurrowed() ? null : Content.GROWL; }
    @Override protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) { return Content.HURT; }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return Content.DEATH; }
    @Override public int getAmbientSoundInterval() { return 240; }
    @Override protected float getSoundVolume() { return isBaby() ? 0.8f : 3f; }
    @Override public float getVoicePitch() { return isBaby() ? 1.6f : isBoss() ? 0.7f : 1; }

    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean mine = isTamed() && owner.equals(player.getStringUUID());
        if (!(level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (!isTamed()) {
            if (isBoss() || !held.is(Content.BAIT)) return InteractionResult.PASS;
            if (!isBaby() && !isExhausted()) {
                say(player, "It is too strong. Wound it until it tires, then offer the bait.");
                return InteractionResult.SUCCESS;
            }
            held.consume(1, player);
            tame(player);
            hearts(level);
            say(player, "The worm is yours.");
            return InteractionResult.SUCCESS;
        }
        if (!mine) return InteractionResult.PASS;
        if (isBaby() && held.is(Items.BUCKET)) {
            var pail = kind == Kind.EMBER ? Content.EMBER_PAIL : kind == Kind.SLATE ? Content.SLATE_PAIL : Content.DUNE_PAIL;
            ItemStack full = new ItemStack(pail);
            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
            tag.putInt("Meals", meals);
            full.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
            player.setItemInHand(hand, full);
            WormBook.remove(level.getServer(), bookId);
            discard();
        } else if (!isBaby() && held.is(Content.NECTAR_BUCKET)) {
            if (breedRest > 0) say(player, "This worm is not ready to breed again yet.");
            else {
                loveFor = 900;
                player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                hearts(level);
            }
        } else if (!isBaby() && held.is(Content.HARNESS) && !isHarnessed()) {
            held.consume(1, player);
            setFlag(HARNESS, true);
            playSound(SoundEvents.HORSE_SADDLE.value(), 2f, 0.6f);
            record();
        } else if (held.is(Content.BAIT) && isBaby() && !Sandmaw.inDunes(level)) {
            say(player, "A baby worm only grows in the Dunes.");
        } else if (held.is(Content.BAIT)) {
            held.consume(1, player);
            heal(60);
            hearts(level);
            if (isBaby()) {
                if (meals + 1 >= MEALS_TO_GROW) {
                    grow(level);
                    say(player, "Your worm is fully grown!");
                } else {
                    setMeals(meals + 1);
                    say(player, "Growing: " + meals + " of " + MEALS_TO_GROW + " meals");
                }
            }
        } else if (player.isShiftKeyDown()) {
            sitting = !sitting;
            say(player, sitting ? "The worm will wait here." : "The worm will follow you.");
        } else if (isHarnessed() && getPassengers().isEmpty()) {
            if (player.startRiding(this)) Goals.grant(player, "ride");
            say(player, "Steer: move keys. Leap: jump. Burrow: R or sprint. Get off: sneak.");
        } else {
            say(player, isBaby() ? "Use an empty bucket to carry it." : "It needs a Worm Harness before you can ride.");
        }
        return InteractionResult.SUCCESS;
    }

    private void grow(ServerLevel level) {
        meals = 0;
        age = 0;
        setBaby(false);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 2, getZ(), 60, 3, 2, 3, 0);
        play(Content.ROAR, 3f, 1.15f);
        record();
        if (!owner.isEmpty()) Goals.grant(level.getPlayerByUUID(UUID.fromString(owner)), "grow");
    }

    private static void say(Player player, String text) { player.displayClientMessage(Component.literal(text), true); }

    private void hearts(ServerLevel level) {
        level.sendParticles(ParticleTypes.HEART, getX(), getY() + getBbHeight() + 0.5, getZ(), 12, 1.2, 0.4, 1.2, 0);
    }

    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_FALL) || source.typeHolder().is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)
                || source.typeHolder().is(net.minecraft.world.damagesource.DamageTypes.CACTUS)) return false;
        if (isBurrowed() && source.getEntity() != null) return false;
        if (source.getEntity() != null && getPassengers().contains(source.getEntity())) return false;
        if (isBoss() && source.is(DamageTypeTags.IS_PROJECTILE)) amount *= 0.6f;
        if (isWinded()) amount *= 2f;   // the window to strike
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && isWinded() && source.getEntity() instanceof Player striker) Goals.grant(striker, "strike");
        if (hurt && !isTamed() && source.getEntity() instanceof LivingEntity attacker && !(attacker instanceof SandWorm)) {
            setTarget(attacker);
            if (!isBoss() && !isExhausted() && isAlive() && getHealth() < getMaxHealth() * 0.4f) {
                setFlag(EXHAUSTED, true);
                exhaustedFor = 500;
                setTarget(null);
            }
        }
        return hurt;
    }

    @Override public void die(DamageSource source) {
        super.die(source);
        if (!(level() instanceof ServerLevel level)) return;
        if (isTamed()) WormBook.remove(level.getServer(), bookId);
        bar.removeAllPlayers();
        ejectPassengers();
        if (!isBaby()) {
            Corpse corpse = Content.CORPSE.create(level, EntitySpawnReason.CONVERSION);
            if (corpse != null) {
                corpse.snapTo(getX(), getY(), getZ(), yBodyRot, 0);
                corpse.setYBodyRot(yBodyRot);
                corpse.setYHeadRot(yBodyRot);
                corpse.setup(kind);
                corpse.pose(spine);
                level.addFreshEntity(corpse);
                discard();
            }
        }
    }

    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (!isTamed() && !isBaby()) bar.addPlayer(player);
    }

    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (isTamed()) {
            WormBook.Entry e = WormBook.get(level.getServer(), bookId);
            // a newer copy was summoned while this one was unloaded
            if (e != null && !e.entity().equals(getStringUUID())) { discard(); return; }
            if (tickCount % 40 == 0) record();
        }
        bar.setProgress(getHealth() / getMaxHealth());
        if (leapRest > 0) leapRest--;
        if (burrowRest > 0) burrowRest--;
        if (breedRest > 0) breedRest--;
        if (burrowFor > 0 && --burrowFor == 0) surface(level);
        if (isBaby() && Sandmaw.inDunes(level) && ++age > 24000) grow(level);
        if (isExhausted()) {
            if (--exhaustedFor <= 0) { setFlag(EXHAUSTED, false); heal(getMaxHealth() * 0.3f); }
            else if (tickCount % 10 == 0)
                level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + getBbHeight(), getZ(), 4, 1, 0.2, 1, 0.01);
            return;
        }
        if (windedFor > 0) {
            if (--windedFor == 0) setFlag(WINDED, false);
            else if (tickCount % 5 == 0)
                level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 3 * getScale(), getZ(), 3, 1.5, 0.2, 1.5, 0.01);
            return;
        }
        if (!isTamed() && !isBaby() && getTarget() != null && ++effort > (isBoss() ? 220 : 160) && onGround() && !leaping) {
            tire(level);
            return;
        }
        if (getTarget() == null) effort = 0;
        if (loveFor > 0) { loveFor--; breed(level); }

        if (getFirstPassenger() instanceof ServerPlayer rider) ridden(level, rider);
        else roam(level);
        if (isBurrowed() && spine.stir() > 0.05 && tickCount % 16 == 0) play(Content.RUMBLE, 2.5f, 1);

        if (leaping && onGround() && getDeltaMovement().y <= 0) land(level);
        if (isBurrowed()) dust(level, 6);
        if (!isBaby() && tickCount % 8 == 0) feed(level);
    }

    /** The opening to attack: it stops, lowers its head and takes extra damage. */
    public void tire(ServerLevel level) {
        surface(level);
        effort = 0;
        windedFor = 200;
        setFlag(WINDED, true);
        setDeltaMovement(0, getDeltaMovement().y, 0);
        breachTime = 0;
        play(Content.GASP, 4f, isBoss() ? 0.75f : 1);
        for (ServerPlayer p : level.players())
            if (distanceTo(p) < 80) p.displayClientMessage(Component.literal("The worm is winded - strike now!"), true);
    }

    private static boolean hidden(Player p) {
        return p.getItemBySlot(EquipmentSlot.HEAD).is(Content.HIDE_HELMET) && p.getItemBySlot(EquipmentSlot.CHEST).is(Content.HIDE_CHEST)
                && p.getItemBySlot(EquipmentSlot.LEGS).is(Content.HIDE_LEGS) && p.getItemBySlot(EquipmentSlot.FEET).is(Content.HIDE_BOOTS);
    }

    private void ridden(ServerLevel level, ServerPlayer rider) {
        Input in = rider.getLastClientInput();
        float yaw = rider.getYRot();
        face(yaw);
        double speed = kind.speed * (isBurrowed() ? 2.2 : 1.4);
        double forward = in.forward() ? 1 : in.backward() ? -0.4 : 0;
        double side = in.left() ? 0.5 : in.right() ? -0.5 : 0;
        double r = Math.toRadians(yaw);
        double x = (-Math.sin(r) * forward + Math.cos(r) * side) * speed;
        double z = (Math.cos(r) * forward + Math.sin(r) * side) * speed;
        setDeltaMovement(x, getDeltaMovement().y, z);
        if (in.jump()) {
            if (isBurrowed() && leapRest == 0 && onGround()) erupt(level, x * 1.5, z * 1.5, rider);
            else leap(level, x * 1.5, z * 1.5);
        }
        // sprint works as well as the Burrow key; either way one press dives and the next surfaces
        if (in.sprint() && !sprintHeld) toggleBurrow(rider);
        sprintHeld = in.sprint();
    }

    /** The rider's dive and surface control. */
    public void toggleBurrow(Player rider) {
        if (!(level() instanceof ServerLevel level) || getFirstPassenger() != rider) return;
        if (isBurrowed()) {
            surface(level);
            burrowRest = 30;
        } else if (isResting()) say(rider, "Your worm is too tired to dive.");
        else if (burrowRest > 0) say(rider, "Your worm is catching its breath...");
        else if (!nearGround()) say(rider, "Land first, then dive.");
        else {
            burrow(level, 600);
            say(rider, "Diving! Press again to surface.");
        }
    }

    /** Dunes are bumpy, so a worm a little way off the ground may still dive. */
    private boolean nearGround() {
        return onGround() || !level().noCollision(this, getBoundingBox().move(0, -3, 0));
    }

    private void roam(ServerLevel level) {
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceTo(target) > 72
                || target instanceof Player p && (p.isCreative() || p.isSpectator()))) {
            setTarget(null);
            target = null;
        }
        if (target == null && tickCount % 20 == 0 && !isTamed() && !isBaby()) {
            Player near = level.getNearestPlayer(this, isBoss() ? 96 : 28);
            if (near != null && !near.isCreative() && !near.isSpectator() && !hidden(near)) setTarget(near);
        }
        if (isTamed()) {
            Player master = level.getPlayerByUUID(UUID.fromString(owner));
            if (!sitting && master != null && distanceTo(master) > 10 + 3 * getScale()) steer(master.position(), 1.2);
            return;
        }
        if (lureFor > 0) {
            lureFor--;
            if (lure.distSqr(blockPosition()) > 36) steer(Vec3.atBottomCenterOf(lure), 1.0);
            return;
        }
        if (target == null) {
            breachTime = warnTime = 0;
            // slow wandering circles
            if (!isNoAi() && (tickCount / 160 + getId()) % 3 != 0) {
                face(getYRot() + (float) Math.sin((tickCount + getId() * 37) * 0.02) * 2.5f);
                move(kind.speed * 0.4);
            }
            return;
        }
        if (!isBaby() && breachTime > 0) {
            stalk(level, target);
            return;
        }
        if (!isBaby() && --ability <= 0) fight(level, target);
        if (isBaby() || breachTime > 0) return;
        steer(target.position(), isBurrowed() ? 1.5 : 0.65);
        if (isBurrowed() && distanceTo(target) < 3.5 * getScale()) surface(level);
        if (tickCount % 30 == 0 && distanceTo(target) < 3 + 1.8 * getScale()) {
            play(Content.BITE, 2.5f, isBoss() ? 0.7f : 1);
            doHurtTarget(level, target);
        }
    }

    private void fight(ServerLevel level, LivingEntity target) {
        ability = isBoss() ? 120 + random.nextInt(60) : 200 + random.nextInt(100);
        Vec3 to = target.position().subtract(position());
        if (isBoss()) {
            int stage = getHealth() < getMaxHealth() / 3 ? 2 : getHealth() < getMaxHealth() * 2 / 3 ? 1 : 0;
            if (stage > phase) {
                phase = stage;
                play(Content.ROAR, 8f, 0.6f);
                if (stage == 2) {   // one helper, only for the last third
                    SandWorm child = Content.EMBER_WORM.spawn(level,
                            blockPosition().offset(24, 1, 0), EntitySpawnReason.MOB_SUMMONED);
                    if (child != null) child.setTarget(target);
                }
            }
            if (random.nextInt(5) == 0) {
                for (ServerPlayer p : level.players()) {
                    if (distanceTo(p) > 48 || p.isCreative()) continue;
                    p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40));
                    p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0));
                }
                level.sendParticles(sand(), getX(), getY() + 4, getZ(), 600, 16, 4, 16, 0.5);
                return;
            }
        }
        if (random.nextBoolean() && to.horizontalDistance() > 5 && nearGround()) breach(level);
        else {
            Vec3 dir = new Vec3(to.x, 0, to.z).normalize();
            double reach = Math.min(1.4, to.horizontalDistance() * 0.08);
            leap(level, dir.x * reach, dir.z * reach);
        }
    }

    /** Dives after the target, then bursts up out of the sand. */
    public void breach(ServerLevel level) {
        surface(level);
        burrow(level, 200);
        if (!isBurrowed()) return;
        breachTime = 100;
        warnTime = 0;
        breachAt = null;
    }

    private void stalk(ServerLevel level, LivingEntity target) {
        breachTime--;
        double ring = 1.6 * getScale();
        if (breachAt == null) {
            steer(target.position(), 1.6);
            // close enough (or out of patience): mark the spot, which can still be escaped
            if (distanceTo(target) < 2.5 * getScale() || breachTime <= 30) {
                breachAt = target.position();
                warnTime = 24;
                breachTime = Math.max(breachTime, 30);
                level.playSound(null, breachAt.x, breachAt.y, breachAt.z, Content.WARN, SoundSource.HOSTILE, 4f, 1f);
            }
        } else {
            if (Math.hypot(breachAt.x - getX(), breachAt.z - getZ()) > 1) steer(breachAt, 1.8);
            else setDeltaMovement(0, getDeltaMovement().y, 0);
            for (int i = 0; i < 20; i++) {
                double a = i * Math.PI / 10 + warnTime * 0.2;
                level.sendParticles(sand(), breachAt.x + Math.cos(a) * ring, breachAt.y + 0.2,
                        breachAt.z + Math.sin(a) * ring, 3, 0.2, 0.3, 0.2, 0.1);
            }
            if (--warnTime <= 0) {
                if (Math.hypot(breachAt.x - getX(), breachAt.z - getZ()) < 2 + getScale()) erupt(level, 0, 0, null);
                else surface(level);
                breachTime = 0;
                breachAt = null;
            }
        }
        if (breachTime == 0) {
            surface(level);
            breachAt = null;
        }
    }

    public boolean isBreaching() { return breachTime > 0; }
    /** The ring of sand is showing: it is about to come up. */
    public boolean isAboutToErupt() { return breachTime > 0 && breachAt != null; }

    /** Straight up out of the sand, flinging whatever stands there. */
    private void erupt(ServerLevel level, double x, double z, Player rider) {
        surface(level);
        leapRest = 60;
        leaping = true;
        setDeltaMovement(x, isBoss() ? 1.7 : 1.35, z);
        hurtMarked = true;
        dust(level, 250);
        play(Content.ROAR, 4f, isBoss() ? 0.7f : 1);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(1.2 * getScale(), 2, 1.2 * getScale()), this::isPrey)) {
            if (e == rider) continue;
            e.hurtServer(level, damageSources().mobAttack(this), (float) kind.damage);
            e.push(0, 1.0, 0);
            e.hurtMarked = true;
        }
    }

    private void steer(Vec3 goal, double boost) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(goal.x - getX()), goal.z - getZ()));
        float turn = net.minecraft.util.Mth.wrapDegrees(yaw - getYRot());
        face(getYRot() + Math.max(-7, Math.min(7, turn)));
        move(kind.speed * boost);
    }

    private void face(float yaw) {
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private void move(double speed) {
        if (leaping) return;
        double r = Math.toRadians(getYRot());
        setDeltaMovement(-Math.sin(r) * speed, getDeltaMovement().y, Math.cos(r) * speed);
    }

    public void leap(ServerLevel level, double x, double z) {
        if (leapRest > 0 || !onGround()) return;
        surface(level);
        leapRest = 60;
        leaping = true;
        setDeltaMovement(x, isBoss() ? 1.4 : 1.1, z);
        hurtMarked = true;
        dust(level, 80);
        play(Content.ROAR, 3f, isBoss() ? 0.7f : 1);
    }

    private void land(ServerLevel level) {
        if (leapRest > 52) return;
        leaping = false;
        dust(level, 150);
        play(Content.SLAM, 3f, isBoss() ? 0.7f : 1);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3 * getScale()), this::isPrey)) {
            e.hurtServer(level, damageSources().mobAttack(this), (float) kind.damage);
            e.knockback(1.6, getX() - e.getX(), getZ() - e.getZ());
        }
    }

    public void burrow(ServerLevel level, int ticks) {
        if (isBurrowed() || !nearGround()) return;
        setBurrowed(true);
        burrowFor = ticks;
        dust(level, 80);
        play(Content.DIVE, 3f, 1);
    }

    private void surface(ServerLevel level) {
        if (!isBurrowed()) return;
        setBurrowed(false);
        burrowFor = 0;
        burrowRest = 80;
        dust(level, 80);
    }

    private BlockParticleOption sand() {
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState());
    }

    private void dust(ServerLevel level, int count) {
        level.sendParticles(sand(), getX(), getY() + 0.3, getZ(), count, getScale() * 1.2, 0.3, getScale() * 1.2, 0.2);
    }

    /** What this worm is willing to bite. Wild worms take anything; tame ones hunt monsters unless ridden. */
    private boolean isPrey(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof SandWorm || e instanceof Corpse || e instanceof ArmorStand) return false;
        if (getPassengers().contains(e)) return false;
        if (e instanceof Player p) return !isTamed() && !p.isCreative() && !p.isSpectator();
        return !isTamed() || getFirstPassenger() != null || e instanceof net.minecraft.world.entity.monster.Enemy;
    }

    private void feed(ServerLevel level) {
        double r = Math.toRadians(getYRot());
        var mouth = getBoundingBox().move(-Math.sin(r) * 2 * getScale(), 0, Math.cos(r) * 2 * getScale()).inflate(0.5);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, mouth, this::isPrey)) {
            if (e instanceof Player || e.getMaxHealth() > 80) {
                e.hurtServer(level, damageSources().mobAttack(this), (float) kind.damage);
            } else {
                level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 0.5, e.getZ(), 10, 0.3, 0.3, 0.3, 0.02);
                e.discard();
                heal(4);
                play(Content.BITE, 2f, 1);
            }
        }
    }

    private void breed(ServerLevel level) {
        for (SandWorm other : level.getEntitiesOfClass(SandWorm.class, getBoundingBox().inflate(16),
                w -> w != this && w.loveFor > 0 && w.owner.equals(owner))) {
            loveFor = other.loveFor = 0;
            breedRest = other.breedRest = 6000;
            @SuppressWarnings("unchecked")
            EntityType<SandWorm> type = (EntityType<SandWorm>) (random.nextBoolean() ? getType() : other.getType());
            SandWorm baby = type.spawn(level, blockPosition().above(), EntitySpawnReason.BREEDING);
            Player master = level.getPlayerByUUID(UUID.fromString(owner));
            if (baby != null && master != null) {
                baby.setBaby(true);
                baby.tame(master);
                hearts(level);
                Goals.grant(master, "breed");
            }
            return;
        }
    }

    @Override protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        double top = (isBurrowed() ? 0.2 : 2.85) * getScale();
        move.accept(passenger, getX(), getY() + top, getZ());
    }

    @Override protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putInt("Flags", entityData.get(FLAGS) & ~(BURROWED | WINDED));
        out.putInt("Meals", meals);
        out.putString("Book", bookId);
        out.putString("Master", owner);
        out.putBoolean("Sitting", sitting);
        out.putInt("Growth", age);
        out.putInt("Phase", phase);
    }

    @Override protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        entityData.set(FLAGS, in.getIntOr("Flags", 0));
        meals = in.getIntOr("Meals", 0);
        bookId = in.getStringOr("Book", "");
        owner = in.getStringOr("Master", "");
        sitting = in.getBooleanOr("Sitting", false);
        age = in.getIntOr("Growth", 0);
        phase = in.getIntOr("Phase", 0);
        exhaustedFor = isExhausted() ? 200 : 0;
        applySize();
        if (getHealth() > getMaxHealth()) setHealth(getMaxHealth());
    }
}
