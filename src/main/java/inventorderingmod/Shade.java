package inventorderingmod;

import java.awt.Color;
import java.util.Map;
import java.util.Optional;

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

    /** The color an item's id names, such as "red_wool" or "light_blue_dye". */
    static Optional<Shade> named(String id) {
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
