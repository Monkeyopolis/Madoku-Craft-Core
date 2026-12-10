package madoku.craft.mixin.core;

import madoku.craft.java.core.enchant.EnchantConfigAPIManager;
import madoku.craft.java.core.enchant.EnchantTableAPIManager;
import madoku.craft.mixin.inventory.AbstractContainerScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies the enchantment shift-click behavior to the inherited container-screen input method. */
@Mixin(AbstractContainerScreen.class)
public abstract class EnchantmentScreenMouseMixin {
	@Inject(method = "mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z", at = @At("HEAD"), cancellable = true)
	private void madokuCraft$handleShiftClick(
		MouseButtonEvent event,
		boolean doubleClick,
		CallbackInfoReturnable<Boolean> cir
	) {
		Object self = this;
		if (!(self instanceof EnchantmentScreen screen)
			|| !EnchantConfigAPIManager.isEnchantmentTableEnabled()
			|| event.button() != 0
			|| !event.hasShiftDown()) {
			return;
		}

		AbstractContainerScreenAccessor screenAccess = (AbstractContainerScreenAccessor) self;
		int left = screenAccess.madokuCraft$getLeftPos();
		int top = screenAccess.madokuCraft$getTopPos();
		for (int option = 0; option < 3; option++) {
			int optionTop = top + 14 + option * 19;
			if (event.x() < left + 60 || event.x() >= left + 168 || event.y() < optionTop || event.y() >= optionTop + 19) continue;

			Minecraft client = Minecraft.getInstance();
			if (client.player == null || client.gameMode == null) return;
			EnchantmentMenu menu = screen.getMenu();
			int encodedButton = EnchantTableAPIManager.encodeShiftButton(option);
			if (menu.clickMenuButton(client.player, encodedButton)) {
				client.gameMode.handleInventoryButtonClick(menu.containerId, encodedButton);
				cir.setReturnValue(true);
			}
			return;
		}
	}
}
