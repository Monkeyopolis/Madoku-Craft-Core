package madoku.craft.core.position;

/** Receives positions selected by Core's gradual position-coverage engine. */
@FunctionalInterface
public interface PositionTickListener {
	/**
	 * Handles one selected position.
	 *
	 * <p>The context is valid only during this callback and must not be retained.</p>
	 */
	void onPositionTick(PositionTickContext context);
}
