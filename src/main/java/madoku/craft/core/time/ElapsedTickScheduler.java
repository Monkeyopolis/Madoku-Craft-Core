package madoku.craft.core.time;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Schedules bounded callbacks against vanilla level game time.
 *
 * <p>This scheduler does not maintain a clock or persist timing state. It reads
 * {@link ServerLevel#getGameTime()} when the server tick callback runs. Callers
 * must register, cancel, and handle tasks on the logical server thread.</p>
 */
public final class ElapsedTickScheduler {
	/** Maximum callbacks this scheduler may execute during one server tick. */
	public static final int MAX_CALLBACKS_PER_SERVER_TICK = 4_096;

	private static final Logger LOGGER = LoggerFactory.getLogger("madoku-craft-core/elapsed-tick-scheduler");
	private static final ElapsedTickScheduler INSTANCE = new ElapsedTickScheduler();

	private final Map<ResourceKey<Level>, PriorityQueue<ScheduledTask>> tasksByLevel = new HashMap<>();
	private long nextSequence;

	private ElapsedTickScheduler() {
	}

	/** Returns the Core-owned scheduler instance. */
	public static ElapsedTickScheduler getInstance() {
		return INSTANCE;
	}

	/**
	 * Schedules a one-shot callback after the requested number of game-time ticks.
	 *
	 * @param level the level whose vanilla game time is used
	 * @param delayTicks the delay; must be at least one tick
	 * @param listener the callback
	 * @return a handle that can cancel the task
	 */
	public ScheduledTask schedule(ServerLevel level, long delayTicks, ElapsedTickListener listener) {
		return scheduleRepeating(level, delayTicks, 0L, listener);
	}

	/**
	 * Schedules a recurring callback against vanilla game time.
	 *
	 * <p>A recurring task is scheduled from the time at which it runs, rather than
	 * replaying every missed interval. This keeps catch-up work bounded during lag,
	 * sleep forwarding, and server recovery.</p>
	 *
	 * @param level the level whose vanilla game time is used
	 * @param initialDelayTicks the delay before the first callback; must be at least one tick
	 * @param intervalTicks the interval after each callback; zero creates a one-shot task
	 * @param listener the callback
	 * @return a handle that can cancel the task
	 */
	public ScheduledTask scheduleRepeating(
		ServerLevel level,
		long initialDelayTicks,
		long intervalTicks,
		ElapsedTickListener listener
	) {
		ServerLevel checkedLevel = Objects.requireNonNull(level, "level");
		ElapsedTickListener checkedListener = Objects.requireNonNull(listener, "listener");
		if (initialDelayTicks < 1L) {
			throw new IllegalArgumentException("initialDelayTicks must be at least one tick.");
		}
		if (intervalTicks < 0L) {
			throw new IllegalArgumentException("intervalTicks must not be negative.");
		}

		long dueGameTime = safeAdd(checkedLevel.getGameTime(), initialDelayTicks);
		ScheduledTask task = new ScheduledTask(
			checkedLevel.dimension(),
			dueGameTime,
			intervalTicks,
			checkedListener,
			nextSequence++
		);
		this.tasksByLevel
			.computeIfAbsent(checkedLevel.dimension(), ignored -> new PriorityQueue<>(ScheduledTask.ORDER))
			.add(task);
		return task;
	}

	/**
	 * Processes tasks due in each currently loaded level.
	 *
	 * <p>This method is intended to be registered once with
	 * {@code ServerTickEvents.END_SERVER_TICK}.</p>
	 */
	public void tick(MinecraftServer server) {
		MinecraftServer checkedServer = Objects.requireNonNull(server, "server");
		int callbacks = 0;
		this.removeUnloadedLevels(checkedServer);

		for (ServerLevel level : checkedServer.getAllLevels()) {
			PriorityQueue<ScheduledTask> queue = this.tasksByLevel.get(level.dimension());
			if (queue == null || queue.isEmpty()) {
				continue;
			}

			long gameTime = level.getGameTime();
			while (!queue.isEmpty() && queue.peek().dueGameTime <= gameTime) {
				ScheduledTask task = queue.poll();
				if (task.cancelled) {
					continue;
				}

				long elapsedTicks = task.hasRun ? Math.max(0L, gameTime - task.lastRunGameTime) : 0L;
				try {
					task.listener.onElapsedTick(level, gameTime, elapsedTicks);
				} catch (RuntimeException exception) {
					task.cancelled = true;
					LOGGER.error("Elapsed tick task failed and was cancelled for {}.", level.dimension(), exception);
				}

				if (!task.cancelled && task.intervalTicks > 0L) {
					task.hasRun = true;
					task.lastRunGameTime = gameTime;
					task.dueGameTime = safeAdd(gameTime, task.intervalTicks);
					queue.add(task);
				} else {
					task.cancelled = true;
				}

				callbacks++;
				if (callbacks >= MAX_CALLBACKS_PER_SERVER_TICK) {
					return;
				}
			}

			if (queue.isEmpty()) {
				this.tasksByLevel.remove(level.dimension());
			}
		}
	}

	private void removeUnloadedLevels(MinecraftServer server) {
		var iterator = this.tasksByLevel.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<ResourceKey<Level>, PriorityQueue<ScheduledTask>> entry = iterator.next();
			if (server.getLevel(entry.getKey()) == null) {
				iterator.remove();
			}
		}
	}

	/** Clears all transient tasks, normally during server shutdown or test reset. */
	public void reset() {
		this.tasksByLevel.clear();
		this.nextSequence = 0L;
	}

	private static long safeAdd(long value, long amount) {
		if (amount > 0L && value > Long.MAX_VALUE - amount) {
			return Long.MAX_VALUE;
		}
		return value + amount;
	}

	/** Handle and state for one scheduled callback. */
	public static final class ScheduledTask {
		private static final Comparator<ScheduledTask> ORDER = Comparator
			.comparingLong((ScheduledTask task) -> task.dueGameTime)
			.thenComparingLong(task -> task.sequence);

		private final ResourceKey<Level> levelKey;
		private final long intervalTicks;
		private final ElapsedTickListener listener;
		private final long sequence;
		private long dueGameTime;
		private long lastRunGameTime;
		private boolean hasRun;
		private boolean cancelled;

		private ScheduledTask(
			ResourceKey<Level> levelKey,
			long dueGameTime,
			long intervalTicks,
			ElapsedTickListener listener,
			long sequence
		) {
			this.levelKey = levelKey;
			this.dueGameTime = dueGameTime;
			this.intervalTicks = intervalTicks;
			this.listener = listener;
			this.sequence = sequence;
		}

		/** Cancels this task. Cancellation is lazy and does not scan the queue. */
		public void cancel() {
			this.cancelled = true;
		}

		/** Returns whether this task has been cancelled. */
		public boolean isCancelled() {
			return this.cancelled;
		}

		/** Returns the level identity used by this task. */
		public ResourceKey<Level> levelKey() {
			return this.levelKey;
		}

		/** Returns the next absolute vanilla game-time deadline. */
		public long dueGameTime() {
			return this.dueGameTime;
		}
	}
}
