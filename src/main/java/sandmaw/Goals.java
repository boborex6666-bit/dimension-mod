package sandmaw;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Awards the advancements the game cannot work out for itself. */
public final class Goals {
    public static void grant(Player player, String name) {
        if (!(player instanceof ServerPlayer p)) return;
        var holder = p.level().getServer().getAdvancements().get(Sandmaw.id(name));
        if (holder != null) p.getAdvancements().award(holder, "done");
    }
}
