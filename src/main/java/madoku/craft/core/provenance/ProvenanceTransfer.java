package madoku.craft.core.provenance;

import java.util.Arrays;
import java.util.List;

/** Explicit helpers for bounded provenance propagation to derived outputs. */
public final class ProvenanceTransfer {
	private ProvenanceTransfer() {
	}

	/** Returns the active action, or the supplied fallback when no action is active. */
	public static ProvenanceSnapshot currentOr(ProvenanceSnapshot fallback) {
		ProvenanceSnapshot current = ProvenanceContext.current();
		return current == null ? fallback : current;
	}

	/** Returns the source unchanged when an output directly inherits its origin. */
	public static ProvenanceSnapshot inherit(ProvenanceSnapshot source) {
		return source;
	}

	/** Attaches one bounded source summary to the current activity. */
	public static ProvenanceSnapshot derive(ProvenanceSnapshot activity, ProvenanceSnapshot source) {
		if (activity == null) {
			return source;
		}
		return activity.withSources(source == null ? List.of() : List.of(source));
	}

	/** Attaches multiple bounded source summaries to the current activity. */
	public static ProvenanceSnapshot derive(ProvenanceSnapshot activity, ProvenanceSnapshot... sources) {
		if (activity == null) {
			return sources == null || sources.length == 0 ? null : sources[0];
		}
		return activity.withSources(sources == null ? List.of() : Arrays.asList(sources));
	}
}
