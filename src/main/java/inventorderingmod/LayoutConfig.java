package inventorderingmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.HolderLookup;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** The slots to fill, the first choosing first, read from config/inventorderingmod.json on every press so edits apply without a restart. */
record LayoutConfig(List<Pin> slots) {
    static final List<String> ROWS = List.of("hotbar", "top", "middle", "bottom");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /**
     * @param row    "hotbar", "top", "middle" or "bottom"
     * @param column 1 to 9, left to right
     * @param item   see {@link Category#matches}
     * @param prefer optional enchantment id that wins between items of the same material
     */
    record Pin(String row, int column, String item, String prefer) {
        /** Position in the player's inventory: 0-8 is the hotbar, 9-35 the main inventory. */
        int inventorySlot() {
            int start = switch (row) {
                case "hotbar" -> 0;
                case "top" -> 9;
                case "middle" -> 18;
                case "bottom" -> 27;
                default -> throw new IllegalArgumentException("Unknown row: " + row);
            };
            if (column < 1 || column > 9) {
                throw new IllegalArgumentException("Column must be 1 to 9: " + column);
            }
            return start + column - 1;
        }

        /** Reads "pickaxe" or "pickaxe with fortune". Blank means the slot is not set. */
        static Optional<Pin> parse(String row, int column, String text) {
            String[] parts = text.trim().toLowerCase(Locale.ROOT).split(" +with +", 2);
            return parts[0].isEmpty() ? Optional.empty()
                    : Optional.of(new Pin(row, column, parts[0].replace(' ', '_'), parts.length > 1 ? parts[1].replace(' ', '_') : null));
        }

        String text() {
            return prefer == null ? item : item + " with " + prefer;
        }
    }

    /** No set slots, so the button only orders the main inventory. */
    static LayoutConfig blank() {
        return new LayoutConfig(List.of());
    }

    String textAt(String row, int column) {
        return slots.stream().filter(pin -> pin.row().equals(row) && pin.column() == column)
                .findFirst().map(Pin::text).orElse("");
    }

    /** @param world see {@link Category#isKnownEnchantment} */
    static boolean isValid(String text, HolderLookup.Provider world) {
        return Pin.parse("hotbar", 1, text).map(pin -> Category.isKnown(pin.item())
                && (pin.prefer() == null || Category.isKnownEnchantment(pin.item(), pin.prefer(), world))).orElse(true);
    }

    boolean save() {
        return ConfigFile.write(file(), GSON.toJson(this));
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("inventorderingmod.json");
    }

    static LayoutConfig load() {
        Path file = file();
        try {
            if (Files.notExists(file)) {
                blank().save();
                return blank();
            }
            LayoutConfig config = GSON.fromJson(Files.readString(file), LayoutConfig.class);
            Set<Integer> seen = new HashSet<>();
            for (Pin pin : config.slots()) {
                if (pin.item() == null || !seen.add(pin.inventorySlot())) {
                    throw new IllegalArgumentException("Missing item or repeated slot: " + pin);
                }
            }
            return config;
        } catch (Exception e) {
            InventoryLayoutClient.LOGGER.error("Can't use {}, so no slots are set", file, e);
            return blank();
        }
    }
}
