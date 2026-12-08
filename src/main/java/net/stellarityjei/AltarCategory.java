package net.stellarityjei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

final class AltarCategory extends BaseCategory<StellarityData.AltarRecipe> {
    static final RecipeType<StellarityData.AltarRecipe> TYPE =
            RecipeType.create(StellarityJeiCompat.MOD_ID, "altar_of_the_accursed", StellarityData.AltarRecipe.class);
    private final IDrawable arrow;

    AltarCategory(IGuiHelper gui, ItemStack icon) {
        super(gui, TYPE, Component.translatableWithFallback("stellarity_jei_compat.category.altar", "Altar of the Accursed"),
                gui.createDrawableItemStack(icon), 140, 72);
        this.arrow = gui.getRecipeArrow();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder b, StellarityData.AltarRecipe r, IFocusGroup focuses) {
        for (int i = 0; i < r.inputs().size(); i++) {
            b.addSlot(RecipeIngredientRole.INPUT, (i % 3) * 18 + 1, (i / 3) * 18 + 1).addItemStacks(r.inputs().get(i));
        }
        b.addOutputSlot(110, 10).addItemStacks(r.outputs());
    }

    @Override
    public void draw(StellarityData.AltarRecipe r, IRecipeSlotsView v, GuiGraphics g, double mx, double my) {
        arrow.draw(g, 70, 11);
        int y = 40;
        Component how = Component.translatableWithFallback("stellarity_jei_compat.altar.how",
                "Drop the items on the activated Altar and strike it with the Dragonblade");
        drawWrapped(g, how, 0, y);
        if (r.keepsEnchants()) {
            y += wrappedHeight(how, 0) + 2;
            drawWrapped(g, Component.translatableWithFallback("stellarity_jei_compat.altar.keeps",
                    "Keeps enchantments and trims"), 0, y);
        }
    }
}
