package net.stellarityjei;

import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import java.util.List;

abstract class BaseCategory<T> implements IRecipeCategory<T> {
    protected static final int TEXT_COLOR = 0xFF555555;

    protected final IGuiHelper gui;
    private final RecipeType<T> type;
    private final Component title;
    private final IDrawable icon;
    private final int width;
    private final int height;

    BaseCategory(IGuiHelper gui, RecipeType<T> type, Component title, IDrawable icon, int width, int height) {
        this.gui = gui;
        this.type = type;
        this.title = title;
        this.icon = icon;
        this.width = width;
        this.height = height;
    }

    @Override public RecipeType<T> getRecipeType() { return type; }
    @Override public Component getTitle() { return title; }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return width; }
    @Override public int getHeight() { return height; }

    /** Draws word-wrapped text lines inside the category width, starting at y. */
    protected void drawWrapped(GuiGraphics g, Component text, int x, int y) {
        var font = Minecraft.getInstance().font;
        List<FormattedCharSequence> lines = font.split(text, width - x);
        for (FormattedCharSequence l : lines) {
            g.drawString(font, l, x, y, TEXT_COLOR, false);
            y += font.lineHeight + 1;
        }
    }

    protected int wrappedHeight(Component text, int x) {
        var font = Minecraft.getInstance().font;
        return font.split(text, width - x).size() * (font.lineHeight + 1);
    }
}
