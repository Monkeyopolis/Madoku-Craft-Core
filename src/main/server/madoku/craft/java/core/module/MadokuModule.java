package madoku.craft.java.core.module;

import java.util.Set;

import net.minecraft.resources.ResourceLocation;

/** Common initialization contract shared by standalone and unified modules. */
public interface MadokuModule {
	ResourceLocation id();

	default Set<ResourceLocation> dependencies() {
		return MadokuModuleIds.defaultDependencies(id());
	}

	void initialize();

	/** Clears runtime state without unregistering process-wide event or registry hooks. */
	default void reset() { }
}
