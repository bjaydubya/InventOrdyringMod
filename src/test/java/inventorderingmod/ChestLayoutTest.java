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

    /** Every slot holds the same item, so there is nowhere to put a stack down in between. */
    @Test
    void ordersAChestFullOfOneItem() {
        for (Item item : new Item[]{Items.STONE, Items.ENDER_PEARL}) {
            int full = new ItemStack(item).getMaxStackSize();
            for (int size : new int[]{27, 54}) {
                for (int place = 0; place < size; place++) {
                    for (int amount = 1; amount < full; amount++) {
                        List<ItemStack> before = new ArrayList<>();
                        for (int slot = 0; slot < size; slot++) {
                            before.add(new ItemStack(item, slot == place ? amount : full));
                        }
                        List<ItemStack> wanted = arrange(ChestLayout.PACKED, before);
                        assertEquals(amount, wanted.getLast().getCount());
                        assertTrue(ClickPlan.between(before, wanted).orElseThrow().size() <= 3, item + " " + size + " " + place + " " + amount);
                        // Neither of these two is a full stack.
                        before.set((place + 1) % size, new ItemStack(item, full / 2));
                        List<ItemStack> swapped = new ArrayList<>(before);
                        Collections.swap(swapped, place, (place + 1) % size);
                        assertTrue(ClickPlan.between(before, swapped).isPresent());
                    }
                }
            }
        }
    }

    /** What keeps items safe if a layout is ever wrong: no clicks at all. */
    @Test
    void refusesALayoutThatDropsAnItem() {
        List<ItemStack> before = chest(27, Items.STONE, Items.BREAD);
        List<ItemStack> wrong = chest(27, Items.STONE);
        assertTrue(ClickPlan.between(before, wrong).isEmpty());
    }

    @Test
    void ordersByNameAndByAmount() {
        List<ItemStack> chest = chest(27, Items.STONE, Items.BREAD, Items.COAL, Items.STONE);
        chest.get(0).setCount(5);
        chest.get(1).setCount(7);
        chest.get(2).setCount(30);
        chest.get(3).setCount(64);
        List<ItemStack> names = arrange(ChestLayout.ALPHABET, chest);
        assertEquals(List.of(Items.BREAD, Items.COAL, Items.STONE), names.stream().limit(3).map(ItemStack::getItem).toList());
        List<ItemStack> amounts = arrange(ChestLayout.MOST, chest);
        assertEquals(List.of(Items.STONE, Items.STONE, Items.COAL, Items.BREAD), amounts.stream().limit(4).map(ItemStack::getItem).toList());
    }

    @Test
    void eachItemRunsDownItsOwnColumn() {
        List<ItemStack> result = arrange(ChestLayout.COLUMNS, chest(27, Items.IRON_SWORD, Items.IRON_SWORD, Items.IRON_SWORD,
                Items.IRON_SWORD, Items.STONE, Items.COAL));
        // Four swords need two columns of three.
        for (int slot : new int[]{0, 9, 18, 1}) {
            assertEquals(Items.IRON_SWORD, result.get(slot).getItem(), "slot " + slot);
        }
        assertEquals(Items.AIR, result.get(10).getItem());
        assertEquals(Items.STONE, result.get(2).getItem());
        assertEquals(Items.COAL, result.get(3).getItem());
    }

    @Test
    void tallBlocksComeFirst() {
        List<ItemStack> result = arrange(ChestLayout.TALLEST, chest(27, Items.COAL, item("white_carpet"), Items.OAK_SLAB,
                Items.STONE, Items.TORCH, Items.OAK_DOOR));
        assertEquals(List.of(Items.OAK_DOOR, Items.STONE, Items.TORCH, Items.OAK_SLAB, item("white_carpet"), Items.COAL),
                result.stream().limit(6).map(ItemStack::getItem).toList());
        everything.forEach(ChestLayout::height);
    }

    @Test
    void plantsAreRealItems() {
        for (String id : Shade.plants()) {
            assertTrue(everything.contains(item(id)), id);
        }
    }

    /** Eight materials in six rows: the four big ones keep a row each, and the metals with only a little share. */
    @Test
    void eachMaterialGetsItsOwnRow() {
        String[] items = {"quartz_block", "coal_block", "coal_block", "coal_block", "coal_block", "iron_block", "gold_block", "gold_block",
                "gold_block", "gold_block", "gold_block", "gold_block", "emerald_block", "emerald_block", "emerald_block", "emerald_block",
                "emerald_block", "emerald_block", "amethyst_cluster", "slime_block", "slime_ball", "quartz", "quartz", "quartz", "quartz", "coal",
                "copper_ingot", "iron_nugget", "gold_nugget", "gold_ingot", "emerald"};
        List<ItemStack> chest = chest(54);
        for (int i = 0; i < items.length; i++) {
            chest.set(i, new ItemStack(item(items[i]), 64));
        }
        List<ItemStack> result = arrange(ChestLayout.MATERIALS, chest);
        String[] words = {"quartz", "coal", "copper|iron|amethyst", "gold", "emerald", "slime"};
        for (int slot = 0; slot < 54; slot++) {
            String id = Sorter.path(result.get(slot));
            assertTrue(id.equals("air") || id.matches(".*(" + words[slot / 9] + ").*"), "slot " + slot + " holds " + id);
        }
    }

    @Test
    void menuHoldsFourInTheOrderPicked() {
        ChestOptions options = ChestOptions.current().copy();
        options.toggle(ChestLayout.LIGHT);
        assertEquals(0, options.place(ChestLayout.LIGHT));
        options.toggle(ChestLayout.ROWS);
        options.toggle(ChestLayout.LIGHT);
        assertEquals(List.of(ChestLayout.PACKED, ChestLayout.TYPES, ChestLayout.COLOR, ChestLayout.LIGHT), options.offered());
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
    void everyBlockGetsItsOwnRowWhenThereIsRoom() {
        List<ItemStack> result = arrange(ChestLayout.TYPES, chest(54, Items.DIRT, Items.STONE, Items.OAK_PLANKS,
                Items.GLASS, Items.STONE, Items.OAK_LOG));
        assertRows(result, Items.OAK_LOG, Items.OAK_PLANKS, Items.STONE, Items.GLASS, Items.DIRT);
        assertEquals(Items.AIR, result.get(1).getItem());
    }

    /** Nine kinds in six rows: the oaks share, then the spruces, then the stones, but never wood with stone. */
    @Test
    void closestRelativesShareWhenRowsRunOut() {
        List<ItemStack> result = arrange(ChestLayout.TYPES, chest(54, Items.OAK_LOG, Items.OAK_PLANKS, Items.SPRUCE_LOG,
                Items.SPRUCE_PLANKS, Items.STONE, Items.COBBLESTONE, Items.GRANITE, Items.GLASS, Items.DIRT));
        assertRows(result, Items.OAK_LOG, Items.SPRUCE_LOG, Items.COBBLESTONE, Items.GRANITE, Items.GLASS, Items.DIRT);
        assertEquals(Items.OAK_PLANKS, result.get(1).getItem());
        assertEquals(Items.SPRUCE_PLANKS, result.get(10).getItem());
        assertEquals(Items.STONE, result.get(19).getItem());
    }

    /** In a single chest there are three rows, so wood, stone and glass each keep one. */
    @Test
    void familiesStayApartInASmallChest() {
        assertRows(arrange(ChestLayout.TYPES, chest(27, Items.OAK_LOG, Items.SPRUCE_LOG, Items.BIRCH_LOG, Items.STONE,
                Items.GRANITE, Items.GLASS)), Items.OAK_LOG, Items.STONE, Items.GLASS);
    }

    @Test
    void toolsAndFoodStayTogether() {
        List<ItemStack> result = arrange(ChestLayout.TYPES, chest(54, Items.IRON_SWORD, Items.IRON_AXE, Items.BREAD,
                Items.APPLE, Items.COAL, Items.IRON_INGOT));
        assertEquals(Items.IRON_AXE, result.get(1).getItem());
        assertEquals(Sorter.Group.FOOD, Sorter.group(result.get(10)));
        assertEquals(Items.COAL, result.get(18).getItem());
        assertEquals(Items.IRON_INGOT, result.get(27).getItem());
    }

    /** A storage room chest: one kind of block in different woods. */
    @Test
    void eachWoodGetsItsOwnRow() {
        for (String block : new String[]{"planks", "log", "leaves"}) {
            List<ItemStack> chest = chest(54);
            String[] woods = {"birch", "oak", "acacia", "spruce", "dark_oak", "jungle"};
            for (int i = 0; i < 30; i++) {
                chest.set(i, new ItemStack(item(woods[i % 6] + "_" + block), 64));
            }
            List<ItemStack> result = arrange(ChestLayout.TYPES, chest);
            String[] order = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak"};
            for (int slot = 0; slot < 54; slot++) {
                assertEquals(slot % 9 < 5 ? item(order[slot / 9] + "_" + block) : Items.AIR, result.get(slot).getItem(), block + " " + slot);
            }
        }
    }

    /** Eight woods in six rows: the four with one stack pair up, and the big ones keep their rows. */
    @Test
    void theSmallestWoodsDoubleUp() {
        List<ItemStack> chest = chest(54);
        String[] woods = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry"};
        int slot = 0;
        for (int i = 0; i < 8; i++) {
            for (int n = 0; n < (i < 4 ? 6 : 1); n++) {
                chest.set(slot++, new ItemStack(item(woods[i] + "_planks"), 64));
            }
        }
        assertRows(arrange(ChestLayout.TYPES, chest), item("oak_planks"), item("spruce_planks"), item("birch_planks"),
                item("jungle_planks"), item("acacia_planks"), item("mangrove_planks"));
    }

    private static Item item(String id) {
        return everything.stream().filter(item -> item.toString().equals("minecraft:" + id)).findFirst().orElseThrow();
    }

    private static void assertRows(List<ItemStack> stacks, Item... firsts) {
        for (int row = 0; row < firsts.length; row++) {
            assertEquals(firsts[row], stacks.get(row * 9).getItem(), "row " + row);
        }
    }

    @Test
    void everyMaterialHasAFamily() {
        for (Material material : Material.values()) {
            material.family();
        }
        assertEquals(Material.Family.WOOD, Material.WOOD.family());
        assertEquals(Material.Family.ROCK, Material.STONE.family());
        assertEquals(Material.Family.MINERAL, Material.COAL.family());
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
        return layout.arrange(stacks, Map.of(), new ChestLayout.Colors() {
            @Override
            public Shade shade(Item item) {
                return Shade.of(item.toString().hashCode() & 0xFFFFFF);
            }

            @Override
            public int light(Item item) {
                return Shade.light(item.toString().hashCode());
            }
        });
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
