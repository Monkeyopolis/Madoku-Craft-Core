package madoku.craft.mixin.core;

import madoku.craft.java.core.sync.MadokuSyncClient;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class ClientLevelTimeMixin {
	@Inject(method = "tickTime", at = @At("HEAD"), cancellable = true)
	private void madokuCraft$preventVanillaTimeDrift(CallbackInfo callbackInfo) {
		if (MadokuSyncClient.isWorldTimeSynchronized()) {
			callbackInfo.cancel();
		}
	}
}
