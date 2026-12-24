package id.arunika.sfrecipes.mixin;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** [kartu-mob] Mob Data Card dari server digambar dengan tekstur kartunya, lihat SlimefunStackFactory.displayStack. */
@Mixin(ItemModelResolver.class)
public abstract class ItemModelResolverMixin {
    @ModifyVariable(method = "appendItemLayers", at = @At("HEAD"), argsOnly = true)
    private ItemStack sfrecipes$mobCard(ItemStack stack) {
        return SlimefunRecipeViewerClient.STACK_FACTORY == null ? stack
                : SlimefunRecipeViewerClient.STACK_FACTORY.displayStack(stack);
    }
}
