package inventorderingmod;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Orders everything that has no fixed slot: grouped by what it is for, then best first or in creative menu order. */
final class Sorter {
    /** In the order they appear in the inventory. */
    enum Group { GEAR, COMBAT, FOOD, UTILITY, BLOCKS, MATERIALS, OTHER }

    /** Gear is ordered by the first of these its id ends with, then best first. */
    private static final List<String> GEAR_ORDER = List.of(
            "sword", "pickaxe", "axe", "shovel", "hoe", "spear", "bow", "crossbow", "trident", "mace",
            "helmet", "chestplate", "leggings", "boots", "elytra", "shield");
    private static final Set<String> COMBAT = Set.of(
            "snowball", "wind_charge", "fire_charge", "firework_rocket", "end_crystal", "tnt");
    private static final Set<String> UTILITY = Set.of(
            "ender_pearl", "ender_eye", "chest", "trapped_chest", "ender_chest", "barrel", "hopper", "ladder",
            "scaffolding", "crafting_table", "furnace", "blast_furnace", "smoker", "anvil", "campfire",
            "soul_campfire", "compass", "recovery_compass", "clock", "map", "filled_map", "lead", "name_tag",
            "minecart", "spyglass", "goat_horn", "experience_bottle");
    private static final List<String> UTILITY_ENDINGS = List.of(
            "torch", "lantern", "bucket", "shulker_box", "bundle", "_bed", "_boat", "_raft", "_minecart", "rail");
    /** These place something in the world, but people carry them as materials. */
    private static final Set<String> NOT_BLOCKS = Set.of("redstone", "string", "nether_wart", "cocoa_beans");

    private Sorter() {
    }

    /** Returns a list of the same size, with part stacks combined and empty slots at the end. */
    static List<ItemStack> sort(List<ItemStack> stacks, Map<Item, Integer> creativeOrder) {
        return sort(stacks, order(creativeOrder));
    }

    static List<ItemStack> sort(List<ItemStack> stacks, Comparator<ItemStack> order) {
        List<ItemStack> result = new ArrayList<>();
        for (ItemStack stack : stacks) {
            addCombined(result, stack.copy());
        }
        result.sort(order);
        while (result.size() < stacks.size()) {
            result.add(ItemStack.EMPTY);
        }
        return result;
    }

    static Group group(ItemStack stack) {
        String id = path(stack);
        if (stack.isDamageableItem()) {
            return Group.GEAR;
        }
        if (COMBAT.contains(id) || id.endsWith("arrow") || stack.has(DataComponents.POTION_CONTENTS)
                || stack.has(DataComponents.DEATH_PROTECTION)) {
            return Group.COMBAT;
        }
        if (stack.has(DataComponents.FOOD)) {
            return Group.FOOD;
        }
        if (UTILITY.contains(id) || UTILITY_ENDINGS.stream().anyMatch(id::endsWith)) {
            return Group.UTILITY;
        }
        if (stack.getItem() instanceof BlockItem && !NOT_BLOCKS.contains(id) && !id.endsWith("_seeds")) {
            return Group.BLOCKS;
        }
        return stack.isStackable() ? Group.MATERIALS : Group.OTHER;
    }

    static Comparator<ItemStack> order(Map<Item, Integer> creativeOrder) {
        return Comparator.comparing(Sorter::group)
                .thenComparing((a, b) -> switch (group(a)) {
                    case GEAR -> Comparator.comparingInt(Sorter::gearType)
                            .thenComparing((x, y) -> bestFirst("gear", x, y)).compare(a, b);
                    case FOOD -> bestFirst("food", a, b);
                    default -> 0;
                })
                // Items the creative menu doesn't list go last in their group.
                .thenComparing(stack -> creativeOrder.getOrDefault(stack.getItem(), Integer.MAX_VALUE))
                .thenComparing(stack -> stack.getItem().getName(stack).getString(), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Sorter::id)
                .thenComparing(ItemStack::getCount, Comparator.reverseOrder())
                .thenComparing(ItemStack::getDamageValue)
                // Last resort, so the same items always end up in the same order.
                .thenComparing(stack -> stack.getComponentsPatch().toString());
    }

    private static int bestFirst(String kind, ItemStack a, ItemStack b) {
        return Arrays.compare(Category.score(kind, null, b), Category.score(kind, null, a));
    }

    private static int gearType(ItemStack stack) {
        String id = path(stack);
        for (int i = 0; i < GEAR_ORDER.size(); i++) {
            String type = GEAR_ORDER.get(i);
            if (id.equals(type) || id.endsWith("_" + type)) {
                return i;
            }
        }
        return GEAR_ORDER.size();
    }

    private static void addCombined(List<ItemStack> result, ItemStack stack) {
        for (ItemStack other : result) {
            if (!stack.isEmpty() && stack.isStackable() && ItemStack.isSameItemSameComponents(other, stack)) {
                int moved = Math.min(stack.getCount(), Math.max(0, other.getMaxStackSize() - other.getCount()));
                other.grow(moved);
                stack.shrink(moved);
            }
        }
        if (!stack.isEmpty()) {
            result.add(stack);
        }
    }

    private static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    static String path(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }
}
