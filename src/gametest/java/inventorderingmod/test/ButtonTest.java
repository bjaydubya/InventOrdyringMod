package inventorderingmod.test;

import inventorderingmod.LayoutButton;
import inventorderingmod.SettingsScreen;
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
        }
    }

    /** Opens the settings the way Mod Menu does, saves, and checks the default layout is what got written. */
    private static void settings(ClientGameTestContext context) {
        java.nio.file.Path file = FabricLoader.getInstance().getConfigDir().resolve("inventorderingmod.json");
        try {
            String before = java.nio.file.Files.readString(file);
            context.setScreen(() -> new SettingsScreen().getModConfigScreenFactory().create(null));
            context.waitTicks(10);
            context.takeScreenshot("settings");
            context.runOnClient(client -> ((me.shedaniel.clothconfig2.gui.AbstractConfigScreen) client.gui.screen()).saveAll(false));
            context.waitTicks(5);
            String after = java.nio.file.Files.readString(file);
            check(before.equals(after), "settings changed on save: " + after);
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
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
