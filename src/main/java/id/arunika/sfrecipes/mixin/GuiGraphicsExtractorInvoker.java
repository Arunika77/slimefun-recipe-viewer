package id.arunika.sfrecipes.mixin;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/**
 * Exposes {@code GuiGraphicsExtractor#setTooltipForNextFrameInternal} so Planner tooltips
 * can include custom inline colored swatch {@link ClientTooltipComponent} rows.
 */
@Mixin(GuiGraphicsExtractor.class)
public interface GuiGraphicsExtractorInvoker {
    @Invoker("setTooltipForNextFrameInternal")
    void sfrecipes$setTooltipForNextFrameInternal(
            Font font,
            List<ClientTooltipComponent> components,
            int x,
            int y,
            ClientTooltipPositioner positioner,
            Identifier background,
            boolean replaceExisting
    );

    /** [ponder] Tempat menitipkan gambar 3D ke GUI. */
    @Accessor("guiRenderState")
    GuiRenderState sfrecipes$guiRenderState();
}
