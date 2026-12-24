package inventorderingmod;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.MapColor;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/** Finds the main color of an item: the one in its name, a block's color on a map, its material, or else its picture. */
final class ItemColors {
    private ItemColors() {
    }

    static Function<Item, Shade> reader(Minecraft minecraft) {
        Map<Item, Shade> known = new HashMap<>();
        return item -> known.computeIfAbsent(item, wanted -> read(minecraft, wanted));
    }

    private static Shade read(Minecraft minecraft, Item item) {
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        Optional<Shade> named = Shade.named(id.getPath());
        if (named.isPresent()) {
            return named.get();
        }
        if (item instanceof BlockItem block && block.getBlock().defaultMapColor() != MapColor.NONE) {
            return Shade.of(block.getBlock().defaultMapColor().col);
        }
        if (item == Items.CARROT) {
            // Its leaves cover more of the picture than the carrot does.
            return Shade.ORANGE;
        }
        Optional<Shade> material = Shade.of(Material.of(new ItemStack(item)));
        if (material.isPresent()) {
            return material.get();
        }
        for (String folder : new String[]{"item", "block"}) {
            Optional<Resource> picture = minecraft.getResourceManager().getResource(
                    Identifier.fromNamespaceAndPath(id.getNamespace(), "textures/" + folder + "/" + id.getPath() + ".png"));
            if (picture.isPresent()) {
                try (InputStream stream = picture.get().open(); NativeImage image = NativeImage.read(stream)) {
                    return Shade.mostCommon(image.getPixels());
                } catch (IOException | RuntimeException e) {
                    InventoryLayoutClient.LOGGER.warn("Can't read the picture of {}", id, e);
                }
            }
        }
        return Shade.NONE;
    }
}
