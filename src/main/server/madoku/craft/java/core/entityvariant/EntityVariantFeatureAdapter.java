package madoku.craft.java.core.entityvariant;

import net.minecraft.world.entity.LivingEntity;

import java.util.Optional;

/**
 * Optional provider of stable, namespaced variant identities for living entities.
 * Providers should return an empty optional when they do not own or recognize the entity.
 */
public interface EntityVariantFeatureAdapter {
	/** Returns the active variant identity, or empty when this adapter does not recognize the entity. */
	Optional<EntityVariantIdentity> resolveVariant(LivingEntity entity);
}
