package madoku.craft.mixin.core;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import madoku.craft.java.core.recipes.RecipesAPIManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies the current recipe configuration after the 1.21.1 reload pass. */
@Mixin(RecipeManager.class)
public abstract class RecipeManagerRecipeOverridesMixin {
	@Shadow
	public abstract Collection<RecipeHolder<?>> getRecipes();

	@Shadow
	public abstract void replaceRecipes(Iterable<RecipeHolder<?>> recipes);

	@Inject(method = "apply", at = @At("TAIL"))
	private void madoku$applyRecipeConfig(
		Map<?, ?> recipes,
		ResourceManager resourceManager,
		ProfilerFiller profiler,
		CallbackInfo ci
	) {
		List<RecipeHolder<?>> resolvedRecipes = RecipesAPIManager.applyRecipeOverrides(this.getRecipes());
		this.replaceRecipes(resolvedRecipes);
	}
}
