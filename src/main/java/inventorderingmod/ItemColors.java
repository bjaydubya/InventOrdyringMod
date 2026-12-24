package inventorderingmod;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.MapColor;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Finds the main color of an item: the one in its name, a block's color on a map, its material, or else its picture. */
final class ItemColors implements ChestLayout.Colors {
    private final Minecraft minecraft;
    private final Map<Item, Shade> shades = new HashMap<>();
    private final Map<Item, Integer> lights = new HashMap<>();

    ItemColors(Minecraft minecraft) {
        this.minecraft = minecraft;
    }

    @Override
    public Shade shade(Item item) {
        return shades.computeIfAbsent(item, this::readShade);
    }

    @Override
    public int light(Item item) {
        return lights.computeIfAbsent(item, this::readLight);
    }

    private int readLight(Item item) {
        return pixels(item).map(Shade::averageLight).orElseGet(() ->
                item instanceof BlockItem block ? Shade.light(block.getBlock().defaultMapColor().col) : 0);
    }

    private Shade readShade(Item item) {
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        Optional<Shade> named = Shade.named(id.getPath());
        if (named.isPresent()) {
            return named.get();
        }
        if (item instanceof BlockItem block && block.getBlock().defaultMapColor() != MapColor.NONE) {
            return Shade.of(block.getBlock().defaultMapColor().col);
        }
        Optional<Shade> material = Shade.of(Material.of(new ItemStack(item)));
        if (material.isPresent()) {
            return material.get();
        }
        return pixels(item).map(Shade::mostCommon).orElse(Shade.NONE);
    }

    private Optional<int[]> pixels(Item item) {
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        for (String folder : new String[]{"item", "block"}) {
            Optional<Resource> picture = minecraft.getResourceManager().getResource(
                    Identifier.fromNamespaceAndPath(id.getNamespace(), "textures/" + folder + "/" + id.getPath() + ".png"));
            if (picture.isPresent()) {
                try (InputStream stream = picture.get().open(); NativeImage image = NativeImage.read(stream)) {
                    return Optional.of(image.getPixels());
                } catch (IOException | RuntimeException e) {
                    InventoryLayoutClient.LOGGER.warn("Can't read the picture of {}", id, e);
                }
            }
        }
        return Optional.empty();
    }
}
