package madoku.craft.java.core.recipes;

import net.minecraft.client.Minecraft;

/** Rebuilds the client recipe lookup caches after synchronized recipe overrides change. */
public final class RecipesClientSyncAPIManager {
	private RecipesClientSyncAPIManager() {
	}

	public static void refresh() {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) {
			return;
		}
		// 1.21.1 rebuilds the recipe indexes during resource reload; there is no
		// public finalizeRecipeLoading hook to invoke after a client sync.
	}
}

