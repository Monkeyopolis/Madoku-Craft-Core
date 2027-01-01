package madoku.craft.core.provenance;

import net.minecraft.resources.Identifier;

/** Namespaced, extensible categories for provenance agents. */
public final class ProvenanceAgentKind {
	public static final Identifier PLAYER = kind("player");
	public static final Identifier ENTITY = kind("entity");
	public static final Identifier AUTOMATION = kind("automation");
	public static final Identifier COMMAND = kind("command");
	public static final Identifier FEATURE = kind("feature");
	public static final Identifier WORLD = kind("world");
	public static final Identifier UNKNOWN = kind("unknown");

	private ProvenanceAgentKind() {
	}

	private static Identifier kind(String path) {
		return Identifier.fromNamespaceAndPath("madoku-craft", path);
	}
}
