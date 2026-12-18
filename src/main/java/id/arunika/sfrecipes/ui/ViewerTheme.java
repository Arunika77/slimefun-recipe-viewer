package id.arunika.sfrecipes.ui;

import java.util.Collection;
import java.util.Locale;

/**
 * Color palettes and rendering styles for Slimefun Recipe Viewer:
 * native Minecraft UI (default) plus optional Clean Neo Brutalism Dark/Light.
 */
public enum ViewerTheme {
    AUTO("sfrecipes.theme.auto"),
    VANILLA("sfrecipes.theme.vanilla"),
    NEO_BRUTAL_LIGHT("sfrecipes.theme.neo_brutal_light"),
    NEO_BRUTAL_DARK("sfrecipes.theme.neo_brutal_dark");

    public record Palette(
            boolean minecraftNative,
            boolean textShadow,
            int hardShadow,
            int topAccent,
            int panelBg,
            int panelBorder,
            int headerBg,
            int slotBg,
            int slotBorder,
            int slotHoverBg,
            int slotHoverBorder,
            int catalystBg,
            int catalystBorder,
            int outputBg,
            int outputBorder,
            int tabActiveBg,
            int tabInactiveBg,
            int buttonBg,
            int buttonHoverBg,
            int searchBg,
            int searchFocusBorder,
            int textPrimary,
            int textMuted,
            int hintColor,
            int okColor,
            int warnColor,
            int transparentSearchBg,
            int transparentBtnBg,
            int transparentBtnHover,
            int accentText,
            int infoText,
            int dangerText,
            int selectedBg,
            int selectedBorder,
            int infoBg,
            int infoBgHover,
            int onAccentText
    ) {
    }

    private static final Palette LIGHT_PALETTE = new Palette(
            false,
            false,
            0xFF3F3D39,
            0xFFFFE45E,
            0xFFF6F3EA,
            0xFF2D2B28,
            0xFFECE6D8,
            0xFFE3DDD0,
            0xFF6E675C,
            0x55FFE45E,
            0xFFD97706,
            0xFFF3E8FF,
            0xFF7E22CE,
            0xFFFFE45E,
            0xFF2D2B28,
            0xFFFFE45E,
            0xFFE5DFD0,
            0xFFFAF7F0,
            0xFFFFE45E,
            0xFFFAF7F0,
            0xFF3B82F6,
            0xFF1F1D1A,
            0xFF4F4A42,
            0xFF57534E,
            0xFF166534,
            0xFF9A3412,
            0xCCFAF7F0,
            0x55FAF7F0,
            0xBBFFE45E,
            0xFF92400E,
            0xFF075985,
            0xFFB91C1C,
            0xFFFFF3B0,
            0xFFB45309,
            0xFFDCEEFB,
            0xFFBAE6FD,
            0xFFFFFFFF
    );

    private static final Palette DARK_PALETTE = new Palette(
            false,
            true,
            0xFF090B0E,
            0xFFFACC15,
            0xFF1A1D24,
            0xFF4B5563,
            0xFF232833,
            0xFF2B303B,
            0xFF555D6E,
            0x4438BDF8,
            0xFFFACC15,
            0xFF3B0764,
            0xFFC084FC,
            0xFFFACC15,
            0xFF4B5563,
            0xFF334155,
            0xFF1F232B,
            0xFF262B36,
            0xFF3B4252,
            0xFF15171C,
            0xFF38BDF8,
            0xFFF3F4F6,
            0xFF9CA3AF,
            0xFF8B97AB,
            0xFF4ADE80,
            0xFFFBBF24,
            0x9912161E,
            0x44000000,
            0x6638BDF8,
            0xFFFACC15,
            0xFF38BDF8,
            0xFFF87171,
            0x553B2F0B,
            0xFFFACC15,
            0x440E7490,
            0x660E7490,
            0xFF090B0E
    );

    private static final Palette VANILLA_PALETTE = new Palette(
            true,
            false,
            0,
            0,
            0xFFC6C6C6,
            0xFF000000,
            0xFFC6C6C6,
            0xFFD2D2D2,
            0xFF555555,
            0x66FFFFFF,
            0xFF2563EB,
            0xFFE9D5FF,
            0xFF7E22CE,
            0xFFD2D2D2,
            0xFF373737,
            0xFFC6C6C6,
            0xFF9A9A9A,
            0xFFC6C6C6,
            0xFFD6D6D6,
            0xFFDADADA,
            0xFFFFFFFF,
            0xFF383838,
            0xFF505050,
            0xFF505050,
            0xFF14532D,
            0xFF7C2D12,
            0x99000000,
            0x44000000,
            0x55FFFFFF,
            0xFF78350F,
            0xFF0C4A6E,
            0xFF991B1B,
            0xFFEFE4B0,
            0xFF92400E,
            0xFFC5DFEE,
            0xFFAAD2E8,
            0xFFFFFFFF
    );

    private final String translationKey;

    ViewerTheme(String translationKey) {
        this.translationKey = translationKey;
    }

    public String translationKey() {
        return translationKey;
    }

    public ViewerTheme next() {
        ViewerTheme[] vals = values();
        return vals[(ordinal() + 1) % vals.length];
    }

    public static ViewerTheme detectAutoPackTheme(Collection<String> selectedPackIds) {
        // Default to native Minecraft UI so panels match vanilla containers and active GUI resource packs.
        return VANILLA;
    }

    public static ViewerTheme resolve(ViewerTheme configured, Collection<String> selectedPackIds) {
        ViewerTheme eff = configured != null ? configured : VANILLA;
        return eff == AUTO ? detectAutoPackTheme(selectedPackIds) : eff;
    }

    public Palette palette() {
        return switch (this) {
            case NEO_BRUTAL_LIGHT -> LIGHT_PALETTE;
            case NEO_BRUTAL_DARK -> DARK_PALETTE;
            case AUTO, VANILLA -> VANILLA_PALETTE;
        };
    }
}
