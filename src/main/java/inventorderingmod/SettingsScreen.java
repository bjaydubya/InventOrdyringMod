package inventorderingmod;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The settings page in Mod Menu. Only loaded when Mod Menu is installed. */
public final class SettingsScreen implements ModMenuApi {
    private static final List<String> CHOICES = List.of("", "sword", "pickaxe", "pickaxe with fortune",
            "pickaxe with silk_touch", "axe", "shovel", "hoe", "spear", "bow", "crossbow", "trident", "mace", "shield",
            "food", "firework_rocket", "ender_chest", "ender_pearl", "torch", "water_bucket", "totem_of_undying");

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return FabricLoader.getInstance().isModLoaded("cloth-config") ? SettingsScreen::create : parent -> null;
    }

    public static Screen create(Screen parent) {
        ConfigBuilder builder = ConfigBuilder.create().setParentScreen(parent).setTitle(Component.literal("InventOrderingMod"));
        ConfigEntryBuilder entries = builder.entryBuilder();
        LayoutConfig config = LayoutConfig.load();
        List<LayoutConfig.Pin> edited = new ArrayList<>();
        for (String row : LayoutConfig.ROWS) {
            ConfigCategory category = builder.getOrCreateCategory(Component.translatable("inventorderingmod.row." + row));
            for (int i = 1; i <= 9; i++) {
                int column = i;
                category.addEntry(entries.startStringDropdownMenu(
                                Component.translatable("inventorderingmod.slot", column), config.textAt(row, column))
                        .setSelections(CHOICES)
                        .setSuggestionMode(true)
                        .setDefaultValue(LayoutConfig.defaults().textAt(row, column))
                        .setTooltip(Component.translatable("inventorderingmod.slot.help"))
                        .setErrorSupplier(text -> LayoutConfig.isValid(text) ? Optional.empty()
                                : Optional.of(Component.translatable("inventorderingmod.slot.unknown")))
                        .setSaveConsumer(text -> LayoutConfig.Pin.parse(row, column, text).ifPresent(edited::add))
                        .build());
            }
        }
        builder.setSavingRunnable(() -> {
            new LayoutConfig(List.copyOf(edited)).save();
            edited.clear();
        });
        return builder.build();
    }
}
