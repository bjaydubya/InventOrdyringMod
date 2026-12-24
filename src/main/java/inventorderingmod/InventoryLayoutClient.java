package inventorderingmod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

public final class InventoryLayoutClient implements ClientModInitializer {
    static final Logger LOGGER = LoggerFactory.getLogger("inventorderingmod");

    @Override
    public void onInitializeClient() {
        LayoutConfig.load();
        ChestLayout.load();
        ChestOptions.load();
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.isClientSide()) {
                ChestKind.used(level.getBlockState(hit.getBlockPos()).getBlock());
            }
            return InteractionResult.PASS;
        });
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide()) {
                ChestKind.used(null);
            }
            return InteractionResult.PASS;
        });
    }

    /** Whether this is a container the settings allow to be ordered. */
    public static boolean canOrder(Screen screen) {
        return ChestKind.of(screen).filter(ChestOptions.current()::allows).isPresent();
    }

    /** Arranges the open screen: the player's inventory, or the chest or shulker box in front of them. */
    public static void apply(Minecraft minecraft) {
        if (minecraft.player == null || minecraft.gameMode == null || minecraft.player.isSpectator()) {
            return;
        }
        AbstractContainerMenu menu = minecraft.player.containerMenu;
        Map<Item, Integer> creativeOrder = CreativeOrder.read(
                minecraft.player.connection.enabledFeatures(), minecraft.player.connection.registryAccess());
        UnaryOperator<List<ItemStack>> sorter = stacks -> Sorter.sort(stacks, creativeOrder);
        int[] menuSlots;
        UnaryOperator<List<ItemStack>> arrange;
        if (menu == minecraft.player.inventoryMenu) {
            menuSlots = inventorySlots(menu, minecraft.player.getInventory());
            arrange = current -> LayoutPlanner.arrange(current, LayoutConfig.load().slots(), sorter);
        } else if (menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu) {
            // A chest's own slots come first in its screen, ahead of the player's.
            menuSlots = IntStream.range(0, menu.slots.size())
                    .filter(i -> menu.slots.get(i).container != minecraft.player.getInventory()).toArray();
            arrange = current -> ChestLayout.selected().arrange(current, creativeOrder, new ItemColors(minecraft));
        } else {
            return;
        }
        if (!menu.getCarried().isEmpty()) {
            tell(minecraft, "inventorderingmod.cursor");
            return;
        }

        List<ItemStack> current = Arrays.stream(menuSlots).mapToObj(i -> menu.slots.get(i).getItem().copy()).toList();
        Optional<List<ClickPlan.Click>> clicks = ClickPlan.between(current, arrange.apply(current));
        if (clicks.isEmpty()) {
            tell(minecraft, "inventorderingmod.no_plan");
            return;
        }
        // Ordinary inventory clicks, so this works on any server.
        for (ClickPlan.Click click : clicks.get()) {
            minecraft.gameMode.handleContainerInput(
                    menu.containerId, menuSlots[click.slot()], click.right() ? 1 : 0, ContainerInput.PICKUP, minecraft.player);
        }
    }

    /** Opens the settings from the inventory, and comes back to it. A chest is closed first, so that one leads back to the game. */
    static void openSettings(Minecraft minecraft, boolean chest) {
        if (!minecraft.player.containerMenu.getCarried().isEmpty()) {
            tell(minecraft, "inventorderingmod.cursor");
            return;
        }
        if (chest) {
            minecraft.player.closeContainer();
            minecraft.gui.setScreen(new SettingsScreen(null, SettingsScreen.CHESTS));
        } else {
            minecraft.gui.setScreen(new SettingsScreen(new InventoryScreen(minecraft.player)));
        }
    }

    /** Maps inventory positions 0-35 to their slot numbers in the open screen. */
    private static int[] inventorySlots(AbstractContainerMenu menu, Inventory inventory) {
        int[] result = new int[LayoutPlanner.SIZE];
        Arrays.fill(result, -1);
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (slot.container == inventory && slot.getContainerSlot() < LayoutPlanner.SIZE) {
                result[slot.getContainerSlot()] = i;
            }
        }
        return result;
    }

    private static void tell(Minecraft minecraft, String key) {
        minecraft.gui.chatListener().handleSystemMessage(Component.translatable(key), true);
    }
}
