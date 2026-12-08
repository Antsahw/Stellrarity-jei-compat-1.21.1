package net.stellarityjei;

import com.mojang.logging.LogUtils;
import java.util.Set;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.IIngredientAliasRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.slf4j.Logger;

@JeiPlugin
public class StellarityJeiPlugin implements IModPlugin {
    private static final Logger LOG = LogUtils.getLogger();
    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(StellarityJeiCompat.MOD_ID, "main");
    /** JEI's own vanilla plugin already owns the subtype rules for these. */
    private static final Set<Item> JEI_OWNED = Set.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION,
            Items.TIPPED_ARROW, Items.ENCHANTED_BOOK, Items.LIGHT, Items.PAINTING, Items.GOAT_HORN,
            Items.FIREWORK_ROCKET, Items.SUSPICIOUS_STEW, Items.OMINOUS_BOTTLE);

    private StellarityData data() {
        return StellarityData.get();
    }

    @Override
    public ResourceLocation getPluginUid() { return UID; }

    /** Tells JEI that two Stellarity items sharing a base item are different ingredients. */
    private static final class MarkerSubtype implements ISubtypeInterpreter<ItemStack> {
        @Override
        public Object getSubtypeData(ItemStack stack, UidContext context) {
            CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
            if (cd == null) return null;
            CompoundTag tag = cd.copyTag();
            if (tag.contains(StellarityData.SPECIAL_KEY)) return tag.getString(StellarityData.SPECIAL_KEY);
            if (tag.contains(StellarityData.ELYTRA_COLOR_KEY)) return "elytra:" + tag.getString(StellarityData.ELYTRA_COLOR_KEY);
            return null;
        }

        @Override
        public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
            Object o = getSubtypeData(stack, context);
            return o == null ? "" : o.toString();
        }
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration reg) {
        MarkerSubtype interpreter = new MarkerSubtype();
        for (Item item : data().markedBaseItems()) {
            if (JEI_OWNED.contains(item)) continue;
            try {
                reg.registerSubtypeInterpreter(item, interpreter);
            } catch (RuntimeException e) {
                LOG.warn("Could not register subtype rule for {}: {}", item, e.toString());
            }
        }
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration reg) {
        var gui = reg.getJeiHelpers().getGuiHelper();
        StellarityData d = data();
        ItemStack blade = d.special("dragonblade");
        ItemStack soot = d.special("starlight_soot");
        reg.addRecipeCategories(
                new CauldronCategory(gui),
                new AltarCategory(gui, blade.isEmpty() ? new ItemStack(Items.NETHERITE_SWORD) : blade),
                new ConsecrationCategory(gui, soot.isEmpty() ? new ItemStack(Items.GLOWSTONE_DUST) : soot));
    }

    @Override
    public void registerRecipes(IRecipeRegistration reg) {
        StellarityData d = data();
        reg.addRecipes(CauldronCategory.TYPE, d.cauldron);
        reg.addRecipes(AltarCategory.TYPE, d.altar);
        reg.addRecipes(ConsecrationCategory.TYPE, d.consecration);
        LOG.info("Stellarity JEI Compat: registered {} cauldron, {} altar, {} consecration recipes",
                d.cauldron.size(), d.altar.size(), d.consecration.size());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration reg) {
        StellarityData d = data();
        reg.addRecipeCatalyst(new ItemStack(Items.CAULDRON), CauldronCategory.TYPE, ConsecrationCategory.TYPE);
        reg.addRecipeCatalyst(new ItemStack(Items.DRAGON_BREATH), CauldronCategory.TYPE);
        ItemStack blade = d.special("dragonblade");
        if (!blade.isEmpty()) reg.addRecipeCatalyst(blade, AltarCategory.TYPE);
        ItemStack soot = d.special("starlight_soot");
        if (!soot.isEmpty()) reg.addRecipeCatalyst(soot, ConsecrationCategory.TYPE);
    }

    /** The custom items belong to the "minecraft" namespace, so give JEI a text hook: search "stellarity". */
    @Override
    public void registerIngredientAliases(IIngredientAliasRegistration reg) {
        reg.addAliases(VanillaTypes.ITEM_STACK, data().allSpecialStacks(), "stellarity_jei_compat.alias");
    }
}
