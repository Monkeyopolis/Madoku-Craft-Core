package madoku.craft.java.core.recipes;

import com.google.gson.JsonObject;

import madoku.craft.java.core.json.JSONFormatAPIManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;

import java.util.Optional;

public final class FormatSmithingManager {
	private static volatile boolean initialized;
	private FormatSmithingManager() { }
	static void initialize() { initialized = true; }
	static void reset() { initialized = false; }
	public static boolean isInitialized() { return initialized; }
	public static String category() { return RecipesConfigManager.CATEGORY_SMITHING; }

	static Recipe<?> buildOverride(JsonObject root, SmithingRecipe recipe, String resultItemId, int resultCount) {
		Ingredient base = RecipesFormatManager.readIngredient(root.get(RecipesConfigManager.FIELD_BASE));
		if (base == null || base.isEmpty()) base = RecipesFormatManager.readSmithingIngredient(recipe, "base");
		if (base == null || base.isEmpty()) return null;
		Optional<Ingredient> template = RecipesFormatManager.readOptionalIngredient(root.get(RecipesConfigManager.FIELD_TEMPLATE));
		if (template.isEmpty()) {
			Ingredient current = RecipesFormatManager.readSmithingIngredient(recipe, "template");
			if (!current.isEmpty()) template = Optional.of(current);
		}
		Optional<Ingredient> addition = RecipesFormatManager.readOptionalIngredient(root.get(RecipesConfigManager.FIELD_ADDITION));
		if (addition.isEmpty()) {
			Ingredient current = RecipesFormatManager.readSmithingIngredient(recipe, "addition");
			if (!current.isEmpty()) addition = Optional.of(current);
		}
		if (recipe instanceof SmithingTransformRecipe) {
			ItemStack result = RecipesFormatManager.buildResultTemplate(root, resultItemId, resultCount);
			if (result == null) return null;
			return new SmithingTransformRecipe(template.orElse(Ingredient.EMPTY), base, addition.orElse(Ingredient.EMPTY), result);
		}
		if (recipe instanceof net.minecraft.world.item.crafting.SmithingTrimRecipe) {
			if (template.isEmpty() || addition.isEmpty()) return null;
			return new net.minecraft.world.item.crafting.SmithingTrimRecipe(template.get(), base, addition.get());
		}
		return null;
	}

	static void writeDefaults(JSONFormatAPIManager.ObjectBuilder root, SmithingRecipe recipe) {
		String templateItemId = RecipesFormatManager.firstItemIdFromIngredient(RecipesFormatManager.readSmithingIngredient(recipe, "template"));
		if (!templateItemId.isBlank()) root.put(RecipesConfigManager.FIELD_TEMPLATE, templateItemId);
		String baseItemId = RecipesFormatManager.firstItemIdFromIngredient(RecipesFormatManager.readSmithingIngredient(recipe, "base"));
		if (!baseItemId.isBlank()) root.put(RecipesConfigManager.FIELD_BASE, baseItemId);
		String additionItemId = RecipesFormatManager.firstItemIdFromIngredient(RecipesFormatManager.readSmithingIngredient(recipe, "addition"));
		if (!additionItemId.isBlank()) root.put(RecipesConfigManager.FIELD_ADDITION, additionItemId);
	}
}

