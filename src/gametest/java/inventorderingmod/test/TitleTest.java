package inventorderingmod.test;

import inventorderingmod.ModMenuEntry;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.TitleScreen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** The settings must also work from the title screen. Runs first, because the game sets items up once a world loads. */
public final class TitleTest implements FabricClientGameTest {
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("inventorderingmod.json");

    @Override
    public void runTest(ClientGameTestContext context) {
        try {
            String before = Files.readString(CONFIG);
            Files.writeString(CONFIG, """
                    {"slots": [
                      {"row": "hotbar", "column": 1, "item": "sword"},
                      {"row": "hotbar", "column": 2, "item": "pickaxe", "prefer": "fortune"},
                      {"row": "hotbar", "column": 3, "item": "ender_pearl"},
                      {"row": "hotbar", "column": 4, "item": "elytra", "prefer": "mending"}
                    ]}""");
            context.setScreen(() -> new ModMenuEntry().getModConfigScreenFactory().create(new TitleScreen()));
            context.waitTicks(5);
            context.takeScreenshot("title_settings");
            check(context, "pickaxe with fortune");
            context.getInput().typeChars("ender pearl");
            context.waitTicks(3);
            context.takeScreenshot("title_settings_search");
            for (String row : new String[]{"top", "chests", "hotbar"}) {
                context.clickScreenButton("inventorderingmod.row." + row);
                context.waitTicks(3);
            }
            check(context, "pickaxe with fortune");
            context.clickScreenButton("inventorderingmod.save");
            context.waitForScreen(TitleScreen.class);
            if (!Files.readString(CONFIG).contains("fortune")) {
                throw new AssertionError("saving on the title screen lost a slot");
            }
            Files.writeString(CONFIG, before);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static void check(ClientGameTestContext context, String second) {
        context.runOnClient(client -> {
            var boxes = client.gui.screen().children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).toList();
            boolean save = client.gui.screen().children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .anyMatch(button -> button.getMessage().getString().equals("Save") && button.active);
            if (boxes.size() != 9 || !boxes.get(1).getValue().equals(second) || !save) {
                throw new AssertionError(boxes.size() + " boxes, can save: " + save);
            }
        });
    }
}
