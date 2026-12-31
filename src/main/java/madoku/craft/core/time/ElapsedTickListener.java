package madoku.craft.core.time;

import net.minecraft.server.level.ServerLevel;

/** Receives one due elapsed-time callback on the logical server thread. */
@FunctionalInterface
public interface ElapsedTickListener {
	/**
	 * Handles a due task.
	 *
	 * @param level the level whose game time made the task due
	 * @param gameTime the current vanilla game-time tick
	 * @param elapsedTicks ticks since this task last ran, or {@code 0} on its first run
	 */
	void onElapsedTick(ServerLevel level, long gameTime, long elapsedTicks);
}
