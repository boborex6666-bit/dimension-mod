package sandmaw;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/** The field guide every player gets the first time they join a world with the mod. */
public final class GuideBook {
    private static final int PAGES = 12;   // the text is book.sandmaw.N in the language file

    public static ItemStack create() {
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int i = 0; i < PAGES; i++) pages.add(Filterable.passThrough(Component.translatable("book.sandmaw." + i)));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT,
                new WrittenBookContent(Filterable.passThrough("Sandmaw Guide"), "A dune wanderer", 0, pages, true));
        return book;
    }

    static void welcome(ServerPlayer player) {
        var server = player.level().getServer();
        if (!WormBook.firstVisit(server, player)) return;
        player.getInventory().placeItemBackInInventory(create());
        player.sendSystemMessage(Component.literal("Sandmaw: a field guide has been added to your inventory."));
    }
}
