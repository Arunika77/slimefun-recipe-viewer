package id.arunika.sfrecipes.ui;

/**
 * Display modes for what sections appear in the in-world Craft Planner HUD overlay.
 */
public enum PlannerHudMode {
    BOTH("sfrecipes.hud.mode.both", "HUD:All"),
    STEPS_ONLY("sfrecipes.hud.mode.steps", "HUD:Step"),
    RAW_ONLY("sfrecipes.hud.mode.raw", "HUD:Raw"),
    RECIPE("sfrecipes.hud.mode.recipe", "HUD:Recipe");

    private final String translationKey;
    private final String shortLabel;

    PlannerHudMode(String translationKey, String shortLabel) {
        this.translationKey = translationKey;
        this.shortLabel = shortLabel;
    }

    public String translationKey() {
        return translationKey;
    }

    public String shortLabel() {
        return shortLabel;
    }

    public PlannerHudMode next() {
        PlannerHudMode[] vals = values();
        return vals[(ordinal() + 1) % vals.length];
    }
}
