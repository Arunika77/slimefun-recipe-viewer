package id.arunika.sfrecipes.ui;

/**
 * Screen anchor positions for the in-world Craft Planner HUD overlay.
 */
public enum PlannerHudAnchor {
    TOP_LEFT("sfrecipes.hud.anchor.top_left"),
    TOP_RIGHT("sfrecipes.hud.anchor.top_right"),
    MIDDLE_LEFT("sfrecipes.hud.anchor.middle_left"),
    MIDDLE_RIGHT("sfrecipes.hud.anchor.middle_right");

    private final String translationKey;

    PlannerHudAnchor(String translationKey) {
        this.translationKey = translationKey;
    }

    public String translationKey() {
        return translationKey;
    }

    public PlannerHudAnchor next() {
        PlannerHudAnchor[] vals = values();
        return vals[(ordinal() + 1) % vals.length];
    }
}
