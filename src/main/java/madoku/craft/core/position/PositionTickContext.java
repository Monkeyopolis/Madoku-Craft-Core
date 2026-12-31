package madoku.craft.core.position;

import java.util.Objects;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/** Read-only view of one position selected by the position-coverage engine. */
public final class PositionTickContext {
	private ServerLevel level;
	private BlockPos position;
	private BlockState blockState;
	private FluidState fluidState;
	private long gameTime;

	PositionTickContext() {
	}

	void update(
		ServerLevel level,
		BlockPos position,
		BlockState blockState,
		FluidState fluidState,
		long gameTime
	) {
		this.level = Objects.requireNonNull(level, "level");
		this.position = Objects.requireNonNull(position, "position");
		this.blockState = Objects.requireNonNull(blockState, "blockState");
		this.fluidState = Objects.requireNonNull(fluidState, "fluidState");
		this.gameTime = gameTime;
	}

	/** Returns the logical server level containing the position. */
	public ServerLevel level() {
		return this.level;
	}

	/**
	 * Returns the selected position.
	 *
	 * <p>The returned position is reused by Core after this callback. Listeners
	 * must not retain or mutate it.</p>
	 */
	public BlockPos position() {
		return this.position;
	}

	/** Returns the block state observed at the selected position. */
	public BlockState blockState() {
		return this.blockState;
	}

	/** Returns the fluid state observed at the selected position. */
	public FluidState fluidState() {
		return this.fluidState;
	}

	/** Returns the vanilla absolute game-time tick at dispatch. */
	public long gameTime() {
		return this.gameTime;
	}
}
