package inventorderingmod;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.List;
import java.util.Set;

/** Decides which stacks fit a layout slot, and which of them is best. */
final class Category {
    private static final List<String> TIERS =
            List.of("wooden", "golden", "stone", "copper", "iron", "diamond", "netherite");
    private static final Set<String> TOOLS = Set.of("sword", "pickaxe", "axe", "shovel", "hoe", "spear");
    /** Foods that are risky or have a side effect you would not want by default. */
    private static final Set<String> NEVER_BEST = Set.of(
            "rotten_flesh", "spider_eye", "poisonous_potato", "pufferfish", "chicken",
            "suspicious_stew", "chorus_fruit", "golden_apple", "enchanted_golden_apple");

    private Category() {
    }

    /** @param item a tool type such as "pickaxe", the word "food", or a plain item id such as "ender_chest" */
    static boolean matches(String item, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        String path = path(stack);
        if (TOOLS.contains(item)) {
            return TIERS.stream().anyMatch(tier -> path.equals(tier + "_" + item));
        }
        if (item.equals("food")) {
            return stack.has(DataComponents.FOOD) && !NEVER_BEST.contains(path);
        }
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return id.equals(item.contains(":") ? item : "minecraft:" + item);
    }

    /**
     * What to type in a slot's box to keep this kind of item there. Tools become "the best one", so the slot still
     * works after an upgrade.
     *
     * @param before what the box says now, which stays when it already fits
     */
    static String describe(ItemStack stack, String before) {
        if (stack.isEmpty()) {
            return "";
        }
        LayoutConfig.Pin pin = LayoutConfig.Pin.parse("hotbar", 1, before).orElse(null);
        boolean fits = pin != null && matches(pin.item(), stack);
        String path = path(stack);
        for (String tool : TOOLS) {
            if (matches(tool, stack)) {
                if (fits && pin.prefer() != null && hasEnchantment(stack, pin.prefer())) {
                    return before;
                }
                for (String enchantment : List.of("fortune", "silk_touch")) {
                    if (tool.equals("pickaxe") && hasEnchantment(stack, enchantment)) {
                        return tool + " with " + enchantment;
                    }
                }
                return tool;
            }
        }
        if (fits) {
            return before;
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals("minecraft") ? path : id.toString();
    }

    private static boolean hasEnchantment(ItemStack stack, String enchantment) {
        String id = enchantment.contains(":") ? enchantment : "minecraft:" + enchantment;
        return EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet().stream()
                .anyMatch(entry -> entry.getKey().getRegisteredName().equals(id));
    }

    static boolean isKnown(String item) {
        if (TOOLS.contains(item) || item.equals("food")) {
            return true;
        }
        Identifier id = Identifier.tryParse(item);
        return id != null && BuiltInRegistries.ITEM.containsKey(id);
    }

    /**
     * Whether an enchantment exists and can go on what the slot holds, so that a typo isn't quietly ignored.
     *
     * @param world the enchantments of the world being played, or null outside one, where only the name can be checked
     */
    static boolean isKnownEnchantment(String item, String enchantment, HolderLookup.Provider world) {
        Identifier id = Identifier.tryParse(enchantment);
        if (id == null) {
            return false;
        }
        HolderLookup.Provider registries = world == null ? VanillaEnchantments.REGISTRIES : world;
        var found = registries.lookupOrThrow(Registries.ENCHANTMENT).get(ResourceKey.create(Registries.ENCHANTMENT, id));
        if (found.isEmpty()) {
            // Other mods and servers bring their own, which may just not be here right now.
            return !id.getNamespace().equals("minecraft");
        }
        if (item.equals("food")) {
            return false;
        }
        if (world == null) {
            return true; // Items aren't set up on the title screen, so what fits can't be checked.
        }
        ItemStack example = new ItemStack(BuiltInRegistries.ITEM.getValue(
                Identifier.parse(TOOLS.contains(item) ? "netherite_" + item : item)));
        // Books keep enchantments they can't use themselves.
        return example.is(Items.ENCHANTED_BOOK) || found.get().value().isSupportedItem(example);
    }

    /** Takes a moment to load, so only when it is needed. */
    private static final class VanillaEnchantments {
        static final HolderLookup.Provider REGISTRIES = VanillaRegistries.createWorldLookup();
    }

    /** Higher is better. Compared left to right. */
    static double[] score(String item, String prefer, ItemStack stack) {
        if (item.equals("food")) {
            FoodProperties food = stack.get(DataComponents.FOOD);
            return new double[]{food.saturation(), food.nutrition(), stack.getCount()};
        }
        Fireworks fireworks = stack.get(DataComponents.FIREWORKS);
        if (fireworks != null) {
            // Rockets with stars hurt you when used to boost an elytra, so plain ones win.
            return new double[]{fireworks.explosions().isEmpty() ? 1 : 0, fireworks.flightDuration(), stack.getCount()};
        }
        String path = path(stack);
        int tier = TIERS.indexOf(path.contains("_") ? path.substring(0, path.indexOf('_')) : "");
        double preferred = 0;
        double levels = 0;
        for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet()) {
            String id = entry.getKey().getRegisteredName();
            if (prefer != null && id.equals(prefer.contains(":") ? prefer : "minecraft:" + prefer)) {
                preferred = 1;
            }
            levels += id.endsWith("_curse") ? -entry.getIntValue() : entry.getIntValue();
        }
        return new double[]{tier, preferred, levels, stack.isStackable() ? stack.getCount() : 0};
    }

    static double remainingDurability(ItemStack stack) {
        return stack.isDamageableItem() ? stack.getMaxDamage() - stack.getDamageValue() : 0;
    }

    private static String path(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }
}
