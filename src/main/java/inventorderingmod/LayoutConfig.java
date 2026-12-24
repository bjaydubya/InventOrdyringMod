package inventorderingmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** The slots to fill, read from config/inventorderingmod.json on every press so edits apply without a restart. */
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
                    : Optional.of(new Pin(row, column, parts[0], parts.length > 1 ? parts[1].replace(' ', '_') : null));
        }

        String text() {
            return prefer == null ? item : item + " with " + prefer;
        }
    }

    /** Earlier entries choose first, so the first pickaxe slot gets the best pickaxe. */
    static LayoutConfig defaults() {
        return new LayoutConfig(List.of(
                new Pin("hotbar", 1, "sword", null),
                new Pin("hotbar", 2, "pickaxe", "fortune"),
                new Pin("hotbar", 3, "axe", null),
                new Pin("hotbar", 4, "shovel", null),
                new Pin("hotbar", 5, "bow", null),
                new Pin("hotbar", 8, "food", null),
                new Pin("hotbar", 9, "firework_rocket", null),
                new Pin("bottom", 1, "ender_chest", null),
                new Pin("bottom", 2, "pickaxe", "silk_touch")));
    }

    String textAt(String row, int column) {
        return slots.stream().filter(pin -> pin.row().equals(row) && pin.column() == column)
                .findFirst().map(Pin::text).orElse("");
    }

    static boolean isValid(String text) {
        return Pin.parse("hotbar", 1, text).map(pin -> Category.isKnown(pin.item())).orElse(true);
    }

    void save() {
        try {
            Files.writeString(file(), GSON.toJson(this));
        } catch (IOException e) {
            InventoryLayoutClient.LOGGER.error("Can't save {}", file(), e);
        }
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("inventorderingmod.json");
    }

    static LayoutConfig load() {
        Path file = file();
        try {
            if (Files.notExists(file)) {
                defaults().save();
                return defaults();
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
            InventoryLayoutClient.LOGGER.error("Can't use {}, so the built-in layout applies", file, e);
            return defaults();
        }
    }
}
