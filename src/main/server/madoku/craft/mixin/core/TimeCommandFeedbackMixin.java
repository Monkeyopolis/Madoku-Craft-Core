package madoku.craft.mixin.core;

import java.util.function.Supplier;

import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.TimeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Makes legacy 1.21.11 time command feedback report absolute ticks like 26.3. */
@Mixin(TimeCommand.class)
public abstract class TimeCommandFeedbackMixin {
	@Redirect(
		method = {"setTime", "addTime"},
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/commands/CommandSourceStack;sendSuccess(Ljava/util/function/Supplier;Z)V"
		)
	)
	private static void madokuCraft$sendAbsoluteTimeFeedback(
		CommandSourceStack source,
		Supplier<Component> ignoredMessage,
		boolean broadcastToOps
	) {
		ServerLevel level = source.getLevel();
		long absoluteDayTime = level.getDayTime();
		source.sendSuccess(
			() -> Component.translatable("message.madoku-craft.time.set.absolute", absoluteDayTime),
			broadcastToOps
		);
	}
}
