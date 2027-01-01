package madoku.craft.core.provenance;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.Identifier;

/** Codecs for bounded provenance values stored by owner-scoped persistence. */
public final class ProvenanceCodecs {
	private static final Codec<UUID> UUID_CODEC = Codec.STRING.comapFlatMap(
		value -> {
			try {
				return DataResult.success(UUID.fromString(value));
			} catch (IllegalArgumentException exception) {
				return DataResult.error(() -> "Invalid provenance UUID: " + value);
			}
		},
		UUID::toString
	);

	private static final Codec<Identifier> IDENTIFIER_CODEC = Codec.STRING.comapFlatMap(
		value -> {
			Identifier identifier = Identifier.tryParse(value);
			return identifier == null
				? DataResult.error(() -> "Invalid provenance identifier: " + value)
				: DataResult.success(identifier);
		},
		Identifier::toString
	);

	public static final Codec<ProvenanceAgent> AGENT = RecordCodecBuilder.create(instance -> instance.group(
		IDENTIFIER_CODEC.fieldOf("kind").forGetter(ProvenanceAgent::kind),
		UUID_CODEC.optionalFieldOf("uuid").forGetter(agent -> Optional.ofNullable(agent.uuid())),
		IDENTIFIER_CODEC.optionalFieldOf("source").forGetter(agent -> Optional.ofNullable(agent.sourceId())),
		IDENTIFIER_CODEC.optionalFieldOf("entity_type").forGetter(agent -> Optional.ofNullable(agent.entityType()))
	).apply(instance, (kind, uuid, source, entityType) -> new ProvenanceAgent(
		kind,
		uuid.orElse(null),
		source.orElse(null),
		entityType.orElse(null)
	)));

	public static final Codec<ProvenanceSubject> SUBJECT = RecordCodecBuilder.create(instance -> instance.group(
		IDENTIFIER_CODEC.fieldOf("kind").forGetter(ProvenanceSubject::kind),
		Codec.STRING.comapFlatMap(
			value -> value.length() <= ProvenanceSubject.MAX_IDENTITY_LENGTH
				? DataResult.success(value)
				: DataResult.error(() -> "Provenance subject identity is too long."),
			value -> value
		).fieldOf("identity").forGetter(ProvenanceSubject::identity)
	).apply(instance, ProvenanceSubject::new));

	public static final Codec<ProvenanceSnapshot> SNAPSHOT = Codec.recursive(
		"provenance_snapshot",
		snapshotCodec -> RecordCodecBuilder.create(instance -> instance.group(
			AGENT.fieldOf("agent").forGetter(ProvenanceSnapshot::agent),
			IDENTIFIER_CODEC.fieldOf("action").forGetter(ProvenanceSnapshot::action),
			SUBJECT.fieldOf("subject").forGetter(ProvenanceSnapshot::subject),
			Codec.LONG.fieldOf("game_time").forGetter(ProvenanceSnapshot::gameTime),
			IDENTIFIER_CODEC.optionalFieldOf("dimension").forGetter(snapshot -> Optional.ofNullable(snapshot.dimension())),
			boundedSources(snapshotCodec).fieldOf("sources").forGetter(ProvenanceSnapshot::sources)
		).apply(instance, (agent, action, subject, gameTime, dimension, sources) -> new ProvenanceSnapshot(
			agent,
			ProvenanceActions.require(action),
			subject,
			gameTime,
			dimension.orElse(null),
			sources
		)))
	);

	private static Codec<List<ProvenanceSnapshot>> boundedSources(Codec<ProvenanceSnapshot> snapshotCodec) {
		return snapshotCodec.listOf().comapFlatMap(
			values -> values.size() <= ProvenanceSnapshot.MAX_SOURCES
				? DataResult.success(List.copyOf(values))
				: DataResult.error(() -> "Provenance source count exceeds the configured bound."),
			values -> values
		);
	}

	private ProvenanceCodecs() {
	}
}
