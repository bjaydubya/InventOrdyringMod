package inventorderingmod;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Sits at the top right of the slots it arranges, or left of Inventory Sorter's button when that mod is installed. */
public final class LayoutButton extends ImageButton {
    public static final int WIDTH = 10;
    public static final int HEIGHT = 9;
    private static final Identifier NORMAL = texture("layout_button");
    private static final Identifier HOVERED = texture("layout_button_hovered");

    private final boolean chest;
    private final Component help;
    private double scrolled;

    public LayoutButton(String name) {
        super(0, 0, WIDTH, HEIGHT, new WidgetSprites(NORMAL, HOVERED), null, Component.translatable(name));
        chest = name.equals("inventorderingmod.chest");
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
            context.setComponentTooltipForNextFrame(Minecraft.getInstance().font, tooltip(), mouseX, mouseY);
        }
    }

    private List<Component> tooltip() {
        Component settings = Component.translatable("inventorderingmod.button.settings").withStyle(ChatFormatting.GRAY);
        if (!chest) {
            return List.of(getMessage(), help, settings);
        }
        List<Component> lines = new ArrayList<>();
        lines.add(getMessage());
        for (ChestLayout layout : ChestOptions.current().offered()) {
            boolean selected = layout == ChestLayout.selected();
            lines.add(Component.literal(selected ? "> " : "   ").append(Component.translatable(layout.translationKey()))
                    .withStyle(selected ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY));
        }
        lines.add(help);
        lines.add(settings);
        return lines;
    }

    /** Right-clicking opens the settings. */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT || !isMouseOver(event.x(), event.y())) {
            return super.mouseClicked(event, doubled);
        }
        InventoryLayoutClient.openSettings(Minecraft.getInstance(), chest);
        return true;
    }

    /** Scrolling only picks the layout. Nothing moves until the button is pressed. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!chest || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        // Touchpads send many small steps, so wait for a whole one.
        scrolled += scrollY;
        if (Math.abs(scrolled) >= 1) {
            ChestLayout.select(ChestLayout.step(scrolled > 0 ? -1 : 1));
            scrolled = 0;
        }
        return true;
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath("inventorderingmod", "textures/gui/" + name + ".png");
    }
}
