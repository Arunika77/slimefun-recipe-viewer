package id.arunika.sfrecipes.render;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.serialization.JsonOps;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData;
import id.arunika.sfrecipes.data.SlimefunData.IconRef;
import id.arunika.sfrecipes.data.SlimefunData.LoreLine;
import id.arunika.sfrecipes.data.SlimefunData.SlimefunItemDef;
import id.arunika.sfrecipes.data.SlimefunData.SlotIngredient;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Builds virtual {@link ItemStack} instances with exact To Infinity resource-pack components
 * (minecraft:custom_name JSON, lore, player_head textures, dyed leather, potion colors, glints)
 * and extracts identity keys from live container/inventory stacks.
 */
public final class SlimefunStackFactory {
    public static final String TAG_SRV_ID = "srv_id";

    private final RecipeIndex index;
    private final Map<String, ItemStack> sfCache = new HashMap<>();
    private final Map<String, Integer> modelIds = SlimefunData.loadModelIds();
    private final Map<String, ItemStack> vanillaCache = new HashMap<>();

    public SlimefunStackFactory(RecipeIndex index) {
        this.index = index;
    }

    /** [resep-guide] Item yang tadinya tidak dikenal tersimpan sebagai Barrier; buat ulang. */
    public void forget() {
        sfCache.clear();
    }

    public ItemStack getStackForSlimefun(String key, int count) {
        ItemStack proto = sfCache.computeIfAbsent(key, this::buildSlimefunPrototype);
        ItemStack copy = proto.copy();
        copy.setCount(Math.max(1, count));
        return copy;
    }

    public ItemStack getStackForVanilla(String id, int count) {
        ItemStack proto = vanillaCache.computeIfAbsent(id, this::buildVanillaPrototype);
        ItemStack copy = proto.copy();
        copy.setCount(Math.max(1, count));
        return copy;
    }

    public ItemStack getStackForIcon(IconRef icon) {
        if (icon == null) {
            return new ItemStack(Items.BARRIER);
        }
        if ("sf".equals(icon.kind())) {
            return getStackForSlimefun(icon.id(), 1);
        }
        if (icon.headHash() != null && "minecraft:player_head".equals(icon.id())) {
            ItemStack head = new ItemStack(Items.PLAYER_HEAD);
            applyHeadTexture(head, icon.headHash());
            return head;
        }
        return getStackForVanilla(icon.id(), 1);
    }

    public ItemStack getStackForSlot(SlotIngredient slot, long nowMs) {
        if (slot == null) {
            return ItemStack.EMPTY;
        }
        int cnt = Math.max(1, slot.count());
        return switch (slot.kind()) {
            case "sf" -> getStackForSlimefun(slot.id(), cnt);
            case "potion" -> buildPotionStack(slot.id(), cnt);
            case "tag" -> {
                List<String> tags = slot.tagItems();
                if (tags == null || tags.isEmpty()) {
                    yield new ItemStack(Items.BARRIER, cnt);
                }
                int idx = (int) ((nowMs / 1000L) % tags.size());
                yield getStackForVanilla(tags.get(idx), cnt);
            }
            case "mob" -> {
                ItemStack mob = getStackForVanilla(slot.id(), cnt);
                if (slot.headHash() != null && "minecraft:player_head".equals(slot.id())) {
                    applyHeadTexture(mob, slot.headHash());
                }
                if (slot.name() != null && !slot.name().isBlank()) {
                    mob.set(DataComponents.CUSTOM_NAME, Component.literal(slot.name())
                            .withStyle(Style.EMPTY.withColor(ChatFormatting.YELLOW).withItalic(false)));
                }
                yield mob;
            }
            default -> getStackForVanilla(slot.id(), cnt);
        };
    }

    /**
     * Resolves any hovered/inventory ItemStack (whether virtual from this mod, server Slimefun4 Bukkit item,
     * slimefun-fabric client item, or vanilla item) to an index key for Recipe/Uses lookup.
     */
    public String identifyStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        String explicitSf = null;
        if (cd != null && !cd.isEmpty()) {
            CompoundTag tag = cd.copyTag();
            if (tag.contains(TAG_SRV_ID)) {
                String srvId = tag.getStringOr(TAG_SRV_ID, "");
                if (!srvId.isEmpty()) {
                    return srvId;
                }
            }
            if (tag.contains("PublicBukkitValues")) {
                var pbvOpt = tag.getCompound("PublicBukkitValues");
                if (pbvOpt.isPresent()) {
                    CompoundTag pbv = pbvOpt.get();
                    String sfItem = pbv.getStringOr("slimefun:slimefun_item", "");
                    if (!sfItem.isEmpty()) {
                        explicitSf = sfItem;
                    }
                    String card = mobCardKey(pbv);
                    if (card != null) {
                        return card;
                    }
                }
            }
        }

        Identifier regId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String regStr = regId != null ? regId.toString() : "";

        Component customNameComp = stack.get(DataComponents.CUSTOM_NAME);
        String customNamePlain = customNameComp != null ? customNameComp.getString() : stack.getHoverName().getString();

        List<String> loreLines = new ArrayList<>();
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore != null) {
            for (Component c : lore.lines()) {
                loreLines.add(c.getString());
            }
        }

        if ("minecraft:potion".equals(regStr) && explicitSf == null) {
            PotionContents pc = stack.get(DataComponents.POTION_CONTENTS);
            if (pc != null && pc.potion().isPresent()) {
                var keyOpt = pc.potion().get().unwrapKey();
                if (keyOpt.isPresent()) {
                    String path = keyOpt.get().identifier().getPath();
                    String typed = index.identifyItemKey("minecraft:potion#" + path, customNamePlain, loreLines, null);
                    if (typed != null) {
                        return typed;
                    }
                }
            }
        }

        return index.identifyItemKey(regStr, customNamePlain, loreLines, explicitSf);
    }

    private String mobCardKey(CompoundTag pbv) {
        // kartu di daftar Guide ber-id lengkap (IE_MOB_DATA_CARD_COW), kartu jadi hanya IE_MOB_DATA_CARD
        String id = pbv.getStringOr("slimefun:slimefun_item", "");
        if (!id.startsWith(RecipeIndex.MOB_CARD_ID)) {
            return null;
        }
        // kartu kosong tidak punya mob_data_id
        return index.mobCardKey(id.endsWith("_EMPTY") ? "empty" : pbv.getStringOr("infinityexpansion2:mob_data_id", ""));
    }

    /**
     * [kartu-mob] Pengganti gambar untuk Mob Data Card dari server. Namanya di server hanya "Mob Data Card", sedangkan
     * pack memilih gambar lewat nama lengkap ("Iron Golem Data Card"), jadi yang digambar kartu versi mod ini.
     * Item aslinya tidak berubah. Dipanggil tiap kali item digambar, jadi pemeriksaan termurah didahulukan.
     */
    public ItemStack displayStack(ItemStack stack) {
        Item item = stack.getItem();
        if (item != Items.DIAMOND_CHESTPLATE && item != Items.IRON_CHESTPLATE && item != Items.NETHERITE_CHESTPLATE
                && item != Items.CHAINMAIL_CHESTPLATE) {
            return stack;
        }
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null || cd.isEmpty() || stack.has(DataComponents.CUSTOM_MODEL_DATA)) {
            return stack;
        }
        String key = cd.copyTag().getCompound("PublicBukkitValues").map(this::mobCardKey).orElse(null);
        if (key == null) {
            return stack;
        }
        ItemStack card = sfCache.computeIfAbsent(key, this::buildSlimefunPrototype);
        return card.getItem() == item ? card : stack;
    }

    /**
     * [isi-tersimpan] Seperti identifyStack, tetapi null untuk penyimpanan Networks yang masih berisi, dan
     * [alat-pemain] untuk alat vanilla yang pernah dipakai atau di-enchant: itu alat pemain, bukan bahan.
     */
    public String identifyIngredient(ItemStack stack) {
        CustomData cd = stack == null ? null : stack.get(DataComponents.CUSTOM_DATA);
        if (cd != null && !cd.isEmpty()) {
            var pbv = cd.copyTag().getCompound("PublicBukkitValues");
            if (pbv.isPresent() && id.arunika.sfrecipes.automake.AutoMakeMath.holdsContents(pbv.get().keySet())) {
                return null;
            }
        }
        String key = identifyStack(stack);
        return key != null && key.startsWith("minecraft:") && (stack.isDamaged() || stack.isEnchanted()) ? null : key;
    }

    private ItemStack buildSlimefunPrototype(String key) {
        SlimefunItemDef def = index.getItem(key);
        if (def == null) {
            return new ItemStack(Items.BARRIER);
        }

        Item baseItem = resolveVanillaItem(def.base());
        ItemStack stack = new ItemStack(baseItem);

        // Exact To Infinity minecraft:custom_name JSON component so resource packs match 1:1
        Component customName = null;
        if (def.whenComponent() != null) {
            customName = ComponentSerialization.CODEC
                    .parse(JsonOps.INSTANCE, def.whenComponent())
                    .result()
                    .orElse(null);
        }
        if (customName == null) {
            customName = Component.literal(def.name()).withStyle(
                    Style.EMPTY.withColor(parseFormatting(def.color())).withBold(def.bold()).withItalic(false));
        }
        stack.set(DataComponents.CUSTOM_NAME, customName);

        // Lore (including CIT Content: X lines)
        if (!def.lore().isEmpty()) {
            List<Component> loreComps = new ArrayList<>(def.lore().size());
            for (LoreLine ll : def.lore()) {
                loreComps.add(Component.literal(ll.text()).withStyle(
                        Style.EMPTY.withColor(parseFormatting(ll.color())).withItalic(ll.italic())));
            }
            stack.set(DataComponents.LORE, new ItemLore(loreComps));
        }

        // Player head skin hash (used by vanilla rendering for items without To Infinity model)
        if (def.headHash() != null && "minecraft:player_head".equals(def.base())) {
            applyHeadTexture(stack, def.headHash());
        }

        if (def.leatherColor() != null) {
            stack.set(DataComponents.DYED_COLOR, new DyedItemColor(def.leatherColor()));
        }

        if (def.potionColor() != null && "minecraft:potion".equals(def.base())) {
            stack.set(DataComponents.POTION_CONTENTS, new PotionContents(
                    Optional.empty(),
                    Optional.of(def.potionColor()),
                    List.of(),
                    Optional.empty()
            ));
        }

        if (def.fireworkColor() != null && "minecraft:firework_star".equals(def.base())) {
            stack.set(DataComponents.FIREWORK_EXPLOSION, new FireworkExplosion(
                    FireworkExplosion.Shape.SMALL_BALL,
                    IntList.of(def.fireworkColor()),
                    IntList.of(),
                    false,
                    false
            ));
        }

        if (def.enchants()) {
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }

        // [model-ids] pack xMikux memilih tekstur lewat nomor; To Infinity lewat nama, jadi nomor ini tidak mengubahnya
        Integer modelId = modelIds.get(def.key());
        if (modelId != null) {
            stack.set(DataComponents.CUSTOM_MODEL_DATA,
                    new CustomModelData(List.of(modelId.floatValue()), List.of(), List.of(), List.of()));
        }

        // [kartu-mob] bahan dasarnya baju zirah, tetapi server membuat kartu yang sudah terisi bisa ditumpuk 64
        if (def.key().startsWith(RecipeIndex.MOB_CARD_ID + "_") && !def.key().endsWith("_EMPTY")) {
            stack.set(DataComponents.MAX_STACK_SIZE, 64);
        }

        CompoundTag tag = new CompoundTag();
        tag.putString(TAG_SRV_ID, def.key());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    private ItemStack buildVanillaPrototype(String id) {
        if (id != null && id.startsWith("minecraft:potion#")) {
            return buildPotionStack(id, 1);
        }
        Item item = resolveVanillaItem(id);
        return new ItemStack(item);
    }

    private static ItemStack buildPotionStack(String potionId, int count) {
        String suffix = "";
        if (potionId != null) {
            int hash = potionId.indexOf('#');
            if (hash >= 0 && hash + 1 < potionId.length()) {
                suffix = potionId.substring(hash + 1).toLowerCase(Locale.ROOT);
            }
        }
        Holder<Potion> holder = switch (suffix) {
            case "strong_swiftness" -> Potions.STRONG_SWIFTNESS;
            case "strong_strength" -> Potions.STRONG_STRENGTH;
            case "strong_healing" -> Potions.STRONG_HEALING;
            case "strong_slowness" -> Potions.STRONG_SLOWNESS;
            case "swiftness" -> Potions.SWIFTNESS;
            case "strength" -> Potions.STRENGTH;
            case "healing" -> Potions.HEALING;
            case "slowness" -> Potions.SLOWNESS;
            default -> Potions.WEAKNESS;
        };
        ItemStack pot = new ItemStack(Items.POTION, Math.max(1, count));
        pot.set(DataComponents.POTION_CONTENTS, new PotionContents(holder));
        return pot;
    }

    private static Item resolveVanillaItem(String id) {
        if (id == null || id.isBlank()) {
            return Items.BARRIER;
        }
        Identifier parsed = Identifier.tryParse(id);
        if (parsed == null) {
            return Items.BARRIER;
        }
        return BuiltInRegistries.ITEM.getOptional(parsed).orElse(Items.BARRIER);
    }

    private static void applyHeadTexture(ItemStack headStack, String shaHex) {
        if (shaHex == null || shaHex.isBlank()) {
            return;
        }
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + shaHex + "\"}}}";
        String b64 = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        UUID uuid = UUID.nameUUIDFromBytes(("sf:" + shaHex).getBytes(StandardCharsets.UTF_8));
        PropertyMap props = new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", b64)));
        GameProfile profile = new GameProfile(uuid, "sf", props);
        headStack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile));
    }

    public static Component tooltipTitle(ItemStack stack, SlimefunItemDef def) {
        if (def != null && !def.name().equals(stack.getHoverName().getString())) {
            return Component.literal(def.name()).withStyle(
                    Style.EMPTY.withColor(parseFormatting(def.color())).withBold(def.bold()).withItalic(false));
        }
        return stack.getHoverName();
    }

    public static ChatFormatting parseFormatting(String name) {
        if (name == null || name.isBlank()) {
            return ChatFormatting.WHITE;
        }
        try {
            return ChatFormatting.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return ChatFormatting.WHITE;
        }
    }
}
