package id.arunika.sfrecipes.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("leftPos")
    int sfrecipes$getLeftPos();

    @Accessor("topPos")
    int sfrecipes$getTopPos();

    @Accessor("imageWidth")
    int sfrecipes$getImageWidth();

    @Accessor("imageHeight")
    int sfrecipes$getImageHeight();

    @Accessor("hoveredSlot")
    Slot sfrecipes$getHoveredSlot();
}
