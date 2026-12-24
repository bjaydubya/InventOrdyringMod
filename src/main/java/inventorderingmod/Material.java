package inventorderingmod;

import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

/** What an item is made of, read from the words in its id. In the order they appear in a chest. */
enum Material {
    OAK("oak"), SPRUCE("spruce"), BIRCH("birch"), JUNGLE("jungle"), ACACIA("acacia"), DARK_OAK("dark_oak"),
    MANGROVE("mangrove"), CHERRY("cherry"), PALE_OAK("pale_oak"), BAMBOO("bamboo"), CRIMSON("crimson"), WARPED("warped"),
    WOOD("wooden"),
    STONE("stone", "cobblestone"), GRANITE("granite"), DIORITE("diorite"), ANDESITE("andesite"), DEEPSLATE("deepslate"),
    TUFF("tuff"), CALCITE("calcite"), DRIPSTONE("dripstone"), MUD("mud"), SANDSTONE("sandstone"),
    RED_SANDSTONE("red_sandstone"), PRISMARINE("prismarine"), BLACKSTONE("blackstone"), BASALT("basalt"),
    NETHER_BRICK("nether_brick", "nether_bricks"), BRICK("brick", "bricks"), END_STONE("end_stone"), PURPUR("purpur"),
    QUARTZ("quartz"),
    COAL("coal", "charcoal"), COPPER("copper"), IRON("iron"), GOLD("gold", "golden"), REDSTONE("redstone"),
    LAPIS("lapis"), EMERALD("emerald"), DIAMOND("diamond"), NETHERITE("netherite"), AMETHYST("amethyst"), RESIN("resin"),
    WOOL("wool", "carpet"), LEATHER("leather"), GLASS("glass"), TERRACOTTA("terracotta"), CONCRETE("concrete"),
    OTHER;

    /** Things made of iron that don't say so. */
    private static final Set<String> PLAIN_IRON = Set.of(
            "shears", "flint_and_steel", "anvil", "chipped_anvil", "damaged_anvil", "hopper", "cauldron", "minecart");

    private final List<String> names;

    Material(String... names) {
        this.names = List.of(names);
    }

    enum Family { WOOD, ROCK, MINERAL, WOOL, LEATHER, GLASS, TERRACOTTA, CONCRETE, OTHER }

    Family family() {
        if (compareTo(WOOD) <= 0) {
            return Family.WOOD;
        }
        if (compareTo(QUARTZ) <= 0) {
            return Family.ROCK;
        }
        return compareTo(RESIN) <= 0 ? Family.MINERAL : Family.valueOf(name());
    }

    static Material of(ItemStack stack) {
        String id = Sorter.path(stack);
        if (PLAIN_IRON.contains(id) || id.endsWith("bucket")) {
            return IRON;
        }
        if (id.equals("ancient_debris")) {
            return NETHERITE;
        }
        Material best = OTHER;
        int bestScore = 0;
        for (Material material : values()) {
            for (String name : material.names) {
                // An ore counts as what it drops, not the rock around it. Otherwise "dark_oak" beats "oak",
                // and "stone_bricks" is stone because plain brick only counts when nothing else fits.
                boolean rock = id.endsWith("_ore") && (material == STONE || material == DEEPSLATE);
                int score = rock || material == BRICK ? 1 : 1 + name.length();
                if (("_" + id + "_").contains("_" + name + "_") && score > bestScore) {
                    best = material;
                    bestScore = score;
                }
            }
        }
        return best;
    }
}
