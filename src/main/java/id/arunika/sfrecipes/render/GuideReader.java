package id.arunika.sfrecipes.render;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.authlib.properties.Property;
import com.mojang.serialization.JsonOps;
import id.arunika.sfrecipes.data.LearnedRecipes.GuideItem;
import id.arunika.sfrecipes.data.SlimefunData.LoreLine;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;

import id.arunika.sfrecipes.data.RecipeIndex;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

/** [resep-guide] Mengubah isi menu Slimefun Guide menjadi data polos untuk LearnedRecipes. */
public final class GuideReader {
    private GuideReader() {
    }

    public static List<GuideItem> slots(AbstractContainerMenu menu, Inventory player) {
        List<GuideItem> out = new ArrayList<>();
        for (Slot slot : menu.slots) {
            if (slot.container == player) {
                break;
            }
            out.add(read(slot.getItem()));
        }
        return out;
    }

    static GuideItem read(ItemStack st) {
        if (st == null || st.isEmpty()) {
            return null;
        }
        String id = BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
        PotionContents potion = st.get(DataComponents.POTION_CONTENTS);
        if ("minecraft:potion".equals(id) && potion != null && potion.potion().isPresent()) {
            id += "#" + potion.potion().get().unwrapKey().map(k -> k.identifier().getPath()).orElse("");
        }
        Component name = st.get(DataComponents.CUSTOM_NAME);
        Component shown = st.getHoverName();
        Style style = firstStyle(shown);
        List<LoreLine> lore = new ArrayList<>();
        ItemLore itemLore = st.get(DataComponents.LORE);
        if (itemLore != null) {
            for (Component c : itemLore.lines()) {
                Style s = firstStyle(c);
                lore.add(new LoreLine(c.getString(), colorName(s, "gray"), s.isItalic()));
            }
        }
        JsonElement component = name == null ? null
                : ComponentSerialization.CODEC.encodeStart(JsonOps.INSTANCE, name).result().orElse(null);
        DyedItemColor dyed = st.get(DataComponents.DYED_COLOR);
        return new GuideItem(slimefunId(st), id, shown.getString(), name != null, st.getCount(),
                colorName(style, "white"), style.isBold(), lore, headHash(st), component,
                dyed == null ? null : dyed.rgb(), st.hasFoil());
    }

    public static String slimefunId(ItemStack st) {
        CustomData cd = st.get(DataComponents.CUSTOM_DATA);
        if (cd == null || cd.isEmpty()) {
            return null;
        }
        var values = cd.copyTag().getCompound("PublicBukkitValues");
        String id = values.map(t -> t.getStringOr("slimefun:slimefun_item", "")).orElse("");
        if (RecipeIndex.MOB_CARD_ID.equals(id)) { // [kartu-mob] tanpa jenis mobnya, resep semua kartu saling menimpa
            String mob = values.get().getStringOr("infinityexpansion2:mob_data_id", "");
            return mob.isEmpty() ? null : id + "_" + mob.toUpperCase(java.util.Locale.ROOT);
        }
        return id.isEmpty() ? null : id;
    }

    /** Gaya potongan teks pertama yang berisi huruf. */
    private static Style firstStyle(Component c) {
        return c.visit((style, text) -> text.isBlank() ? Optional.<Style>empty() : Optional.of(style), Style.EMPTY)
                .orElse(Style.EMPTY);
    }

    /** Nama warna chat; warna bebas (#rrggbb) didekatkan ke warna chat yang paling mirip. */
    private static String colorName(Style style, String fallback) {
        TextColor color = style.getColor();
        if (color == null) {
            return fallback;
        }
        int rgb = color.getValue();
        String best = fallback;
        int bestDist = Integer.MAX_VALUE;
        for (ChatFormatting f : ChatFormatting.values()) {
            TextColor named = TextColor.fromLegacyFormat(f);
            if (named == null) {
                continue;
            }
            int v = named.getValue();
            int r = (rgb >> 16 & 255) - (v >> 16 & 255);
            int g = (rgb >> 8 & 255) - (v >> 8 & 255);
            int b = (rgb & 255) - (v & 255);
            int dist = r * r + g * g + b * b;
            if (dist < bestDist) {
                bestDist = dist;
                best = f.name().toLowerCase(java.util.Locale.ROOT);
            }
        }
        return best;
    }

    private static String headHash(ItemStack st) {
        ResolvableProfile profile = st.get(DataComponents.PROFILE);
        if (profile == null) {
            return null;
        }
        for (Property p : profile.partialProfile().properties().get("textures")) {
            try {
                String url = JsonParser.parseString(new String(Base64.getDecoder().decode(p.value()), StandardCharsets.UTF_8))
                        .getAsJsonObject().getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").getAsString();
                String hash = url.substring(url.lastIndexOf('/') + 1);
                if (hash.matches("[0-9a-fA-F]+")) {
                    return hash;
                }
            } catch (RuntimeException ignored) { // tekstur yang tidak terbaca dilewati
            }
        }
        return null;
    }
}
