package inventorderingmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Which containers get a button, and which layouts it offers, in order. Kept in config/inventorderingmod-chest-options.json. */
record ChestOptions(Map<String, Boolean> containers, List<String> layouts) {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    /** More than this makes a long list to scroll through. */
    static final int MOST_LAYOUTS = 4;
    private static ChestOptions current = new ChestOptions(Map.of(), List.of("packed", "rows", "types", "color"));

    static ChestOptions current() {
        return current;
    }

    /** A copy to change before saving it. */
    ChestOptions copy() {
        return new ChestOptions(new TreeMap<>(containers), new ArrayList<>(layouts));
    }

    /** What the file doesn't mention keeps its default. */
    boolean allows(ChestKind kind) {
        return containers.getOrDefault(kind.id(), true);
    }

    /** The layout's place in the menu, from 1, or 0 when it isn't offered. */
    int place(ChestLayout layout) {
        return layouts.indexOf(layout.id()) + 1;
    }

    /** Puts a layout last in the menu, or takes it out so that the ones after it move up. */
    void toggle(ChestLayout layout) {
        if (!layouts.remove(layout.id()) && layouts.size() < MOST_LAYOUTS) {
            layouts.add(layout.id());
        }
    }

    /** Never empty, because the button needs something to do. */
    List<ChestLayout> offered() {
        List<ChestLayout> result = layouts.stream().flatMap(id -> Arrays.stream(ChestLayout.values()).filter(layout -> layout.id().equals(id))).toList();
        return result.isEmpty() ? List.of(ChestLayout.PACKED) : result;
    }

    void save() {
        current = copy();
        try {
            Files.writeString(file(), GSON.toJson(this));
        } catch (IOException e) {
            InventoryLayoutClient.LOGGER.error("Can't save {}", file(), e);
        }
    }

    static void load() {
        try {
            if (Files.exists(file())) {
                ChestOptions read = GSON.fromJson(Files.readString(file()), ChestOptions.class);
                current = new ChestOptions(Map.copyOf(read.containers()),
                        read.layouts().stream().distinct().limit(MOST_LAYOUTS).toList());
            }
        } catch (Exception e) {
            InventoryLayoutClient.LOGGER.error("Can't use {}, so every container can be ordered", file(), e);
        }
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("inventorderingmod-chest-options.json");
    }
}
