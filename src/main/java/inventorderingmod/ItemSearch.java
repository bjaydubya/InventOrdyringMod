package inventorderingmod;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Everything a slot can be set to, found by name or id. */
final class ItemSearch {
    /** @param text what goes in the slot's box, such as "pickaxe with fortune" or "ender_pearl" */
    record Entry(String text, String name, ItemStack icon) {
    }

    private final List<Entry> entries = new ArrayList<>();

    /** @param creativeOrder may be empty, which lists the items in the order the game registers them */
    ItemSearch(Map<Item, Integer> creativeOrder) {
        add("sword", "Best sword", Items.NETHERITE_SWORD);
        add("pickaxe", "Best pickaxe", Items.NETHERITE_PICKAXE);
        add("pickaxe with fortune", "Best pickaxe, Fortune first", Items.NETHERITE_PICKAXE);
        add("pickaxe with silk_touch", "Best pickaxe, Silk Touch first", Items.NETHERITE_PICKAXE);
        add("axe", "Best axe", Items.NETHERITE_AXE);
        add("shovel", "Best shovel", Items.NETHERITE_SHOVEL);
        add("hoe", "Best hoe", Items.NETHERITE_HOE);
        add("spear", "Best spear", Items.NETHERITE_SPEAR);
        add("food", "Best food", Items.GOLDEN_CARROT);
        BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR)
                .sorted(Comparator.comparing(item -> creativeOrder.getOrDefault(item, Integer.MAX_VALUE)))
                .forEach(item -> {
                    Identifier id = BuiltInRegistries.ITEM.getKey(item);
                    ItemStack icon = icon(item);
                    entries.add(new Entry(id.getNamespace().equals("minecraft") ? id.getPath() : id.toString(),
                            (icon.isEmpty() ? Component.translatable(item.getDescriptionId()) : item.getName(icon)).getString(), icon));
                });
    }

    private void add(String text, String name, Item icon) {
        entries.add(new Entry(text, name, icon(icon)));
    }

    /** Empty on the title screen, because the game only sets items up once a world loads. */
    private static ItemStack icon(Item item) {
        return item.builtInRegistryHolder().areComponentsBound() ? new ItemStack(item) : ItemStack.EMPTY;
    }

    /** Closest matches first. Blank finds everything. */
    List<Entry> find(String query) {
        String wanted = plain(query);
        return entries.stream().filter(entry -> rank(entry, wanted) < 4)
                .sorted(Comparator.comparing(entry -> rank(entry, wanted))).toList();
    }

    ItemStack icon(String text) {
        String wanted = plain(text);
        return entries.stream().filter(entry -> plain(entry.text()).equals(wanted)).findFirst()
                .or(() -> LayoutConfig.Pin.parse("hotbar", 1, text).filter(pin -> pin.prefer() != null)
                        .flatMap(pin -> entries.stream().filter(entry -> entry.text().equals(pin.item())).findFirst()))
                .map(Entry::icon).orElse(ItemStack.EMPTY);
    }

    private static int rank(Entry entry, String wanted) {
        return Math.min(rank(plain(entry.text()), wanted), rank(plain(entry.name()), wanted));
    }

    private static int rank(String name, String wanted) {
        if (name.equals(wanted) || wanted.isEmpty()) {
            return 0;
        }
        if (name.startsWith(wanted)) {
            return 1;
        }
        if ((" " + name).contains(" " + wanted)) {
            return 2;
        }
        for (String word : wanted.split(" ")) {
            if (!name.contains(word)) {
                return 4;
            }
        }
        return 3;
    }

    private static String plain(String text) {
        return text.toLowerCase(Locale.ROOT).replace('_', ' ').replace("minecraft:", "").trim();
    }
}
