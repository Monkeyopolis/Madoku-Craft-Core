package madoku.craft.mixin.core;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import madoku.craft.java.core.loot.LootTableAPIManager;

@Mixin(ContainerEntity.class)
public interface ContainerEntityLootMixin {
	@Inject(
		method = "unpackChestVehicleLootTable(Lnet/minecraft/world/entity/player/Player;)V",
		at = @At("HEAD"),
		cancellable = true
	)
	private void madokuCraft$applyManagedVehicleLootTable(Player player, CallbackInfo ci) {
		ContainerEntity container = (ContainerEntity) (Object) this;
		ResourceKey<LootTable> lootTableKey = container.getLootTable();
		if (lootTableKey == null) {
			return;
		}
		if (!(container.level() instanceof ServerLevel level)) {
			return;
		}

		ServerPlayer serverPlayer = player instanceof ServerPlayer resolved ? resolved : null;
		long lootTableSeed = container.getLootTableSeed();
		container.setLootTable(null);
		container.setLootTableSeed(0L);

		boolean handled = false;
		try {
			handled = LootTableAPIManager.applyManagedLootTable(
				container,
				lootTableKey,
				lootTableSeed,
				level,
				serverPlayer
			);
		} finally {
			if (!handled) {
				container.setLootTable(lootTableKey);
				container.setLootTableSeed(lootTableSeed);
			}
		}
		if (!handled) {
			return;
		}

		ci.cancel();
	}
}


