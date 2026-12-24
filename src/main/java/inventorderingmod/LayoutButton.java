package inventorderingmod;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;

/** Sits at the top right of the slots it arranges, or left of Inventory Sorter's button when that mod is installed. */
public final class LayoutButton extends ImageButton {
    public static final int WIDTH = 10;
    public static final int HEIGHT = 9;
    private static final Identifier NORMAL = texture("layout_button");
    private static final Identifier HOVERED = texture("layout_button_hovered");

    private final Component help;

    public LayoutButton(String name) {
        super(0, 0, WIDTH, HEIGHT, new WidgetSprites(NORMAL, HOVERED), null, Component.translatable(name));
        help = Component.translatable(name + ".help").withStyle(ChatFormatting.GRAY);
    }

    @Override
    public void onPress(InputWithModifiers input) {
        InventoryLayoutClient.apply(Minecraft.getInstance());
    }

    @Override
    public void extractContents(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
        context.blit(RenderPipelines.GUI_TEXTURED, isHovered() ? HOVERED : NORMAL,
                getX(), getY(), 0, 0, WIDTH, HEIGHT, WIDTH, HEIGHT);
        if (isHovered()) {
            context.setComponentTooltipForNextFrame(Minecraft.getInstance().font, List.of(
                    getMessage(),
                    help), mouseX, mouseY);
        }
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath("inventorderingmod", "textures/gui/" + name + ".png");
    }
}
