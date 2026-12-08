package madoku.craft.mixin.core;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

/** Sleep forwarding is driven by the server clock for the 1.21.1 API. */
@Mixin(Player.class)
public abstract class PlayerSleepTickMixin {
}
