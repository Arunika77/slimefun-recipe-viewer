package id.arunika.sfrecipes.mixin;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Screen.class)
public interface ScreenWidgetInvoker {
    @Invoker("addWidget")
    <T extends GuiEventListener & NarratableEntry> T sfrecipes$addWidget(T widget);
}
