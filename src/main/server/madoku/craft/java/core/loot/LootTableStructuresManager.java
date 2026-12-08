package madoku.craft.java.core.loot;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import madoku.craft.java.core.json.JSONFormatAPIManager;
import madoku.craft.java.core.json.JSONAPIManager;
import madoku.craft.java.core.rarity.RarityAPIManager;
import madoku.craft.java.core.rarity.RarityAPIManager.Tier;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.functions.ExplorationMapFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.functions.SetNameFunction;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class LootTableStructuresManager {
	private static final Logger LOGGER = LoggerFactory.getLogger(LootTableStructuresManager.class);

	private static final String LOOT_CONFIG_ROOT_FOLDER_NAME = LootTableAPIManager.CONFIG_ROOT_FOLDER_NAME;
	private static final String LOOT_CONFIG_SETTINGS_FILE_NAME = "madoku-loot-tables";
	private static final String LOOT_CONFIG_TABLES_FOLDER_NAME = "madoku-structures";
	private static final String LOOT_CONFIG_CHEST_TABLES_FOLDER_NAME = "chests";
	private static final String LOOT_CONFIG_BARREL_TABLES_FOLDER_NAME = "barrels";
	private static final String STRUCTURE_CHEST_NAMESPACE = "minecraft";
	private static final String STRUCTURE_CHEST_PREFIX = "minecraft:structure_chests/";
	private static final String STRUCTURE_BARREL_PREFIX = "minecraft:structure_barrels/";
	private static final String GROUP_TAG_MADOKU_PETS = "madoku-pets";
	private static final String GROUP_TAG_MADOKU_LUCK = "madoku-luck";
	private static final String GROUP_TAG_MADOKU_RARITY = "madoku-rarity";

	private static volatile Settings settings = Settings.defaults();
	private static volatile Map<String, ManagedLootTable> tablesById = Map.of();
	private static volatile long nextReloadAtMillis;

	private LootTableStructuresManager() {
	}

	public static void initialize() {
		reloadNow(null);
	}

	public static void reset() {
		settings = Settings.defaults();
		tablesById = Map.of();
		nextReloadAtMillis = 0L;
	}

	public static boolean applyManagedLootTable(
		Container container,
		ResourceKey<LootTable> lootTableKey,
		long lootTableSeed,
		ServerLevel level,
		ServerPlayer player
	) {
		if (container == null || lootTableKey == null || level == null) {
			return false;
		}

		reloadIfNeeded(level.getServer());
		Settings activeSettings = settings;
		if (!activeSettings.enabled || !activeSettings.overrideStructureLootTables) {
			return false;
		}

		String tableId = normalizeTableId(lootTableKey.location().toString());
		ManagedLootTable managed = resolveManagedTableByLootId(tableId);
		if (managed == null) {
			return false;
		}
		RandomSource random = createRandom(level, lootTableSeed);
		BlockPos containerPos = container instanceof RandomizableContainer randomizable
			? randomizable.getBlockPos()
			: null;
		LootParams.Builder paramsBuilder = new LootParams.Builder(level)
			.withParameter(
				LootContextParams.ORIGIN,
				containerPos == null ? Vec3.ZERO : Vec3.atCenterOf(containerPos)
			);
		if (player != null) {
			paramsBuilder
				.withLuck(player.getLuck())
				.withParameter(LootContextParams.THIS_ENTITY, player);
		}
		LootParams lootParams = paramsBuilder.create(LootContextParamSets.CHEST);
		LootContext lootContext = new LootContext.Builder(lootParams)
			.withOptionalRandomSource(random)
			.create(Optional.empty());

		List<ItemStack> generated = rollManagedLootTable(
			managed,
			lootContext.getRandom(),
			player,
			activeSettings,
			lootContext
		);
		fillContainer(container, generated, lootContext.getRandom());
		return true;
	}

	public static List<ItemStack> generateManagedLootForContext(LootContext lootContext) {
		if (lootContext == null) {
			return null;
		}

		ServerLevel contextLevel = lootContext.getLevel();
		reloadIfNeeded(contextLevel == null ? null : contextLevel.getServer());
		Settings activeSettings = settings;
		if (!activeSettings.enabled || !activeSettings.overrideStructureLootTables) {
			return null;
		}

		String tableId = resolveQueriedLootTableId(lootContext);
		if (tableId.isBlank()) {
			return null;
		}

		ManagedLootTable managed = resolveManagedTableByLootId(tableId);
		if (managed == null) {
			return null;
		}

		RandomSource random = lootContext.getRandom();
		if (random == null) {
			ServerLevel level = lootContext.getLevel();
			random = level == null ? RandomSource.create() : level.getRandom();
		}
		ServerPlayer player = resolveLootContextPlayer(lootContext);
		return rollManagedLootTable(managed, random, player, activeSettings, lootContext);
	}

	private static void fillContainer(Container container, List<ItemStack> generated, RandomSource random) {
		if (container == null) {
			return;
		}
		if (generated == null || generated.isEmpty()) {
			container.setChanged();
			return;
		}
		List<ItemStack> consolidated = consolidateStacks(generated);
		if (consolidated.isEmpty()) {
			container.setChanged();
			return;
		}

		int containerSize = container.getContainerSize();
		if (containerSize <= 0) {
			container.setChanged();
			return;
		}
		List<Integer> targetSlots = new ArrayList<>(containerSize);
		for (int slot = 0; slot < containerSize; slot++) {
			targetSlots.add(slot);
		}

		if (random != null) {
			for (int index = targetSlots.size() - 1; index > 0; index--) {
				int swap = random.nextInt(index + 1);
				Collections.swap(targetSlots, index, swap);
			}
		}

		int maxPlacements = Math.min(targetSlots.size(), consolidated.size());
		for (int index = 0; index < maxPlacements; index++) {
			ItemStack stack = consolidated.get(index);
			if (stack == null || stack.isEmpty()) {
				continue;
			}
			container.setItem(targetSlots.get(index), stack.copy());
		}
		container.setChanged();
	}

	private static List<ItemStack> consolidateStacks(List<ItemStack> generated) {
		List<ItemStack> consolidated = new ArrayList<>();
		for (ItemStack source : generated) {
			if (source == null || source.isEmpty()) {
				continue;
			}

			int remaining = source.getCount();
			int maxStackSize = Math.max(1, source.getMaxStackSize());
			for (ItemStack target : consolidated) {
				if (!ItemStack.isSameItemSameComponents(source, target) || target.getCount() >= maxStackSize) {
					continue;
				}

				int amount = Math.min(remaining, maxStackSize - target.getCount());
				target.grow(amount);
				remaining -= amount;
				if (remaining <= 0) {
					break;
				}
			}

			while (remaining > 0) {
				int amount = Math.min(maxStackSize, remaining);
				consolidated.add(source.copyWithCount(amount));
				remaining -= amount;
			}
		}
		return consolidated;
	}

	private static RandomSource createRandom(ServerLevel level, long lootTableSeed) {
		if (lootTableSeed != 0L) {
			return RandomSource.create(lootTableSeed);
		}
		return level == null ? RandomSource.create() : level.getRandom();
	}

	private static List<ItemStack> rollManagedLootTable(
		ManagedLootTable managed,
		RandomSource random,
		ServerPlayer player,
		Settings activeSettings,
		LootContext lootContext
	) {
		boolean luckActive = isLuckActiveForLoot(player, activeSettings);
		double luckStat = resolveLuckStat(player, activeSettings);
		return rollTable(managed, random, luckStat, luckActive, lootContext);
	}

	private static List<ItemStack> rollTable(
		ManagedLootTable table,
		RandomSource random,
		double luckStat,
		boolean luckActive,
		LootContext lootContext
	) {
		if (table == null || random == null || table.groups().isEmpty()) {
			return List.of();
		}

		int minRolls = Math.max(0, table.minRolls());
		int maxRolls = Math.max(minRolls, table.maxRolls());
		int rolls = minRolls;
		if (maxRolls > minRolls) {
			rolls = minRolls + random.nextInt((maxRolls - minRolls) + 1);
		}
		rolls = applyRollLuckMultiplier(rolls, luckStat, luckActive, random);

		List<ItemStack> generated = new ArrayList<>(rolls);
		String originBiome = resolveLootContextBiome(lootContext);
		Map<ManagedLootGroup, List<ManagedLootEntry>> eligibleEntriesByGroup = new HashMap<>();
		for (ManagedLootGroup group : table.groups()) {
			if (group != null) {
				eligibleEntriesByGroup.put(group, filterEligibleEntries(group.entries(), originBiome));
			}
		}
		Map<ExplorationMapSpec, ResolvedExplorationMap> mapResolutionCache = table.hasContextualEntries()
			? new HashMap<>()
			: Map.of();
		for (int roll = 0; roll < rolls; roll++) {
			ManagedLootGroup group = pickGroup(table.groups(), random, luckStat, luckActive);
			if (group == null) {
				continue;
			}

			ManagedLootEntry entry = pickEntry(eligibleEntriesByGroup.get(group), random);
			if (entry == null || entry.item() == null) {
				continue;
			}

			int count = randomCount(entry.minCount(), entry.maxCount(), random);
			appendSingleStackForRoll(generated, entry, count, random, lootContext, mapResolutionCache);
		}
		return List.copyOf(generated);
	}

	private static ManagedLootGroup pickGroup(
		List<ManagedLootGroup> groups,
		RandomSource random,
		double luckStat,
		boolean luckActive
	) {
		if (groups == null || groups.isEmpty()) {
			return null;
		}

		double totalWeight = 0.0d;
		List<Double> effectiveWeights = new ArrayList<>(groups.size());
		for (ManagedLootGroup group : groups) {
			if (group == null
				|| group.weight() <= 0
				|| group.entries().isEmpty()
				|| !isGroupEnabledByTags(group.tags())) {
				effectiveWeights.add(0.0d);
				continue;
			}
			double rarityMultiplier = resolveGroupWeightMultiplier(group.rarity(), luckStat, luckActive);
			double weight = Math.max(0.0d, group.weight() * rarityMultiplier);
			effectiveWeights.add(weight);
			totalWeight += weight;
		}
		if (totalWeight <= 0.0d) {
			return null;
		}

		double pick = random.nextDouble() * totalWeight;
		double cursor = 0.0d;
		for (int index = 0; index < groups.size(); index++) {
			double weight = effectiveWeights.get(index);
			if (weight <= 0.0d) {
				continue;
			}
			cursor += weight;
			if (pick <= cursor) {
				return groups.get(index);
			}
		}
		return groups.getLast();
	}

	private static ManagedLootEntry pickEntry(List<ManagedLootEntry> entries, RandomSource random) {
		if (entries == null || entries.isEmpty()) {
			return null;
		}

		int totalWeight = 0;
		for (ManagedLootEntry entry : entries) {
			if (entry != null && entry.weight() > 0) {
				totalWeight += entry.weight();
			}
		}
		if (totalWeight <= 0) {
			return null;
		}

		int pick = random.nextInt(totalWeight);
		int cursor = 0;
		for (ManagedLootEntry entry : entries) {
			if (entry == null || entry.weight() <= 0) {
				continue;
			}
			cursor += entry.weight();
			if (pick < cursor) {
				return entry;
			}
		}
		return null;
	}

	private static List<ManagedLootEntry> filterEligibleEntries(List<ManagedLootEntry> entries, String originBiome) {
		if (entries == null || entries.isEmpty()) {
			return List.of();
		}

		List<ManagedLootEntry> eligible = new ArrayList<>(entries.size());
		for (ManagedLootEntry entry : entries) {
			if (isEntryEligible(entry, originBiome)) {
				eligible.add(entry);
			}
		}
		return eligible.isEmpty() ? List.of() : List.copyOf(eligible);
	}

	private static boolean isEntryEligible(ManagedLootEntry entry, String originBiome) {
		if (entry == null || entry.explorationMap() == null) {
			return entry != null;
		}
		String excludedBiome = entry.explorationMap().excludedBiome();
		if (excludedBiome == null || excludedBiome.isBlank() || originBiome == null || originBiome.isBlank()) {
			return true;
		}
		return !excludedBiome.equals(originBiome);
	}

	private static String resolveLootContextBiome(LootContext lootContext) {
		if (lootContext == null || lootContext.getLevel() == null) {
			return "";
		}

		BlockPos position = resolveLootContextOrigin(lootContext);
		if (position == null) {
			return "";
		}

		return lootContext.getLevel().getBiome(position)
			.unwrapKey()
			.map(key -> normalizeBiomeIdentifier(key.location().toString()))
			.orElse("");
	}

	private static BlockPos resolveLootContextOrigin(LootContext lootContext) {
		Entity originEntity = resolveLootContextParameter(lootContext, "ORIGIN", Entity.class);
		if (originEntity != null) {
			return originEntity.blockPosition();
		}

		Object origin = resolveLootContextParameter(lootContext, "ORIGIN", Object.class);
		return origin instanceof net.minecraft.world.phys.Vec3 position
			? BlockPos.containing(position)
			: null;
	}

	private static String normalizeBiomeIdentifier(String biomeId) {
		if (biomeId == null || biomeId.isBlank()) {
			return "";
		}
		String normalized = biomeId.trim().toLowerCase(Locale.ROOT);
		if (!normalized.contains(":")) {
			normalized = "minecraft:" + normalized;
		}
		return normalized;
	}

	private static int randomCount(int minCount, int maxCount, RandomSource random) {
		int min = Math.max(0, minCount);
		int max = Math.max(min, maxCount);
		if (max == min) {
			return min;
		}
		return min + random.nextInt((max - min) + 1);
	}

	private static void appendSingleStackForRoll(
		List<ItemStack> into,
		ManagedLootEntry entry,
		int count,
		RandomSource random,
		LootContext lootContext,
		Map<ExplorationMapSpec, ResolvedExplorationMap> mapResolutionCache
	) {
		if (into == null || entry == null || entry.item() == null || count <= 0) {
			return;
		}

		if (entry.explorationMap() != null) {
			ItemStack map = createExplorationMap(
				entry.item(),
				entry.explorationMap(),
				lootContext,
				mapResolutionCache
			);
			if (map.isEmpty()) {
				return;
			}
			map.setCount(Math.min(Math.max(1, map.getMaxStackSize()), count));
			into.add(map);
			return;
		}

		Item item = entry.item();
		ItemStack probe = new ItemStack(item, 1);
		int maxStackSize = Math.max(1, probe.getMaxStackSize());
		int stackCount = Math.min(maxStackSize, count);
		ItemStack stack = new ItemStack(item, stackCount);
		LootFeatureAPIManager.applyGeneratedItemLevel(stack, random);
		if (entry.itemRarity() != null) {
			RarityAPIManager.applyConfiguredRarity(stack, entry.itemRarity());
		}
		LootFeatureAPIManager.applyPetLore(stack);
		into.add(stack);
	}

	private static ItemStack createExplorationMap(
		Item item,
		ExplorationMapSpec specification,
		LootContext lootContext,
		Map<ExplorationMapSpec, ResolvedExplorationMap> mapResolutionCache
	) {
		if (item == null || specification == null || lootContext == null) {
			return ItemStack.EMPTY;
		}

		ResolvedExplorationMap resolved = mapResolutionCache.computeIfAbsent(
			specification,
			key -> resolveExplorationMap(key, lootContext)
		);
		if (!resolved.valid()) {
			return ItemStack.EMPTY;
		}

		try {
			ItemStack result = new ItemStack(item, 1);
			LootItemFunction mapFunction = ExplorationMapFunction.makeExplorationMap()
				.setDestination(specification.destinationTagKey())
				.setMapDecoration(resolved.decoration())
				.build();
			result = mapFunction.apply(result, lootContext);
			if (result == null || result.isEmpty() || result.get(DataComponents.MAP_ID) == null) {
				return ItemStack.EMPTY;
			}

			if (specification.name() != null && !specification.name().isBlank()) {
				LootItemFunction nameFunction = SetNameFunction.setName(
					Component.translatable(specification.name()),
					SetNameFunction.Target.ITEM_NAME
				).build();
				result = nameFunction.apply(result, lootContext);
			}
			return result == null ? ItemStack.EMPTY : result;
		} catch (RuntimeException exception) {
			LOGGER.warn("Unable to generate configured exploration map for destination {}.", specification.destinationTag(), exception);
			return ItemStack.EMPTY;
		}
	}

	private static ResolvedExplorationMap resolveExplorationMap(
		ExplorationMapSpec specification,
		LootContext lootContext
	) {
		if (specification == null || lootContext == null) {
			return ResolvedExplorationMap.EMPTY;
		}

		try {
			HolderSet.Named<Structure> destination = lootContext.getResolver()
				.lookupOrThrow(Registries.STRUCTURE)
				.get(specification.destinationTagKey())
				.orElse(null);
			Holder<MapDecorationType> decoration = lootContext.getResolver()
				.lookupOrThrow(Registries.MAP_DECORATION_TYPE)
				.get(specification.decorationKey())
				.orElse(null);
			if (destination == null || destination.size() == 0 || decoration == null) {
				return ResolvedExplorationMap.EMPTY;
			}
			return new ResolvedExplorationMap(destination, decoration);
		} catch (RuntimeException exception) {
			LOGGER.warn(
				"Unable to resolve configured exploration map destination {}.",
				specification.destinationTag(),
				exception
			);
			return ResolvedExplorationMap.EMPTY;
		}
	}

	private static ResourceLocation parseIdentifier(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		String normalized = raw.trim();
		if (normalized.startsWith("#")) {
			normalized = normalized.substring(1);
		}
		return ResourceLocation.tryParse(JSONAPIManager.normalizeRegistryIdentifierForLookup(normalized));
	}

	private static int applyRollLuckMultiplier(
		int baseRolls,
		double luckStat,
		boolean luckActive,
		RandomSource random
	) {
		if (baseRolls <= 0) {
			return 0;
		}
		double multiplier = resolveRollLuckMultiplier(luckStat, luckActive);
		if (!Double.isFinite(multiplier)) {
			return baseRolls;
		}
		double rawRolls = Math.max(0.0d, baseRolls * multiplier);
		int whole = (int) Math.floor(rawRolls);
		double fractional = rawRolls - whole;
		if (fractional > 0.0d && random != null && random.nextDouble() < fractional) {
			whole++;
		}
		return Math.max(0, whole);
	}

	private static double resolveRollLuckMultiplier(double luckStat, boolean luckActive) {
		if (!luckActive || !Double.isFinite(luckStat)) {
			return 1.0d;
		}
		return Math.max(0.0d, 1.0d + (Math.max(0.0d, luckStat) * 0.01d));
	}

	private static double resolveGroupWeightMultiplier(Tier rarity, double luckStat, boolean luckActive) {
		if (rarity == null) {
			return 0.0d;
		}
		return RarityAPIManager.resolveWeightMultiplier(rarity, luckStat, luckActive);
	}

	private static boolean isLuckActiveForLoot(ServerPlayer player, Settings activeSettings) {
		return player != null
			&& activeSettings != null
			&& activeSettings.useMadokuLuck
			&& LootFeatureAPIManager.isLuckEnabled();
	}

	private static double resolveLuckStat(ServerPlayer player, Settings activeSettings) {
		if (!isLuckActiveForLoot(player, activeSettings)) {
			return 0.0d;
		}
		return LootFeatureAPIManager.resolveLootLuckStat(player);
	}

	private static String resolveQueriedLootTableId(LootContext lootContext) {
		Object value = invokeNoArgMethodIfPresent(lootContext, "getQueriedLootTableId");
		String fromMethod = normalizeIdentifierObject(value);
		if (!fromMethod.isBlank()) {
			return fromMethod;
		}

		value = invokeNoArgMethodIfPresent(lootContext, "queriedLootTableId");
		fromMethod = normalizeIdentifierObject(value);
		if (!fromMethod.isBlank()) {
			return fromMethod;
		}

		value = readFieldIfPresent(lootContext, "queriedLootTableId");
		return normalizeIdentifierObject(value);
	}

	private static String normalizeIdentifierObject(Object value) {
		if (value == null) {
			return "";
		}
		if (value instanceof Optional<?> optional) {
			if (optional.isEmpty()) {
				return "";
			}
			return normalizeIdentifierObject(optional.get());
		}
		if (value instanceof ResourceKey<?> key) {
			return normalizeTableId(key.location().toString());
		}

		String candidate = value.toString();
		if (candidate == null || candidate.isBlank()) {
			return "";
		}
		String trimmed = candidate.trim();
		if (trimmed.startsWith("Optional[") && trimmed.endsWith("]")) {
			trimmed = trimmed.substring("Optional[".length(), trimmed.length() - 1);
		}
		var parsed = net.minecraft.resources.ResourceLocation.tryParse(trimmed.toLowerCase(Locale.ROOT));
		return parsed == null ? "" : parsed.toString();
	}

	private static Object invokeNoArgMethodIfPresent(Object target, String methodName) {
		if (target == null || methodName == null || methodName.isBlank()) {
			return null;
		}
		try {
			Method method = target.getClass().getMethod(methodName);
			method.setAccessible(true);
			return method.invoke(target);
		} catch (ReflectiveOperationException | RuntimeException ignored) {
			return null;
		}
	}

	private static Object readFieldIfPresent(Object target, String fieldName) {
		if (target == null || fieldName == null || fieldName.isBlank()) {
			return null;
		}
		try {
			Field field = target.getClass().getDeclaredField(fieldName);
			field.setAccessible(true);
			return field.get(target);
		} catch (ReflectiveOperationException | RuntimeException ignored) {
			return null;
		}
	}

	private static ServerPlayer resolveLootContextPlayer(LootContext lootContext) {
		ServerPlayer player = resolveLootContextParameter(lootContext, "LAST_DAMAGE_PLAYER", ServerPlayer.class);
		if (player != null) {
			return player;
		}

		Entity attacker = resolveLootContextParameter(lootContext, "ATTACKING_ENTITY", Entity.class);
		if (attacker instanceof ServerPlayer serverPlayer) {
			return serverPlayer;
		}

		Entity directAttacker = resolveLootContextParameter(lootContext, "DIRECT_ATTACKING_ENTITY", Entity.class);
		if (directAttacker instanceof ServerPlayer serverPlayer) {
			return serverPlayer;
		}

		Entity thisEntity = resolveLootContextParameter(lootContext, "THIS_ENTITY", Entity.class);
		if (thisEntity instanceof ServerPlayer serverPlayer) {
			return serverPlayer;
		}

		Entity interactingEntity = resolveLootContextParameter(lootContext, "INTERACTING_ENTITY", Entity.class);
		if (interactingEntity instanceof ServerPlayer serverPlayer) {
			return serverPlayer;
		}

		return null;
	}

	private static <T> T resolveLootContextParameter(LootContext lootContext, String fieldName, Class<T> targetType) {
		if (lootContext == null || fieldName == null || fieldName.isBlank() || targetType == null) {
			return null;
		}

		Object parameter = resolveLootContextParameterKey(fieldName);
		if (parameter == null) {
			return null;
		}

		try {
			Method hasParameter = findLootContextMethod(lootContext.getClass(), "hasParameter", parameter.getClass());
			if (hasParameter != null) {
				Object present = hasParameter.invoke(lootContext, parameter);
				if (!(present instanceof Boolean) || !((Boolean) present)) {
					return null;
				}
			}

			for (String methodName : new String[] { "getParameter", "getParam", "getOptionalParameter", "getParamOrNull", "get" }) {
				Method method = findLootContextMethod(lootContext.getClass(), methodName, parameter.getClass());
				if (method == null) {
					continue;
				}

				Object value = method.invoke(lootContext, parameter);
				if (targetType.isInstance(value)) {
					return targetType.cast(value);
				}
			}
		} catch (ReflectiveOperationException | RuntimeException ignored) {
			return null;
		}

		return null;
	}

	private static Object resolveLootContextParameterKey(String fieldName) {
		try {
			Field field = LootContextParams.class.getField(fieldName);
			return field.get(null);
		} catch (ReflectiveOperationException | RuntimeException ignored) {
			return null;
		}
	}

	private static Method findLootContextMethod(Class<?> type, String name, Class<?> parameterType) {
		if (type == null || name == null || parameterType == null) {
			return null;
		}

		for (Method method : type.getMethods()) {
			if (!name.equals(method.getName()) || method.getParameterCount() != 1) {
				continue;
			}
			Class<?> candidateType = method.getParameterTypes()[0];
			if (candidateType.isAssignableFrom(parameterType) || parameterType.isAssignableFrom(candidateType)) {
				return method;
			}
		}
		return null;
	}

	private static void reloadIfNeeded(net.minecraft.server.MinecraftServer server) {
		long now = System.currentTimeMillis();
		if (now < nextReloadAtMillis) {
			return;
		}
		reloadNow(server);
	}

	private static synchronized void reloadNow(net.minecraft.server.MinecraftServer server) {
		long now = System.currentTimeMillis();
		try {
			Path rootDirectory = JSONAPIManager.getOrCreateGlobalSystemDirectory(LOOT_CONFIG_ROOT_FOLDER_NAME);
			Path settingsFile = resolveJsonFile(rootDirectory, LOOT_CONFIG_SETTINGS_FILE_NAME);
			JsonObject defaults = LootTableConfigManager.buildSettingsDefaults();
			JsonObject normalizedSettings = JSONFormatAPIManager.ensureManagedFile(settingsFile, defaults);
			Settings loadedSettings = Settings.fromJson(normalizedSettings);
			JSONFormatAPIManager.writeManagedFile(settingsFile, loadedSettings.toConfigJson(), defaults);

			Path tablesDirectory = rootDirectory.resolve(LOOT_CONFIG_TABLES_FOLDER_NAME);
			Map<String, ManagedLootTable> resolvedTables = new HashMap<>();
			loadStructureTableFolder(
				tablesDirectory.resolve(LOOT_CONFIG_CHEST_TABLES_FOLDER_NAME),
				buildStructureChestStaticDefaults(),
				resolvedTables
			);
			loadStructureTableFolder(
				tablesDirectory.resolve(LOOT_CONFIG_BARREL_TABLES_FOLDER_NAME),
				buildStructureBarrelStaticDefaults(),
				resolvedTables
			);

			settings = loadedSettings;
			tablesById = Map.copyOf(resolvedTables);
		} catch (IOException | RuntimeException exception) {
			LOGGER.error("Failed to reload Madoku loot tables; preserving last valid cache.", exception);
		} finally {
			nextReloadAtMillis = now + LootTableAPIManager.resolveReloadIntervalMillis(server);
		}
	}

	private static void loadStructureTableFolder(
		Path folder,
		Map<String, JsonObject> staticDefaults,
		Map<String, ManagedLootTable> resolvedTables
	) throws IOException {
		Map<String, JsonObject> normalizedFiles = JSONFormatAPIManager.ensureManagedFolder(
			folder,
			staticDefaults,
			ignored -> new JsonObject(),
			LootTableStructuresManager::isSupportedLootTableFile,
			LootTableStructuresManager::copyDynamicEntry
		);

		for (JsonObject tableRoot : normalizedFiles.values()) {
			ManagedLootTable table = parseTable(tableRoot);
			if (table != null) {
				resolvedTables.put(table.tableId(), table);
			}
		}
	}

	private static boolean isSupportedLootTableFile(String fileKey, JsonObject sourceRoot) {
		if (sourceRoot == null || sourceRoot.isEmpty()) {
			return false;
		}
		if (!readBoolean(sourceRoot, LootTableConfigManager.FIELD_ENABLED, true)) {
			return true;
		}
		String tableId = normalizeTableId(readString(sourceRoot, LootTableConfigManager.FIELD_TABLE_ID, ""));
		return !tableId.isBlank();
	}

	private static JsonElement copyDynamicEntry(String key, JsonElement sourceValue) {
		if (sourceValue == null || sourceValue.isJsonNull()) {
			return null;
		}
		return sourceValue.deepCopy();
	}

	private static ManagedLootTable parseTable(JsonObject root) {
		if (root == null || !readBoolean(root, LootTableConfigManager.FIELD_ENABLED, true)) {
			return null;
		}

		String tableId = normalizeTableId(readString(root, LootTableConfigManager.FIELD_TABLE_ID, ""));
		if (tableId.isBlank()) {
			return null;
		}

		JsonObject rolls = readJsonObject(root, LootTableConfigManager.FIELD_ROLLS);
		int minRolls = Math.max(0, readInt(rolls, LootTableConfigManager.FIELD_MIN, 1));
		int maxRolls = Math.max(minRolls, readInt(rolls, LootTableConfigManager.FIELD_MAX, minRolls));

		List<ManagedLootGroup> groups = parseGroups(root.get(LootTableConfigManager.FIELD_GROUPS));
		if (groups.isEmpty()) {
			return null;
		}

		return new ManagedLootTable(tableId, minRolls, maxRolls, List.copyOf(groups));
	}

	private static Map<String, JsonObject> buildStructureChestStaticDefaults() {
		return StructuresConfigManager.buildDefaultStructureChestTableFiles();
	}

	private static Map<String, JsonObject> buildStructureBarrelStaticDefaults() {
		return StructuresConfigManager.buildDefaultStructureBarrelTableFiles();
	}

	private static List<ManagedLootGroup> parseGroups(JsonElement element) {
		if (!(element instanceof JsonArray groupsArray) || groupsArray.isEmpty()) {
			return List.of();
		}

		List<ManagedLootGroup> groups = new ArrayList<>();
		for (JsonElement entry : groupsArray) {
			if (!(entry instanceof JsonObject groupRoot)) {
				continue;
			}

			Tier parsedRarity = RarityAPIManager.fromString(
				readString(groupRoot, LootTableConfigManager.FIELD_RARITY, Tier.COMMON.id())
			);
			if (parsedRarity == null) {
				parsedRarity = Tier.COMMON;
			}
			double weight = Math.max(0.0d, readDouble(groupRoot, LootTableConfigManager.FIELD_WEIGHT, 0.0d));
			if (weight <= 0.0d) {
				continue;
			}

			List<ManagedLootEntry> entries = parseEntries(groupRoot.get(LootTableConfigManager.FIELD_ENTRIES));
			if (entries.isEmpty()) {
				continue;
			}
			List<String> tags = parseGroupTags(groupRoot.get(LootTableConfigManager.FIELD_TAGS));
			groups.add(new ManagedLootGroup(parsedRarity, weight, List.copyOf(entries), tags));
		}
		return groups;
	}

	private static List<String> parseGroupTags(JsonElement element) {
		if (!(element instanceof JsonArray tagsArray) || tagsArray.isEmpty()) {
			return List.of();
		}

		Set<String> tags = new LinkedHashSet<>();
		for (JsonElement tagElement : tagsArray) {
			if (!(tagElement instanceof JsonPrimitive primitive) || !primitive.isString()) {
				continue;
			}
			String normalizedTag = normalizeGroupTag(primitive.getAsString());
			if (!normalizedTag.isBlank()) {
				tags.add(normalizedTag);
			}
		}
		return tags.isEmpty() ? List.of() : List.copyOf(tags);
	}

	private static boolean isGroupEnabledByTags(List<String> tags) {
		if (tags == null || tags.isEmpty()) {
			return true;
		}
		for (String tag : tags) {
			if (!isGroupTagEnabled(tag)) {
				return false;
			}
		}
		return true;
	}

	private static boolean isGroupTagEnabled(String rawTag) {
		String tag = normalizeGroupTag(rawTag);
		if (tag.isBlank()) {
			return true;
		}
		return switch (tag) {
			case GROUP_TAG_MADOKU_PETS -> LootFeatureAPIManager.isPetsEnabled();
			case GROUP_TAG_MADOKU_LUCK -> LootFeatureAPIManager.isLuckEnabled();
			case GROUP_TAG_MADOKU_RARITY -> RarityAPIManager.isEnabled();
			default -> true;
		};
	}

	private static String normalizeGroupTag(String value) {
		if (value == null || value.isBlank()) {
			return "";
		}
		return value.trim().toLowerCase(Locale.ROOT);
	}

	private static List<ManagedLootEntry> parseEntries(JsonElement element) {
		if (!(element instanceof JsonArray entriesArray) || entriesArray.isEmpty()) {
			return List.of();
		}

		List<ManagedLootEntry> entries = new ArrayList<>();
		for (JsonElement rawEntry : entriesArray) {
			if (!(rawEntry instanceof JsonObject entryRoot)) {
				continue;
			}

			String itemId = readString(entryRoot, LootTableConfigManager.FIELD_ITEM, "");
			if (itemId.isBlank()) {
				itemId = readString(entryRoot, LootTableConfigManager.FIELD_BLOCK, "");
			}
			Item item = resolveItem(itemId);
			if (item == null) {
				continue;
			}

			int weight = Math.max(1, readInt(entryRoot, LootTableConfigManager.FIELD_WEIGHT, 1));
			int minCount = Math.max(0, readInt(entryRoot, LootTableConfigManager.FIELD_MIN_COUNT, 1));
			int maxCount = Math.max(minCount, readInt(entryRoot, LootTableConfigManager.FIELD_MAX_COUNT, minCount));
			Tier itemRarity = RarityAPIManager.fromString(
				readString(entryRoot, LootTableConfigManager.FIELD_ITEM_RARITY, Tier.COMMON.id())
			);
			if (itemRarity == null) {
				itemRarity = Tier.COMMON;
			}
			ExplorationMapSpec explorationMap = parseExplorationMap(entryRoot);
			entries.add(new ManagedLootEntry(item, weight, minCount, maxCount, itemRarity, explorationMap));
		}
		return entries;
	}

	private static ExplorationMapSpec parseExplorationMap(JsonObject entryRoot) {
		String entryType = readString(entryRoot, LootTableConfigManager.FIELD_ENTRY_TYPE, "");
		JsonObject mapRoot = readJsonObject(entryRoot, LootTableConfigManager.FIELD_EXPLORATION_MAP);
		if (!"exploration-map".equalsIgnoreCase(entryType) && mapRoot.isEmpty()) {
			return null;
		}

		String destinationTag = readString(mapRoot, LootTableConfigManager.FIELD_DESTINATION_TAG, "");
		String decoration = readString(mapRoot, LootTableConfigManager.FIELD_DECORATION, "");
		String name = readString(mapRoot, LootTableConfigManager.FIELD_NAME, "");
		String excludedBiome = normalizeBiomeIdentifier(
			readString(mapRoot, LootTableConfigManager.FIELD_EXCLUDED_BIOME, "")
		);
		ResourceLocation destinationIdentifier = parseIdentifier(destinationTag);
		ResourceLocation decorationIdentifier = parseIdentifier(decoration);
		if (destinationIdentifier == null || decorationIdentifier == null) {
			return null;
		}
		return new ExplorationMapSpec(
			destinationTag,
			decoration,
			name,
			excludedBiome,
			TagKey.create(Registries.STRUCTURE, destinationIdentifier),
			ResourceKey.create(Registries.MAP_DECORATION_TYPE, decorationIdentifier)
		);
	}

	private static Item resolveItem(String itemId) {
		if (itemId == null || itemId.isBlank()) {
			return null;
		}
		var identifier = net.minecraft.resources.ResourceLocation.tryParse(
			JSONAPIManager.normalizeRegistryIdentifierForLookup(itemId)
		);
		if (identifier == null || !BuiltInRegistries.ITEM.containsKey(identifier)) {
			return null;
		}
		Item item = BuiltInRegistries.ITEM.get(identifier);
		return item == null ? null : item;
	}

	private static Path resolveJsonFile(Path directory, String fileName) {
		String normalized = fileName == null ? "" : fileName.trim();
		if (normalized.isEmpty()) {
			throw new IllegalArgumentException("Loot config file name must not be blank.");
		}
		if (!normalized.endsWith(".json")) {
			normalized = normalized + ".json";
		}
		return directory.resolve(normalized);
	}

	private static String normalizeTableId(String tableId) {
		if (tableId == null || tableId.isBlank()) {
			return "";
		}
		return JSONAPIManager.normalizeRegistryIdentifierForLookup(tableId);
	}

	private static ManagedLootTable resolveManagedTableByLootId(String rawLootTableId) {
		String normalized = normalizeTableId(rawLootTableId);
		if (normalized.isBlank()) {
			return null;
		}
		String canonicalStructureId = resolveStructureTableCanonicalId(normalized);
		if (!canonicalStructureId.isBlank()) {
			return tablesById.get(canonicalStructureId);
		}
		return tablesById.get(normalized);
	}

	private static String resolveStructureTableCanonicalId(String rawLootTableId) {
		var identifier = net.minecraft.resources.ResourceLocation.tryParse(normalizeTableId(rawLootTableId));
		if (identifier == null) {
			return "";
		}
		if (!STRUCTURE_CHEST_NAMESPACE.equals(identifier.getNamespace())) {
			return "";
		}

		String path = identifier.getPath();
		if (path == null) {
			return "";
		}
		if (path.startsWith("barrels/")) {
			String barrelKey = path.substring("barrels/".length());
			return switch (barrelKey) {
				case "abandoned_camp_barrel" -> STRUCTURE_BARREL_PREFIX + "abandoned_camp";
				default -> "";
			};
		}
		if (!path.startsWith("chests/")) {
			return "";
		}
		String chestKey = path.substring("chests/".length());
		if (chestKey.isBlank()) {
			return "";
		}
		if (chestKey.equals("abandoned_camp_common_chest")) {
			return STRUCTURE_CHEST_PREFIX + "abandoned_camp";
		}
		if (chestKey.equals("abandoned_camp_secret_chest")) {
			return STRUCTURE_CHEST_PREFIX + "abandoned_camp";
		}
		if (chestKey.startsWith("ancient_city")) {
			return STRUCTURE_CHEST_PREFIX + "ancient_city";
		}
		if (chestKey.startsWith("bastion_")) {
			return STRUCTURE_CHEST_PREFIX + "bastion_remnant";
		}
		if (chestKey.startsWith("shipwreck_")) {
			return STRUCTURE_CHEST_PREFIX + "shipwreck";
		}
		if (chestKey.startsWith("stronghold_")) {
			return STRUCTURE_CHEST_PREFIX + "stronghold";
		}
		if (chestKey.startsWith("underwater_ruin_")) {
			return STRUCTURE_CHEST_PREFIX + "underwater_ruin";
		}
		if (chestKey.startsWith("trial_chambers/") || chestKey.startsWith("trial_chambers_")) {
			return STRUCTURE_CHEST_PREFIX + "trial_chambers";
		}
		if (chestKey.startsWith("village/") || chestKey.startsWith("village_")) {
			return STRUCTURE_CHEST_PREFIX + "village";
		}

		return switch (chestKey) {
			case "abandoned_mineshaft" -> STRUCTURE_CHEST_PREFIX + "abandoned_mineshaft";
			case "buried_treasure" -> STRUCTURE_CHEST_PREFIX + "buried_treasure";
			case "desert_pyramid" -> STRUCTURE_CHEST_PREFIX + "desert_pyramid";
			case "end_city_treasure" -> STRUCTURE_CHEST_PREFIX + "end_city";
			case "igloo_chest" -> STRUCTURE_CHEST_PREFIX + "igloo";
			case "jungle_temple" -> STRUCTURE_CHEST_PREFIX + "jungle_temple";
			case "nether_bridge" -> STRUCTURE_CHEST_PREFIX + "nether_fortress";
			case "pillager_outpost" -> STRUCTURE_CHEST_PREFIX + "pillager_outpost";
			case "ruined_portal" -> STRUCTURE_CHEST_PREFIX + "ruined_portal";
			case "simple_dungeon" -> STRUCTURE_CHEST_PREFIX + "dungeon";
			case "spawn_bonus_chest" -> STRUCTURE_CHEST_PREFIX + "starter_chest";
			case "woodland_mansion" -> STRUCTURE_CHEST_PREFIX + "woodland_mansion";
			default -> "";
		};
	}

	private static JsonObject readJsonObject(JsonObject root, String key) {
		if (root == null || key == null) {
			return new JsonObject();
		}
		JsonElement element = root.get(key);
		if (element instanceof JsonObject object) {
			return object;
		}
		return new JsonObject();
	}

	private static boolean readBoolean(JsonObject root, String key, boolean fallback) {
		if (root == null || key == null) {
			return fallback;
		}
		JsonElement element = root.get(key);
		if (!(element instanceof JsonPrimitive primitive) || !primitive.isBoolean()) {
			return fallback;
		}
		return primitive.getAsBoolean();
	}

	private static int readInt(JsonObject root, String key, int fallback) {
		if (root == null || key == null) {
			return fallback;
		}
		JsonElement element = root.get(key);
		if (!(element instanceof JsonPrimitive primitive) || !primitive.isNumber()) {
			return fallback;
		}
		return primitive.getAsInt();
	}

	private static double readDouble(JsonObject root, String key, double fallback) {
		if (root == null || key == null) {
			return fallback;
		}
		JsonElement element = root.get(key);
		if (!(element instanceof JsonPrimitive primitive) || !primitive.isNumber()) {
			return fallback;
		}
		return primitive.getAsDouble();
	}

	private static String readString(JsonObject root, String key, String fallback) {
		if (root == null || key == null) {
			return fallback;
		}
		JsonElement element = root.get(key);
		if (!(element instanceof JsonPrimitive primitive) || !primitive.isString()) {
			return fallback;
		}
		return primitive.getAsString();
	}

	private record ManagedLootTable(String tableId, int minRolls, int maxRolls, List<ManagedLootGroup> groups) {
		private boolean hasContextualEntries() {
			return groups.stream().anyMatch(group -> group.entries().stream().anyMatch(entry -> entry.explorationMap() != null));
		}
	}

	private record ManagedLootGroup(
		Tier rarity,
		double weight,
		List<ManagedLootEntry> entries,
		List<String> tags
	) {
	}

	private record ManagedLootEntry(
		Item item,
		int weight,
		int minCount,
		int maxCount,
		Tier itemRarity,
		ExplorationMapSpec explorationMap
	) {
	}

	private record ExplorationMapSpec(
		String destinationTag,
		String decoration,
		String name,
		String excludedBiome,
		TagKey<Structure> destinationTagKey,
		ResourceKey<MapDecorationType> decorationKey
	) {
	}

	private record ResolvedExplorationMap(
		HolderSet.Named<Structure> destination,
		Holder<MapDecorationType> decoration
	) {
		private static final ResolvedExplorationMap EMPTY = new ResolvedExplorationMap(null, null);

		private boolean valid() {
			return destination != null && decoration != null;
		}
	}

	private static final class Settings {
		private final boolean enabled;
		private final boolean useMadokuLuck;
		private final boolean overrideStructureLootTables;
		private final boolean overrideEntityLootTables;

		private Settings(
			boolean enabled,
			boolean useMadokuLuck,
			boolean overrideStructureLootTables,
			boolean overrideEntityLootTables
		) {
			this.enabled = enabled;
			this.useMadokuLuck = useMadokuLuck;
			this.overrideStructureLootTables = overrideStructureLootTables;
			this.overrideEntityLootTables = overrideEntityLootTables;
		}

		private static Settings defaults() {
			JsonObject defaults = LootTableConfigManager.buildSettingsDefaults();
			return new Settings(
				readBoolean(defaults, LootTableConfigManager.FIELD_ENABLED, true),
				readBoolean(defaults, LootTableConfigManager.FIELD_USE_MADOKU_LUCK, true),
				readBoolean(defaults, LootTableConfigManager.FIELD_OVERRIDE_STRUCTURE_LOOT_TABLES, true),
				readBoolean(defaults, LootTableConfigManager.FIELD_OVERRIDE_ENTITY_LOOT_TABLES, true)
			);
		}

		private static Settings fromJson(JsonObject source) {
			Settings defaults = defaults();

			return new Settings(
				readBoolean(source, LootTableConfigManager.FIELD_ENABLED, defaults.enabled),
				readBoolean(source, LootTableConfigManager.FIELD_USE_MADOKU_LUCK, defaults.useMadokuLuck),
				readBoolean(
					source,
					LootTableConfigManager.FIELD_OVERRIDE_STRUCTURE_LOOT_TABLES,
					defaults.overrideStructureLootTables
				),
				readBoolean(
					source,
					LootTableConfigManager.FIELD_OVERRIDE_ENTITY_LOOT_TABLES,
					defaults.overrideEntityLootTables
				)
			);
		}

		private JsonObject toConfigJson() {
			return madoku.craft.java.core.json.JSONFormatAPIManager.object()
				.put(LootTableConfigManager.FIELD_ENABLED, enabled)
				.put(LootTableConfigManager.FIELD_USE_MADOKU_LUCK, useMadokuLuck)
				.put(LootTableConfigManager.FIELD_OVERRIDE_STRUCTURE_LOOT_TABLES, overrideStructureLootTables)
				.put(LootTableConfigManager.FIELD_OVERRIDE_ENTITY_LOOT_TABLES, overrideEntityLootTables)
				.build();
		}

	}
}
