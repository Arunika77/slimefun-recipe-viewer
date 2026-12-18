package id.arunika.sfrecipes.data;

import net.minecraft.world.item.DyeColor;

import java.util.Locale;

/**
 * 16 Minecraft dye color presets assignable to Tracked Chests for both
 * in-world chest recoloring and compact colored swatch indicators in tooltips.
 */
public enum ChestColor {
    WHITE("white", "White", DyeColor.WHITE, 0xFFF9FFFE, 0xFFF9FFFE),
    LIGHT_GRAY("light_gray", "Light Gray", DyeColor.LIGHT_GRAY, 0xFFB0B0A8, 0xFFB8B8B0),
    GRAY("gray", "Gray", DyeColor.GRAY, 0xFF6B747A, 0xFF6D767C),
    BLACK("black", "Black", DyeColor.BLACK, 0xFF2B2B33, 0xFF33333D),
    BROWN("brown", "Brown", DyeColor.BROWN, 0xFF9C663F, 0xFFA26B42),
    RED("red", "Red", DyeColor.RED, 0xFFEB4438, 0xFFE8463B),
    ORANGE("orange", "Orange", DyeColor.ORANGE, 0xFFFF8824, 0xFFFA8828),
    YELLOW("yellow", "Yellow", DyeColor.YELLOW, 0xFFFEE044, 0xFFFDDD44),
    LIME("lime", "Lime", DyeColor.LIME, 0xFF88D424, 0xFF8CD628),
    GREEN("green", "Green", DyeColor.GREEN, 0xFF4CA830, 0xFF52AE36),
    CYAN("cyan", "Cyan", DyeColor.CYAN, 0xFF1BB2B2, 0xFF20B5B5),
    LIGHT_BLUE("light_blue", "Light Blue", DyeColor.LIGHT_BLUE, 0xFF45C2EC, 0xFF4AC4ED),
    BLUE("blue", "Blue", DyeColor.BLUE, 0xFF4662DE, 0xFF4D68E2),
    PURPLE("purple", "Purple", DyeColor.PURPLE, 0xFF9C42CF, 0xFFA24AD4),
    MAGENTA("magenta", "Magenta", DyeColor.MAGENTA, 0xFFD95BCE, 0xFFDC62D2),
    PINK("pink", "Pink", DyeColor.PINK, 0xFFFA94B3, 0xFFF99BB8);

    private final String id;
    private final String displayName;
    private final DyeColor dyeColor;
    private final int uiArgb;
    private final int worldTintArgb;

    ChestColor(String id, String displayName, DyeColor dyeColor, int uiArgb, int worldTintArgb) {
        this.id = id;
        this.displayName = displayName;
        this.dyeColor = dyeColor;
        this.uiArgb = uiArgb;
        this.worldTintArgb = worldTintArgb;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public DyeColor dyeColor() {
        return dyeColor;
    }

    public int uiArgb() {
        return uiArgb;
    }

    public int worldTintArgb() {
        return worldTintArgb;
    }

    /**
     * Contrasting 1px border color for 2D UI swatch boxes so dark/bright colors stay crisp on any background.
     */
    public int swatchBorderArgb() {
        int r = (uiArgb >> 16) & 0xFF;
        int g = (uiArgb >> 8) & 0xFF;
        int b = uiArgb & 0xFF;
        int luma = (r * 299 + g * 587 + b * 114) / 1000;
        return luma < 105 ? 0xFFE2E8F0 : 0xFF1E293B;
    }

    public static ChestColor byId(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String norm = raw.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        for (ChestColor c : values()) {
            if (c.id.equals(norm)) {
                return c;
            }
        }
        return null;
    }

    public static ChestColor cycleNext(ChestColor current) {
        ChestColor[] all = values();
        if (current == null) {
            return all[0];
        }
        int nextIdx = current.ordinal() + 1;
        return nextIdx < all.length ? all[nextIdx] : null;
    }
}
