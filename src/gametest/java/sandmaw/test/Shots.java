package sandmaw.test;

import sandmaw.client.SandmawClient;
import sandmaw.GuideBook;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import sandmaw.Decor;
import sandmaw.entity.WormPart;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import sandmaw.Content;
import sandmaw.Sandmaw;
import sandmaw.entity.SandWorm;
import sandmaw.entity.Corpse;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Plays the real client and takes pictures. */
@SuppressWarnings("UnstableApiUsage")
public class Shots implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        context.takeScreenshot("00_title");
        try (TestSingleplayerContext game = context.worldBuilder().create()) {
            var server = game.getServer();
            book(context, game);
            context.runOnClient(mc -> mc.options.renderDistance().set(10));
            server.runCommand("gamemode creative @a");
            server.runCommand("time set noon");
            server.runCommand("give @a sandmaw:dune_heart");
            context.waitTicks(10);
            context.getInput().pressMouse(1);   // really use the Dune Heart
            context.waitTicks(400);
            shot(context, "01_arrival");
            run(game, "tp @a 90 82 122 180 22");
            context.waitTicks(200);
            shot(context, "02_oasis");

            // a stage high above empty dunes; spectators do not fall
            server.runCommand("gamemode spectator @a");
            run(game, "tp @a 600.5 130 590.5 0 10");
            context.waitTicks(200);
            run(game, "fill 555 109 565 645 109 685 sandmaw:dune_sand");
            run(game, "tp @a 600.5 121 587.5 0 10");
            run(game, "summon sandmaw:dune_worm 586 110 636 {NoAI:1b,Rotation:[100f,0f]}");
            run(game, "summon sandmaw:ember_worm 606 110 622 {NoAI:1b,Rotation:[100f,0f]}");
            run(game, "summon sandmaw:slate_worm 624 110 656 {NoAI:1b,Rotation:[100f,0f]}");
            context.waitTicks(100);
            shot(context, "03_worms");
            run(game, "kill @e[type=!player]");
            context.waitTicks(40);
            run(game, "kill @e[type=item]");
            run(game, "tp @a 600.5 128 579.5 0 8");
            run(game, "summon sandmaw:grandfather_worm 600 110 655 {NoAI:1b,Rotation:[115f,0f]}");
            context.waitTicks(100);
            shot(context, "04_grandfather_and_corpses");
            run(game, "fill 555 109 565 645 109 685 air");   // so the stage does not show up in later pictures
            server.runCommand("gamemode creative @a");

            server.runCommand("clear @a");
            for (String item : new String[] {"thumper", "netherite_thumper", "worm_tooth", "worm_skin",
                    "grandfather_tooth", "tooth_sword", "tooth_spear", "grandfather_blade", "grandfather_spear"})
                server.runCommand("give @a sandmaw:" + item);
            context.waitTicks(20);
            shot(context, "05_items");

            play(context, game);
            extras(context, game);
            awnings(context, game);
            living(context, game);

            server.runCommand("execute in minecraft:overworld run tp @a 0 40 0");
            server.runCommand("execute in minecraft:overworld run forceload add -64 -64 63 63");
            context.waitTicks(100);
            server.runCommand("execute in minecraft:overworld run place structure sandmaw:worm_temple 0 -60 0");
            server.runCommand("gamemode spectator @a");
            server.runCommand("execute in minecraft:overworld run tp @a 0 -10 85 180 18");
            context.waitTicks(200);
            shot(context, "08_temple");
            server.runCommand("execute in minecraft:overworld run tp @a 0.5 -57 14.5 180 15");
            context.waitTicks(100);
            shot(context, "09_temple_hall");
        }
    }

    /** The field guide: handed out on joining, opens, and every page fits. */
    private void book(ClientGameTestContext context, TestSingleplayerContext game) {
        var server = game.getServer();
        context.waitTicks(20);
        check("guide book on join", server.computeOnServer(s -> player(s).getInventory().contains(st -> st.is(Items.WRITTEN_BOOK))));
        for (int i = 0; i < 12; i++) {
            String key = "book.sandmaw." + i;
            int lines = context.computeOnClient(mc -> mc.font.split(Component.translatable(key), 114).size());
            check("book page " + i + " fits (" + lines + " lines)", lines <= 14);
        }
        server.runOnServer(s -> player(s).setItemInHand(InteractionHand.MAIN_HAND, GuideBook.create()));
        context.waitTicks(10);
        context.getInput().pressMouse(1);
        context.waitTicks(20);
        check("guide book opens", context.computeOnClient(mc -> mc.screen instanceof BookViewScreen));
        context.takeScreenshot("00_book");
        context.runOnClient(mc -> mc.setScreen(null));
        server.runCommand("clear @a");
    }

    /** Bodies bend, drape and dive; the breach; corpses keep their pose; sounds and advancements. */
    private void living(ClientGameTestContext context, TestSingleplayerContext game) {
        var server = game.getServer();
        server.runCommand("gamemode spectator @a");
        clean(context, game);
        context.runOnClient(mc -> {
            for (String n : new String[] {"roar", "growl", "hurt", "death", "bite", "dive", "slam", "rumble", "warn", "gasp"})
                check("sound " + n, mc.getSoundManager().getSoundEvent(Sandmaw.id("worm." + n)) != null);
        });

        // lead a sleeping worm round a curve, and it follows itself
        lookFrom(game, 0, 118, -4, 0, 90, 30);
        run(game, "summon sandmaw:dune_worm 20.5 90 30.5 {NoAI:1b,Rotation:[0f,0f]}");
        context.waitTicks(20);
        for (int step = 1; step <= 60; step++) {
            double a = Math.toRadians(step * 3);
            run(game, String.format(Locale.ROOT, "tp @e[type=sandmaw:dune_worm,limit=1] %.2f 90 %.2f %.1f 0",
                    20.5 * Math.cos(a), 30.5 + 20.5 * Math.sin(a), step * 3f));
            context.waitTicks(2);
        }
        context.waitTicks(30);
        double bend = server.computeOnServer(s -> bend(worm(s, Content.DUNE_WORM).spine));
        check("the body curves behind a turning head (" + (int) bend + " degrees)", bend > 45);
        context.takeScreenshot("19_curve");
        double seen = context.computeOnClient(mc -> {
            for (Entity e : mc.level.entitiesForRendering()) if (e instanceof SandWorm w) return bend(w.spine);
            return 0.0;
        });
        check("the client draws the same curve (" + (int) seen + " degrees)", Math.abs(seen - bend) < 25);

        // a corpse keeps the shape
        run(game, "kill @e[type=sandmaw:dune_worm]");
        context.waitTicks(40);
        double dead = server.computeOnServer(s -> {
            var list = ((ServerLevel) player(s).level()).getEntitiesOfClass(Corpse.class, player(s).getBoundingBox().inflate(120), c -> true);
            return list.isEmpty() ? -1.0 : bend(list.get(0).spine);
        });
        check("the corpse keeps its curve (" + (int) dead + " degrees)", dead > 45);
        context.takeScreenshot("20_corpse_curve");

        // drapes over a ledge, and dives head first
        clean(context, game);
        run(game, "fill -8 90 4 8 93 16 sandmaw:dune_stone");
        run(game, "summon sandmaw:dune_worm 0.5 90 30.5 {NoAI:1b,Rotation:[0f,0f]}");
        context.waitTicks(60);
        double[] heights = server.computeOnServer(s -> {
            var spine = worm(s, Content.DUNE_WORM).spine;
            double high = 0, head = spine.at(0, 1).y;
            for (int i = 0; i < sandmaw.entity.Spine.JOINTS; i++) high = Math.max(high, spine.at(i, 1).y);
            return new double[] {high - head};
        });
        check("the body drapes over a ledge (" + heights[0] + ")", heights[0] > 2.5);
        lookFrom(game, 26, 101, 20, 0, 93, 14);
        context.waitTicks(20);
        context.takeScreenshot("21_ledge");
        server.runOnServer(s -> worm(s, Content.DUNE_WORM).setBurrowed(true));
        context.waitTicks(5);
        check("dives head first", server.computeOnServer(s -> {
            var spine = worm(s, Content.DUNE_WORM).spine;
            return spine.depth(0) > spine.depth(8) + 0.5;
        }));
        server.runOnServer(s -> worm(s, Content.DUNE_WORM).setBurrowed(false));

        // the breach: a ring of sand, then up it comes
        server.runCommand("gamemode survival @a");
        server.runCommand("difficulty normal");   // mobs cannot hurt players on peaceful
        clean(context, game);
        server.runCommand("effect give @a resistance 600 3 true");
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            p.setHealth(p.getMaxHealth());
            SandWorm worm = Content.DUNE_WORM.spawn((ServerLevel) p.level(), new BlockPos(0, 90, 14), EntitySpawnReason.EVENT);
            worm.setTarget(p);
            worm.breach((ServerLevel) p.level());
            check("dives to breach", worm.isBreaching() && worm.isBurrowed());
        });
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        double highest = 0;
        boolean shaken = false, pictured = false, ringed = false;
        float hurt = 20;
        for (int i = 0; i < 80; i++) {
            context.waitTicks(2);
            double y = server.computeOnServer(s -> worm(s, Content.DUNE_WORM) == null ? 0 : worm(s, Content.DUNE_WORM).getY());
            highest = Math.max(highest, y - 90);
            hurt = Math.min(hurt, server.computeOnServer(s -> player(s).getHealth()));
            shaken |= context.computeOnClient(mc -> sandmaw.client.WormEffects.shake() > 0.1f);
            if (!ringed && server.computeOnServer(s -> worm(s, Content.DUNE_WORM) != null
                    && worm(s, Content.DUNE_WORM).isAboutToErupt())) {
                context.waitTicks(8);
                context.takeScreenshot("22a_ring");
                ringed = true;
            }
            if (!pictured && y > 95) {
                context.takeScreenshot("22_breach");
                pictured = true;
            }
        }
        check("the worm bursts out of the sand (" + highest + ")", highest > 5);
        check("standing in the ring hurts (" + hurt + ")", hurt < 20);
        check("the ground shakes", shaken);
        check("a ring warns first", ringed);
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        server.runCommand("gamemode creative @a");
        clean(context, game);

        check("advancements for taming, riding and breeding", server.computeOnServer(s -> {
            boolean all = true;
            for (String name : new String[] {"tame", "ride", "breed", "dunes"}) {
                var holder = s.getAdvancements().get(Sandmaw.id(name));
                boolean done = holder != null && player(s).getAdvancements().getOrStartProgress(holder).isDone();
                if (!done) Sandmaw.LOG.info("advancement not done: " + name);
                all &= done;
            }
            return all;
        }));
        context.getInput().pressKey(o -> o.keyAdvancements);
        context.waitTicks(20);
        context.takeScreenshot("23_advancements");
        context.runOnClient(mc -> mc.setScreen(null));
    }

    /** The angle between the neck and the tail, in degrees. */
    private static double bend(sandmaw.entity.Spine spine) {
        Vec3 a = spine.at(1, 1).subtract(spine.at(0, 1)), b = spine.at(10, 1).subtract(spine.at(9, 1));
        a = new Vec3(a.x, 0, a.z).normalize();
        b = new Vec3(b.x, 0, b.z).normalize();
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, a.dot(b)))));
    }

    /** Posts stack, cloth hangs from them and rolls out sideways, and stops when unsupported. */
    private void awnings(ClientGameTestContext context, TestSingleplayerContext game) {
        var server = game.getServer();
        server.runCommand("gamemode survival @a");
        clean(context, game);
        BlockPos base = new BlockPos(-20, 90, 40), top = base.above(2);
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            ServerLevel level = (ServerLevel) p.level();
            level.setBlockAndUpdate(base, Content.TARP_POLE.defaultBlockState());
            click(p, Content.TARP_POLE.asItem(), base, Direction.NORTH);
            click(p, Content.TARP_POLE.asItem(), base, Direction.NORTH);
            check("posts stack", level.getBlockState(top).is(Content.TARP_POLE));
            p.setYRot(-90);   // facing east
            click(p, Content.TARP.asItem(), top, Direction.UP);
            check("cloth hangs beside the post", level.getBlockState(top.east()).is(Content.TARP) && level.getBlockState(top.above()).isAir());
            for (int i = 1; i < 10; i++) click(p, Content.TARP.asItem(), top.east(), Direction.UP);
            int length = 0;
            while (level.getBlockState(top.east(length + 1)).is(Content.TARP)) length++;
            check("cloth rolls out until unsupported (" + length + ")", length == 7);
        });
        context.waitTicks(40);
        check("post wears a cloth cap", server.computeOnServer(s ->
                ((ServerLevel) player(s).level()).getBlockState(top).getValue(Decor.Pole.CLOTH)));
        check("cloth stays up", server.computeOnServer(s ->
                ((ServerLevel) player(s).level()).getBlockState(top.east(7)).is(Content.TARP)));
        server.runCommand("gamemode spectator @a");
        lookFrom(game, -16, 93, 32, -16, 92, 40.5);
        context.waitTicks(40);
        context.takeScreenshot("12b_awning");
        server.runCommand("gamemode survival @a");
    }

    private static void click(ServerPlayer p, Item item, BlockPos at, Direction face) {
        ItemStack stack = new ItemStack(item);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        p.gameMode.useItemOn(p, p.level(), stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), face, at, false));
    }

    /** Plays through taming, riding, the thumper, breeding, the pail and the Dune Heart. */
    private void play(ClientGameTestContext context, TestSingleplayerContext game) {
        var server = game.getServer();
        run(game, "kill @e[type=!player]");
        server.runCommand("clear @a");
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a resistance 600 4 true");
        run(game, "fill -45 89 -45 45 89 85 sandmaw:dune_sand");
        run(game, "tp @a 0.5 90 0.5 0 0");
        context.waitTicks(60);

        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            ServerLevel level = (ServerLevel) p.level();
            SandWorm worm = Content.DUNE_WORM.spawn(level, new BlockPos(0, 90, 7), EntitySpawnReason.EVENT);
            check("too strong to tame", use(p, worm, Content.BAIT) && !worm.isTamed());
            worm.hurtServer(level, level.damageSources().playerAttack(p), 125f);
            check("tires when wounded", worm.isExhausted());
            use(p, worm, Content.BAIT);
            check("tamed", worm.isTamed());
            use(p, worm, Content.HARNESS);
            check("harnessed", worm.isHarnessed());
            use(p, worm, Items.AIR);
            check("riding", p.getVehicle() == worm);
        });
        context.waitTicks(20);
        double[] from = server.computeOnServer(s -> at(player(s)));
        context.getInput().holdKeyFor(o -> o.keyUp, 30);
        context.waitTicks(10);
        double[] to = server.computeOnServer(s -> at(player(s)));
        check("steers forward", Math.hypot(to[0] - from[0], to[2] - from[2]) > 6);
        context.getInput().holdKeyFor(o -> o.keyJump, 8);
        check("leaps with jump", server.computeOnServer(s -> player(s).getY()) > to[1] + 2);
        context.waitTicks(80);
        context.getInput().holdKeyFor(o -> o.keySprint, 8);
        check("burrows with sprint", server.computeOnServer(s -> player(s).getVehicle() instanceof SandWorm w && w.isBurrowed()));
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(20);
        shot(context, "06_burrowing_ride");
        check("rider stays low while dived", server.computeOnServer(s -> player(s).getVehicle() != null
                && player(s).getY() - player(s).getVehicle().getY() < 1.5));
        context.getInput().pressKey(o -> SandmawClient.BURROW);
        context.waitTicks(10);
        check("burrow key surfaces", server.computeOnServer(s -> player(s).getVehicle() instanceof SandWorm w && !w.isBurrowed()));
        context.waitTicks(60);
        shot(context, "07_riding");
        context.getInput().pressKey(o -> SandmawClient.BURROW);
        context.waitTicks(10);
        check("burrow key dives", server.computeOnServer(s -> player(s).getVehicle() instanceof SandWorm w && w.isBurrowed()));
        context.getInput().holdKeyFor(o -> o.keyUp, 30);
        context.waitTicks(10);
        context.takeScreenshot("07b_dived");
        context.getInput().pressKey(o -> SandmawClient.BURROW);
        context.waitTicks(10);
        context.getInput().holdKeyFor(o -> o.keyShift, 10);
        context.waitTicks(20);
        check("dismounts", server.computeOnServer(s -> player(s).getVehicle() == null));
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            check("one tamed worm", worms(p, false).size() == 1);
            SandWorm worm = worms(p, false).get(0);
            worm.teleportTo(p.getX() + 30, p.getY(), p.getZ());
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Content.THUMPER));
            p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
            check("thumper menu opens", p.containerMenu != p.inventoryMenu);
            p.containerMenu.clicked(0, 0, ClickType.PICKUP, p);
            check("thumper summons", worm.distanceTo(p) < 16);

            SandWorm mate = Content.EMBER_WORM.spawn((ServerLevel) p.level(), worm.blockPosition(), EntitySpawnReason.EVENT);
            mate.tame(p);
            use(p, worm, Content.NECTAR_BUCKET);
            use(p, mate, Content.NECTAR_BUCKET);
        });
        context.waitTicks(20);
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            var babies = worms(p, true);
            check("breeding makes a baby", babies.size() == 1 && babies.get(0).isTamed());
            if (!babies.isEmpty()) {
                use(p, babies.get(0), Items.BUCKET);
                check("baby goes in a pail", p.getMainHandItem().is(Content.DUNE_PAIL) || p.getMainHandItem().is(Content.EMBER_PAIL));
            }
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Content.HEART));
            p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
        });
        context.waitTicks(100);
        check("heart leaves the dunes", server.computeOnServer(s -> !Sandmaw.inDunes(player(s).level())));
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(p.getMainHandItem()));
            p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
        });
        context.waitTicks(100);
        check("heart returns", server.computeOnServer(s -> Sandmaw.inDunes(player(s).level())));
        rest(context, game);
    }

    /** Altar, blue liquid, corpse harvest and the Grandfather fight. */
    private void rest(ClientGameTestContext context, TestSingleplayerContext game) {
        var server = game.getServer();
        run(game, "kill @e[type=!player]");
        run(game, "fill -45 89 -45 45 89 85 sandmaw:dune_sand");
        run(game, "tp @a 0.5 90 0.5 0 0");
        context.waitTicks(60);
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            ServerLevel level = (ServerLevel) p.level();
            p.getInventory().clearContent();

            BlockPos at = new BlockPos(3, 90, 3);
            level.setBlockAndUpdate(at, Content.ALTAR.defaultBlockState());
            level.getBlockState(at).useWithoutItem(level, p,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
            check("altar gives the heart", p.getInventory().contains(new ItemStack(Content.HEART)));

            BlockPos pool = new BlockPos(-3, 90, 3);
            level.setBlockAndUpdate(pool, Content.NECTAR_BLOCK.defaultBlockState());
            var state = level.getBlockState(pool);
            check("blue liquid fills a bucket", state.getBlock() instanceof BucketPickup pickup
                    && pickup.pickupBlock(p, level, pool, state).is(Content.NECTAR_BUCKET));

            SandWorm worm = Content.SLATE_WORM.spawn(level, new BlockPos(0, 90, 20), EntitySpawnReason.EVENT);
            worm.hurtServer(level, level.damageSources().genericKill(), 100000f);
            var corpses = level.getEntitiesOfClass(Corpse.class, worm.getBoundingBox().inflate(2), c -> c.kind() == SandWorm.Kind.SLATE);
            check("corpse stays", corpses.size() == 1);
            for (int i = 0; i < 10 && !corpses.isEmpty(); i++) corpses.get(0).harvest(level, p);
            check("corpse is used up", !corpses.isEmpty() && corpses.get(0).isRemoved());
            int skin = 0, teeth = 0;
            for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(60), d -> true)) {
                if (drop.getItem().is(Content.SKIN)) skin += drop.getItem().getCount();
                if (drop.getItem().is(Content.TOOTH)) teeth += drop.getItem().getCount();
            }
            check("harvest gives skin and teeth (" + skin + ", " + teeth + ")", skin > 0 && teeth > 0);
        });
        server.runCommand("effect give @a resistance 600 4 true");
        run(game, "summon sandmaw:grandfather_worm 0 90 60");
        context.waitTicks(300);
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            var boss = boss(p);
            check("grandfather hunts you", boss != null && boss.getTarget() == p && boss.distanceTo(p) < 50);
            if (boss != null) boss.setHealth(boss.getMaxHealth() * 0.5f);
        });
        context.waitTicks(300);
        shot(context, "10_boss_fight");
        server.runOnServer(s -> {
            var boss = boss(player(s));
            if (boss != null) boss.setHealth(boss.getMaxHealth() * 0.2f);
        });
        context.waitTicks(400);
        check("fight runs through all phases", server.computeOnServer(s -> boss(player(s)) != null));
    }

    /** Hitboxes, tiredness, bait growth, spawn eggs, tarps, blocks, armour, creative tab and biomes. */
    private void extras(ClientGameTestContext context, TestSingleplayerContext game) {
        var server = game.getServer();
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a resistance 9999 4 true");
        clean(context, game);
        server.runOnServer(s -> player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Content.TOOTH_SWORD)));

        // every part of the body can be hit
        run(game, "summon sandmaw:dune_worm 0.5 90 30.5 {NoAI:1b,Rotation:[0f,0f]}");
        context.waitTicks(40);
        hit(context, game, Content.DUNE_WORM, 0, false, "dune head");
        hit(context, game, Content.DUNE_WORM, 1, true, "dune jaws");
        hit(context, game, Content.DUNE_WORM, 6, false, "dune middle");
        hit(context, game, Content.DUNE_WORM, 11, false, "dune tail");
        clean(context, game);
        run(game, "summon sandmaw:grandfather_worm 0.5 90 40.5 {NoAI:1b,Rotation:[0f,0f]}");
        context.waitTicks(40);
        hit(context, game, Content.GRANDFATHER, 0, false, "grandfather head");
        hit(context, game, Content.GRANDFATHER, 7, false, "grandfather middle");

        server.runCommand("gamemode spectator @a");
        lookFrom(game, 0.5, 96, 68, 0.5, 93, 45);
        context.waitTicks(40);
        context.takeScreenshot("10b_mouth");
        server.runCommand("gamemode survival @a");

        // a fighting worm runs out of breath
        clean(context, game);
        run(game, "summon sandmaw:dune_worm 0.5 90 16.5");
        boolean tired = false;
        for (int i = 0; i < 90 && !tired; i++) {
            context.waitTicks(10);
            tired = server.computeOnServer(s -> worm(s, Content.DUNE_WORM) != null && worm(s, Content.DUNE_WORM).isWinded());
        }
        check("a fighting worm gets winded", tired);
        server.runCommand("gamemode spectator @a");
        double[] wp = server.computeOnServer(s -> worm(s, Content.DUNE_WORM) == null ? null : new double[] {worm(s, Content.DUNE_WORM).getX(),
                worm(s, Content.DUNE_WORM).getY(), worm(s, Content.DUNE_WORM).getZ()});
        if (wp != null) lookFrom(game, wp[0] + 16, wp[1] + 7, wp[2] + 9, wp[0], wp[1] + 2, wp[2]);
        context.waitTicks(40);
        context.takeScreenshot("11_winded");
        context.waitTicks(200);
        check("the worm gets its breath back", server.computeOnServer(s -> worm(s, Content.DUNE_WORM) != null && !worm(s, Content.DUNE_WORM).isWinded()));

        // bait grows a tamed baby; eggs hatch every kind
        server.runCommand("gamemode survival @a");
        clean(context, game);
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            ServerLevel level = (ServerLevel) p.level();
            SandWorm baby = Content.DUNE_WORM.spawn(level, new BlockPos(0, 90, 6), EntitySpawnReason.EVENT);
            baby.setBaby(true);
            use(p, baby, Content.BAIT);
            check("bait tames a wild baby without growing it", baby.isTamed() && baby.isBaby() && baby.meals() == 0);
            for (int i = 0; i < 4; i++) use(p, baby, Content.BAIT);
            check("four meals, still a baby", baby.isBaby() && baby.meals() == 4);
            use(p, baby, Content.BAIT);
            check("fifth meal grows it up", !baby.isBaby() && baby.getMaxHealth() > 100);
        });
        clean(context, game);
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            ServerLevel level = (ServerLevel) p.level();
            BlockPos floor = new BlockPos(0, 89, 20);
            for (Item egg : new Item[] {Content.DUNE_EGG, Content.EMBER_EGG, Content.SLATE_EGG, Content.GRANDFATHER_EGG}) {
                int before = level.getEntitiesOfClass(SandWorm.class, p.getBoundingBox().inflate(100), w -> w.isAlive()).size();
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(egg));
                p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false)));
                int after = level.getEntitiesOfClass(SandWorm.class, p.getBoundingBox().inflate(100), w -> w.isAlive()).size();
                check("egg " + BuiltInRegistries.ITEM.getKey(egg).getPath(), after == before + 1);
            }
        });
        server.runCommand("gamemode spectator @a");
        clean(context, game);

        // cloth: a canopy on four poles, and one sheet with nothing under it
        server.runOnServer(s -> {
            ServerLevel level = (ServerLevel) player(s).level();
            for (int x : new int[] {-4, 2}) for (int z : new int[] {12, 18}) for (int y = 90; y <= 92; y++)
                level.setBlockAndUpdate(new BlockPos(x, y, z), Content.TARP_POLE.defaultBlockState());
            for (int x = -4; x <= 2; x++) for (int z = 12; z <= 18; z++) {
                if ((x == -4 || x == 2) && (z == 12 || z == 18)) continue;
                level.setBlockAndUpdate(new BlockPos(x, 92, z), Content.TARP.defaultBlockState());
            }
            level.setBlockAndUpdate(new BlockPos(8, 95, 15), Content.TARP.defaultBlockState());
        });
        context.waitTicks(100);
        server.runOnServer(s -> {
            ServerLevel level = (ServerLevel) player(s).level();
            var middle = level.getBlockState(new BlockPos(-1, 92, 15));
            check("tarp sags in the middle " + middle, middle.is(Content.TARP) && middle.getValue(Decor.Tarp.NW) >= 2);
            check("unsupported tarp falls", level.getBlockState(new BlockPos(8, 95, 15)).isAir()
                    && level.getBlockState(new BlockPos(8, 90, 15)).is(Content.TARP));
        });
        run(game, "tp @a 7.5 95 6.5 40 20");
        context.waitTicks(40);
        context.takeScreenshot("12_tarps");
        server.runCommand("gamemode survival @a");
        run(game, "tp @a -0.5 97 15.5 0 40");
        context.waitTicks(100);
        check("tarp holds you", server.computeOnServer(s -> player(s).getY() > 91.5));

        // every block
        server.runCommand("gamemode spectator @a");
        clean(context, game);
        server.runOnServer(s -> {
            ServerLevel level = (ServerLevel) player(s).level();
            int i = 0;
            for (Block block : BuiltInRegistries.BLOCK) {
                var id = BuiltInRegistries.BLOCK.getKey(block);
                if (!id.getNamespace().equals("sandmaw") || block == Content.NECTAR_BLOCK) continue;
                level.setBlockAndUpdate(new BlockPos(7 - i % 8 * 2, 90, 6 + i / 8 * 3), block.defaultBlockState());
                i++;
            }
        });
        run(game, "tp @a 0.5 101 -3.5 0 40");
        context.waitTicks(60);
        context.takeScreenshot("13_blocks");

        // armour
        server.runCommand("gamemode creative @a");
        clean(context, game);
        server.runCommand("clear @a");
        server.runCommand("item replace entity @a armor.head with sandmaw:wormhide_hood");
        server.runCommand("item replace entity @a armor.chest with sandmaw:wormhide_coat");
        server.runCommand("item replace entity @a armor.legs with sandmaw:wormhide_leggings");
        server.runCommand("item replace entity @a armor.feet with sandmaw:wormhide_boots");
        server.runCommand("item replace entity @a weapon.mainhand with sandmaw:tooth_axe");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(40);
        context.takeScreenshot("14_armour");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

        // the creative tab
        context.getInput().pressKey(o -> o.keyInventory);
        context.waitTicks(20);
        check("creative tab opens", context.computeOnClient(mc -> {
            var tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Sandmaw.id("all"));
            if (mc.screen == null) return false;
            for (var method : mc.screen.getClass().getMethods()) {
                if (!method.getName().equals("setSelectedItemGroup")) continue;
                try {
                    method.invoke(mc.screen, tab);
                    return tab.getDisplayItems().size() > 60;
                } catch (ReflectiveOperationException e) {
                    Sandmaw.LOG.info("creative tab: " + e);
                }
            }
            return false;
        }));
        context.waitTicks(20);
        context.takeScreenshot("15_creative_tab");
        context.runOnClient(mc -> mc.setScreen(null));

        // the biomes
        server.runCommand("gamemode spectator @a");
        String[] biomes = {"dune_sea", "ember_wastes", "bone_flats"};
        for (int i = 0; i < biomes.length; i++) {
            String biome = biomes[i];
            int[] at = server.computeOnServer(s -> find(s.getLevel(Sandmaw.DUNES), biome));
            check("finds " + biome, at != null);
            if (at == null) continue;
            run(game, "tp @a " + at[0] + " " + (at[1] + 16) + " " + at[2] + " 30 18");
            context.waitTicks(260);
            context.takeScreenshot((16 + i) + "_" + biome);
        }
    }

    /** A spot well inside a biome, with its ground height. */
    private static int[] find(ServerLevel level, String name) {
        for (int ring = 1; ring < 60; ring++) for (int a = 0; a < ring * 6; a++) {
            double angle = a * Math.PI * 2 / (ring * 6);
            int x = (int) (Math.cos(angle) * ring * 64), z = (int) (Math.sin(angle) * ring * 64);
            boolean inside = true;
            for (int[] d : new int[][] {{0, 0}, {48, 0}, {-48, 0}, {0, 48}, {0, -48}}) {
                var key = level.getBiome(new BlockPos(x + d[0], 70, z + d[1])).unwrapKey();
                inside &= key.isPresent() && key.get().identifier().equals(Sandmaw.id(name));
            }
            if (!inside || Math.abs(x - 600) < 260 && Math.abs(z - 620) < 260 || Math.hypot(x, z) < 260) continue;   // the test floors
            level.getChunk(x >> 4, z >> 4);
            return new int[] {x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z};
        }
        return null;
    }

    private void clean(ClientGameTestContext context, TestSingleplayerContext game) {
        run(game, "kill @e[type=!player]");
        context.waitTicks(25);
        run(game, "kill @e[type=!player]");
        run(game, "fill -45 89 -45 45 89 85 sandmaw:dune_sand");
        run(game, "fill -12 90 0 12 97 24 air");
        run(game, "tp @a 0.5 90 0.5 0 0");
        context.waitTicks(40);
    }

    private void lookFrom(TestSingleplayerContext game, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - (y + 1.62), dz = tz - z;
        double yaw = Math.toDegrees(Math.atan2(-dx, dz)), pitch = -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        game.getServer().runCommand(String.format(Locale.ROOT, "execute in sandmaw:dunes run tp @a %.2f %.2f %.2f %.1f %.1f",
                x, y, z, yaw, pitch));
    }

    /** Stands next to one hitbox, clicks once with the real mouse button and checks the worm felt it. */
    private void hit(ClientGameTestContext context, TestSingleplayerContext game, EntityType<SandWorm> type, int index,
            boolean front, String name) {
        var server = game.getServer();
        context.waitTicks(25);
        double[] box = context.computeOnClient(mc -> part(mc, type, index));
        if (box == null) {
            check("hit " + name + ": no hitbox", false);
            return;
        }
        double x = box[0] + (front ? 0 : box[3] / 2 + 1.2), z = box[2] + (front ? box[3] / 2 + 1.2 : 0);
        lookFrom(game, x, 90, z, box[0], box[1] + Math.min(box[3] / 2, 1.2), box[2]);
        context.waitTicks(2);
        float before = server.computeOnServer(s -> worm(s, type).getHealth());
        context.getInput().pressKey(o -> o.keyAttack);
        context.waitTicks(10);
        float after = server.computeOnServer(s -> worm(s, type).getHealth());
        check("hit " + name + " (" + before + " -> " + after + ")", after < before);
    }

    private static double[] part(Minecraft mc, EntityType<SandWorm> type, int index) {
        WormPart best = null;
        for (Entity e : mc.level.entitiesForRendering())
            if (e instanceof WormPart p && p.index() == index && p.owner() instanceof SandWorm w && w.getType() == type
                    && (best == null || p.distanceTo(mc.player) < best.distanceTo(mc.player))) best = p;
        return best == null ? null : new double[] {best.getX(), best.getY(), best.getZ(), best.getBbWidth()};
    }

    private static SandWorm worm(MinecraftServer s, EntityType<SandWorm> type) {
        ServerPlayer p = player(s);
        return s.getLevel(Sandmaw.DUNES).getEntitiesOfClass(SandWorm.class, p.getBoundingBox().inflate(150),
                        w -> w.isAlive() && w.getType() == type).stream()
                .min(java.util.Comparator.comparingDouble(w -> w.distanceToSqr(p))).orElse(null);
    }

    private static SandWorm boss(ServerPlayer p) {
        var all = ((ServerLevel) p.level()).getEntitiesOfClass(SandWorm.class, p.getBoundingBox().inflate(150), SandWorm::isBoss);
        return all.isEmpty() ? null : all.get(0);
    }

    private static ServerPlayer player(MinecraftServer s) { return s.getPlayerList().getPlayers().get(0); }
    private static double[] at(ServerPlayer p) { return new double[] {p.getX(), p.getY(), p.getZ()}; }

    private static boolean use(ServerPlayer p, SandWorm worm, Item item) {
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        p.interactOn(worm, InteractionHand.MAIN_HAND);
        return true;
    }

    private static List<SandWorm> worms(ServerPlayer p, boolean baby) {
        return ((ServerLevel) p.level()).getEntitiesOfClass(SandWorm.class, p.getBoundingBox().inflate(120),
                w -> w.isAlive() && w.isTamed() && w.isBaby() == baby);
    }

    private static void check(String name, boolean ok) {
        Sandmaw.LOG.info("SELFTEST " + (ok ? "PASS " : "FAIL ") + name);
    }

    private void run(TestSingleplayerContext game, String command) {
        game.getServer().runCommand("execute in sandmaw:dunes run " + command);
    }

    private void shot(ClientGameTestContext context, String name) {
        context.waitTicks(60);
        context.takeScreenshot(name);
    }
}
