package inventorderingmod;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.UnaryOperator;

/** Works out the finished inventory. Never changes the stacks it is given. */
final class LayoutPlanner {
    static final int HOTBAR = 9;
    static final int SIZE = 36;

    private LayoutPlanner() {
    }

    /**
     * @param current the 36 inventory stacks, hotbar first
     * @param sorter  orders the free main-inventory slots, returning a list of the same size
     */
    static List<ItemStack> arrange(List<ItemStack> current, List<LayoutConfig.Pin> pins, UnaryOperator<List<ItemStack>> sorter) {
        ItemStack[] left = current.stream().map(ItemStack::copy).toArray(ItemStack[]::new);
        ItemStack[] result = new ItemStack[SIZE];
        Arrays.fill(result, ItemStack.EMPTY);
        boolean[] pinned = new boolean[SIZE];

        for (LayoutConfig.Pin pin : pins) {
            int slot = pin.inventorySlot();
            int best = best(left, pin, slot);
            if (best >= 0) {
                result[slot] = left[best];
                left[best] = ItemStack.EMPTY;
                pinned[slot] = true;
            }
        }
        for (int slot = 0; slot < SIZE; slot++) {
            if (pinned[slot]) {
                topUp(result[slot], left);
            }
        }

        // Anything pushed out of a filled layout slot needs a new home.
        List<ItemStack> displaced = new ArrayList<>();
        List<Integer> free = new ArrayList<>();
        List<ItemStack> rest = new ArrayList<>();
        for (int slot = 0; slot < SIZE; slot++) {
            if (pinned[slot]) {
                if (!left[slot].isEmpty()) {
                    displaced.add(left[slot]);
                }
            } else if (slot < HOTBAR) {
                result[slot] = left[slot];
            } else {
                free.add(slot);
                rest.add(left[slot]);
            }
        }
        for (int i = 0; i < rest.size() && !displaced.isEmpty(); i++) {
            if (rest.get(i).isEmpty()) {
                rest.set(i, displaced.removeFirst());
            }
        }
        for (int slot = 0; slot < HOTBAR && !displaced.isEmpty(); slot++) {
            if (result[slot].isEmpty()) {
                result[slot] = displaced.removeFirst();
            }
        }

        List<ItemStack> sorted = sorter.apply(rest);
        for (int i = 0; i < free.size(); i++) {
            result[free.get(i)] = sorted.get(i);
        }
        return List.of(result);
    }

    private static int best(ItemStack[] stacks, LayoutConfig.Pin pin, int home) {
        Comparator<Integer> quality = (a, b) -> Arrays.compare(
                Category.score(pin.item(), pin.prefer(), stacks[a]),
                Category.score(pin.item(), pin.prefer(), stacks[b]));
        // Equal items stay where they are, so repeated presses don't shuffle them as they wear.
        Comparator<Integer> order = quality
                .thenComparing(slot -> slot == home)
                .thenComparing(slot -> Category.remainingDurability(stacks[slot]));
        int best = -1;
        for (int slot = 0; slot < SIZE; slot++) {
            if (Category.matches(pin.item(), stacks[slot]) && (best < 0 || order.compare(slot, best) > 0)) {
                best = slot;
            }
        }
        return best;
    }

    private static void topUp(ItemStack target, ItemStack[] left) {
        for (int slot = 0; slot < SIZE; slot++) {
            if (target.isStackable() && ItemStack.isSameItemSameComponents(target, left[slot])) {
                int moved = Math.min(left[slot].getCount(), target.getMaxStackSize() - target.getCount());
                target.grow(moved);
                left[slot].shrink(moved);
            }
            if (left[slot].isEmpty()) {
                left[slot] = ItemStack.EMPTY;
            }
        }
    }
}
