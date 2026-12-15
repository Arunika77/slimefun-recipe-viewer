package id.arunika.sfrecipes;

import com.mojang.blaze3d.platform.InputConstants;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData;
import id.arunika.sfrecipes.data.TrackedChestState;
import id.arunika.sfrecipes.data.TrackedChestState.ChestTarget;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.ContainerOverlayController;
import id.arunika.sfrecipes.ui.CraftPlannerScreen;
import id.arunika.sfrecipes.ui.PlannerHudOverlay;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;

/**
 * Client entrypoint for Slimefun Recipe Viewer (Minecraft 26.2 Fabric).
 */
public final class SlimefunRecipeViewerClient implements ClientModInitializer {
    public static final String MOD_ID = "slimefunrecipeviewer";

    public static ViewerConfig CONFIG;
    public static RecipeIndex INDEX;
    public static SlimefunStackFactory STACK_FACTORY;

    public static KeyMapping.Category KEY_CATEGORY;
    public static KeyMapping SHOW_RECIPES_KEY;
    public static KeyMapping SHOW_USES_KEY;
    public static KeyMapping BOOKMARK_KEY;
    public static KeyMapping PLAN_CRAFT_KEY;
    public static KeyMapping OPEN_PLANNER_MENU_KEY;
    public static KeyMapping TOGGLE_PLANNER_HUD_KEY;
    public static KeyMapping TRACK_CHEST_KEY;
    public static KeyMapping TOGGLE_OVERLAY_KEY;
    public static KeyMapping FOCUS_SEARCH_KEY;

    @Override
    public void onInitializeClient() {
        CONFIG = ViewerConfig.loadDefault();
        INDEX = new RecipeIndex(SlimefunData.loadFromClasspath());
        STACK_FACTORY = new SlimefunStackFactory(INDEX);

        KEY_CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "category"));

        SHOW_RECIPES_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.recipes",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                KEY_CATEGORY
        ));
        SHOW_USES_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.uses",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_U,
                KEY_CATEGORY
        ));
        BOOKMARK_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.bookmark",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_A,
                KEY_CATEGORY
        ));
        PLAN_CRAFT_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.plan",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_P,
                KEY_CATEGORY
        ));
        OPEN_PLANNER_MENU_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.open_planner",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_V,
                KEY_CATEGORY
        ));
        TOGGLE_PLANNER_HUD_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.toggle_planner_hud",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_H,
                KEY_CATEGORY
        ));
        TRACK_CHEST_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.track_chest",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_K,
                KEY_CATEGORY
        ));
        // Unbound by default so Ctrl+O works out-of-the-box without colliding with vanilla keys
        TOGGLE_OVERLAY_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.toggle_overlay",
                InputConstants.Type.KEYSYM,
                InputConstants.UNKNOWN.getValue(),
                KEY_CATEGORY
        ));
        // Unbound by default so ChestSearch's Ctrl+F stays untouched
        FOCUS_SEARCH_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.slimefunrecipeviewer.focus_search",
                InputConstants.Type.KEYSYM,
                InputConstants.UNKNOWN.getValue(),
                KEY_CATEGORY
        ));

        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof AbstractContainerScreen<?> containerScreen) {
                ContainerOverlayController.attach(client, containerScreen, INDEX, STACK_FACTORY);
            }
        });

        HudElementRegistry.attachElementAfter(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "planner_hud"),
                PlannerHudOverlay::extractRenderState
        );

        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            TrackedChestState.recordBlockInteract(Minecraft.getInstance(), player, level, hand, hitResult);
            return InteractionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.level == null) {
                return;
            }
            ContainerOverlayController.tickActiveTracked(client);
            if (client.gui.screen() != null) {
                while (OPEN_PLANNER_MENU_KEY.consumeClick()) {
                }
                while (TOGGLE_PLANNER_HUD_KEY.consumeClick()) {
                }
                while (TRACK_CHEST_KEY.consumeClick()) {
                }
                return;
            }
            while (OPEN_PLANNER_MENU_KEY.consumeClick()) {
                client.gui.setScreen(new CraftPlannerScreen(null, INDEX, STACK_FACTORY, null, 1));
            }
            while (TOGGLE_PLANNER_HUD_KEY.consumeClick()) {
                CONFIG.plannerHudVisible = !CONFIG.plannerHudVisible;
                CONFIG.saveDefault();
                PlannerState.markDirty();
                Component msg;
                if (!CONFIG.plannerHudVisible) {
                    msg = Component.translatable("sfrecipes.hud.toggled_off");
                } else if (PlannerState.hasActivePlan(CONFIG)) {
                    msg = Component.translatable("sfrecipes.hud.toggled_on");
                } else {
                    msg = Component.translatable("sfrecipes.hud.toggled_on_empty",
                            OPEN_PLANNER_MENU_KEY.getTranslatedKeyMessage());
                }
                client.gui.hud.setOverlayMessage(msg, false);
            }
            while (TRACK_CHEST_KEY.consumeClick()) {
                if (client.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
                    ChestTarget t = TrackedChestState.fromWorldBlock(client, client.level, bhr.getBlockPos());
                    if (t != null) {
                        if (TrackedChestState.matchesConfigured(CONFIG, t)) {
                            TrackedChestState.clearTrackedChest(CONFIG, true);
                            client.gui.hud.setOverlayMessage(Component.translatable("sfrecipes.chest.untracked"), false);
                        } else {
                            TrackedChestState.setTrackedTarget(CONFIG, t, true, true);
                            client.gui.hud.setOverlayMessage(
                                    Component.translatable("sfrecipes.chest.tracked_set", t.shortCoords()), false);
                        }
                    } else {
                        client.gui.hud.setOverlayMessage(Component.translatable("sfrecipes.chest.aim_hint"), false);
                    }
                } else if (TrackedChestState.hasTrackedChest(CONFIG)) {
                    ChestTarget cur = TrackedChestState.configuredTarget(CONFIG);
                    String status = TrackedChestState.formatRelativeSyncAge(
                            CONFIG.trackedChestLastSyncMs, System.currentTimeMillis());
                    client.gui.hud.setOverlayMessage(
                            Component.translatable("sfrecipes.chest.current_status",
                                    cur != null ? cur.shortCoords() : "-", status), false);
                } else {
                    client.gui.hud.setOverlayMessage(Component.translatable("sfrecipes.chest.aim_hint"), false);
                }
            }
        });
    }

    public static boolean isShowRecipesKey(KeyEvent event) {
        return SHOW_RECIPES_KEY != null && !SHOW_RECIPES_KEY.isUnbound() && SHOW_RECIPES_KEY.matches(event);
    }

    public static boolean isShowUsesKey(KeyEvent event) {
        return SHOW_USES_KEY != null && !SHOW_USES_KEY.isUnbound() && SHOW_USES_KEY.matches(event);
    }

    public static boolean isBookmarkKey(KeyEvent event) {
        return BOOKMARK_KEY != null && !BOOKMARK_KEY.isUnbound() && BOOKMARK_KEY.matches(event);
    }

    public static boolean isPlanKey(KeyEvent event) {
        return PLAN_CRAFT_KEY != null && !PLAN_CRAFT_KEY.isUnbound() && PLAN_CRAFT_KEY.matches(event);
    }

    public static boolean isOpenPlannerKey(KeyEvent event) {
        return OPEN_PLANNER_MENU_KEY != null && !OPEN_PLANNER_MENU_KEY.isUnbound() && OPEN_PLANNER_MENU_KEY.matches(event);
    }

    public static boolean isTogglePlannerHudKey(KeyEvent event) {
        return TOGGLE_PLANNER_HUD_KEY != null && !TOGGLE_PLANNER_HUD_KEY.isUnbound() && TOGGLE_PLANNER_HUD_KEY.matches(event);
    }

    public static boolean isToggleOverlayKey(KeyEvent event) {
        if (event.hasControlDownWithQuirk() && event.key() == GLFW.GLFW_KEY_O) {
            return true;
        }
        return TOGGLE_OVERLAY_KEY != null && !TOGGLE_OVERLAY_KEY.isUnbound() && TOGGLE_OVERLAY_KEY.matches(event);
    }

    public static boolean isFocusSearchKey(KeyEvent event) {
        return FOCUS_SEARCH_KEY != null && !FOCUS_SEARCH_KEY.isUnbound() && FOCUS_SEARCH_KEY.matches(event);
    }
}
