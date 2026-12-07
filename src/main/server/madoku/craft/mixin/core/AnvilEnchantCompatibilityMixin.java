package madoku.craft.mixin.core;

import madoku.craft.java.core.enchant.BooksConfigAPIManager;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Prevents an anvil from consuming an invalid enchantment book without producing a valid result. */
@Mixin(AnvilMenu.class)
public abstract class AnvilEnchantCompatibilityMixin {
	@Inject(method = "createResult", at = @At("TAIL"))
	private void madokuCraft$rejectIncompatibleEnchantments(CallbackInfo callbackInfo) {
		AnvilMenu menu = (AnvilMenu) (Object) this;
		ItemStack target = menu.getSlot(0).getItem();
		ItemStack source = menu.getSlot(1).getItem();
		if (BooksConfigAPIManager.hasCompatibleEnchantments(target, source)) return;

		menu.getSlot(2).set(ItemStack.EMPTY);
	}
}
