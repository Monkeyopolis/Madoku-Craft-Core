package madoku.craft.core;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;

import madoku.craft.core.lifecycle.ModuleLifecycle;
import madoku.craft.core.lifecycle.ModuleLifecycleRegistrar;
import madoku.craft.core.position.PositionTickEngine;
import madoku.craft.core.provenance.ProvenanceContext;
import madoku.craft.core.time.ElapsedTickScheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MadokuCraftCore implements ModInitializer, ModuleLifecycle {
	public static final String MOD_ID = "madoku-craft-core";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	private static final ElapsedTickScheduler ELAPSED_TICK_SCHEDULER = ElapsedTickScheduler.getInstance();
	private static final PositionTickEngine POSITION_TICK_ENGINE = PositionTickEngine.getInstance();

	@Override
	public void onInitialize() {
		ServerTickEvents.END_SERVER_TICK.register(ELAPSED_TICK_SCHEDULER::tick);
		ModuleLifecycleRegistrar.register(this);
	}

	@Override
	public void initialize() {
		ELAPSED_TICK_SCHEDULER.reset();
		POSITION_TICK_ENGINE.initialize();
		POSITION_TICK_ENGINE.reset();
		LOGGER.info("Madoku Craft Core initialized.");
	}

	@Override
	public void onServerStopping(MinecraftServer server) {
		ELAPSED_TICK_SCHEDULER.reset();
		POSITION_TICK_ENGINE.reset();
		ProvenanceContext.clearCurrentThread();
	}
}
