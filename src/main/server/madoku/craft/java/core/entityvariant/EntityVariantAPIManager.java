package madoku.craft.java.core.entityvariant;

import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/** Shared resolver for stable entity variant identities supplied by optional feature modules. */
public final class EntityVariantAPIManager {
	private static final List<EntityVariantFeatureAdapter> adapters = new CopyOnWriteArrayList<>();

	private EntityVariantAPIManager() {
	}

	public static void registerAdapter(EntityVariantFeatureAdapter candidate) {
		if (candidate == null) throw new IllegalArgumentException("Entity variant feature adapter must not be null.");
		if (!adapters.contains(candidate)) adapters.add(candidate);
	}

	public static void unregisterAdapter(EntityVariantFeatureAdapter candidate) {
		if (candidate != null) adapters.remove(candidate);
	}

	public static void clearAdapters() {
		adapters.clear();
	}

	public static Optional<EntityVariantIdentity> resolveVariant(LivingEntity entity) {
		if (entity == null) return Optional.empty();
		for (EntityVariantFeatureAdapter adapter : adapters) {
			Optional<EntityVariantIdentity> identity = adapter.resolveVariant(entity);
			if (identity != null && identity.isPresent()) return identity;
		}
		return Optional.empty();
	}
}
