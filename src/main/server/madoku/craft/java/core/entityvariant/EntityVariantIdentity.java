package madoku.craft.java.core.entityvariant;

import net.minecraft.resources.ResourceLocation;

/** Stable identity for a configured variant of an entity type. Variant ids are namespaced ids, never display names. */
public record EntityVariantIdentity(ResourceLocation entityTypeId, ResourceLocation variantId) {
	public EntityVariantIdentity {
		if (entityTypeId == null) throw new IllegalArgumentException("Entity type id must not be null.");
		if (variantId == null) throw new IllegalArgumentException("Entity variant id must not be null.");
	}
}
