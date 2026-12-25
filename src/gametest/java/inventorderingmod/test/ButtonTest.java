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
            chestSettings(context, server);
            everyMethod(context, server);
            minerals(context, server);
            fullOfStone(context, server);
            failedSave(context);
            enchantments(context);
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

    /** Turns shulker boxes and barrels off and changes the menu, then opens each container the way a player does. */
    private static void chestSettings(ClientGameTestContext context, TestServerContext server) {
        context.setScreen(() -> null);
        String[] blocks = {"chest", "barrel", "barrel{CustomName:'Mine'}", "shulker_box", "ender_chest"};
        for (String block : blocks) {
            check(buttonOn(context, server, block), "no button on " + block + " at first");
        }

        // The last one is right-clicked from its own button.
        use(context, server, "chest");
        double[] button = buttonPosition(context);
        context.getInput().setCursorPos(button[0], button[1]);
        context.waitTicks(3);
        context.takeScreenshot("chest_tooltip_before");
        context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitForScreen(inventorderingmod.SettingsScreen.class);
        context.waitTicks(5);
        check(server.computeOnServer(s -> {
            var player = s.getPlayerList().getPlayers().getFirst();
            return player.containerMenu == player.inventoryMenu;
        }), "the chest stayed open on the server");
        context.takeScreenshot("chests_tab");
        // Every method explains itself, also the ones that can't be added to a full menu.
        for (String label : new String[]{"Material rows", "Packed together", "Rarest first"}) {
            hover(context, label);
            context.takeScreenshot("chests_tab_help_" + label.toLowerCase(java.util.Locale.ROOT).replace(' ', '_'));
        }
        // Leaving every method unticked can't be saved.
        for (String label : new String[]{"Packed together", "Group rows", "Type rows", "By color"}) {
            pick(context, label);
        }
        context.takeScreenshot("chests_tab_none");
        check(context.computeOnClient(client -> client.gui.screen().children().stream()
                .filter(net.minecraft.client.gui.components.Button.class::isInstance)
                .map(net.minecraft.client.gui.components.Button.class::cast)
                .anyMatch(b -> b.getMessage().getString().equals("Save") && !b.active)), "no sorting method could be saved");
        for (String label : new String[]{"Color columns", "Most first", "Light to dark"}) {
            pick(context, label);
        }
        for (String label : new String[]{"Barrels", "Shulker boxes"}) {
            tick(context, label);
        }
        // Switching tabs keeps the ticks.
        click(context, "inventorderingmod.row.hotbar");
        click(context, "inventorderingmod.row.chests");
        context.takeScreenshot("chests_tab_changed");
        String slots = read();
        click(context, "inventorderingmod.save");
        check(slots.equals(read()), "the chest page changed the slots");

        boolean[] expected = {true, false, false, false, true};
        for (int i = 0; i < blocks.length; i++) {
            check(buttonOn(context, server, blocks[i]) == expected[i], "wrong button on " + blocks[i]);
        }
        use(context, server, "chest");
        button = buttonPosition(context);
        context.getInput().setCursorPos(button[0], button[1]);
        context.waitTicks(3);
        List<String> chosen = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            context.getInput().scroll(-1);
            context.waitTicks(3);
            try {
                chosen.add(java.nio.file.Files.readString(FabricLoader.getInstance().getConfigDir().resolve("inventorderingmod-chest.txt")));
            } catch (java.io.IOException e) {
                throw new AssertionError(e);
            }
        }
        context.takeScreenshot("chest_tooltip_after");
        check(chosen.equals(List.of("most", "light", "color_columns", "most")), "scrolled through " + chosen);
        context.setScreen(() -> null);
    }

    private static void pick(ClientGameTestContext context, String label) {
        clickAt(context, context.computeOnClient(client -> {
            var button = client.gui.screen().children().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance)
                    .map(net.minecraft.client.gui.components.Button.class::cast)
                    .filter(b -> b.getMessage().getString().endsWith(label)).findFirst().orElseThrow();
            return new double[]{button.getX() + 6, button.getY() + 6};
        }));
    }

    private static void tick(ClientGameTestContext context, String label) {
        clickAt(context, context.computeOnClient(client -> {
            var box = client.gui.screen().children().stream().filter(net.minecraft.client.gui.components.Checkbox.class::isInstance)
                    .map(net.minecraft.client.gui.components.Checkbox.class::cast)
                    .filter(b -> b.getMessage().getString().equals(label)).findFirst().orElseThrow();
            return new double[]{box.getX() + 6, box.getY() + 6};
        }));
    }

    private static boolean buttonOn(ClientGameTestContext context, TestServerContext server, String block) {
        use(context, server, block);
        context.takeScreenshot("open_" + block.replaceAll("\\W", "_"));
        boolean result = context.computeOnClient(client -> client.gui.screen().children().stream().anyMatch(LayoutButton.class::isInstance));
        context.runOnClient(client -> client.player.closeContainer());
        context.waitTicks(5);
        return result;
    }

    /** Orders the same messy chest by each method in turn. */
    private static void everyMethod(ClientGameTestContext context, TestServerContext server) {
        java.nio.file.Path options = FabricLoader.getInstance().getConfigDir().resolve("inventorderingmod-chest-options.json");
        for (String[] four : new String[][]{{"color_rows", "color_columns", "light", "columns"}, {"creative", "alphabet", "most", "fewest"}, {"rarest", "tallest"}}) {
            open(context);
            click(context, "inventorderingmod.row.chests");
            for (String id : java.util.stream.Stream.of("packed", "rows", "types", "color", "color_rows", "color_columns", "light", "columns",
                    "creative", "alphabet", "most", "fewest").filter(id -> readOptions(options).contains("\"" + id + "\"")).toList()) {
                pick(context, net.minecraft.client.resources.language.I18n.get("inventorderingmod.short." + id));
            }
            for (String id : four) {
                pick(context, net.minecraft.client.resources.language.I18n.get("inventorderingmod.short." + id));
            }
            click(context, "inventorderingmod.save");
            for (int step = 0; step < four.length; step++) {
                use(context, server, "chest");
                String[] items = {"red_wool 40", "red_concrete 12", "poppy 9", "yellow_wool 30", "gold_ingot 22", "dandelion 5", "blue_wool 64",
                        "blue_wool 11", "lapis_lazuli 33", "green_wool 7", "emerald 3", "white_wool 50", "black_wool 18", "enchanted_golden_apple 1",
                        "nether_star 1", "pink_wool 25", "oak_planks 64", "oak_planks 64", "oak_planks 10",
                        "oak_door 3", "oak_slab 20", "white_carpet 8"};
                for (int i = 0; i < 27; i++) {
                    int from = i * 11 % 27;
                    server.runCommand("execute at @p run item replace block ~ ~1 ~2 container." + i + " with minecraft:"
                            + (from < items.length ? items[from] : "air"));
                }
                context.waitTicks(5);
                double[] at = buttonPosition(context);
                context.getInput().setCursorPos(at[0], at[1]);
                context.waitTicks(2);
                if (step > 0) {
                    context.getInput().scroll(-1);
                    context.waitTicks(2);
                }
                Map<String, Integer> before = server.computeOnServer(s -> chestTotal(s.getPlayerList().getPlayers().getFirst(), 27));
                context.clickScreenButton("inventorderingmod.chest");
                context.waitTicks(10);
                context.getInput().setCursorPos(1, 1);
                context.waitTicks(2);
                context.takeScreenshot("method_" + four[step]);
                Map<String, Integer> after = server.computeOnServer(s -> chestTotal(s.getPlayerList().getPlayers().getFirst(), 27));
                check(before.size() == 19, "test chest holds " + before);
                check(before.equals(after), four[step] + " changed the items: " + before + " to " + after);
                List<String> ordered = server.computeOnServer(s -> chestList(s.getPlayerList().getPlayers().getFirst()));
                String order = ordered.toString();
                check(!four[step].equals("color_rows") || order.indexOf("poppy") < order.indexOf("yellow_wool")
                        && order.indexOf("dandelion") < order.indexOf("green_wool"), "flowers are not with their color: " + ordered);
                System.out.println("METHOD " + four[step] + " " + server.computeOnServer(s -> chestList(s.getPlayerList().getPlayers().getFirst()).subList(0, 27)));
                context.runOnClient(client -> client.player.closeContainer());
                context.waitTicks(5);
            }
        }
    }

    /** A double chest of blocks, ingots and nuggets. */
    private static void minerals(ClientGameTestContext context, TestServerContext server) {
        open(context);
        click(context, "inventorderingmod.row.chests");
        for (String label : new String[]{"Rarest first", "Tallest first", "Material rows"}) {
            pick(context, label);
        }
        context.takeScreenshot("chests_tab_materials");
        click(context, "inventorderingmod.save");
        String[] items = {"quartz_block 60", "coal_block 64", "coal_block 64", "coal_block 64", "coal_block 7", "iron_block 64", "gold_block 64",
                "gold_block 64", "gold_block 64", "gold_block 64", "gold_block 64", "gold_block 31", "emerald_block 64", "emerald_block 64",
                "emerald_block 64", "emerald_block 64", "emerald_block 64", "emerald_block 16", "amethyst_cluster 64", "slime_block 35",
                "quartz 64", "quartz 64", "quartz 64", "quartz 2", "coal 21", "copper_ingot 1", "iron_nugget 24", "gold_nugget 16", "gold_ingot 55", "emerald 5"};
        server.runCommand("execute at @p run fill ~-1 ~ ~2 ~2 ~2 ~2 air");
        server.runCommand("execute at @p run setblock ~ ~1 ~2 chest[facing=north,type=left]");
        server.runCommand("execute at @p run setblock ~1 ~1 ~2 chest[facing=north,type=right]");
        for (int i = 0; i < 54; i++) {
            int from = i * 23 % 54;
            if (from < items.length) {
                server.runCommand("execute at @p run item replace block ~" + i / 27 + " ~1 ~2 container." + i % 27 + " with minecraft:" + items[from]);
            }
        }
        context.waitTicks(5);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitForScreen(ContainerScreen.class);
        context.waitTicks(5);
        Map<String, Integer> before = server.computeOnServer(s -> chestTotal(s.getPlayerList().getPlayers().getFirst()));
        check(before.size() == 14, "test chest holds " + before);
        context.clickScreenButton("inventorderingmod.chest");
        context.waitTicks(10);
        context.getInput().setCursorPos(1, 1);
        context.waitTicks(2);
        context.takeScreenshot("materials");
        List<String> after = server.computeOnServer(s -> chestList(s.getPlayerList().getPlayers().getFirst()));
        System.out.println("CHEST materials " + after);
        check(before.equals(server.computeOnServer(s -> chestTotal(s.getPlayerList().getPlayers().getFirst()))), "materials changed the items");
        check(after.get(19).contains("iron") && after.get(21).contains("amethyst"), "shared row is out of order: " + after);
        String[] words = {"quartz", "coal", "copper|iron|amethyst", "gold", "emerald", "slime"};
        for (int slot = 0; slot < 54; slot++) {
            check(after.get(slot).matches(".*(air|" + words[slot / 9] + ").*"), "slot " + slot + " holds " + after.get(slot));
        }
    }

    private static void fullOfStone(ClientGameTestContext context, TestServerContext server) {
        context.runOnClient(client -> client.player.closeContainer());
        context.waitTicks(5);
        use(context, server, "chest");
        for (int i = 0; i < 27; i++) {
            server.runCommand("execute at @p run item replace block ~ ~1 ~2 container." + i + " with minecraft:stone " + (i == 0 ? 5 : 64));
        }
        context.waitTicks(5);
        context.clickScreenButton("inventorderingmod.chest");
        context.waitTicks(10);
        List<Integer> counts = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().containerMenu.slots.stream()
                .limit(27).map(slot -> slot.getItem().getCount()).toList());
        System.out.println("CHEST stone " + counts);
        check(counts.getFirst() == 64 && counts.getLast() == 5 && counts.stream().mapToInt(i -> i).sum() == 26 * 64 + 5, "stone: " + counts);
        context.runOnClient(client -> client.player.closeContainer());
        context.waitTicks(5);
    }

    private static void enchantments(ClientGameTestContext context) {
        open(context);
        Map<String, Boolean> expected = new java.util.LinkedHashMap<>();
        expected.put("axe with sharpness", true);
        expected.put("axe with sharpnes", false);
        expected.put("shovel with looting", false);
        expected.put("pickaxe with silk touch", true);
        expected.put("elytra with mending", true);
        expected.put("enchanted_book with mending", true);
        expected.put("food with fortune", false);
        expected.forEach((text, valid) -> {
            click(context, "inventorderingmod.row.top");
            click(context, "inventorderingmod.row.hotbar");
            clickBox(context, 2);
            context.getInput().typeChars(text);
            context.waitTicks(3);
            context.takeScreenshot("enchantment_" + text.replace(' ', '_'));
            boolean canSave = context.computeOnClient(client -> client.gui.screen().children().stream()
                    .filter(net.minecraft.client.gui.components.Button.class::isInstance)
                    .map(net.minecraft.client.gui.components.Button.class::cast)
                    .anyMatch(b -> b.getMessage().getString().equals("Save") && b.active));
            check(canSave == valid, text + ": save " + canSave);
        });
        click(context, "gui.cancel");
    }

    /** A folder in the file's place can't be overwritten. */
    private static void failedSave(ClientGameTestContext context) {
        java.nio.file.Path aside = file().resolveSibling("aside.json");
        try {
            String before = read();
            open(context);
            clickBox(context, 6);
            context.getInput().typeChars("ladder");
            context.waitTicks(3);
            context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
            context.waitTicks(3);
            java.nio.file.Files.move(file(), aside);
            java.nio.file.Files.createDirectories(file().resolve("folder"));
            click(context, "inventorderingmod.save");
            context.takeScreenshot("save_failed");
            check(context.computeOnClient(client -> client.gui.screen() instanceof inventorderingmod.SettingsScreen), "closed without saving");
            java.nio.file.Files.delete(file().resolve("folder"));
            java.nio.file.Files.delete(file());
            java.nio.file.Files.move(aside, file());
            check(before.equals(read()), "the old file changed");
            click(context, "inventorderingmod.save");
            check(read().contains("ladder") && !context.computeOnClient(client -> client.gui.screen() instanceof inventorderingmod.SettingsScreen),
                    "second try did not save: " + read());
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    private static String readOptions(java.nio.file.Path options) {
        try {
            return java.nio.file.Files.readString(options);
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    /** Puts the block in front of the player and right-clicks it. */
    private static void use(ClientGameTestContext context, TestServerContext server, String block) {
        server.runCommand("execute at @p run fill ~-1 ~ ~2 ~2 ~2 ~2 air");
        server.runCommand("execute at @p run setblock ~ ~1 ~2 " + block);
        server.runCommand("item replace entity @p weapon.mainhand with air");
        server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 0");
        context.waitTicks(5);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitFor(client -> client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen);
        context.waitTicks(3);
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

    private static void hover(ClientGameTestContext context, String label) {
        double[] at = context.computeOnClient(client -> {
            var widget = client.gui.screen().children().stream().filter(net.minecraft.client.gui.components.AbstractWidget.class::isInstance)
                    .map(net.minecraft.client.gui.components.AbstractWidget.class::cast)
                    .filter(w -> w.getMessage().getString().endsWith(label)).findFirst().orElseThrow();
            double scale = client.getWindow().getGuiScale();
            return new double[]{(widget.getX() + 20) * scale, (widget.getY() + 8) * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(15);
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
        return chestTotal(player, 54);
    }

    private static Map<String, Integer> chestTotal(Player player, int size) {
        Map<String, Integer> result = new TreeMap<>();
        for (int i = 0; i < size; i++) {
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
