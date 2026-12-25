package inventorderingmod;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The ways to order a chest. Each returns the same items in a list of the same size. */
enum ChestLayout {
    /** Groups follow each other without gaps. */
    PACKED(Group.EVERYDAY),
    /** Each group starts at the left edge. */
    ROWS(Group.EVERYDAY),
    /** Each block or material starts at the left edge, as far as there is room. */
    TYPES(Group.EVERYDAY),
    /** Everything made of one material starts at the left edge: gold blocks, ingots and nuggets together. */
    MATERIALS(Group.EVERYDAY),
    /** Reds first, then through the rainbow to brown, white, gray and black. */
    COLOR(Group.LOOK),
    COLOR_ROWS(Group.LOOK),
    COLOR_COLUMNS(Group.LOOK),
    /** Light to dark, whatever the color. */
    LIGHT(Group.LOOK),
    /** By how tall the placed block is. What can't be placed goes last. */
    TALLEST(Group.LOOK),
    /** Each kind of item runs from top to bottom. */
    COLUMNS(Group.EVERYDAY),
    /** As in the creative menu, without grouping by purpose. */
    CREATIVE(Group.LIST),
    /** By name. */
    ALPHABET(Group.LIST),
    /** What the chest holds most of comes first. */
    MOST(Group.LIST),
    FEWEST(Group.LIST),
    /** By the color of the name: purple, light blue, yellow, white. */
    RAREST(Group.LIST);

    /** How the settings page groups them, a column each. */
    enum Group {
        EVERYDAY, LOOK, LIST;

        String translationKey() {
            return "inventorderingmod.group." + name().toLowerCase(Locale.ROOT);
        }

        List<ChestLayout> layouts() {
            return Arrays.stream(ChestLayout.values()).filter(layout -> layout.group == this).toList();
        }
    }

    /** How items look. */
    interface Colors {
        /** The main color. */
        Shade shade(Item item);

        /** 0 is black and 255 is white. */
        int light(Item item);
    }

    private static final int ROW = 9;
    private static ChestLayout selected = PACKED;

    private final Group group;

    ChestLayout(Group group) {
        this.group = group;
    }

    /** The chosen layout, or the first one offered if the settings now hide it. */
    static ChestLayout selected() {
        List<ChestLayout> offered = ChestOptions.current().offered();
        return offered.contains(selected) ? selected : offered.getFirst();
    }

    /** Remembers the choice for every chest, also after a restart. */
    static void select(ChestLayout layout) {
        selected = layout;
        ConfigFile.write(file(), layout.id());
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

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    String translationKey() {
        return "inventorderingmod.chest." + id();
    }

    /** Short enough for a column in the settings. */
    String shortKey() {
        return "inventorderingmod.short." + id();
    }

    String helpKey() {
        return "inventorderingmod.about." + id();
    }

    /** The next or previous layout that is offered. */
    static ChestLayout step(int by) {
        List<ChestLayout> offered = ChestOptions.current().offered();
        return offered.get(Math.floorMod(offered.indexOf(selected()) + by, offered.size()));
    }

    List<ItemStack> arrange(List<ItemStack> stacks, Map<Item, Integer> creativeOrder, Colors colors) {
        Comparator<ItemStack> usual = Sorter.order(creativeOrder);
        Comparator<ItemStack> byColor = Comparator.comparing((ItemStack stack) -> colors.shade(stack.getItem())).thenComparing(usual);
        return switch (this) {
            case PACKED -> Sorter.sort(stacks, usual);
            case ROWS -> inRows(Sorter.sort(stacks, usual));
            case TYPES -> TypeRows.arrange(stacks, usual);
            case MATERIALS -> MaterialRows.arrange(stacks, usual);
            case COLOR -> Sorter.sort(stacks, byColor);
            case COLOR_ROWS -> Lanes.arrange(Sorter.sort(stacks, byColor), stack -> colors.shade(stack.getItem()), false);
            case COLOR_COLUMNS -> Lanes.arrange(Sorter.sort(stacks, byColor), stack -> colors.shade(stack.getItem()), true);
            case LIGHT -> Sorter.sort(stacks, Comparator.comparing(
                    (ItemStack stack) -> colors.light(stack.getItem()), Comparator.reverseOrder()).thenComparing(usual));
            case TALLEST -> Sorter.sort(stacks, Comparator.comparing(
                    (ItemStack stack) -> height(stack.getItem()), Comparator.reverseOrder()).thenComparing(usual));
            case COLUMNS -> Lanes.arrange(Sorter.sort(stacks, usual), ItemStack::getItem, true);
            case ALPHABET -> Sorter.sort(stacks, Comparator.comparing(
                    (ItemStack stack) -> stack.getHoverName().getString(), String.CASE_INSENSITIVE_ORDER).thenComparing(usual));
            case MOST -> Sorter.sort(stacks, byAmount(stacks).reversed().thenComparing(usual));
            case FEWEST -> Sorter.sort(stacks, byAmount(stacks).thenComparing(usual));
            case RAREST -> Sorter.sort(stacks, Comparator.comparing(ItemStack::getRarity).reversed().thenComparing(usual));
            case CREATIVE -> Sorter.sort(stacks, Comparator.comparing(
                    (ItemStack stack) -> creativeOrder.getOrDefault(stack.getItem(), Integer.MAX_VALUE)).thenComparing(usual));
        };
    }

    /** In blocks: 2 for a door, 1 for stone, 0.5 for a slab and -1 for what isn't a block. */
    static double height(Item item) {
        if (!(item instanceof BlockItem block)) {
            return -1;
        }
        BlockState state = block.getBlock().defaultBlockState();
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return 2;
        }
        VoxelShape shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        return shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
    }

    /** How many of an item there are in the whole chest. */
    private static Comparator<ItemStack> byAmount(List<ItemStack> stacks) {
        Map<Item, Integer> totals = new HashMap<>();
        stacks.forEach(stack -> totals.merge(stack.getItem(), stack.getCount(), Integer::sum));
        return Comparator.comparing(stack -> totals.get(stack.getItem()));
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
            int slots = sections.stream().mapToInt(section -> Math.ceilDiv(section.size(), ROW) * ROW).sum();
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
                result.set(row * ROW + i, section.get(i));
            }
            row += Math.ceilDiv(section.size(), ROW);
        }
        return result;
    }
}
