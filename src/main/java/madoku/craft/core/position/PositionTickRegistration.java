package madoku.craft.core.position;

/** Cancellable registration for one position-tick listener. */
public final class PositionTickRegistration {
	private final PositionTickEngine engine;
	private final PositionTickListener listener;
	private boolean registered = true;

	PositionTickRegistration(PositionTickEngine engine, PositionTickListener listener) {
		this.engine = engine;
		this.listener = listener;
	}

	/** Removes this listener from future position dispatches. */
	public void unregister() {
		if (!this.registered) {
			return;
		}
		this.registered = false;
		this.engine.unregister(this);
	}

	/** Returns whether this listener is still registered. */
	public boolean isRegistered() {
		return this.registered;
	}

	PositionTickListener listener() {
		return this.listener;
	}
}
