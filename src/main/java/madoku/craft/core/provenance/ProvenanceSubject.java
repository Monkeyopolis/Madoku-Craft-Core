package madoku.craft.core.provenance;

import java.util.Objects;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/** Stable, bounded identity for the object affected by an activity. */
public record ProvenanceSubject(Identifier kind, String identity) {
	public static final int MAX_IDENTITY_LENGTH = 256;

	public ProvenanceSubject {
		kind = Objects.requireNonNull(kind, "kind");
		identity = Objects.requireNonNull(identity, "identity");
		if (identity.isBlank() || identity.length() > MAX_IDENTITY_LENGTH) {
			throw new IllegalArgumentException("Provenance subject identity must be bounded and non-blank.");
		}
		for (int index = 0; index < identity.length(); index++) {
			if (Character.isISOControl(identity.charAt(index))) {
				throw new IllegalArgumentException("Provenance subject identity must not contain control characters.");
			}
		}
	}

	/** Creates a stable block reference without retaining a live world object. */
	public static ProvenanceSubject block(Identifier dimension, BlockPos position) {
		return new ProvenanceSubject(
			ProvenanceSubjectKind.BLOCK,
			Objects.requireNonNull(dimension, "dimension") + ":" + Objects.requireNonNull(position, "position").asLong()
		);
	}

	/** Creates a stable entity reference without retaining the entity instance. */
	public static ProvenanceSubject entity(Identifier dimension, UUID uuid) {
		return new ProvenanceSubject(
			ProvenanceSubjectKind.ENTITY,
			Objects.requireNonNull(dimension, "dimension") + ":" + Objects.requireNonNull(uuid, "uuid")
		);
	}
}
