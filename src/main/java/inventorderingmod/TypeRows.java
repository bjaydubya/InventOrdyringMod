package inventorderingmod;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Gives each block and material its own rows. When they don't all fit, the closest relatives share first:
 * oak logs with oak planks, then oak with spruce, then wood with stone, and different groups last of all.
 */
final class TypeRows {
    private static final int COLUMNS = 9;
    /** There are at most 54 stacks, so one step up always outweighs every smaller step together. */
    private static final double SAME_MATERIAL = 1;
    private static final double SAME_FAMILY = 100;
    private static final double SAME_GROUP = 10_000;
    private static final double UNRELATED = 1_000_000;
    /** Only settles ties, so that short rows share rather than long ones. */
    private static final double PER_SQUARED_LENGTH = 1e-5;

    private TypeRows() {
    }

    static List<ItemStack> arrange(List<ItemStack> stacks, Comparator<ItemStack> usual) {
        List<ItemStack> sorted = Sorter.sort(stacks, Comparator.comparing(Sorter::group)
                .thenComparing(stack -> splits(stack) ? Material.of(stack) : Material.OTHER)
                .thenComparing(usual));
        List<List<ItemStack>> types = new ArrayList<>();
        for (ItemStack stack : sorted) {
            if (stack.isEmpty()) {
                break;
            }
            if (types.isEmpty() || !sameType(types.getLast().getFirst(), stack)) {
                types.add(new ArrayList<>());
            }
            types.getLast().add(stack);
        }
        return place(types, sorted);
    }

    /** Finds the cheapest way to cut the types into sections that each start a row. */
    private static List<ItemStack> place(List<List<ItemStack>> types, List<ItemStack> sorted) {
        int rows = sorted.size() / COLUMNS;
        int count = types.size();
        // cost[n][r]: the best way to put the first n types in exactly r rows. from[n][r]: where its last section starts.
        double[][] cost = new double[count + 1][rows + 1];
        int[][] from = new int[count + 1][rows + 1];
        for (double[] line : cost) {
            Arrays.fill(line, Double.POSITIVE_INFINITY);
        }
        cost[0][0] = 0;
        for (int end = 1; end <= count; end++) {
            int length = 0;
            double joins = 0;
            for (int start = end - 1; start >= 0; start--) {
                length += types.get(start).size();
                if (start < end - 1) {
                    joins += distance(types.get(start).getFirst(), types.get(start + 1).getFirst());
                }
                int needed = Math.ceilDiv(length, COLUMNS);
                for (int used = needed; used <= rows; used++) {
                    double total = cost[start][used - needed] + joins + length * length * PER_SQUARED_LENGTH;
                    if (total < cost[end][used]) {
                        cost[end][used] = total;
                        from[end][used] = start;
                    }
                }
            }
        }
        int used = 0;
        for (int r = 1; r <= rows; r++) {
            if (cost[count][r] < cost[count][used]) {
                used = r;
            }
        }
        if (count == 0 || cost[count][used] == Double.POSITIVE_INFINITY) {
            return sorted;
        }
        List<ItemStack> result = new ArrayList<>(Collections.nCopies(sorted.size(), ItemStack.EMPTY));
        for (int end = count; end > 0; ) {
            int start = from[end][used];
            List<ItemStack> section = types.subList(start, end).stream().flatMap(List::stream).toList();
            used -= Math.ceilDiv(section.size(), COLUMNS);
            for (int i = 0; i < section.size(); i++) {
                result.set(used * COLUMNS + i, section.get(i));
            }
            end = start;
        }
        return result;
    }

    /** Tools and food stay together, or a few of them would take up the whole chest. */
    private static boolean splits(ItemStack stack) {
        Sorter.Group group = Sorter.group(stack);
        return group == Sorter.Group.BLOCKS || group == Sorter.Group.MATERIALS;
    }

    private static boolean sameType(ItemStack a, ItemStack b) {
        return Sorter.group(a) == Sorter.group(b) && (!splits(a) || a.is(b.getItem()));
    }

    private static double distance(ItemStack a, ItemStack b) {
        if (Sorter.group(a) != Sorter.group(b)) {
            return UNRELATED;
        }
        Material first = Material.of(a);
        Material second = Material.of(b);
        if (first == second && first != Material.OTHER) {
            return SAME_MATERIAL;
        }
        return first.family() == second.family() ? SAME_FAMILY : SAME_GROUP;
    }
}
