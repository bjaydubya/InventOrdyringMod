package inventorderingmod;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/** Gives each kind of item its own rows or columns. When they don't all fit, the shortest neighbors share. */
final class Lanes {
    private static final int COLUMNS = 9;

    private Lanes() {
    }

    /** @param sorted with everything of a kind together, and empty slots at the end */
    static List<ItemStack> arrange(List<ItemStack> sorted, Function<ItemStack, ?> kind, boolean columns) {
        int rows = sorted.size() / COLUMNS;
        int length = columns ? rows : COLUMNS;
        int lanes = columns ? COLUMNS : rows;
        List<List<ItemStack>> sections = new ArrayList<>();
        Object last = null;
        for (ItemStack stack : sorted) {
            if (stack.isEmpty()) {
                break;
            }
            Object current = kind.apply(stack);
            if (sections.isEmpty() || !current.equals(last)) {
                sections.add(new ArrayList<>());
            }
            sections.getLast().add(stack);
            last = current;
        }
        // One section always fits, so this ends.
        while (sections.stream().mapToInt(section -> Math.ceilDiv(section.size(), length)).sum() > lanes) {
            int shortest = 0;
            for (int i = 1; i < sections.size() - 1; i++) {
                if (sections.get(i).size() + sections.get(i + 1).size()
                        < sections.get(shortest).size() + sections.get(shortest + 1).size()) {
                    shortest = i;
                }
            }
            sections.get(shortest).addAll(sections.remove(shortest + 1));
        }
        List<ItemStack> result = new ArrayList<>(Collections.nCopies(sorted.size(), ItemStack.EMPTY));
        int lane = 0;
        for (List<ItemStack> section : sections) {
            for (int i = 0; i < section.size(); i++) {
                int across = lane + i / length;
                result.set(columns ? i % length * COLUMNS + across : across * COLUMNS + i % length, section.get(i));
            }
            lane += Math.ceilDiv(section.size(), length);
        }
        return result;
    }
}
