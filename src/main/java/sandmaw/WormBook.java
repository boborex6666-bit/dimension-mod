package sandmaw;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import sandmaw.entity.SandWorm;

/** Saved per world: every tamed worm, and where each player left from. */
public final class WormBook {
    private static Properties data;

    public record Entry(String id, String owner, String type, String entity, boolean harness, boolean baby) {
        String label() {
            String name = type.contains("ember") ? "Ember Worm" : type.contains("slate") ? "Slate Worm" : "Dune Worm";
            return (baby ? "Baby " : "") + name + " #" + id.substring(0, 4) + (harness ? " (harnessed)" : "");
        }
        String pack() { return owner + "," + type + "," + entity + "," + harness + "," + baby; }
    }

    record Spot(ServerLevel level, double x, double y, double z) {}

    static void forget() { data = null; }

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("sandmaw.properties");
    }

    private static Properties data(MinecraftServer server) {
        if (data == null) {
            data = new Properties();
            if (Files.exists(file(server))) {
                try (Reader r = Files.newBufferedReader(file(server))) { data.load(r); }
                catch (IOException e) { Sandmaw.LOG.warn("Could not read worm book", e); }
            }
        }
        return data;
    }

    private static void save(MinecraftServer server) {
        try (Writer w = Files.newBufferedWriter(file(server))) { data.store(w, null); }
        catch (IOException e) { Sandmaw.LOG.warn("Could not save worm book", e); }
    }

    public static Entry get(MinecraftServer server, String id) {
        String v = data(server).getProperty("worm." + id);
        if (v == null) return null;
        String[] s = v.split(",");
        return new Entry(id, s[0], s[1], s[2], Boolean.parseBoolean(s[3]), Boolean.parseBoolean(s[4]));
    }

    public static void put(MinecraftServer server, Entry e) {
        if (e.pack().equals(data(server).getProperty("worm." + e.id()))) return;
        data(server).setProperty("worm." + e.id(), e.pack());
        save(server);
    }

    public static void remove(MinecraftServer server, String id) {
        if (data(server).remove("worm." + id) != null) save(server);
    }

    /** True once per player and world. */
    static boolean firstVisit(MinecraftServer server, ServerPlayer p) {
        if (data(server).putIfAbsent("guide." + p.getStringUUID(), "1") != null) return false;
        save(server);
        return true;
    }

    static List<Entry> owned(MinecraftServer server, ServerPlayer p) {
        List<Entry> out = new ArrayList<>();
        for (String key : new TreeSet<>(data(server).stringPropertyNames())) {
            if (!key.startsWith("worm.")) continue;
            Entry e = get(server, key.substring(5));
            if (e.owner().equals(p.getStringUUID())) out.add(e);
        }
        return out;
    }

    /** Moves a loaded worm, or re-creates one that is in an unloaded chunk (the old copy removes itself). */
    static void summon(ServerLevel level, Entry entry, double x, double y, double z) {
        Entry e = get(level.getServer(), entry.id());
        if (e == null) return;
        Entity existing = level.getEntity(UUID.fromString(e.entity()));
        if (existing instanceof SandWorm worm) {
            worm.ejectPassengers();
            worm.teleportTo(x, y, z);
            return;
        }
        EntityType<SandWorm> type = e.type().contains("ember") ? Content.EMBER_WORM
                : e.type().contains("slate") ? Content.SLATE_WORM : Content.DUNE_WORM;
        SandWorm worm = type.create(level, EntitySpawnReason.EVENT);
        if (worm == null) return;
        worm.snapTo(x, y, z, 0, 0);
        worm.restore(e);
        level.addFreshEntity(worm);
        put(level.getServer(), new Entry(e.id(), e.owner(), e.type(), worm.getStringUUID(), e.harness(), e.baby()));
    }

    static void setHome(MinecraftServer server, ServerPlayer p) {
        String dim = p.level().dimension() == Level.NETHER ? "nether" : p.level().dimension() == Level.END ? "end" : "over";
        data(server).setProperty("home." + p.getStringUUID(), dim + "," + p.getX() + "," + p.getY() + "," + p.getZ());
        save(server);
    }

    static Spot home(MinecraftServer server, ServerPlayer p) {
        String v = data(server).getProperty("home." + p.getStringUUID());
        if (v != null) {
            String[] s = v.split(",");
            ServerLevel level = server.getLevel(s[0].equals("nether") ? Level.NETHER : s[0].equals("end") ? Level.END : Level.OVERWORLD);
            if (level != null) return new Spot(level, Double.parseDouble(s[1]), Double.parseDouble(s[2]), Double.parseDouble(s[3]));
        }
        BlockPos spawn = new BlockPos(0, 100, 0);
        return new Spot(server.overworld(), spawn.getX(), spawn.getY(), spawn.getZ());
    }
}
