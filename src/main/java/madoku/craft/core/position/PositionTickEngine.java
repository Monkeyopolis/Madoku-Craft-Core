package madoku.craft.core.position;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Owns gradual position coverage while leaving vanilla random-tick callbacks
 * intact after position selection.
 */
public final class PositionTickEngine {
	public static final int SECTION_POSITION_COUNT = 4_096;
	public static final int SECTION_POSITION_MASK = SECTION_POSITION_COUNT - 1;
	public static final long COVERAGE_INTERVAL_TICKS = 2L;

	private static final Logger LOGGER = LoggerFactory.getLogger("madoku-craft-core/position-tick");
	private static final PositionTickEngine INSTANCE = new PositionTickEngine();

	private final Map<ServerLevel, Map<LevelChunk, ChunkState>> statesByLevel = new IdentityHashMap<>();
	private final List<PositionTickRegistration> registrations = new ArrayList<>();
	private final BlockPos.MutableBlockPos currentPosition = new BlockPos.MutableBlockPos();
	private final PositionTickContext context = new PositionTickContext();
	private ChunkInvocation currentInvocation;
	private int activeListenerCount;
	private boolean initialized;

	private PositionTickEngine() {
	}

	/** Returns the Core-owned position engine instance. */
	public static PositionTickEngine getInstance() {
		return INSTANCE;
	}

	/** Registers chunk-unload cleanup once during Core initialization. */
	public void initialize() {
		if (this.initialized) {
			return;
		}
		this.initialized = true;
		ServerChunkEvents.CHUNK_UNLOAD.register(this::onChunkUnload);
	}

	/** Registers an all-position listener. */
	public PositionTickRegistration register(PositionTickListener listener) {
		PositionTickRegistration registration = new PositionTickRegistration(this, Objects.requireNonNull(listener, "listener"));
		this.registrations.add(registration);
		this.activeListenerCount++;
		return registration;
	}

	/** Returns whether at least one position listener requires coverage. */
	public boolean hasListeners() {
		return this.activeListenerCount > 0;
	}

	/** Starts the narrow invocation context used by the ServerLevel mixin. */
	public void beginChunkTick(ServerLevel level, LevelChunk chunk, int randomTickSpeed) {
		this.currentInvocation = new ChunkInvocation(
			Objects.requireNonNull(level, "level"),
			Objects.requireNonNull(chunk, "chunk"),
			randomTickSpeed,
			(level.getGameTime() % COVERAGE_INTERVAL_TICKS) == 0L
		);
	}

	/** Clears the current invocation context after vanilla chunk ticking completes. */
	public void endChunkTick() {
		this.currentInvocation = null;
	}

	/**
	 * Replaces vanilla's random section eligibility check.
	 *
	 * <p>On the coverage phase, a listener activates every section. Without a
	 * listener, vanilla's own section random-ticking flag remains authoritative.</p>
	 */
	public boolean shouldTickSection(ServerLevel level, LevelChunkSection section) {
		ChunkInvocation invocation = this.currentInvocation;
		if (invocation == null || invocation.level != level || !invocation.coveragePhase || invocation.randomTickSpeed <= 0) {
			return false;
		}
		return section.isRandomlyTicking() || this.hasListeners();
	}

	/**
	 * Returns the next cursor position for the active vanilla random-tick section
	 * and dispatches the position to registered listeners.
	 */
	public BlockPos nextPosition(ServerLevel level, int sectionMinY) {
		ChunkInvocation invocation = this.currentInvocation;
		if (invocation == null || invocation.level != level) {
			throw new IllegalStateException("Position selection occurred outside a chunk-tick invocation.");
		}

		LevelChunk chunk = invocation.chunk;
		int sectionIndex = (sectionMinY - chunk.getMinY()) >> 4;
		LevelChunkSection[] sections = chunk.getSections();
		if (sectionIndex < 0 || sectionIndex >= sections.length) {
			throw new IllegalStateException("Vanilla selected an invalid chunk section index: " + sectionIndex);
		}

		SectionCursor cursor = this.chunkState(invocation.level, chunk, sections.length).cursor(sectionIndex, invocation.level, chunk);
		int positionIndex = cursor.nextIndex();
		int localX = positionIndex & 15;
		int localZ = (positionIndex >> 4) & 15;
		int localY = (positionIndex >> 8) & 15;
		this.currentPosition.set(
			chunk.getPos().getMinBlockX() + localX,
			sectionMinY + localY,
			chunk.getPos().getMinBlockZ() + localZ
		);

		if (this.hasListeners()) {
			LevelChunkSection section = sections[sectionIndex];
			this.context.update(
				level,
				this.currentPosition,
				section.getBlockState(localX, localY, localZ),
				section.getFluidState(localX, localY, localZ),
				level.getGameTime()
			);
			this.dispatch();
		}

		return this.currentPosition;
	}

	/**
	 * Clears transient cursor and invocation state.
	 *
	 * <p>Listener registrations are process-scoped and intentionally survive a
	 * server restart within the same JVM. Callers own registration handles and
	 * must unregister them when their module is unloaded.</p>
	 */
	public void reset() {
		this.currentInvocation = null;
		this.statesByLevel.clear();
	}

	private void dispatch() {
		for (int index = 0; index < this.registrations.size(); index++) {
			PositionTickRegistration registration = this.registrations.get(index);
			if (!registration.isRegistered()) {
				continue;
			}
			try {
				registration.listener().onPositionTick(this.context);
			} catch (RuntimeException exception) {
				LOGGER.error("Position tick listener failed and was unregistered.", exception);
				registration.unregister();
			}
		}
	}

	void unregister(PositionTickRegistration registration) {
		this.activeListenerCount = Math.max(0, this.activeListenerCount - 1);
		if (this.activeListenerCount == 0) {
			this.registrations.clear();
		}
	}

	private ChunkState chunkState(ServerLevel level, LevelChunk chunk, int sectionCount) {
		Map<LevelChunk, ChunkState> states = this.statesByLevel.computeIfAbsent(level, ignored -> new IdentityHashMap<>());
		return states.computeIfAbsent(chunk, ignored -> new ChunkState(sectionCount));
	}

	private void onChunkUnload(ServerLevel level, LevelChunk chunk) {
		Map<LevelChunk, ChunkState> states = this.statesByLevel.get(level);
		if (states == null) {
			return;
		}
		states.remove(chunk);
		if (states.isEmpty()) {
			this.statesByLevel.remove(level);
		}
	}

	private static long seedFor(ServerLevel level, LevelChunk chunk, int sectionIndex) {
		long seed = 0x9E3779B97F4A7C15L;
		seed ^= (long) chunk.getPos().x() * 0x632BE59BD9B4E019L;
		seed ^= (long) chunk.getPos().z() * 0xC6BC279692B5CC83L;
		seed ^= (long) sectionIndex * 0x94D049BB133111EBL;
		seed ^= level.dimension().hashCode() * 0xD6E8FEB86659FD93L;
		return mix(seed);
	}

	private static long mix(long value) {
		value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
		value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
		return value ^ (value >>> 31);
	}

	private static final class ChunkInvocation {
		private final ServerLevel level;
		private final LevelChunk chunk;
		private final int randomTickSpeed;
		private final boolean coveragePhase;

		private ChunkInvocation(ServerLevel level, LevelChunk chunk, int randomTickSpeed, boolean coveragePhase) {
			this.level = level;
			this.chunk = chunk;
			this.randomTickSpeed = randomTickSpeed;
			this.coveragePhase = coveragePhase;
		}
	}

	private static final class ChunkState {
		private final SectionCursor[] cursors;

		private ChunkState(int sectionCount) {
			this.cursors = new SectionCursor[sectionCount];
		}

		private SectionCursor cursor(int index, ServerLevel level, LevelChunk chunk) {
			SectionCursor cursor = this.cursors[index];
			if (cursor == null) {
				cursor = new SectionCursor(seedFor(level, chunk, index));
				this.cursors[index] = cursor;
			}
			return cursor;
		}
	}

	private static final class SectionCursor {
		private final int start;
		private final int stride;
		private int cursor;

		private SectionCursor(long seed) {
			this.start = (int) seed & SECTION_POSITION_MASK;
			this.stride = (((int) (seed >>> 32)) & SECTION_POSITION_MASK) | 1;
		}

		private int nextIndex() {
			int index = (this.start + this.cursor * this.stride) & SECTION_POSITION_MASK;
			this.cursor = (this.cursor + 1) & SECTION_POSITION_MASK;
			return index;
		}
	}
}
