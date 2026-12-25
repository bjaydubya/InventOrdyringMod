package inventorderingmod;

import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LayoutPlannerTest {
    private static final List<LayoutConfig.Pin> PINS = List.of(
            pin("hotbar", 1, "sword"), pin("hotbar", 2, "pickaxe with fortune"), pin("hotbar", 3, "axe"),
            pin("hotbar", 4, "shovel"), pin("hotbar", 5, "bow"), pin("hotbar", 8, "food"),
            pin("hotbar", 9, "firework_rocket"), pin("bottom", 1, "ender_chest"), pin("bottom", 2, "pickaxe with silk_touch"));

    private static HolderLookup.Provider registries;

    @BeforeAll
    static void start() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = VanillaRegistries.createWorldLookup();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(registries).forEach(pending -> pending.apply());
    }

    @Test
    void buildsTheScreenshotLayout() {
        List<ItemStack> inventory = empty();
        inventory.set(10, new ItemStack(Items.NETHERITE_SWORD));
        inventory.set(0, new ItemStack(Items.IRON_SWORD));
        inventory.set(11, new ItemStack(Items.NETHERITE_PICKAXE));
        inventory.set(12, new ItemStack(Items.DIAMOND_PICKAXE));
        inventory.set(13, new ItemStack(Items.NETHERITE_AXE));
        inventory.set(14, new ItemStack(Items.NETHERITE_SHOVEL));
        inventory.set(15, new ItemStack(Items.BOW));
        inventory.set(16, new ItemStack(Items.BREAD, 30));
        inventory.set(17, new ItemStack(Items.GOLDEN_CARROT, 21));
        inventory.set(18, new ItemStack(Items.COOKED_BEEF, 64));
        inventory.set(19, new ItemStack(Items.ENDER_CHEST, 2));
        inventory.set(20, new ItemStack(Items.FIREWORK_ROCKET, 51));
        inventory.set(21, new ItemStack(Items.FIREWORK_ROCKET, 20));
        inventory.set(5, new ItemStack(Items.TORCH, 6));

        List<ItemStack> result = press(inventory);

        assertItem(result, 0, Items.NETHERITE_SWORD, 1);
        assertItem(result, 1, Items.NETHERITE_PICKAXE, 1);
        assertItem(result, 2, Items.NETHERITE_AXE, 1);
        assertItem(result, 3, Items.NETHERITE_SHOVEL, 1);
        assertItem(result, 4, Items.BOW, 1);
        assertItem(result, 5, Items.TORCH, 6);
        assertTrue(result.get(6).isEmpty());
        assertItem(result, 7, Items.GOLDEN_CARROT, 21);
        assertItem(result, 8, Items.FIREWORK_ROCKET, 64);
        assertItem(result, 27, Items.ENDER_CHEST, 2);
        assertItem(result, 28, Items.DIAMOND_PICKAXE, 1);
        // Spare gear, then combat, then food with the best first.
        assertItem(result, 9, Items.IRON_SWORD, 1);
        assertItem(result, 10, Items.FIREWORK_ROCKET, 7);
        assertItem(result, 11, Items.COOKED_BEEF, 64);
        assertItem(result, 12, Items.BREAD, 30);
    }

    @Test
    void groupsComeInOrder() {
        List<ItemStack> mixed = List.of(new ItemStack(Items.LEATHER, 2), new ItemStack(Items.COBBLESTONE, 42),
                new ItemStack(Items.TORCH, 6), new ItemStack(Items.BREAD), new ItemStack(Items.ARROW, 2),
                new ItemStack(Items.SADDLE), new ItemStack(Items.STONE, 64), new ItemStack(Items.SHEARS), ItemStack.EMPTY);
        assertEquals(List.of(Items.SHEARS, Items.ARROW, Items.BREAD, Items.TORCH, Items.COBBLESTONE, Items.STONE,
                Items.LEATHER, Items.SADDLE, Items.AIR), sort(mixed).stream().map(ItemStack::getItem).toList());
    }

    private static LayoutConfig.Pin pin(String row, int column, String text) {
        return LayoutConfig.Pin.parse(row, column, text).orElseThrow();
    }

    @Test
    void searchFindsItemsByNameAndId() {
        ItemSearch search = new ItemSearch(Map.of());
        List<String> arrows = search.find("arrow").stream().map(ItemSearch.Entry::text).toList();
        assertEquals("arrow", arrows.getFirst());
        assertTrue(arrows.containsAll(List.of("spectral_arrow", "tipped_arrow")));
        assertEquals("ender_pearl", search.find("ender pe").getFirst().text());
        assertEquals("pickaxe with fortune", search.find("fortune").getFirst().text());
        assertTrue(search.find("zzz").isEmpty());
        assertTrue(search.find("").size() > 1000);
        // Whatever the list offers must be accepted by the box.
        assertTrue(search.find("").stream().allMatch(entry -> LayoutConfig.isValid(entry.text(), null)));
        assertTrue(LayoutConfig.isValid("Ender Pearl", null));
        assertTrue(!search.icon("pickaxe with efficiency").isEmpty());
    }

    @Test
    void copyingDescribesWhatIsInTheSlot() {
        assertEquals("", Category.describe(ItemStack.EMPTY, "sword"));
        assertEquals("sword", Category.describe(new ItemStack(Items.IRON_SWORD), ""));
        assertEquals("pickaxe", Category.describe(new ItemStack(Items.IRON_PICKAXE), "pickaxe with fortune"));
        assertEquals("pickaxe with silk_touch", Category.describe(enchanted(Enchantments.SILK_TOUCH, 1), "pickaxe with fortune"));
        assertEquals("pickaxe with efficiency", Category.describe(enchanted(Enchantments.EFFICIENCY, 5), "pickaxe with efficiency"));
        assertEquals("arrow", Category.describe(new ItemStack(Items.ARROW, 5), "torch"));
        assertEquals("golden_carrot", Category.describe(new ItemStack(Items.GOLDEN_CARROT), ""));
        assertEquals("food", Category.describe(new ItemStack(Items.GOLDEN_CARROT), "food"));
    }

    @Test
    void blankSettingsLeaveTheHotbarAlone() {
        List<ItemStack> inventory = empty();
        inventory.set(3, new ItemStack(Items.BREAD));
        inventory.set(20, new ItemStack(Items.NETHERITE_SWORD));
        List<ItemStack> result = LayoutPlanner.arrange(inventory, LayoutConfig.blank().slots(), LayoutPlannerTest::sort);
        assertItem(result, 3, Items.BREAD, 1);
        assertItem(result, 9, Items.NETHERITE_SWORD, 1);
    }

    @Test
    void settingsTextSurvivesARoundTrip() {
        for (LayoutConfig.Pin pin : PINS) {
            assertEquals(pin, LayoutConfig.Pin.parse(pin.row(), pin.column(), pin.text()).orElseThrow());
            assertTrue(LayoutConfig.isValid(pin.text(), null));
        }
        assertTrue(LayoutConfig.Pin.parse("top", 1, " ").isEmpty());
        assertTrue(!LayoutConfig.isValid("pickaxxe", null));
        assertTrue(!LayoutConfig.isValid("pickaxe with fortun", null));
        assertTrue(!LayoutConfig.isValid("pickaxe with !", null));
        assertTrue(!LayoutConfig.isValid("food with fortune", null));
        assertTrue(LayoutConfig.isValid("Pickaxe with Silk Touch", null));
        assertTrue(LayoutConfig.isValid("pickaxe with minecraft:fortune", null));
        assertTrue(LayoutConfig.isValid("pickaxe with othermod:magnet", null));
    }

    @Test
    void secondPressDoesNothing() {
        Random random = new Random(7);
        for (int i = 0; i < 300; i++) {
            List<ItemStack> once = press(random(random, 20));
            assertSame(once, press(once), "run " + i);
        }
    }

    @Test
    void equalToolsStayPutAsTheyWear() {
        List<ItemStack> inventory = empty();
        ItemStack worn = new ItemStack(Items.NETHERITE_SWORD);
        worn.setDamageValue(500);
        inventory.set(0, worn);
        inventory.set(9, new ItemStack(Items.NETHERITE_SWORD));
        assertEquals(500, press(inventory).get(0).getDamageValue());
    }

    @Test
    void fortuneGoesToTheHotbarAndSilkTouchToTheBackupSlot() {
        List<ItemStack> inventory = empty();
        ItemStack silk = enchanted(Enchantments.SILK_TOUCH, 1);
        silk.enchant(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY), 5);
        inventory.set(1, silk);
        inventory.set(28, enchanted(Enchantments.FORTUNE, 3));
        inventory.set(30, new ItemStack(Items.NETHERITE_PICKAXE));
        List<ItemStack> result = press(inventory);
        assertTrue(ItemStack.matches(inventory.get(28), result.get(1)));
        assertTrue(ItemStack.matches(silk, result.get(28)));
    }

    private static ItemStack enchanted(ResourceKey<Enchantment> enchantment, int level) {
        ItemStack stack = new ItemStack(Items.NETHERITE_PICKAXE);
        stack.enchant(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), level);
        return stack;
    }

    @Test
    void plainRocketsBeatExplodingOnes() {
        List<ItemStack> inventory = empty();
        ItemStack exploding = new ItemStack(Items.FIREWORK_ROCKET, 64);
        exploding.set(DataComponents.FIREWORKS, new Fireworks(3, List.of(
                net.minecraft.world.item.component.FireworkExplosion.DEFAULT)));
        ItemStack plain = new ItemStack(Items.FIREWORK_ROCKET, 5);
        plain.set(DataComponents.FIREWORKS, new Fireworks(1, List.of()));
        inventory.set(8, exploding);
        inventory.set(9, plain);
        assertEquals(5, press(inventory).get(8).getCount());
    }

    /** No random inventory, however full, may lose, create or strand an item. */
    @Test
    void neverLosesItems() {
        Random random = new Random(42);
        int most = 0;
        for (int i = 0; i < 20000; i++) {
            List<ItemStack> before = random(random, random.nextInt(37));
            List<ItemStack> wanted = arrange(before);
            assertEquals(count(before), count(wanted), "run " + i);
            most = Math.max(most, ClickPlan.between(before, wanted).orElseThrow().size());
        }
        System.out.println("Most clicks in one press: " + most);
    }

    private static List<ItemStack> press(List<ItemStack> before) {
        List<ItemStack> wanted = arrange(before);
        // A plan is only returned when its clicks give exactly the wanted result.
        assertTrue(ClickPlan.between(before, wanted).isPresent());
        return wanted;
    }

    private static List<ItemStack> arrange(List<ItemStack> before) {
        return LayoutPlanner.arrange(before, PINS, LayoutPlannerTest::sort);
    }

    /** Without a world there is no creative menu, so ties fall back to the name. */
    private static List<ItemStack> sort(List<ItemStack> stacks) {
        return Sorter.sort(stacks, Map.of());
    }

    private static List<ItemStack> random(Random random, int filled) {
        Item[] items = {Items.NETHERITE_SWORD, Items.IRON_SWORD, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE,
                Items.IRON_AXE, Items.DIAMOND_SHOVEL, Items.BOW, Items.GOLDEN_CARROT, Items.COOKED_BEEF, Items.BREAD,
                Items.FIREWORK_ROCKET, Items.ENDER_CHEST, Items.ENDER_PEARL, Items.ARROW, Items.TORCH, Items.COAL,
                Items.LEATHER, Items.BONE, Items.CHEST, Items.SHEARS};
        List<ItemStack> result = empty();
        for (int i = 0; i < filled; i++) {
            ItemStack stack = new ItemStack(items[random.nextInt(items.length)]);
            if (stack.isStackable()) {
                stack.setCount(random.nextInt(3) == 0 ? stack.getMaxStackSize() : 1 + random.nextInt(stack.getMaxStackSize()));
            } else if (stack.isDamageableItem()) {
                stack.setDamageValue(random.nextInt(100));
            }
            result.set(i, stack);
        }
        Collections.shuffle(result, random);
        return result;
    }

    private static Map<String, Integer> count(List<ItemStack> stacks) {
        Map<String, Integer> total = new HashMap<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                total.merge(stack.getItem() + "/" + stack.getDamageValue(), stack.getCount(), Integer::sum);
            }
        }
        return total;
    }

    private static void assertSame(List<ItemStack> expected, List<ItemStack> actual, String message) {
        for (int i = 0; i < 36; i++) {
            assertTrue(ItemStack.matches(expected.get(i), actual.get(i)), message + ", slot " + i);
        }
    }

    private static void assertItem(List<ItemStack> stacks, int slot, Item item, int count) {
        assertEquals(item, stacks.get(slot).getItem(), "slot " + slot);
        assertEquals(count, stacks.get(slot).getCount(), "slot " + slot);
    }

    private static List<ItemStack> empty() {
        return new ArrayList<>(Collections.nCopies(36, ItemStack.EMPTY));
    }
}
