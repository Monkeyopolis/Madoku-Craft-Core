package madoku.craft.java.core.sync;

import madoku.craft.java.core.recipes.RecipesClientSyncAPIManager;
import madoku.craft.java.core.season.SeasonClientAPIManager;
import madoku.craft.java.core.season.SeasonPayloadAPIManager;
import madoku.craft.mixin.core.ClientLevelDataAccessor;
import madoku.craft.java.core.time.TimePayloadAPIManager;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Client-side receiver for Core configuration synchronization. */
public final class MadokuSyncClient {
	private static final Logger LOGGER = LoggerFactory.getLogger(MadokuSyncClient.class);
	private static boolean initialized;
	private static volatile boolean worldTimeSynchronized;

	private MadokuSyncClient() { }

	public static boolean isWorldTimeSynchronized() {
		return worldTimeSynchronized;
	}

	public static void initialize() {
		if (initialized) return;
		initialized = true;

		ClientPlayNetworking.registerGlobalReceiver(SyncPayloadAPIManager.TYPE, (payload, context) ->
			context.client().execute(() -> {
				try {
					SyncConfigAPIManager.applyClientSnapshot(payload.configId(), payload.snapshot());
					if ("recipes".equals(payload.configId())) {
						RecipesClientSyncAPIManager.refresh();
					}
				} catch (RuntimeException exception) {
					LOGGER.warn("Failed to process synchronized configuration {}.", payload.configId(), exception);
				}
			})
		);
		ClientPlayNetworking.registerGlobalReceiver(SeasonPayloadAPIManager.TYPE, (payload, context) ->
			context.client().execute(() -> {
				SeasonClientAPIManager.update(
					payload.season(),
					payload.temperatureOffset(),
					payload.humidityOffset(),
					payload.weatherCondition(),
					payload.seasonDay(),
					payload.seasonLengthDays());
			})
		);
		ClientPlayNetworking.registerGlobalReceiver(TimePayloadAPIManager.TYPE, (payload, context) ->
			context.client().execute(() -> {
				worldTimeSynchronized = true;
				if (context.client().level != null) {
					((ClientLevelDataAccessor) (Object) context.client().level.getLevelData())
						.madokuCraft$setDayTime(payload.absoluteDayTime());
				}
			})
		);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
			{
				SyncConfigAPIManager.resetClientSynchronizedState();
				worldTimeSynchronized = false;
			}
		);
	}
}
