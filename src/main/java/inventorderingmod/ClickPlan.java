package inventorderingmod;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Turns one inventory into another using only left and right clicks. Every click is applied to a
 * simulated inventory as it is added, so a finished plan is known to give the wanted result.
 */
final class ClickPlan {
    /** @param slot index into the lists given to {@link #between}, not a screen slot */
    record Click(int slot, boolean right) {
    }

    private final ItemStack[] slots;
    private final List<ItemStack> wanted;
    private final List<Click> clicks = new ArrayList<>();
    private ItemStack cursor = ItemStack.EMPTY;

    private ClickPlan(List<ItemStack> current, List<ItemStack> wanted) {
        this.slots = current.stream().map(ItemStack::copy).toArray(ItemStack[]::new);
        this.wanted = wanted;
    }

    /** Empty when the result can't be reached, in which case nothing should be clicked. */
    static Optional<List<Click>> between(List<ItemStack> current, List<ItemStack> wanted) {
        ClickPlan plan = new ClickPlan(current, wanted);
        plan.matchStackSizes();
        plan.moveIntoPlace();
        return plan.isDone() ? Optional.of(List.copyOf(plan.clicks)) : Optional.empty();
    }

    /** Moves items between stacks of the same kind until the stack sizes are the wanted ones. */
    private void matchStackSizes() {
        boolean[] handled = new boolean[slots.length];
        for (int first = 0; first < slots.length; first++) {
            if (handled[first] || slots[first].isEmpty()) {
                continue;
            }
            ItemStack kind = slots[first].copy();
            List<Integer> places = new ArrayList<>();
            List<Integer> sizes = new ArrayList<>();
            for (int i = 0; i < slots.length; i++) {
                if (ItemStack.isSameItemSameComponents(kind, slots[i])) {
                    handled[i] = true;
                    places.add(i);
                }
                if (ItemStack.isSameItemSameComponents(kind, wanted.get(i))) {
                    sizes.add(wanted.get(i).getCount());
                }
            }
            // Stacks that are already a wanted size are left alone.
            places.removeIf(place -> sizes.remove((Integer) slots[place].getCount()));
            places.sort(Comparator.comparingInt((Integer place) -> slots[place].getCount()).reversed());
            sizes.sort(Comparator.reverseOrder());
            while (sizes.size() < places.size()) {
                sizes.add(0);
            }
            if (sizes.size() == places.size()) {
                balance(places, sizes);
            }
        }
    }

    private void balance(List<Integer> places, List<Integer> sizes) {
        for (int to = 0; to < places.size(); to++) {
            for (int from = 0; from < places.size(); from++) {
                int missing = sizes.get(to) - slots[places.get(to)].getCount();
                int spare = slots[places.get(from)].getCount() - sizes.get(from);
                if (missing > 0 && spare > 0) {
                    transfer(places.get(from), places.get(to), Math.min(missing, spare));
                }
            }
        }
    }

    private void transfer(int from, int to, int amount) {
        int available = slots[from].getCount();
        int room = slots[to].getMaxStackSize() - slots[to].getCount();
        click(from, false);
        if (Math.min(available, room) == amount) {
            click(to, false);
        } else {
            for (int i = 0; i < amount; i++) {
                click(to, true);
            }
        }
        if (!cursor.isEmpty()) {
            click(from, false);
        }
    }

    private void moveIntoPlace() {
        for (int target = 0; target < slots.length; target++) {
            if (ItemStack.matches(slots[target], wanted.get(target))) {
                continue;
            }
            if (wanted.get(target).isEmpty()) {
                // Whatever is here gets collected by the slot that wants it.
                continue;
            }
            int source = find(wanted.get(target));
            if (source < 0) {
                return;
            }
            if (ItemStack.isSameItemSameComponents(slots[source], slots[target])) {
                swapSameKind(target, source);
            } else {
                swap(target, source);
            }
        }
    }

    /** A stack of this exact kind and size that is not already where it belongs. */
    private int find(ItemStack stack) {
        for (int i = 0; i < slots.length; i++) {
            if (ItemStack.matches(slots[i], stack) && !ItemStack.matches(slots[i], wanted.get(i))) {
                return i;
            }
        }
        return -1;
    }

    private void swap(int a, int b) {
        click(b, false);
        click(a, false);
        if (!cursor.isEmpty()) {
            click(b, false);
        }
    }

    /** Clicking one stack onto another of its kind merges them, so either use that or park one elsewhere first. */
    private void swapSameKind(int a, int b) {
        int smaller = slots[a].getCount() < slots[b].getCount() ? a : b;
        int larger = smaller == a ? b : a;
        int difference = slots[larger].getCount() - slots[smaller].getCount();
        if (slots[larger].getCount() == slots[larger].getMaxStackSize()) {
            // Topping up the smaller one leaves its old size on the cursor. This also needs no other slot.
            transfer(larger, smaller, difference);
            return;
        }
        for (int spot = 0; spot < slots.length; spot++) {
            if (!ItemStack.isSameItemSameComponents(slots[spot], slots[a])) {
                swap(spot, a);
                swap(a, b);
                swap(b, spot);
                return;
            }
        }
        // Nothing but this item in every slot.
        transfer(larger, smaller, difference);
    }

    private boolean isDone() {
        if (!cursor.isEmpty()) {
            return false;
        }
        for (int i = 0; i < slots.length; i++) {
            if (!ItemStack.matches(slots[i], wanted.get(i))) {
                return false;
            }
        }
        return true;
    }

    /** Records a click and applies it the way Minecraft does. */
    private void click(int slot, boolean right) {
        clicks.add(new Click(slot, right));
        ItemStack there = slots[slot];
        boolean sameKind = ItemStack.isSameItemSameComponents(cursor, there);
        if (!cursor.isEmpty() && (sameKind || there.isEmpty())) {
            int room = cursor.getMaxStackSize() - there.getCount();
            int moved = Math.max(0, Math.min(right ? 1 : cursor.getCount(), room));
            slots[slot] = cursor.copyWithCount(there.getCount() + moved);
            cursor = cursor.copyWithCount(cursor.getCount() - moved);
        } else {
            slots[slot] = cursor;
            cursor = there;
        }
    }
}
