package madoku.craft.java.core.input;

import java.util.LinkedHashMap;
import java.util.Map;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;

/** Shared registration boundary for customizable client keybinds. */
public final class KeybindAPIManager {
	public static final ResourceLocation MADOKU_CRAFT_CATEGORY_ID = ResourceLocation.fromNamespaceAndPath("madoku-craft", "main");
	private static final Map<ResourceLocation, KeyMapping> KEYBINDS = new LinkedHashMap<>();
	private static String madokuCraftCategory;

	private KeybindAPIManager() { }

	public static KeyMapping register(ResourceLocation id, String translationKey, int defaultKeyCode) {
		if (id == null) throw new IllegalArgumentException("Keybind id must not be null.");
		if (translationKey == null || translationKey.isBlank()) {
			throw new IllegalArgumentException("Keybind translation key must not be blank.");
		}

		KeyMapping existing = KEYBINDS.get(id);
		if (existing != null) return existing;

		KeyMapping mapping = new KeyMapping(translationKey, defaultKeyCode, madokuCraftCategory());
		KeyBindingHelper.registerKeyBinding(mapping);
		KEYBINDS.put(id, mapping);
		return mapping;
	}

	public static String madokuCraftCategory() {
		if (madokuCraftCategory == null) {
			madokuCraftCategory = "key.categories.madoku-craft.main";
		}
		return madokuCraftCategory;
	}

	public static KeyMapping get(ResourceLocation id) {
		return id == null ? null : KEYBINDS.get(id);
	}
}
