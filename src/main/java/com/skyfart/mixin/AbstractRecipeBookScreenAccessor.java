package com.skyfart.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Inventory Buttons: whether the recipe book is open beside (or, on narrow windows, over) the inventory. */
@Mixin(AbstractRecipeBookScreen.class)
public interface AbstractRecipeBookScreenAccessor {

    @Accessor("recipeBookComponent")
    RecipeBookComponent<?> getSkyfartRecipeBook();

    @Accessor("widthTooNarrow")
    boolean isSkyfartTooNarrow();
}
