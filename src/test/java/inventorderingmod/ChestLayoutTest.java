package inventorderingmod;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChestLayoutTest {
    private static List<Item> everything;

    @BeforeAll
    static void start() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup())
                .forEach(pending -> pending.apply());
        everything = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).toList();
    }

    /** No chest, however full, may lose, create or strand an item, in any layout. */
    @Test
    void neverLosesItems() {
        Random random = new Random(42);
        int most = 0;
        for (int run = 0; run < 12000; run++) {
            int size = run % 2 == 0 ? 27 : 54;
            // Every third chest is completely full, and every third nearly so.
            int filled = switch (run % 3) {
                case 0 -> size;
                case 1 -> size - 1 - random.nextInt(4);
                default -> random.nextInt(size + 1);
            };
            List<ItemStack> before = random(random, size, filled);
            for (ChestLayout layout : ChestLayout.values()) {
                List<ItemStack> wanted = arrange(layout, before);
                String message = layout + ", run " + run;
                assertEquals(size, wanted.size(), message);
                assertEquals(count(before), count(wanted), message);
                // A plan is only returned when its clicks give exactly the wanted result.
                most = Math.max(most, ClickPlan.between(before, wanted).orElseThrow().size());
                List<ItemStack> again = arrange(layout, wanted);
                for (int slot = 0; slot < size; slot++) {
                    assertTrue(ItemStack.matches(wanted.get(slot), again.get(slot)), message + ", slot " + slot);
                }
            }
        }
        System.out.println("Most clicks for one chest: " + most);
    }

    /** What keeps items safe if a layout is ever wrong: no clicks at all. */
    @Test
    void refusesALayoutThatDropsAnItem() {
        List<ItemStack> before = chest(27, Items.STONE, Items.BREAD);
        List<ItemStack> wrong = chest(27, Items.STONE);
        assertTrue(ClickPlan.between(before, wrong).isEmpty());
    }

    @Test
    void groupsStartOnTheirOwnRow() {
        List<ItemStack> result = arrange(ChestLayout.ROWS,
                chest(54, Items.COAL, Items.STONE, Items.BREAD, Items.IRON_SWORD, Items.TORCH, Items.BOW));
        assertEquals(Items.IRON_SWORD, result.get(0).getItem());
        assertEquals(Items.BOW, result.get(1).getItem());
        assertEquals(Items.BREAD, result.get(9).getItem());
        assertEquals(Items.TORCH, result.get(18).getItem());
        assertEquals(Items.STONE, result.get(27).getItem());
        assertEquals(Items.COAL, result.get(36).getItem());
    }

    /** Seven groups in six rows: only the two smallest neighbors share. */
    @Test
    void smallestNeighborsShareWhenRowsRunOut() {
        List<ItemStack> result = arrange(ChestLayout.ROWS, chest(54, Items.IRON_SWORD, Items.BOW, Items.SHIELD,
                Items.ARROW, Items.BREAD, Items.TORCH, Items.LADDER, Items.CLOCK, Items.STONE, Items.DIRT, Items.COAL,
                Items.STICK, Items.SADDLE));
        assertEquals(Items.IRON_SWORD, result.get(0).getItem());
        assertEquals(Items.ARROW, result.get(9).getItem());
        assertEquals(Items.BREAD, result.get(10).getItem());
        assertEquals(Sorter.Group.UTILITY, Sorter.group(result.get(18)));
        assertEquals(Sorter.Group.BLOCKS, Sorter.group(result.get(27)));
        assertEquals(Sorter.Group.MATERIALS, Sorter.group(result.get(36)));
        assertEquals(Items.SADDLE, result.get(45).getItem());
    }

    @Test
    void materials() {
        Map<Item, Material> expected = Map.ofEntries(
                Map.entry(Items.DARK_OAK_PLANKS, Material.DARK_OAK), Map.entry(Items.STRIPPED_OAK_LOG, Material.OAK),
                Map.entry(Items.COBBLESTONE, Material.STONE), Map.entry(Items.STONE_BRICKS, Material.STONE),
                Map.entry(Items.END_STONE_BRICKS, Material.END_STONE), Map.entry(Items.NETHER_BRICKS, Material.NETHER_BRICK),
                Map.entry(Items.BRICKS, Material.BRICK), Map.entry(Items.DEEPSLATE_IRON_ORE, Material.IRON),
                Map.entry(Items.RED_SANDSTONE, Material.RED_SANDSTONE), Map.entry(Items.REDSTONE, Material.REDSTONE),
                Map.entry(Items.GOLDEN_CARROT, Material.GOLD), Map.entry(Items.WATER_BUCKET, Material.IRON),
                Map.entry(Items.GLOWSTONE, Material.OTHER), Map.entry(Items.BREAD, Material.OTHER));
        expected.forEach((item, material) -> assertEquals(material, Material.of(new ItemStack(item)), item.toString()));
    }

    @Test
    void shades() {
        Map<Integer, Shade> expected = Map.ofEntries(
                Map.entry(0xFFFFFF, Shade.WHITE), Map.entry(0x707070, Shade.GRAY), Map.entry(0x191919, Shade.BLACK),
                Map.entry(0x993333, Shade.RED), Map.entry(0xD87F33, Shade.ORANGE), Map.entry(0xE5E533, Shade.YELLOW),
                Map.entry(0x667F33, Shade.GREEN), Map.entry(0x4C7F99, Shade.BLUE), Map.entry(0x334CB2, Shade.BLUE),
                Map.entry(0x7F3FB2, Shade.PURPLE), Map.entry(0xF27FA5, Shade.PINK), Map.entry(0x8F7748, Shade.BROWN),
                Map.entry(0x664C33, Shade.BROWN), Map.entry(0x5CDBD5, Shade.CYAN));
        expected.forEach((rgb, shade) -> assertEquals(shade, Shade.of(rgb), Integer.toHexString(rgb)));
        assertEquals(Shade.BLUE, Shade.named("light_blue_wool").orElseThrow());
        assertTrue(Shade.named("redstone").isEmpty());
        assertEquals(Shade.YELLOW, Shade.of(Material.of(new ItemStack(Items.GOLDEN_CARROT))).orElseThrow());
        int see = 0;
        int black = 0xFF000000;
        int red = 0xFFFF0000;
        assertEquals(Shade.RED, Shade.mostCommon(new int[]{see, see, see, black, black, red, red}));
        assertEquals(Shade.BLACK, Shade.mostCommon(new int[]{black, black, red}));
    }

    private static List<ItemStack> arrange(ChestLayout layout, List<ItemStack> stacks) {
        // There are no pictures without the game running, so use a made-up color for each item.
        return layout.arrange(stacks, Map.of(), item -> Shade.of(item.toString().hashCode() & 0xFFFFFF));
    }

    private static List<ItemStack> chest(int size, Item... items) {
        List<ItemStack> result = new ArrayList<>(Collections.nCopies(size, ItemStack.EMPTY));
        for (int i = 0; i < items.length; i++) {
            result.set(i, new ItemStack(items[i]));
        }
        return result;
    }

    private static List<ItemStack> random(Random random, int size, int filled) {
        // A few kinds make many part stacks to combine; many kinds make many groups.
        int kinds = 1 + random.nextInt(60);
        List<Item> items = random.ints(kinds, 0, everything.size()).mapToObj(everything::get).toList();
        List<ItemStack> result = new ArrayList<>(Collections.nCopies(size, ItemStack.EMPTY));
        for (int i = 0; i < filled; i++) {
            ItemStack stack = new ItemStack(items.get(random.nextInt(kinds)));
            if (stack.isStackable()) {
                stack.setCount(1 + random.nextInt(stack.getMaxStackSize()));
            } else if (stack.isDamageableItem()) {
                stack.setDamageValue(random.nextInt(stack.getMaxDamage()));
            }
            result.set(i, stack);
        }
        Collections.shuffle(result, random);
        return result;
    }

    private static Map<String, Integer> count(List<ItemStack> stacks) {
        Map<String, Integer> total = new TreeMap<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                total.merge(stack.getItem() + "/" + stack.getDamageValue(), stack.getCount(), Integer::sum);
            }
        }
        return total;
    }
}
