package id.arunika.sfrecipes.ui;

import java.util.Collection;
import java.util.Locale;

/**
 * Color palettes for Slimefun Recipe Viewer matching To Infinity 26.2 Clean Neo Brutalism Dark/Light and Vanilla Classic.
 */
public enum ViewerTheme {
    AUTO("sfrecipes.theme.auto"),
    NEO_BRUTAL_LIGHT("sfrecipes.theme.neo_brutal_light"),
    NEO_BRUTAL_DARK("sfrecipes.theme.neo_brutal_dark"),
    VANILLA("sfrecipes.theme.vanilla");

    public record Palette(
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
            false,
            0,
            0,
            0xF5C6C6C6,
            0xFF373737,
            0xFFDFDFDF,
            0xFFD2D2D2,
            0xFF555555,
            0x55FFFFFF,
            0xFF2563EB,
            0xFFE9D5FF,
            0xFF7E22CE,
            0xFFD2D2D2,
            0xFF373737,
            0xFFEAEAEA,
            0xFFB4B4B4,
            0xFFE4E4E4,
            0xFFF5F5F5,
            0xFFF5F5F5,
            0xFF2563EB,
            0xFF1E1E1E,
            0xFF4A4A4A,
            0xFF4B4B4B,
            0xFF14532D,
            0xFF7C2D12,
            0x991A1A1A,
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
        if (selectedPackIds == null || selectedPackIds.isEmpty()) {
            return NEO_BRUTAL_DARK;
        }
        ViewerTheme resolved = null;
        for (String id : selectedPackIds) {
            if (id == null) {
                continue;
            }
            String lower = id.toLowerCase(Locale.ROOT);
            boolean neoOrInfinity = lower.contains("neo brutalism")
                    || lower.contains("neo_brutalism")
                    || lower.contains("neo-brutalism")
                    || lower.contains("to infinity");
            if (neoOrInfinity) {
                if (lower.contains("dark")) {
                    resolved = NEO_BRUTAL_DARK;
                } else if (lower.contains("light") || lower.contains("clean neo brutalism")) {
                    resolved = NEO_BRUTAL_LIGHT;
                }
            }
        }
        return resolved != null ? resolved : NEO_BRUTAL_DARK;
    }

    public static ViewerTheme resolve(ViewerTheme configured, Collection<String> selectedPackIds) {
        ViewerTheme eff = configured != null ? configured : AUTO;
        return eff == AUTO ? detectAutoPackTheme(selectedPackIds) : eff;
    }

    public Palette palette() {
        return switch (this) {
            case NEO_BRUTAL_LIGHT -> LIGHT_PALETTE;
            case VANILLA -> VANILLA_PALETTE;
            case AUTO, NEO_BRUTAL_DARK -> DARK_PALETTE;
        };
    }
}
