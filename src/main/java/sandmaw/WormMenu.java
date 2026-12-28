package sandmaw;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/** A chest screen used as a pick list. Nothing can be taken out of it. */
final class WormMenu extends ChestMenu {
    private final List<WormBook.Entry> entries;

    private WormMenu(int id, Inventory inv, SimpleContainer box, List<WormBook.Entry> entries) {
        super(MenuType.GENERIC_9x3, id, inv, box, 3);
        this.entries = entries;
    }

    static WormMenu create(int id, Inventory inv, List<WormBook.Entry> entries) {
        SimpleContainer box = new SimpleContainer(27);
        for (int i = 0; i < Math.min(27, entries.size()); i++) {
            WormBook.Entry e = entries.get(i);
            ItemStack icon = new ItemStack(e.type().contains("ember") ? Content.EMBER_PAIL
                    : e.type().contains("slate") ? Content.SLATE_PAIL : Content.DUNE_PAIL);
            icon.set(DataComponents.CUSTOM_NAME, Component.literal(e.label()));
            box.setItem(i, icon);
        }
        return new WormMenu(id, inv, box, entries);
    }

    @Override public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot >= 0 && slot < Math.min(27, entries.size()) && player instanceof ServerPlayer p) {
            p.closeContainer();
            Gear.Thumper.call(p, entries.get(slot));
        }
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
