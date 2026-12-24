package inventorderingmod;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;

import java.util.Locale;
import java.util.Optional;

/** The containers that can be ordered. Each can be turned off in the settings. */
enum ChestKind {
    /** Also double and trapped chests, chest minecarts and boats, and anything else that opens as a chest. */
    CHEST,
    BARREL,
    ENDER_CHEST,
    SHULKER_BOX;

    /** What the player last right-clicked, or null when that was not a block. */
    private static Block lastUsed;

    static void used(Block block) {
        lastUsed = block;
    }

    /** Chests, barrels and ender chests open the same screen, so its title tells them apart. */
    static Optional<ChestKind> of(Screen screen) {
        if (screen instanceof ShulkerBoxScreen) {
            return Optional.of(SHULKER_BOX);
        }
        if (!(screen instanceof ContainerScreen)) {
            return Optional.empty();
        }
        if (screen.getTitle().getContents() instanceof TranslatableContents title) {
            return Optional.of(switch (title.getKey()) {
                case "container.barrel" -> BARREL;
                case "container.enderchest" -> ENDER_CHEST;
                default -> CHEST;
            });
        }
        // Renamed on an anvil. Ender chests can't be.
        return Optional.of(lastUsed instanceof BarrelBlock ? BARREL : CHEST);
    }

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    String translationKey() {
        return "inventorderingmod.kind." + id();
    }
}
