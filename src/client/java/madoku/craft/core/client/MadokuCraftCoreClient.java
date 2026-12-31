package madoku.craft.core.client;

import net.fabricmc.api.ClientModInitializer;

import madoku.craft.core.client.lifecycle.ClientModuleLifecycle;
import madoku.craft.core.client.lifecycle.ClientModuleLifecycleRegistrar;

public class MadokuCraftCoreClient implements ClientModInitializer, ClientModuleLifecycle {
	@Override
	public void onInitializeClient() {
		ClientModuleLifecycleRegistrar.register(this);
	}
}
