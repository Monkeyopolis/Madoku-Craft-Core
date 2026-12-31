package madoku.craft.core.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import madoku.craft.core.position.PositionTickEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

@Mixin(ServerLevel.class)
public abstract class ServerLevelPositionTickMixin {
	private static final PositionTickEngine MADOKU_POSITION_TICK_ENGINE = PositionTickEngine.getInstance();

	@Inject(method = "tickChunk", at = @At("HEAD"))
	private void madoku$beginPositionTick(LevelChunk chunk, int randomTickSpeed, CallbackInfo callbackInfo) {
		MADOKU_POSITION_TICK_ENGINE.beginChunkTick((ServerLevel) (Object) this, chunk, randomTickSpeed);
	}

	@Inject(method = "tickChunk", at = @At("TAIL"))
	private void madoku$endPositionTick(LevelChunk chunk, int randomTickSpeed, CallbackInfo callbackInfo) {
		MADOKU_POSITION_TICK_ENGINE.endChunkTick();
	}

	@Redirect(
		method = "tickChunk",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;isRandomlyTicking()Z"
		)
	)
	private boolean madoku$redirectSectionEligibility(LevelChunkSection section) {
		return MADOKU_POSITION_TICK_ENGINE.shouldTickSection((ServerLevel) (Object) this, section);
	}

	@Redirect(
		method = "tickChunk",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;getBlockRandomPos(IIII)Lnet/minecraft/core/BlockPos;",
			ordinal = 1
		)
	)
	private BlockPos madoku$redirectRandomPosition(ServerLevel level, int minX, int minY, int minZ, int maxY) {
		return MADOKU_POSITION_TICK_ENGINE.nextPosition(level, minY);
	}
}
