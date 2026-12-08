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
import net.minecraft.world.item.Items;

final class CauldronCategory extends BaseCategory<StellarityData.CauldronRecipe> {
    static final RecipeType<StellarityData.CauldronRecipe> TYPE =
            RecipeType.create(StellarityJeiCompat.MOD_ID, "cauldron_crafting", StellarityData.CauldronRecipe.class);
    private static final int FOOTER_Y = 40;
    private final IDrawable arrow;

    CauldronCategory(IGuiHelper gui) {
        super(gui, TYPE, Component.translatableWithFallback("stellarity_jei_compat.category.cauldron", "Cauldron Crafting"),
                gui.createDrawableItemLike(Items.CAULDRON), 140, 62);
        this.arrow = gui.getRecipeArrow();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder b, StellarityData.CauldronRecipe r, IFocusGroup focuses) {
        for (int i = 0; i < r.inputs().size(); i++) {
            b.addSlot(RecipeIngredientRole.INPUT, (i % 3) * 18 + 1, (i / 3) * 18 + 1).addItemStack(r.inputs().get(i));
        }
        b.addOutputSlot(110, 10).addItemStack(r.output());
    }

    @Override
    public void draw(StellarityData.CauldronRecipe r, IRecipeSlotsView v, GuiGraphics g, double mx, double my) {
        arrow.draw(g, 70, 11);
        drawWrapped(g, Component.translatableWithFallback("stellarity_jei_compat.cauldron.breath",
                "Uses %s of 7 Dragon's Breath charges", r.breath()), 0, FOOTER_Y);
    }
}
