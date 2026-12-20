package id.arunika.sfrecipes.mixin;

import id.arunika.sfrecipes.data.PackMetaFix;
import net.minecraft.server.packs.resources.ResourceMetadata;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** [pack-lama] Lengkapi pack.mcmeta lama sebelum dibaca game, lihat {@link PackMetaFix}. */
@Mixin(ResourceMetadata.class)
public interface ResourceMetadataMixin {
    @ModifyVariable(method = "fromJsonStream", at = @At("HEAD"), argsOnly = true)
    private static InputStream sfrecipes$completeOldPack(InputStream in) throws IOException {
        String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        return new ByteArrayInputStream(PackMetaFix.complete(json).getBytes(StandardCharsets.UTF_8));
    }
}
