package madoku.craft.mixin.core;

import net.minecraft.client.gui.GuiPipeline;

import madoku.craft.java.core.enchant.EnchantConfigAPIManager;
import madoku.craft.mixin.inventory.AbstractContainerScreenAccessor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnchantmentScreen.class)
public abstract class EnchantmentScreenMixin {
	private static final Identifier MADOKU_BOOK_SLOT = Identifier.fromNamespaceAndPath("madoku-craft", "textures/shared-ui/book-slot.png");
	private static final Identifier MADOKU_BOTTLE_SLOT = Identifier.fromNamespaceAndPath("madoku-craft", "textures/shared-ui/bottle-slot.png");
	@Unique private int madokuCraft$slotIconTick;

	@Inject(method = "containerTick()V", at = @At("TAIL"))
	private void madokuCraft$tickSlotIcon(CallbackInfo ci) {
		if (EnchantConfigAPIManager.isEnchantmentTableEnabled()) madokuCraft$slotIconTick++;
	}

	@Inject(method = "extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At("TAIL"))
	private void madokuCraft$drawInputSlotIcon(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (!EnchantConfigAPIManager.isEnchantmentTableEnabled()) return;
		EnchantmentScreen screen = (EnchantmentScreen) (Object) this;
		if (!screen.getMenu().getSlot(0).getItem().isEmpty()) return;

		Identifier texture = (madokuCraft$slotIconTick / 40) % 2 == 0 ? MADOKU_BOOK_SLOT : MADOKU_BOTTLE_SLOT;
		AbstractContainerScreenAccessor screenAccess = (AbstractContainerScreenAccessor) (Object) this;
		graphics.blit(
			GuiPipeline.TEXTURED,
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
