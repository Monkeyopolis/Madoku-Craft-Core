package madoku.craft.core.provenance;

import java.util.Objects;
import java.util.UUID;

import net.minecraft.resources.Identifier;

/** Immutable stable identity for the actor responsible for an activity. */
public record ProvenanceAgent(
	Identifier kind,
	UUID uuid,
	Identifier sourceId,
	Identifier entityType
) {
	public static final ProvenanceAgent UNKNOWN = new ProvenanceAgent(
		ProvenanceAgentKind.UNKNOWN,
		null,
		null,
		null
	);

	public ProvenanceAgent {
		kind = Objects.requireNonNull(kind, "kind");
	}

	public static ProvenanceAgent player(UUID uuid) {
		return new ProvenanceAgent(ProvenanceAgentKind.PLAYER, Objects.requireNonNull(uuid, "uuid"), null, null);
	}

	public static ProvenanceAgent entity(UUID uuid, Identifier entityType) {
		return new ProvenanceAgent(ProvenanceAgentKind.ENTITY, Objects.requireNonNull(uuid, "uuid"), null, entityType);
	}

	public static ProvenanceAgent automation(Identifier sourceId) {
		return new ProvenanceAgent(ProvenanceAgentKind.AUTOMATION, null, Objects.requireNonNull(sourceId, "sourceId"), null);
	}

	public static ProvenanceAgent command(Identifier sourceId) {
		return new ProvenanceAgent(ProvenanceAgentKind.COMMAND, null, Objects.requireNonNull(sourceId, "sourceId"), null);
	}

	public static ProvenanceAgent feature(Identifier sourceId) {
		return new ProvenanceAgent(ProvenanceAgentKind.FEATURE, null, Objects.requireNonNull(sourceId, "sourceId"), null);
	}

	public static ProvenanceAgent world(Identifier sourceId) {
		return new ProvenanceAgent(ProvenanceAgentKind.WORLD, null, sourceId, null);
	}
}
