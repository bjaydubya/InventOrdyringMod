package inventorderingmod.test;

import inventorderingmod.LayoutButton;
import inventorderingmod.ModMenuEntry;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Presses the real button in a real single-player world and checks what the server ends up with. */
public final class ButtonTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            var server = world.getServer();
            check(slots(read()) == 0, "a new install should start blank");
            java.nio.file.Files.writeString(file(), LAYOUT);
            server.runCommand("gamemode survival @a");
            String[] start = {
                    "0 iron_sword", "1 netherite_pickaxe[enchantments={silk_touch:1,efficiency:5}]", "2 torch 6", "5 shield",
                    "9 cooked_beef 64", "10 golden_carrot 21", "11 netherite_sword[enchantments={sharpness:5}]",
                    "12 netherite_pickaxe[enchantments={fortune:3}]", "13 netherite_axe", "14 netherite_shovel",
                    "15 bow[damage=200]", "16 firework_rocket 51", "17 firework_rocket 20", "20 ender_chest 2",
                    "22 arrow 64", "23 arrow 2", "27 coal 47", "28 ender_pearl 9", "30 leather 2"};
            for (String line : start) {
                String[] parts = line.split(" ", 2);
                server.runCommand("item replace entity @a container." + parts[0] + " with minecraft:" + parts[1]);
            }
            context.waitTicks(10);
            Map<String, Integer> before = server.computeOnServer(s -> total(s.getPlayerList().getPlayers().getFirst()));

            context.getInput().pressKey(options -> options.keyInventory);
            context.waitForScreen(InventoryScreen.class);
            context.takeScreenshot("before");
            context.clickScreenButton("inventorderingmod.button");
            context.waitTicks(10);
            context.takeScreenshot("after");

            List<String> onServer = server.computeOnServer(s -> list(s.getPlayerList().getPlayers().getFirst()));
            List<String> onClient = context.computeOnClient(client -> list(client.player));
            System.out.println("LAYOUT " + onServer);
            check(onServer.equals(onClient), "client and server disagree: " + onClient);
            check(before.equals(server.computeOnServer(s -> total(s.getPlayerList().getPlayers().getFirst()))), "items changed");
            String[] hotbar = {"netherite_sword 1", "netherite_pickaxe 1", "netherite_axe 1", "netherite_shovel 1", "bow 1",
                    "shield 1", "air 0", "golden_carrot 21", "firework_rocket 64"};
            for (int i = 0; i < 9; i++) {
                check(onServer.get(i).equals(hotbar[i]), "slot " + i + " holds " + onServer.get(i));
            }
            check(onServer.get(27).equals("ender_chest 2") && onServer.get(28).equals("netherite_pickaxe 1"), "bottom row");
            check(context.computeOnClient(client -> client.player.getInventory().getItem(1).getEnchantments().toString()).contains("fortune"),
                    "Fortune pickaxe is not in the hotbar");
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitTicks(5);
            doubleChest(context, server);
            settings(context);
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    private static final String LAYOUT = """
            {"slots": [{"row": "hotbar", "column": 1, "item": "sword"}, {"row": "hotbar", "column": 2, "item": "pickaxe", "prefer": "fortune"},
            {"row": "hotbar", "column": 3, "item": "axe"}, {"row": "hotbar", "column": 4, "item": "shovel"}, {"row": "hotbar", "column": 5, "item": "bow"},
            {"row": "hotbar", "column": 8, "item": "food"}, {"row": "hotbar", "column": 9, "item": "firework_rocket"},
            {"row": "bottom", "column": 1, "item": "ender_chest"}, {"row": "bottom", "column": 2, "item": "pickaxe", "prefer": "silk_touch"}]}""";

    private static java.nio.file.Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("inventorderingmod.json");
    }

    private static String read() {
        try {
            return java.nio.file.Files.readString(file());
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    /** Uses the settings page with a real mouse and keyboard. */
    private static void settings(ClientGameTestContext context) {
        String before = read();
        open(context);
        context.takeScreenshot("settings");
        click(context, "inventorderingmod.save");
        check(before.replaceAll("\\s", "").contains("sword") && slots(read()) == 9, "saving without changes lost slots: " + read());

        // Click the sixth box, type, and take the first match with Enter.
        open(context);
        clickBox(context, 5);
        context.getInput().typeChars("arrow");
        context.waitTicks(3);
        context.takeScreenshot("settings_arrow");
        context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
        // Then the seventh, and pick the second match with the mouse.
        clickBox(context, 6);
        context.getInput().typeChars("arrow");
        context.waitTicks(3);
        double[] line = context.computeOnClient(client -> new double[]{(client.gui.screen().width - 410) / 2.0 + 260, 40 + 18 + 9});
        clickAt(context, line);
        context.takeScreenshot("settings_picked");
        click(context, "inventorderingmod.save");
        check(slots(read()) == 11 && read().contains("\"arrow\"") && read().contains("_arrow\""), "arrows not saved: " + read());

        // Tab moves to the next box, and the bottom row is a tab away.
        open(context);
        click(context, "inventorderingmod.row.bottom");
        context.takeScreenshot("settings_bottom");
        clickBox(context, 3);
        context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_TAB);
        context.waitTicks(3);
        context.getInput().typeChars("ender pearl");
        context.waitTicks(3);
        context.takeScreenshot("settings_tab");
        click(context, "inventorderingmod.save");
        check(read().replaceAll("\\s", "").contains("\"bottom\",\"column\":5,\"item\":\"ender_pearl\""), "tab went to the wrong slot: " + read());

        // Typing over a finished box replaces it, and a mistake can't be saved.
        open(context);
        clickBox(context, 0);
        context.getInput().typeChars("arrowz");
        context.waitTicks(3);
        context.takeScreenshot("settings_mistake");
        check(context.computeOnClient(client -> client.gui.screen().children().stream()
                .filter(net.minecraft.client.gui.components.Button.class::isInstance)
                .map(net.minecraft.client.gui.components.Button.class::cast)
                .anyMatch(button -> button.getMessage().getString().equals("Save") && !button.active)), "a mistake could be saved");
        check(context.computeOnClient(client -> client.gui.screen().children().stream()
                .filter(net.minecraft.client.gui.components.EditBox.class::isInstance)
                .map(net.minecraft.client.gui.components.EditBox.class::cast).findFirst().orElseThrow().getValue()).equals("arrowz"),
                "typing did not replace the old text");
        click(context, "gui.cancel");
        check(slots(read()) == 12, "cancel changed the slots");

        open(context);
        click(context, "inventorderingmod.clear_all");
        context.takeScreenshot("settings_blank");
        click(context, "inventorderingmod.save");
        check(slots(read()) == 0, "clear all left something: " + read());

        context.setScreen(() -> new com.terraformersmc.modmenu.gui.ModsScreen(null));
        context.waitTicks(20);
        context.takeScreenshot("mods_list");

        // From the inventory: right-click the button, copy the hotbar and the bottom row, save, and be back.
        context.setScreen(() -> null);
        context.waitTicks(3);
        context.getInput().pressKey(options -> options.keyInventory);
        context.waitForScreen(InventoryScreen.class);
        List<String> carried = context.computeOnClient(client -> list(client.player));
        double[] button = buttonPosition(context);
        context.getInput().setCursorPos(button[0], button[1]);
        context.waitTicks(3);
        context.takeScreenshot("inventory_tooltip");
        context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitForScreen(inventorderingmod.SettingsScreen.class);
        click(context, "inventorderingmod.copy_row");
        context.takeScreenshot("settings_copied");
        click(context, "inventorderingmod.row.bottom");
        click(context, "inventorderingmod.copy_row");
        context.takeScreenshot("settings_copied_bottom");
        click(context, "inventorderingmod.save");
        context.waitForScreen(InventoryScreen.class);
        System.out.println("COPIED " + read().replaceAll("\\s", ""));
        check(slots(read()) == 10, "copied slots: " + read());
        // The inventory already is as copied, so the button must leave those rows alone.
        context.clickScreenButton("inventorderingmod.button");
        context.waitTicks(10);
        List<String> now = context.computeOnClient(client -> list(client.player));
        check(carried.subList(0, 9).equals(now.subList(0, 9)) && carried.subList(27, 29).equals(now.subList(27, 29)),
                "copied rows moved: " + carried + " to " + now);
    }

    private static int slots(String json) {
        return json.split("\"column\"", -1).length - 1;
    }

    private static void open(ClientGameTestContext context) {
        context.setScreen(() -> new ModMenuEntry().getModConfigScreenFactory().create(null));
        context.waitTicks(5);
    }

    private static void click(ClientGameTestContext context, String button) {
        context.clickScreenButton(button);
        context.waitTicks(3);
    }

    private static void clickBox(ClientGameTestContext context, int index) {
        clickAt(context, context.computeOnClient(client -> {
            var box = client.gui.screen().children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance)
                    .map(net.minecraft.client.gui.components.EditBox.class::cast).toList().get(index);
            return new double[]{box.getX() + 20, box.getY() + 8};
        }));
    }

    private static void clickAt(ClientGameTestContext context, double[] at) {
        double scale = context.computeOnClient(client -> (double) client.getWindow().getGuiScale());
        context.getInput().setCursorPos(at[0] * scale, at[1] * scale);
        context.waitTicks(2);
        context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    /** Fills a double chest with a messy mix, presses its button and checks nothing went missing. */
    private static void doubleChest(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("execute at @p run setblock ~ ~ ~2 chest[facing=north,type=left]");
        server.runCommand("execute at @p run setblock ~1 ~ ~2 chest[facing=north,type=right]");
        String[] items = {"bone 11", "coal 40", "coal 40", "cobblestone 64", "bread 5", "iron_axe", "torch 30", "leather 3",
                "cobblestone 20", "oak_planks 64", "birch_planks 8", "stone 5", "oak_stairs 9", "arrow 9", "saddle", "golden_carrot 3", "iron_sword", "ender_pearl 4"};
        for (int i = 0; i < 27; i++) {
            for (int side = 0; side < 2; side++) {
                server.runCommand("execute at @p run item replace block ~" + side + " ~ ~2 container." + i
                        + " with minecraft:" + items[(i * 7 + side * 4) % items.length]);
            }
        }
        context.waitTicks(5);
        server.runOnServer(s -> {
            var player = s.getPlayerList().getPlayers().getFirst();
            var pos = player.blockPosition().offset(0, 0, 2);
            player.openMenu(player.level().getBlockState(pos).getMenuProvider(player.level(), pos));
        });
        context.waitForScreen(ContainerScreen.class);
        context.waitTicks(5);
        Map<String, Integer> before = server.computeOnServer(s -> chestTotal(s.getPlayerList().getPlayers().getFirst()));
        context.takeScreenshot("chest_before");
        context.clickScreenButton("inventorderingmod.chest");
        context.waitTicks(10);
        context.takeScreenshot("chest_after");
        Map<String, Integer> after = server.computeOnServer(s -> chestTotal(s.getPlayerList().getPlayers().getFirst()));
        System.out.println("CHEST " + after);
        System.out.println("ORDER " + server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst()
                .containerMenu.slots.stream().limit(54).map(slot -> slot.getItem().toString()).toList()));
        check(!before.isEmpty() && before.equals(after), "chest items changed: " + before);
        check(server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().containerMenu.getSlot(0).getItem()
                .is(Items.IRON_SWORD)), "chest was not ordered");
        otherLayouts(context, server, before);
        planks(context, server);
    }

    /** A storage room chest: each wood should get its own row. */
    private static void planks(ClientGameTestContext context, TestServerContext server) {
        String[] woods = {"birch", "oak", "acacia", "spruce", "jungle"};
        for (int i = 0; i < 27; i++) {
            for (int side = 0; side < 2; side++) {
                server.runCommand("execute at @p run item replace block ~" + side + " ~ ~2 container." + i + " with minecraft:"
                        + (i < 11 ? woods[(i * 2 + side) % 5] + "_planks " + (20 + i * 4) : "air"));
            }
        }
        context.waitTicks(5);
        double[] cursor = buttonPosition(context);
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        context.waitTicks(2);
        context.getInput().scroll(-1);
        context.waitTicks(2);
        context.getInput().scroll(-1);
        context.waitTicks(2);
        context.takeScreenshot("planks_before_tooltip");
        Map<String, Integer> before = server.computeOnServer(s -> chestTotal(s.getPlayerList().getPlayers().getFirst()));
        context.clickScreenButton("inventorderingmod.chest");
        context.waitTicks(10);
        context.getInput().setCursorPos(1, 1);
        context.waitTicks(2);
        context.takeScreenshot("planks_types");
        List<String> after = server.computeOnServer(s -> chestList(s.getPlayerList().getPlayers().getFirst()));
        System.out.println("CHEST planks " + after);
        check(before.equals(server.computeOnServer(s -> chestTotal(s.getPlayerList().getPlayers().getFirst()))), "planks changed");
        String[] order = {"oak", "spruce", "birch", "jungle", "acacia"};
        for (int row = 0; row < order.length; row++) {
            check(after.get(row * 9).endsWith(":" + order[row] + "_planks"), "row " + row + " starts with " + after.get(row * 9));
        }
    }

    private static double[] buttonPosition(ClientGameTestContext context) {
        return context.computeOnClient(client -> {
            var button = client.gui.screen().children().stream()
                    .filter(LayoutButton.class::isInstance).map(LayoutButton.class::cast).findFirst().orElseThrow();
            double scale = client.getWindow().getGuiScale();
            return new double[]{(button.getX() + 5) * scale, (button.getY() + 4) * scale};
        });
    }

    /** Scrolls over the button to each layout in turn, and presses it. */
    private static void otherLayouts(ClientGameTestContext context, TestServerContext server, Map<String, Integer> before) {
        double[] cursor = buttonPosition(context);
        for (String layout : new String[]{"rows", "types", "color", "packed"}) {
            context.getInput().setCursorPos(cursor[0], cursor[1]);
            context.waitTicks(2);
            List<String> untouched = server.computeOnServer(s -> chestList(s.getPlayerList().getPlayers().getFirst()));
            context.getInput().scroll(-1);
            context.waitTicks(5);
            check(untouched.equals(server.computeOnServer(s -> chestList(s.getPlayerList().getPlayers().getFirst()))),
                    "scrolling moved items");
            try {
                check(java.nio.file.Files.readString(FabricLoader.getInstance().getConfigDir()
                        .resolve("inventorderingmod-chest.txt")).equals(layout), "expected layout " + layout);
            } catch (java.io.IOException e) {
                throw new AssertionError(e);
            }
            context.takeScreenshot("chest_" + layout + "_tooltip");
            context.clickScreenButton("inventorderingmod.chest");
            context.waitTicks(10);
            context.getInput().setCursorPos(1, 1);
            context.waitTicks(2);
            context.takeScreenshot("chest_" + layout);
            List<String> onServer = server.computeOnServer(s -> chestList(s.getPlayerList().getPlayers().getFirst()));
            System.out.println("CHEST " + layout + " " + onServer);
            int[] rowsStartWith = {0, 9, 18, 36, 45};
            String[] starts = {"iron_sword", "arrow", "oak_planks", "coal", "saddle"};
            for (int i = 0; layout.equals("rows") && i < starts.length; i++) {
                check(onServer.get(rowsStartWith[i]).endsWith(":" + starts[i]), "row starts with " + onServer.get(rowsStartWith[i]));
            }
            check(onServer.equals(context.computeOnClient(client -> chestList(client.player))), "client and server disagree");
            check(before.equals(server.computeOnServer(s -> chestTotal(s.getPlayerList().getPlayers().getFirst()))),
                    layout + " changed the items");
        }
    }

    private static List<String> chestList(Player player) {
        return player.containerMenu.slots.stream().limit(54).map(slot -> slot.getItem().toString()).toList();
    }

    private static Map<String, Integer> chestTotal(Player player) {
        Map<String, Integer> result = new TreeMap<>();
        for (int i = 0; i < 54; i++) {
            ItemStack stack = player.containerMenu.getSlot(i).getItem();
            if (!stack.isEmpty()) {
                result.merge(stack.getItem().toString(), stack.getCount(), Integer::sum);
            }
        }
        return result;
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }

    private static List<String> list(Player player) {
        List<String> result = new ArrayList<>();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            result.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath() + " " + stack.getCount());
        }
        return result;
    }

    private static Map<String, Integer> total(Player player) {
        Map<String, Integer> result = new TreeMap<>();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty()) {
                result.merge(stack.getItem() + " " + stack.getComponentsPatch(), stack.getCount(), Integer::sum);
            }
        }
        return result;
    }
}
