package madoku.craft.core.client.lifecycle;

import net.minecraft.client.Minecraft;

/** Defines the client lifecycle callbacks shared by a Madoku module. */
public interface ClientModuleLifecycle {
	/** Performs process-scoped client initialization from the client entrypoint. */
	default void initializeClient() {
	}

	/** Called when the client is ready to run. */
	default void onClientStarted(Minecraft client) {
	}

	/** Called when the client begins stopping. */
	default void onClientStopping(Minecraft client) {
	}
}
