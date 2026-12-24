package inventorderingmod;

import java.awt.Color;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Sorts colors into the ones people have names for. In the order they appear in a chest. */
enum Shade {
    RED, ORANGE, YELLOW, GREEN, CYAN, BLUE, PURPLE, PINK, BROWN, WHITE, GRAY, BLACK,
    /** For items without a picture. */
    NONE;

    private static final Map<String, Shade> WORDS = Map.ofEntries(
            Map.entry("red", RED), Map.entry("orange", ORANGE), Map.entry("yellow", YELLOW), Map.entry("lime", GREEN),
            Map.entry("green", GREEN), Map.entry("cyan", CYAN), Map.entry("blue", BLUE), Map.entry("purple", PURPLE),
            Map.entry("magenta", PINK), Map.entry("pink", PINK), Map.entry("brown", BROWN), Map.entry("white", WHITE),
            Map.entry("gray", GRAY), Map.entry("black", BLACK));

    /** The game counts flowers and crops as green, and pictures show their leaves. */
    private static final Map<String, Shade> PLANTS = Map.ofEntries(
            Map.entry("poppy", RED), Map.entry("dandelion", YELLOW), Map.entry("golden_dandelion", YELLOW),
            Map.entry("allium", PURPLE), Map.entry("azure_bluet", WHITE), Map.entry("oxeye_daisy", WHITE),
            Map.entry("cornflower", BLUE), Map.entry("lily_of_the_valley", WHITE), Map.entry("wither_rose", BLACK),
            Map.entry("torchflower", ORANGE), Map.entry("sunflower", YELLOW), Map.entry("lilac", PINK),
            Map.entry("rose_bush", RED), Map.entry("peony", PINK), Map.entry("pitcher_plant", BLUE),
            Map.entry("wildflowers", YELLOW), Map.entry("cactus_flower", PINK), Map.entry("spore_blossom", PINK),
            Map.entry("open_eyeblossom", ORANGE), Map.entry("closed_eyeblossom", GRAY), Map.entry("cherry_sapling", PINK),
            Map.entry("sweet_berries", RED), Map.entry("glow_berries", ORANGE), Map.entry("nether_wart", RED),
            Map.entry("carrot", ORANGE), Map.entry("potato", YELLOW), Map.entry("cocoa_beans", BROWN),
            Map.entry("beetroot_seeds", BROWN), Map.entry("golden_apple", YELLOW), Map.entry("enchanted_golden_apple", YELLOW));

    static Set<String> plants() {
        return PLANTS.keySet();
    }

    /** The color an item's id names, such as "red_wool" or "light_blue_dye", or a plant is known for. */
    static Optional<Shade> named(String id) {
        if (PLANTS.containsKey(id)) {
            return Optional.of(PLANTS.get(id));
        }
        for (String word : id.split("_")) {
            if (WORDS.containsKey(word)) {
                return Optional.of(WORDS.get(word));
            }
        }
        return Optional.empty();
    }

    /** Tools would otherwise take the color of their stick, and gold turns brown in its own shadows. */
    static Optional<Shade> of(Material material) {
        return Optional.ofNullable(switch (material) {
            case WOOD -> BROWN;
            case STONE -> GRAY;
            case COAL, NETHERITE -> BLACK;
            case COPPER -> ORANGE;
            case IRON -> WHITE;
            case GOLD -> YELLOW;
            case REDSTONE -> RED;
            case LAPIS -> BLUE;
            case EMERALD -> GREEN;
            case DIAMOND -> CYAN;
            case AMETHYST -> PURPLE;
            default -> null;
        });
    }

    /** @param rgb 0xRRGGBB */
    static Shade of(int rgb) {
        float[] hsb = Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
        float hue = hsb[0] * 360;
        float saturation = hsb[1];
        float brightness = hsb[2];
        if (brightness < 0.2f) {
            return BLACK;
        }
        if (saturation < 0.15f) {
            return brightness > 0.75f ? WHITE : GRAY;
        }
        if (hue >= 12 && hue < 50 && (brightness < 0.7f || hue < 45 && saturation < 0.55f && brightness < 0.85f)) {
            return BROWN;
        }
        if (hue < 15 || hue >= 345) {
            return RED;
        }
        return hue < 42 ? ORANGE : hue < 68 ? YELLOW : hue < 160 ? GREEN : hue < 195 ? CYAN
                : hue < 255 ? BLUE : hue < 290 ? PURPLE : PINK;
    }

    /** How bright a color looks, 0 to 255. @param rgb 0xRRGGBB */
    static int light(int rgb) {
        return ((rgb >> 16 & 255) * 299 + (rgb >> 8 & 255) * 587 + (rgb & 255) * 114) / 1000;
    }

    /** @param pixels as 0xAARRGGBB; see-through ones are left out */
    static int averageLight(int[] pixels) {
        return (int) Arrays.stream(pixels).filter(pixel -> pixel >>> 24 > 127).map(Shade::light).average().orElse(0);
    }

    /** @param pixels as 0xAARRGGBB; see-through ones are left out */
    static Shade mostCommon(int[] pixels) {
        int[] counts = new int[values().length];
        int total = 0;
        for (int pixel : pixels) {
            if (pixel >>> 24 > 127) {
                counts[of(pixel).ordinal()]++;
                total++;
            }
        }
        // Pictures have dark outlines, so black only counts when it is most of the picture.
        if (counts[BLACK.ordinal()] * 2 <= total) {
            counts[BLACK.ordinal()] = 0;
        }
        Shade best = NONE;
        for (Shade shade : values()) {
            if (counts[shade.ordinal()] > counts[best.ordinal()]) {
                best = shade;
            }
        }
        return best;
    }
}
