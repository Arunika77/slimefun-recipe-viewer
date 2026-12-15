package id.arunika.sfrecipes.ui;

/**
 * Controls how vanilla active potion effects beside Inventory / Creative screens
 * are rendered when Slimefun Recipe Viewer is installed.
 */
public enum InventoryEffectsMode {
    COMPACT_NO_BG("sfrecipes.effects.compact_no_bg"),
    COMPACT("sfrecipes.effects.compact"),
    HIDDEN("sfrecipes.effects.hidden"),
    VANILLA("sfrecipes.effects.vanilla");

    private final String translationKey;

    InventoryEffectsMode(String translationKey) {
        this.translationKey = translationKey;
    }

    public String translationKey() {
        return translationKey;
    }
}
