package madoku.craft.core.lifecycle;

import net.minecraft.server.MinecraftServer;

/** Defines the server lifecycle callbacks shared by a Madoku module. */
public interface ModuleLifecycle {
	/** Performs process-scoped initialization from the module's Fabric entrypoint. */
	default void initialize() {
	}

	/** Called while the server is starting, before levels are guaranteed to be available. */
	default void onServerStarting(MinecraftServer server) {
	}

	/** Called when the server is ready and its levels are live. */
	default void onServerStarted(MinecraftServer server) {
	}

	/** Called while the server is stopping and its levels are still available. */
	default void onServerStopping(MinecraftServer server) {
	}

	/** Called after the server has stopped and its levels have closed. */
	default void onServerStopped(MinecraftServer server) {
	}
}
