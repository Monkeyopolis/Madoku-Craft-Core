package madoku.craft.mixin.core;

import com.mojang.blaze3d.platform.InputConstants;
import madoku.craft.java.core.enchant.EnchantConfigAPIManager;
import madoku.craft.java.core.enchant.EnchantTableAPIManager;
import madoku.craft.mixin.inventory.AbstractContainerScreenAccessor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.Minecraft;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnchantmentScreen.class)
public abstract class EnchantmentScreenMixin {
	private static final ResourceLocation MADOKU_BOOK_SLOT = ResourceLocation.fromNamespaceAndPath("madoku-craft", "textures/shared-ui/book-slot.png");
	private static final ResourceLocation MADOKU_BOTTLE_SLOT = ResourceLocation.fromNamespaceAndPath("madoku-craft", "textures/shared-ui/bottle-slot.png");
	@Unique private int madokuCraft$slotIconTick;

	@Inject(method = "containerTick()V", at = @At("TAIL"))
	private void madokuCraft$tickSlotIcon(CallbackInfo ci) {
		if (EnchantConfigAPIManager.isEnchantmentTableEnabled()) madokuCraft$slotIconTick++;
	}

	@Inject(method = "mouseClicked(DDI)Z", at = @At("HEAD"), cancellable = true)
	private void madokuCraft$handleShiftClick(
		double mouseX, double mouseY, int button,
		boolean doubleClick,
		CallbackInfoReturnable<Boolean> cir
	) {
		if (!EnchantConfigAPIManager.isEnchantmentTableEnabled() || button != InputConstants.MOUSE_BUTTON_LEFT || !Screen.hasShiftDown()) return;

		EnchantmentScreen screen = (EnchantmentScreen) (Object) this;
		AbstractContainerScreenAccessor screenAccess = (AbstractContainerScreenAccessor) (Object) this;
		int left = screenAccess.madokuCraft$getLeftPos();
		int top = screenAccess.madokuCraft$getTopPos();
		for (int option = 0; option < 3; option++) {
			int optionTop = top + 14 + option * 19;
			if (mouseX < left + 60 || mouseX >= left + 168 || mouseY < optionTop || mouseY >= optionTop + 19) continue;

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

	@Inject(method = "renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V", at = @At("TAIL"))
	private void madokuCraft$drawInputSlotIcon(GuiGraphics graphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
		if (!EnchantConfigAPIManager.isEnchantmentTableEnabled()) return;
		EnchantmentScreen screen = (EnchantmentScreen) (Object) this;
		if (!screen.getMenu().getSlot(0).getItem().isEmpty()) return;

		ResourceLocation texture = (madokuCraft$slotIconTick / 40) % 2 == 0 ? MADOKU_BOOK_SLOT : MADOKU_BOTTLE_SLOT;
		AbstractContainerScreenAccessor screenAccess = (AbstractContainerScreenAccessor) (Object) this;
		graphics.blit(
			
			texture,
			screenAccess.madokuCraft$getLeftPos() + 15,
			screenAccess.madokuCraft$getTopPos() + 47,
			0.0F,
			0.0F,
			16,
			16,
			16,
			16
		);
	}
}
