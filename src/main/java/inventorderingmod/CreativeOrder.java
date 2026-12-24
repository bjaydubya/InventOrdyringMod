package inventorderingmod;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Where each item sits in the creative menu, whatever its wear or enchantments. */
final class CreativeOrder {
    private CreativeOrder() {
    }

    static Map<Item, Integer> read(FeatureFlagSet features, HolderLookup.Provider registries) {
        List<CreativeModeTab> tabs = CreativeModeTabs.allTabs().stream()
                .filter(tab -> tab.getType() == CreativeModeTab.Type.CATEGORY).toList();
        Map<Item, Integer> order = new HashMap<>();
        for (CreativeModeTab tab : tabs) {
            // The game only fills the tabs once the creative menu has been opened.
            if (tab.getDisplayItems().isEmpty()) {
                tab.buildContents(new CreativeModeTab.ItemDisplayParameters(features, false, registries));
            }
            for (ItemStack stack : tab.getDisplayItems()) {
                order.putIfAbsent(stack.getItem(), order.size());
            }
        }
        return order;
    }
}
