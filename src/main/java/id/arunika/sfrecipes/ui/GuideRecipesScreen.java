package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.data.LearnedRecipes;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
import id.arunika.sfrecipes.data.SlimefunData.RecipeTypeDef;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import net.minecraft.client.gui.screens.Screen;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** [resep-guide] Daftar resep yang dibaca dari Slimefun Guide, dengan tombol ekspor dan hapus. */
public final class GuideRecipesScreen extends WikiScreen {
    private static final String HOW = "Open a recipe in the server's Slimefun Guide. If this mod does not know it yet, "
            + "it is saved here and works in Recipe Viewer and Planner right away.";
    private static final String EXPORT_NAME = "slimefun-recipe-viewer-export.json";

    private final Scroll list = new Scroll();
    private boolean confirmClear;
    private String message = "";

    public GuideRecipesScreen(Screen returnScreen, RecipeIndex index, SlimefunStackFactory stackFactory) {
        super("Guide Recipes", returnScreen, index, stackFactory);
    }

    @Override
    protected String iconKey() {
        return "minecraft:enchanted_book";
    }

    @Override
    protected String[] tabs() {
        return new String[]{"Learned Recipes"};
    }

    @Override
    protected String hint() {
        return message.isEmpty() ? "Click a recipe to open it" : message;
    }

    @Override
    protected void drawTab() {
        LearnedRecipes learned = SlimefunRecipeViewerClient.LEARNED;
        List<String> keys = learned.keys();
        Rect b = body();
        int y = note(HOW, b.x(), b.y(), b.w());

        int w = (b.w() - 6) / 3;
        choice(new Rect(b.x(), y, w, 16), "Read Guide: " + (config.learnFromGuide ? "ON" : "OFF"), config.learnFromGuide, () -> {
            config.learnFromGuide = !config.learnFromGuide;
            config.saveDefault();
        });
        boolean any = !keys.isEmpty();
        button(new Rect(b.x() + w + 3, y, w, 16), "Export", any ? p.textPrimary() : p.textMuted(), c -> export(learned),
                "Export", "Copies the list and saves it as " + EXPORT_NAME + " in the game folder, so it can be added to the next mod release.",
                "Holds items and recipes only, no player name or server address.");
        button(new Rect(b.x() + (w + 3) * 2, y, b.x() + b.w() - b.x() - (w + 3) * 2, 16),
                confirmClear ? "Click again" : "Forget all", any ? p.dangerText() : p.textMuted(), c -> forget(learned),
                "Forget all", "Removes every recipe in this list. Recipes that come with the mod stay.");
        y += 20;

        Rect view = new Rect(b.x(), y, b.w(), b.y() + b.h() - y);
        int at = begin(list, view);
        if (!any) {
            at = wrap(config.learnFromGuide ? "Nothing here yet."
                    : "Reading is OFF. Click the Read Guide button above to turn it on, then open the recipe again.", innerX(view), at, innerW(view), p.textMuted());
        }
        for (String key : keys) {
            if (visible(at, 26)) {
                RecipeDef r = index.getRecipesFor(key).stream().findFirst().orElse(null);
                RecipeTypeDef type = r == null ? null : index.getRecipeType(r.recipeType());
                card(new Rect(innerX(view), at, innerW(view), 24), key, index.getDisplayName(key),
                        type == null ? key : type.name() + ", " + key, c -> openRecipe(key, false));
            }
            at += 26;
        }
        end(list, at);
    }

    private void export(LearnedRecipes learned) {
        confirmClear = false;
        if (learned.keys().isEmpty()) {
            message = "Nothing to export yet";
            return;
        }
        String json = learned.export();
        this.minecraft.keyboardHandler.setClipboard(json);
        Path out = this.minecraft.gameDirectory.toPath().resolve(EXPORT_NAME);
        try {
            Files.writeString(out, json, StandardCharsets.UTF_8);
            message = learned.keys().size() + " copied. File: " + EXPORT_NAME;
        } catch (IOException e) {
            message = "Copied to the clipboard, but the file could not be saved";
        }
    }

    private void forget(LearnedRecipes learned) {
        if (learned.keys().isEmpty()) {
            return;
        }
        if (!confirmClear) {
            confirmClear = true;
            message = "This removes " + learned.keys().size() + " recipes. Click again to confirm";
            return;
        }
        confirmClear = false;
        learned.clear();
        SlimefunRecipeViewerClient.reloadLearned();
        panels.refreshItems();
        message = "All Guide recipes removed";
    }

    @Override
    protected void panelItemClicked(String key, boolean rightClick) {
        openRecipe(key, rightClick);
    }
}
