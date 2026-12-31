package madoku.craft.core;

import net.fabricmc.api.ModInitializer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MadokuCraftCore implements ModInitializer {
	public static final String MOD_ID = "madoku-craft-core";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("Madoku Craft Core initialized.");
	}
}
