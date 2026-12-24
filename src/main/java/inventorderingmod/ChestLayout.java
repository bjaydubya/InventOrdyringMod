package inventorderingmod;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/** The ways to order a chest. Each returns the same items in a list of the same size. */
enum ChestLayout {
    /** Groups follow each other without gaps. */
    PACKED,
    /** Each group starts at the left edge. */
    ROWS,
    /** Everything oak, then everything iron, and so on. */
    MATERIAL,
    /** Reds first, then through the rainbow to brown, white, gray and black. */
    COLOR;

    private static final int COLUMNS = 9;
    private static ChestLayout selected = PACKED;

    static ChestLayout selected() {
        return selected;
    }

    /** Remembers the choice for every chest, also after a restart. */
    static void select(ChestLayout layout) {
        selected = layout;
        try {
            Files.writeString(file(), layout.id());
        } catch (IOException e) {
            InventoryLayoutClient.LOGGER.error("Can't save {}", file(), e);
        }
    }

    static void load() {
        try {
            if (Files.exists(file())) {
                selected = valueOf(Files.readString(file()).trim().toUpperCase(Locale.ROOT));
            }
        } catch (IOException | IllegalArgumentException e) {
            InventoryLayoutClient.LOGGER.error("Can't use {}, so chests are packed together", file(), e);
        }
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("inventorderingmod-chest.txt");
    }

    private String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    String translationKey() {
        return "inventorderingmod.chest." + id();
    }

    ChestLayout step(int by) {
        return values()[Math.floorMod(ordinal() + by, values().length)];
    }

    /** @param shade the main color of an item */
    List<ItemStack> arrange(List<ItemStack> stacks, Map<Item, Integer> creativeOrder, Function<Item, Shade> shade) {
        Comparator<ItemStack> usual = Sorter.order(creativeOrder);
        return switch (this) {
            case PACKED -> Sorter.sort(stacks, usual);
            case ROWS -> inRows(Sorter.sort(stacks, usual));
            case MATERIAL -> Sorter.sort(stacks, Comparator.comparing(Material::of).thenComparing(usual));
            case COLOR -> Sorter.sort(stacks,
                    Comparator.comparing((ItemStack stack) -> shade.apply(stack.getItem())).thenComparing(usual));
        };
    }

    /**
     * Gives each group its own rows. When they don't all fit, as few groups as possible share, the smallest first.
     * All groups sharing is the same as packed together, so there is always a way that fits.
     */
    private static List<ItemStack> inRows(List<ItemStack> sorted) {
        List<List<ItemStack>> groups = new ArrayList<>();
        for (ItemStack stack : sorted) {
            if (stack.isEmpty()) {
                break;
            }
            if (groups.isEmpty() || Sorter.group(groups.getLast().getFirst()) != Sorter.group(stack)) {
                groups.add(new ArrayList<>());
            }
            groups.getLast().add(stack);
        }
        List<List<ItemStack>> best = null;
        int bestShared = 0;
        // Each bit says whether the group after it joins the one before. There are only seven groups.
        for (int joins = 0; joins < 1 << Math.max(0, groups.size() - 1); joins++) {
            List<List<ItemStack>> sections = new ArrayList<>();
            int shared = 0;
            for (int i = 0; i < groups.size(); i++) {
                boolean joinsPrevious = i > 0 && (joins >> (i - 1) & 1) == 1;
                boolean joinsNext = (joins >> i & 1) == 1;
                if (!joinsPrevious) {
                    sections.add(new ArrayList<>());
                }
                sections.getLast().addAll(groups.get(i));
                shared += joinsPrevious || joinsNext ? groups.get(i).size() : 0;
            }
            int slots = sections.stream().mapToInt(section -> Math.ceilDiv(section.size(), COLUMNS) * COLUMNS).sum();
            if (slots <= sorted.size() && (best == null || sections.size() > best.size()
                    || sections.size() == best.size() && shared < bestShared)) {
                best = sections;
                bestShared = shared;
            }
        }
        if (best == null) {
            return sorted;
        }
        List<ItemStack> result = new ArrayList<>(Collections.nCopies(sorted.size(), ItemStack.EMPTY));
        int row = 0;
        for (List<ItemStack> section : best) {
            for (int i = 0; i < section.size(); i++) {
                result.set(row * COLUMNS + i, section.get(i));
            }
            row += Math.ceilDiv(section.size(), COLUMNS);
        }
        return result;
    }
}
