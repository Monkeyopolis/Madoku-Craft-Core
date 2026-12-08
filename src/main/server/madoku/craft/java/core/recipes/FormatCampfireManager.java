package madoku.craft.java.core.recipes;

import com.google.gson.JsonObject;

import madoku.craft.java.core.json.JSONFormatAPIManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;

public final class FormatCampfireManager {
	private static volatile boolean initialized;
	private FormatCampfireManager() { }
	static void initialize() { initialized = true; }
	static void reset() { initialized = false; }
	public static boolean isInitialized() { return initialized; }
	public static String category() { return RecipesConfigManager.CATEGORY_CAMPFIRE; }

	static Recipe<?> buildOverride(JsonObject root, CampfireCookingRecipe recipe, String resultItemId, int resultCount) {
		Ingredient input = RecipesFormatManager.readIngredient(root.get(RecipesConfigManager.FIELD_INPUT));
		if (input == null || input.isEmpty()) input = recipe.getIngredients().isEmpty() ? null : recipe.getIngredients().get(0);
		ItemStack result = RecipesFormatManager.buildResultTemplate(root, resultItemId, resultCount);
		if (input == null || input.isEmpty() || result == null) return null;
		return new CampfireCookingRecipe(RecipesFormatManager.readRecipeGroup(root, recipe.getGroup()), recipe.category(),
			input, result, recipe.getExperience(), recipe.getCookingTime());
	}

	static void writeDefaults(JSONFormatAPIManager.ObjectBuilder root, CampfireCookingRecipe recipe) {
		RecipesFormatManager.writeSingleInputDefaults(root, recipe);
	}
}

