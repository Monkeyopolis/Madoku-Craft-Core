package madoku.craft.core.provenance;

import net.minecraft.resources.Identifier;

/** Namespaced categories for stable provenance subject references. */
public final class ProvenanceSubjectKind {
	public static final Identifier BLOCK = kind("block");
	public static final Identifier BLOCK_ENTITY = kind("block-entity");
	public static final Identifier CONTAINER = kind("container");
	public static final Identifier ENTITY = kind("entity");
	public static final Identifier ITEM = kind("item");
	public static final Identifier WORLD = kind("world");
	public static final Identifier UNKNOWN = kind("unknown");

	private ProvenanceSubjectKind() {
	}

	private static Identifier kind(String path) {
		return Identifier.fromNamespaceAndPath("madoku-craft", path);
	}
}
