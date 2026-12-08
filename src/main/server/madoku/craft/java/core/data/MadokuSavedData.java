package madoku.craft.java.core.data;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

/** Raw NBT-backed SavedData used by Madoku's data APIs. */
public final class MadokuSavedData extends SavedData {
	public static final Codec<MadokuSavedData> CODEC = CompoundTag.CODEC.xmap(
		MadokuSavedData::new,
		MadokuSavedData::copyData
	);

	private CompoundTag data;

	public MadokuSavedData() {
		this(new CompoundTag());
	}

	private MadokuSavedData(CompoundTag data) {
		this.data = data == null ? new CompoundTag() : data.copy();
	}

	public CompoundTag copyData() {
		return data.copy();
	}

	@Override
	public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
		tag.merge(data);
		return tag;
	}

	public void replaceData(CompoundTag data) {
		CompoundTag replacement = data == null ? new CompoundTag() : data.copy();
		if (this.data.equals(replacement)) return;
		this.data = replacement;
		setDirty();
	}

	public static SavedData.Factory<MadokuSavedData> type(net.minecraft.resources.ResourceLocation id) {
		return new SavedData.Factory<>(
			MadokuSavedData::new,
			(data, registries) -> new MadokuSavedData(data),
			DataFixTypes.SAVED_DATA_COMMAND_STORAGE
		);
	}
}
