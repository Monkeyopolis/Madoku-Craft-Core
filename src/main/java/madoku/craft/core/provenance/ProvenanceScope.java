package madoku.craft.core.provenance;

import java.util.Objects;

/** Auto-closeable handle for one nested provenance action scope. */
public final class ProvenanceScope implements AutoCloseable {
	private final ProvenanceSnapshot snapshot;
	private boolean open = true;

	ProvenanceScope(ProvenanceSnapshot snapshot) {
		this.snapshot = Objects.requireNonNull(snapshot, "snapshot");
	}

	public ProvenanceSnapshot snapshot() {
		return this.snapshot;
	}

	public boolean isOpen() {
		return this.open;
	}

	@Override
	public void close() {
		if (!this.open) {
			return;
		}
		ProvenanceContext.close(this);
		this.open = false;
	}
}
