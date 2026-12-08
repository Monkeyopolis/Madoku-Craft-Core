package madoku.craft.mixin.core;

import com.mojang.datafixers.util.Either;
import madoku.craft.java.core.time.TimeAPIManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerSleepTimeMixin {
	@Inject(method = "startSleepInBed", at = @At("HEAD"), cancellable = true)
	private void madoku$applyConfiguredSleepTime(
		BlockPos sleepingPos,
		CallbackInfoReturnable<Either<Player.BedSleepingProblem, Unit>> cir
	) {
		ServerPlayer player = (ServerPlayer) (Object) this;
		if (!TimeAPIManager.shouldAllowBedSleepByTime(player.level(), player)
			&& !TimeAPIManager.isThunderstormBypassEnabled()) {
			cir.setReturnValue(Either.left(Player.BedSleepingProblem.NOT_POSSIBLE_NOW));
		}
	}

	@Inject(method = "startSleepInBed", at = @At("RETURN"))
	private void madoku$recordSleepStart(
		BlockPos sleepingPos,
		CallbackInfoReturnable<Either<Player.BedSleepingProblem, Unit>> cir
	) {
		if (cir.getReturnValue() != null && cir.getReturnValue().right().isPresent()) {
			TimeAPIManager.onSleepStarted((ServerPlayer) (Object) this);
		}
	}
}
