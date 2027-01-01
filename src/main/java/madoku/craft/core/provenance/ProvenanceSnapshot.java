package madoku.craft.core.provenance;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

import net.minecraft.resources.Identifier;

/**
 * Compact immutable provenance state for a meaningful activity or derived
 * result. This is a snapshot, not an event-history record.
 */
public record ProvenanceSnapshot(
	ProvenanceAgent agent,
	Identifier action,
	ProvenanceSubject subject,
	long gameTime,
	Identifier dimension,
	List<ProvenanceSnapshot> sources
) {
	public static final int MAX_SOURCES = 4;

	public ProvenanceSnapshot {
		agent = Objects.requireNonNull(agent, "agent");
		action = ProvenanceActions.require(action);
		subject = Objects.requireNonNull(subject, "subject");
		sources = sources == null ? List.of() : List.copyOf(sources);
		if (sources.size() > MAX_SOURCES) {
			throw new IllegalArgumentException("Provenance source count must not exceed " + MAX_SOURCES + ".");
		}
		for (ProvenanceSnapshot source : sources) {
			if (!source.sources().isEmpty()) {
				throw new IllegalArgumentException("Provenance source depth must not exceed one.");
			}
		}
	}

	/** Returns this snapshot without sources for bounded propagation. */
	public ProvenanceSnapshot sourceSummary() {
		return new ProvenanceSnapshot(this.agent, this.action, this.subject, this.gameTime, this.dimension, List.of());
	}

	/** Compatibility alias for callers that use parent terminology. */
	public ProvenanceSnapshot parentSummary() {
		return sourceSummary();
	}

	/** Returns a copy with bounded source summaries. */
	public ProvenanceSnapshot withSources(Collection<ProvenanceSnapshot> sourceValues) {
		List<ProvenanceSnapshot> summaries = new ArrayList<>();
		if (sourceValues != null) {
			for (ProvenanceSnapshot source : sourceValues) {
				if (source != null) {
					summaries.add(source.sourceSummary());
				}
			}
		}
		return new ProvenanceSnapshot(this.agent, this.action, this.subject, this.gameTime, this.dimension, summaries);
	}

	/** Compatibility helper for one-source derivation. */
	public ProvenanceSnapshot withParent(ProvenanceSnapshot source) {
		return withSources(source == null ? List.of() : List.of(source));
	}
}
