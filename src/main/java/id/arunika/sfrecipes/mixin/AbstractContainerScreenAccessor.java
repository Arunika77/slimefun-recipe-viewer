package id.arunika.sfrecipes.mixin;

import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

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

    @Invoker("getHoveredSlot")
    SlotWidget sfrecipes$getHoveredSlotWidget();
}
