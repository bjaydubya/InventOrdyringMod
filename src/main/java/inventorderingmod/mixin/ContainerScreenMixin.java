package inventorderingmod.mixin;

import inventorderingmod.LayoutButton;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
abstract class ContainerScreenMixin extends Screen {
    @Shadow
    protected int imageWidth;
    @Shadow
    protected int leftPos;
    @Shadow
    protected int topPos;
    @Unique
    private static final int inventorderingmod$FROM_RIGHT =
            FabricLoader.getInstance().isModLoaded("inventorysorter") ? 32 : 20;
    @Unique
    private LayoutButton inventorderingmod$button;
    @Unique
    private int inventorderingmod$offsetY;

    protected ContainerScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void inventorderingmod$init(CallbackInfo info) {
        boolean inventory = (Object) this instanceof InventoryScreen;
        if (inventory || (Object) this instanceof ContainerScreen || (Object) this instanceof ShulkerBoxScreen) {
            inventorderingmod$button = addRenderableWidget(
                    new LayoutButton(inventory ? "inventorderingmod.button" : "inventorderingmod.chest"));
            inventorderingmod$offsetY = inventory ? 72 : 6;
            inventorderingmod$place();
        }
    }

    // The recipe book slides the inventory sideways, so follow it.
    @Inject(method = "extractContents", at = @At("HEAD"))
    private void inventorderingmod$follow(CallbackInfo info) {
        inventorderingmod$place();
    }

    // Container screens don't pass scrolling on to their buttons.
    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void inventorderingmod$scroll(double mouseX, double mouseY, double scrollX, double scrollY,
                                          CallbackInfoReturnable<Boolean> info) {
        if (inventorderingmod$button != null && inventorderingmod$button.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            info.setReturnValue(true);
        }
    }

    @Unique
    private void inventorderingmod$place() {
        if (inventorderingmod$button != null) {
            inventorderingmod$button.setPosition(leftPos + imageWidth - inventorderingmod$FROM_RIGHT, topPos + inventorderingmod$offsetY);
        }
    }
}
