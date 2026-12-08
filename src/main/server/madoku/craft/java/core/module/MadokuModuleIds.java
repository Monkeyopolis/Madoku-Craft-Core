package madoku.craft.java.core.module;

import java.util.Set;

import net.minecraft.resources.ResourceLocation;

/** Stable internal IDs used by the Madoku module lifecycle. */
public final class MadokuModuleIds {
	public static final ResourceLocation CORE = id("core");
	public static final ResourceLocation ATTRIBUTES = id("attributes");
	public static final ResourceLocation COMPAT = id("compat");
	public static final ResourceLocation ECOSYSTEM = id("ecosystem");
	public static final ResourceLocation FARMING = id("farming");
	public static final ResourceLocation HUD = id("hud");
	public static final ResourceLocation ITEMS = id("items");
	public static final ResourceLocation LEVELS = id("levels");
	public static final ResourceLocation MOBS = id("mobs");
	public static final ResourceLocation PETS = id("pets");
	public static final ResourceLocation QUESTS = id("quests");
	public static final ResourceLocation UTILITY = id("utility");

	private MadokuModuleIds() { }

	public static Set<ResourceLocation> defaultDependencies(ResourceLocation moduleId) {
		return CORE.equals(moduleId) ? Set.of() : Set.of(CORE);
	}

	private static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath("madoku-craft", path);
	}
}
