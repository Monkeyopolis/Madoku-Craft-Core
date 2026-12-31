package madoku.craft.core.data.world;

import java.util.Objects;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.SavedDataStorage;

/**
 * Typed access to vanilla world and dimension SavedData storage.
 *
 * <p>The store does not maintain a second cache or save pipeline. Vanilla's
 * {@link SavedDataStorage} remains responsible for loading, caching, dirty
 * tracking, and saving the returned object.</p>
 *
 * @param <T> the vanilla SavedData type owned by the caller
 */
public final class WorldSavedDataStore<T extends SavedData> {
	private final SavedDataType<T> type;

	public WorldSavedDataStore(SavedDataType<T> type) {
		this.type = Objects.requireNonNull(type, "type");
	}

	/** Returns the data stored in the world's global SavedData storage. */
	public T getGlobal(MinecraftServer server) {
		Objects.requireNonNull(server, "server");
		return get(server.getDataStorage());
	}

	/** Returns the data stored in one dimension's SavedData storage. */
	public T getDimension(ServerLevel level) {
		Objects.requireNonNull(level, "level");
		return get(level.getDataStorage());
	}

	/** Returns the vanilla type used by this store. */
	public SavedDataType<T> type() {
		return type;
	}

	private T get(SavedDataStorage storage) {
		return Objects.requireNonNull(storage, "storage").computeIfAbsent(type);
	}
}
