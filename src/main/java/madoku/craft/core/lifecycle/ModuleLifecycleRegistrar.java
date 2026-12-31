package madoku.craft.core.lifecycle;

import java.util.Objects;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

/** Registers a module lifecycle contract with Fabric's server lifecycle events. */
public final class ModuleLifecycleRegistrar {
	private ModuleLifecycleRegistrar() {
	}

	/**
	 * Registers one module with Fabric and invokes its process-scoped initialization.
	 *
	 * <p>The module entrypoint must call this method exactly once. This registrar does
	 * not retain a module registry or manage module dependencies.</p>
	 */
	public static void register(ModuleLifecycle lifecycle) {
		ModuleLifecycle module = Objects.requireNonNull(lifecycle, "lifecycle");
		module.initialize();
		ServerLifecycleEvents.SERVER_STARTING.register(module::onServerStarting);
		ServerLifecycleEvents.SERVER_STARTED.register(module::onServerStarted);
		ServerLifecycleEvents.SERVER_STOPPING.register(module::onServerStopping);
		ServerLifecycleEvents.SERVER_STOPPED.register(module::onServerStopped);
	}
}
