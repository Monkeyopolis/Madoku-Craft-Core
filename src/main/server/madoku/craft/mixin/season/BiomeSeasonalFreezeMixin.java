package madoku.craft.mixin.season;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import madoku.craft.java.core.season.SeasonAPIManager;
import madoku.craft.java.core.season.SeasonEnvironmentTransitionAPIManager;

@Mixin(Biome.class)
public abstract class BiomeSeasonalFreezeMixin {
	@Inject(
		method = "shouldFreeze(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z",
		at = @At("HEAD"),
		cancellable = true
	)
	private void madoku$seasonalShouldFreeze(
		LevelReader levelReader,
		BlockPos pos,
		CallbackInfoReturnable<Boolean> cir
	) {
		if (!SeasonAPIManager.isEnabled()
			|| !SeasonEnvironmentTransitionAPIManager.isWaterTransitionEnabled()
			|| !(levelReader instanceof ServerLevel serverLevel)
			|| pos == null
			|| !madoku$isSeasonalWaterCandidate(levelReader, pos)) {
			return;
		}

		cir.setReturnValue(SeasonAPIManager.shouldSeasonFreezeAt(serverLevel, (Biome) (Object) this, pos));
	}

	@Inject(
		method = "shouldFreeze(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Z)Z",
		at = @At("HEAD"),
		cancellable = true
	)
	private void madoku$seasonalShouldFreezeWithVanillaSignature(
		LevelReader levelReader,
		BlockPos pos,
		boolean mustBeAtEdge,
		CallbackInfoReturnable<Boolean> cir
	) {
		if (!SeasonAPIManager.isEnabled()
			|| !SeasonEnvironmentTransitionAPIManager.isWaterTransitionEnabled()
			|| !(levelReader instanceof ServerLevel serverLevel)
			|| pos == null
			|| !madoku$isSeasonalWaterCandidate(levelReader, pos)) {
			return;
		}

		cir.setReturnValue(SeasonAPIManager.shouldSeasonFreezeAt(serverLevel, (Biome) (Object) this, pos));
	}

	@Inject(
		method = "shouldSnow(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z",
		at = @At("RETURN"),
		cancellable = true
	)
	private void madoku$seasonalShouldSnow(
		LevelReader levelReader,
		BlockPos pos,
		CallbackInfoReturnable<Boolean> cir
	) {
		if (!SeasonAPIManager.isEnabled() || !SeasonEnvironmentTransitionAPIManager.isWeatherTransitionEnabled()
			|| !(levelReader instanceof ServerLevel serverLevel) || pos == null) {
			return;
		}
		Biome biome = (Biome) (Object) this;
		Biome.Precipitation resolvedPrecipitation = SeasonAPIManager.resolveSeasonalPrecipitation(serverLevel, pos, biome);
		if (resolvedPrecipitation != Biome.Precipitation.SNOW) {
			cir.setReturnValue(false);
			return;
		}
		if (cir.getReturnValue()) {
			return;
		}

		boolean seasonalSnow = SeasonAPIManager.shouldSeasonSnowAt(serverLevel, biome, pos);
		BlockState stateAtPos = levelReader.getBlockState(pos);
		boolean air = stateAtPos != null && stateAtPos.isAir();
		boolean canSurvive = air && Blocks.SNOW.defaultBlockState().canSurvive(levelReader, pos);
		if (!seasonalSnow || !canSurvive) {
			cir.setReturnValue(false);
			return;
		}

		cir.setReturnValue(true);
	}

	private static boolean madoku$isSeasonalWaterCandidate(LevelReader levelReader, BlockPos pos) {
		BlockState state = levelReader.getBlockState(pos);
		return state != null
			&& state.getFluidState().is(FluidTags.WATER)
			&& state.getFluidState().isSource();
	}

}
