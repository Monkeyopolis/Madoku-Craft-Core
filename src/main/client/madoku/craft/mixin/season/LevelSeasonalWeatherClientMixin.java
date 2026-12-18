package madoku.craft.mixin.season;

import madoku.craft.java.core.season.SeasonClientAPIManager;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
public abstract class LevelSeasonalWeatherClientMixin {
	@Inject(method = "getRainLevel(F)F", at = @At("RETURN"), cancellable = true)
	private void madoku$seasonalRainLevel(float partialTick, CallbackInfoReturnable<Float> cir) {
		boolean clientLevel = (Object) this instanceof ClientLevel;
		float vanillaLevel = cir.getReturnValue();
		float resolvedLevel = clientLevel ? SeasonClientAPIManager.resolveRainLevel(vanillaLevel) : vanillaLevel;
		if (clientLevel) {
			cir.setReturnValue(resolvedLevel);
		}
	}

	@Inject(method = "getThunderLevel(F)F", at = @At("RETURN"), cancellable = true)
	private void madoku$seasonalThunderLevel(float partialTick, CallbackInfoReturnable<Float> cir) {
		boolean clientLevel = (Object) this instanceof ClientLevel;
		float vanillaLevel = cir.getReturnValue();
		float resolvedLevel = clientLevel ? SeasonClientAPIManager.resolveThunderLevel(vanillaLevel) : vanillaLevel;
		if (clientLevel) {
			cir.setReturnValue(resolvedLevel);
		}
	}
}
