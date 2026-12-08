package net.stellarityjei;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.LinkedHashSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ItemLore;
import org.slf4j.Logger;

/**
 * Loads recipes.json (generated from the Stellarity data pack's public mechanics) and turns the
 * described items into display ItemStacks that match what Stellarity hands out in-game.
 */
public final class StellarityData {
    private static final Logger LOG = LogUtils.getLogger();
    public static final String SPECIAL_KEY = "stellarity.special_item";
    public static final String ELYTRA_COLOR_KEY = "stellarity.elytra_color";

    public record CauldronRecipe(List<ItemStack> inputs, ItemStack output, int breath) {}
    /** Each slot is a list of alternatives that JEI cycles through. */
    public record AltarRecipe(List<List<ItemStack>> inputs, List<ItemStack> outputs, boolean keepsEnchants) {}
    public record ConsecrationRecipe(List<ItemStack> inputs, ItemStack output) {}

    public final List<CauldronRecipe> cauldron = new ArrayList<>();
    public final List<AltarRecipe> altar = new ArrayList<>();
    public final List<ConsecrationRecipe> consecration = new ArrayList<>();

    private final JsonObject items;
    private final Map<String, ItemStack> cache = new LinkedHashMap<>();

    private StellarityData(JsonObject root) {
        this.items = root.getAsJsonObject("items");
        loadCauldron(root.getAsJsonArray("cauldron"));
        loadAltar(root.getAsJsonArray("altar"), root.getAsJsonArray("elytra_dyes"));
        loadConsecration(root.getAsJsonArray("consecration"));
    }

    private static StellarityData instance;

    /** Shared lazily-loaded instance (used by the JEI plugin and the creative tab). */
    public static synchronized StellarityData get() {
        if (instance == null) instance = load();
        return instance;
    }

    /** Every Stellarity custom item described in the data, one display stack each. */
    public List<ItemStack> allSpecialStacks() {
        List<ItemStack> out = new ArrayList<>();
        for (String key : items.keySet()) {
            ItemStack s = special(key);
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }

    public static StellarityData load() {
        try (var in = StellarityData.class.getResourceAsStream("/assets/" + StellarityJeiCompat.MOD_ID + "/recipes.json")) {
            if (in == null) throw new IllegalStateException("recipes.json missing from mod jar");
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            return new StellarityData(root);
        } catch (Exception e) {
            LOG.error("Stellarity JEI Compat: failed to load recipe data", e);
            throw new RuntimeException(e);
        }
    }

    // ------------------------------------------------------------------ stacks

    /** A fresh copy of a Stellarity special item, or EMPTY if unknown. */
    public ItemStack special(String key) {
        ItemStack cached = cache.computeIfAbsent(key, this::buildSpecial);
        return cached.copy();
    }

    private ItemStack buildSpecial(String key) {
        if (!items.has(key)) return ItemStack.EMPTY;
        JsonObject o = items.getAsJsonObject(key);
        Item base = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(o.get("base").getAsString())).orElse(Items.AIR);
        if (base == Items.AIR) return ItemStack.EMPTY;
        ItemStack s = new ItemStack(base);
        if (o.has("cmd") && o.get("cmd").isJsonPrimitive()) {
            s.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(o.get("cmd").getAsInt()));
        }
        if (o.has("data")) {
            Tag t = JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE, o.get("data"));
            if (t instanceof CompoundTag ct) s.set(DataComponents.CUSTOM_DATA, CustomData.of(ct));
        }
        if (o.has("name")) s.set(DataComponents.ITEM_NAME, segment(o.getAsJsonObject("name"), false));
        if (o.has("rarity")) {
            try {
                s.set(DataComponents.RARITY, Rarity.valueOf(o.get("rarity").getAsString().toUpperCase()));
            } catch (IllegalArgumentException ignored) {}
        }
        if (o.has("food")) {
            JsonObject f = o.getAsJsonObject("food");
            s.set(DataComponents.FOOD, new FoodProperties(f.get("n").getAsInt(), f.get("s").getAsFloat(),
                    f.get("always").getAsBoolean(), 1.6F, Optional.empty(), List.of()));
        }
        if (o.has("lore")) {
            List<Component> lines = new ArrayList<>();
            for (JsonElement line : o.getAsJsonArray("lore")) {
                MutableComponent c = Component.empty();
                for (JsonElement seg : line.getAsJsonArray()) c.append(segment(seg.getAsJsonObject(), true));
                lines.add(c);
            }
            s.set(DataComponents.LORE, new ItemLore(lines));
        }
        return s;
    }

    private static MutableComponent segment(JsonObject seg, boolean applyItalic) {
        MutableComponent c;
        if (seg.has("k")) {
            c = seg.has("f") ? Component.translatableWithFallback(seg.get("k").getAsString(), seg.get("f").getAsString())
                    : Component.translatable(seg.get("k").getAsString());
        } else {
            c = Component.literal(seg.has("t") ? seg.get("t").getAsString() : "");
        }
        Style st = Style.EMPTY;
        if (seg.has("c")) {
            Optional<TextColor> color = TextColor.parseColor(seg.get("c").getAsString()).result();
            if (color.isPresent()) st = st.withColor(color.get());
        }
        if (applyItalic && seg.has("i")) st = st.withItalic(seg.get("i").getAsBoolean());
        return c.withStyle(st);
    }

    /** {"s": specialKey | "v": vanillaId, "n": count} -> stack (EMPTY when it can't be resolved). */
    private ItemStack resolve(JsonObject ref) {
        int n = ref.has("n") ? ref.get("n").getAsInt() : 1;
        ItemStack s;
        if (ref.has("s")) {
            s = special(ref.get("s").getAsString());
        } else {
            Item item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(ref.get("v").getAsString())).orElse(Items.AIR);
            s = item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
        }
        if (!s.isEmpty()) s.setCount(n);
        return s;
    }

    // ------------------------------------------------------------------ loaders

    private void loadCauldron(JsonArray arr) {
        for (JsonElement e : arr) {
            JsonObject r = e.getAsJsonObject();
            List<ItemStack> in = new ArrayList<>();
            boolean ok = true;
            for (JsonElement i : r.getAsJsonArray("in")) {
                ItemStack s = resolve(i.getAsJsonObject());
                if (s.isEmpty()) ok = false; else in.add(s);
            }
            ItemStack out = resolve(r.getAsJsonObject("out"));
            if (!ok || out.isEmpty()) { LOG.warn("Skipping unresolvable cauldron recipe {}", r); continue; }
            cauldron.add(new CauldronRecipe(in, out, r.get("breath").getAsInt()));
        }
    }

    private void loadAltar(JsonArray arr, JsonArray dyes) {
        for (JsonElement e : arr) {
            JsonObject r = e.getAsJsonObject();
            List<List<ItemStack>> in = new ArrayList<>();
            boolean ok = true;
            for (JsonElement i : r.getAsJsonArray("in")) {
                ItemStack s = resolve(i.getAsJsonObject());
                if (s.isEmpty()) ok = false; else in.add(List.of(s));
            }
            ItemStack out = resolve(r.getAsJsonObject("out"));
            if (!ok || out.isEmpty()) { LOG.warn("Skipping unresolvable altar recipe {}", r); continue; }
            altar.add(new AltarRecipe(in, List.of(out), r.get("keeps").getAsBoolean()));
        }
        // Elytra dyeing: one recipe whose dye/result slots cycle through the 16 colours together.
        List<ItemStack> dyeItems = new ArrayList<>();
        List<ItemStack> results = new ArrayList<>();
        for (JsonElement e : dyes) {
            JsonArray pair = e.getAsJsonArray();
            Item dye = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("minecraft:" + pair.get(0).getAsString())).orElse(Items.AIR);
            if (dye == Items.AIR) continue;
            ItemStack coloured = new ItemStack(Items.ELYTRA);
            CompoundTag tag = new CompoundTag();
            tag.putString(ELYTRA_COLOR_KEY, pair.get(1).getAsString());
            coloured.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            dyeItems.add(new ItemStack(dye));
            results.add(coloured);
        }
        if (!dyeItems.isEmpty()) {
            altar.add(new AltarRecipe(List.of(List.of(new ItemStack(Items.ELYTRA)), dyeItems), results, false));
        }
    }

    private void loadConsecration(JsonArray arr) {
        for (JsonElement e : arr) {
            JsonObject r = e.getAsJsonObject();
            List<ItemStack> in = new ArrayList<>();
            for (JsonElement i : r.getAsJsonArray("in")) {
                ItemStack s = resolve(i.getAsJsonObject());
                if (!s.isEmpty()) in.add(s);
            }
            ItemStack out = resolve(r.getAsJsonObject("out"));
            if (in.isEmpty() || out.isEmpty()) { LOG.warn("Skipping unresolvable consecration recipe {}", r); continue; }
            consecration.add(new ConsecrationRecipe(in, out));
        }
    }

    // ------------------------------------------------------------------ helpers for the plugin

    /** Every base item that carries a special-item/elytra-colour marker, for subtype registration. */
    public Set<Item> markedBaseItems() {
        Set<Item> set = new LinkedHashSet<>();
        for (String key : items.keySet()) {
            ItemStack s = special(key);
            if (!s.isEmpty()) set.add(s.getItem());
        }
        set.add(Items.ELYTRA);
        return set;
    }

    /** All special stacks that appear in a recipe, so they can be looked up in JEI's item list. */
    public List<ItemStack> recipeSpecialStacks() {
        List<ItemStack> out = new ArrayList<>();
        java.util.function.Consumer<ItemStack> add = s -> {
            if (!s.isEmpty() && s.has(DataComponents.CUSTOM_DATA)) {
                for (ItemStack o : out) if (ItemStack.isSameItemSameComponents(o, s)) return;
                ItemStack c = s.copy(); c.setCount(1); out.add(c);
            }
        };
        for (var r : cauldron) { r.inputs().forEach(add); add.accept(r.output()); }
        for (var r : altar) { r.inputs().forEach(l -> l.forEach(add)); r.outputs().forEach(add); }
        for (var r : consecration) { r.inputs().forEach(add); add.accept(r.output()); }
        return out;
    }
}
