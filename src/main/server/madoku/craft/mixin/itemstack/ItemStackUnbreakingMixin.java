package madoku.craft.mixin.itemstack;

import madoku.craft.java.core.enchant.EnchantBooksAPIManager;
import madoku.craft.java.core.enchant.BooksConfigAPIManager;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reconciles configured Unbreaking whenever an item's enchantment component changes. */
@Mixin(ItemStack.class)
public abstract class ItemStackUnbreakingMixin {
	private static final ThreadLocal<Boolean> SANITIZING_ENCHANTMENTS = ThreadLocal.withInitial(() -> false);

	@Inject(
		method = "<init>(Lnet/minecraft/core/Holder;ILnet/minecraft/core/component/DataComponentPatch;)V",
		at = @At("RETURN")
	)
	private void madokuCraft$reconcileUnbreakingOnConstruction(
		Holder<Item> item,
		int count,
		DataComponentPatch components,
		CallbackInfo callbackInfo
	) {
		ItemStack stack = (ItemStack) (Object) this;
		ItemEnchantments existing = stack.get(DataComponents.ENCHANTMENTS);
		ItemEnchantments sanitized = sanitizeCrossbowEnchantments(stack, existing, "ItemStack.constructor");
		if (sanitized != existing) {
			SANITIZING_ENCHANTMENTS.set(true);
			try {
				stack.set(DataComponents.ENCHANTMENTS, sanitized);
			} finally {
				SANITIZING_ENCHANTMENTS.remove();
			}
		}
		EnchantBooksAPIManager.reconcileConfiguredUnbreaking(stack);
	}

	@Inject(
		method = "set(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;",
		at = @At("RETURN")
	)
	private <T> void madokuCraft$reconcileUnbreakingOnSet(
		DataComponentType<T> componentType,
		T value,
		CallbackInfoReturnable<T> callbackInfo
	) {
		if (componentType == DataComponents.ENCHANTMENTS) {
			ItemStack stack = (ItemStack) (Object) this;
			ItemEnchantments requested = value instanceof ItemEnchantments enchantments ? enchantments : null;
			ItemEnchantments sanitized = SANITIZING_ENCHANTMENTS.get()
				? requested
				: sanitizeCrossbowEnchantments(stack, requested, "ItemStack.set");
			if (sanitized != requested) {
				SANITIZING_ENCHANTMENTS.set(true);
				try {
					stack.set(DataComponents.ENCHANTMENTS, sanitized);
				} finally {
					SANITIZING_ENCHANTMENTS.remove();
				}
			}
			EnchantBooksAPIManager.reconcileConfiguredUnbreaking((ItemStack) (Object) this);
		}
	}

	private static ItemEnchantments sanitizeCrossbowEnchantments(
		ItemStack stack,
		ItemEnchantments enchantments,
		String source
	) {
		return BooksConfigAPIManager.sanitizeConfiguredEnchantments(stack, enchantments, source);
	}

	@Inject(
		method = "remove(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;",
		at = @At("RETURN")
	)
	private <T> void madokuCraft$reconcileUnbreakingOnRemove(
		DataComponentType<? extends T> componentType,
		CallbackInfoReturnable<T> callbackInfo
	) {
		if (componentType == DataComponents.ENCHANTMENTS) {
			EnchantBooksAPIManager.reconcileConfiguredUnbreaking((ItemStack) (Object) this);
		}
	}

}

