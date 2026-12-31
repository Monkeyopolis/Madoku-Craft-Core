package madoku.craft.core.client.lifecycle;

import java.util.Objects;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;

/** Registers a client lifecycle contract with Fabric's client lifecycle events. */
public final class ClientModuleLifecycleRegistrar {
	private ClientModuleLifecycleRegistrar() {
	}

	/**
	 * Registers one client module with Fabric and invokes its client initialization.
	 *
	 * <p>The client entrypoint must call this method exactly once. This registrar does
	 * not retain a module registry or manage module dependencies.</p>
	 */
	public static void register(ClientModuleLifecycle lifecycle) {
		ClientModuleLifecycle module = Objects.requireNonNull(lifecycle, "lifecycle");
		module.initializeClient();
		ClientLifecycleEvents.CLIENT_STARTED.register(module::onClientStarted);
		ClientLifecycleEvents.CLIENT_STOPPING.register(module::onClientStopping);
	}
}
