package madoku.craft.java.core.farming;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Public event bridge for systems that need to observe completed crop harvests. */
public final class CropHarvestAPIManager {
	@FunctionalInterface
	public interface Listener {
		void onCropHarvested(ServerPlayer player, List<ItemStack> drops);
	}

	private static final CopyOnWriteArrayList<Listener> LISTENERS = new CopyOnWriteArrayList<>();

	private CropHarvestAPIManager() {
	}

	public static void registerListener(Listener listener) {
		if (listener != null && !LISTENERS.contains(listener)) {
			LISTENERS.add(listener);
		}
	}

	public static void unregisterListener(Listener listener) {
		if (listener != null) {
			LISTENERS.remove(listener);
		}
	}

	/** Notifies listeners with an immutable snapshot of the actual harvested drops. */
	public static void notifyHarvest(ServerPlayer player, List<ItemStack> drops) {
		if (player == null || drops == null || drops.isEmpty() || LISTENERS.isEmpty()) {
			return;
		}

		List<ItemStack> snapshot = new ArrayList<>(drops.size());
		for (ItemStack drop : drops) {
			if (drop != null && !drop.isEmpty()) {
				snapshot.add(drop.copy());
			}
		}
		if (snapshot.isEmpty()) {
			return;
		}

		List<ItemStack> immutableSnapshot = Collections.unmodifiableList(snapshot);
		for (Listener listener : LISTENERS) {
			listener.onCropHarvested(player, immutableSnapshot);
		}
	}
}
