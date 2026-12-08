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

final class ConsecrationCategory extends BaseCategory<StellarityData.ConsecrationRecipe> {
    static final RecipeType<StellarityData.ConsecrationRecipe> TYPE =
            RecipeType.create(StellarityJeiCompat.MOD_ID, "consecration", StellarityData.ConsecrationRecipe.class);
    private final IDrawable arrow;

    ConsecrationCategory(IGuiHelper gui, ItemStack icon) {
        super(gui, TYPE, Component.translatableWithFallback("stellarity_jei_compat.category.consecration", "Consecration"),
                gui.createDrawableItemStack(icon), 140, 54);
        this.arrow = gui.getRecipeArrow();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder b, StellarityData.ConsecrationRecipe r, IFocusGroup focuses) {
        b.addSlot(RecipeIngredientRole.INPUT, 31, 11).addItemStacks(r.inputs());
        b.addOutputSlot(110, 10).addItemStack(r.output());
    }

    @Override
    public void draw(StellarityData.ConsecrationRecipe r, IRecipeSlotsView v, GuiGraphics g, double mx, double my) {
        arrow.draw(g, 70, 11);
        drawWrapped(g, Component.translatableWithFallback("stellarity_jei_compat.consecration.how",
                "Toss into a Water Cauldron consecrated with Starlight Soot"), 0, 36);
    }
}
