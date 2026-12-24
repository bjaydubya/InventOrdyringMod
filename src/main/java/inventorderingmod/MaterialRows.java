package inventorderingmod;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Gives each material its own rows: gold blocks with gold ingots and nuggets, slime blocks with slime balls. When they
 * don't all fit, the smallest share a row and the big ones keep theirs.
 */
final class MaterialRows {
    private static final int ROW = 9;
    /** Unrelated materials share only when that saves at least this many slots over related ones. */
    private static final int UNRELATED = 4;
    /** The shapes one material comes in, for materials that {@link Material} doesn't list. */
    private static final List<String> SHAPES = List.of(
            "_block", "_ball", "_dust", "_shard", "_meal", "_cream", "_spike", "_crystals", "_ingot", "_scrap");

    private record Section(List<ItemStack> stacks, Material.Family family) {
        int rows() {
            return Math.ceilDiv(stacks.size(), ROW);
        }
    }

    private MaterialRows() {
    }

    static List<ItemStack> arrange(List<ItemStack> stacks, Comparator<ItemStack> usual) {
        Comparator<ItemStack> order = Comparator.comparing(MaterialRows::placeOfGroup).thenComparing(MaterialRows::material)
                .thenComparing(MaterialRows::name).thenComparing(usual);
        List<ItemStack> sorted = Sorter.sort(stacks, order);
        List<Section> sections = new ArrayList<>();
        ItemStack last = ItemStack.EMPTY;
        for (ItemStack stack : sorted) {
            if (stack.isEmpty()) {
                break;
            }
            if (last.isEmpty() || !together(last, stack)) {
                sections.add(new Section(new ArrayList<>(), material(stack).family()));
            }
            sections.getLast().stacks().add(stack);
            last = stack;
        }
        // One section always fits, so this ends.
        while (sections.stream().mapToInt(Section::rows).sum() > sorted.size() / ROW) {
            mergeTwo(sections);
        }
        List<ItemStack> result = new ArrayList<>(Collections.nCopies(sorted.size(), ItemStack.EMPTY));
        int row = 0;
        for (Section section : sections) {
            section.stacks().sort(order);
            for (int i = 0; i < section.stacks().size(); i++) {
                result.set(row * ROW + i, section.stacks().get(i));
            }
            row += section.rows();
        }
        return result;
    }

    /** Joins the two smallest sections, if possible two that need fewer rows together. */
    private static void mergeTwo(List<Section> sections) {
        int bestCost = Integer.MAX_VALUE;
        int first = 0;
        int second = 1;
        for (int i = 0; i < sections.size(); i++) {
            for (int j = i + 1; j < sections.size(); j++) {
                Section a = sections.get(i);
                Section b = sections.get(j);
                int size = a.stacks().size() + b.stacks().size();
                int cost = size + (a.family() == b.family() ? 0 : UNRELATED)
                        + (Math.ceilDiv(size, ROW) < a.rows() + b.rows() ? 0 : 1000);
                if (cost < bestCost) {
                    bestCost = cost;
                    first = i;
                    second = j;
                }
            }
        }
        Section removed = sections.remove(second);
        Section kept = sections.get(first);
        kept.stacks().addAll(removed.stacks());
        sections.set(first, new Section(kept.stacks(), kept.family() == removed.family() ? kept.family() : Material.Family.OTHER));
    }

    /** Blocks and materials mix. Tools, food and the like keep to their own group. */
    private static boolean splits(ItemStack stack) {
        Sorter.Group group = Sorter.group(stack);
        return group == Sorter.Group.BLOCKS || group == Sorter.Group.MATERIALS;
    }

    private static Sorter.Group placeOfGroup(ItemStack stack) {
        return splits(stack) ? Sorter.Group.BLOCKS : Sorter.group(stack);
    }

    private static boolean together(ItemStack a, ItemStack b) {
        return placeOfGroup(a) == placeOfGroup(b) && material(a) == material(b) && name(a).equals(name(b));
    }

    private static Material material(ItemStack stack) {
        return splits(stack) ? Material.of(stack) : Material.OTHER;
    }

    /** What to call a material that isn't in the list, such as "slime" for a slime block. */
    private static String name(ItemStack stack) {
        if (!splits(stack) || material(stack) != Material.OTHER) {
            return "";
        }
        String id = Sorter.path(stack);
        return SHAPES.stream().filter(id::endsWith).findFirst()
                .map(shape -> id.substring(0, id.length() - shape.length())).orElse(id);
    }
}
