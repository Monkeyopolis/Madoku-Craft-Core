package madoku.craft.core.provenance;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/** Server-thread-scoped nested provenance context. */
public final class ProvenanceContext {
	private static final ThreadLocal<Deque<ProvenanceScope>> ACTIVE = new ThreadLocal<>();

	private ProvenanceContext() {
	}

	/** Opens a nested action scope. The caller must close the returned scope. */
	public static ProvenanceScope open(ProvenanceSnapshot snapshot) {
		ProvenanceScope scope = new ProvenanceScope(Objects.requireNonNull(snapshot, "snapshot"));
		Deque<ProvenanceScope> scopes = ACTIVE.get();
		if (scopes == null) {
			scopes = new ArrayDeque<>();
			ACTIVE.set(scopes);
		}
		scopes.addLast(scope);
		return scope;
	}

	/** Returns the innermost active scope, or {@code null} when no action is active. */
	public static ProvenanceSnapshot current() {
		Deque<ProvenanceScope> scopes = ACTIVE.get();
		return scopes == null || scopes.isEmpty() ? null : scopes.peekLast().snapshot();
	}

	static void close(ProvenanceScope scope) {
		Deque<ProvenanceScope> scopes = ACTIVE.get();
		if (scopes == null || scopes.isEmpty() || scopes.peekLast() != scope) {
			throw new IllegalStateException("Provenance scopes must close in reverse nesting order.");
		}
		scopes.removeLast();
		if (scopes.isEmpty()) {
			ACTIVE.remove();
		}
	}

	/** Clears the current thread's context after a failed or interrupted operation. */
	public static void clearCurrentThread() {
		ACTIVE.remove();
	}
}
