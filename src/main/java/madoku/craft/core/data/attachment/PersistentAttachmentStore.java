package madoku.craft.core.data.attachment;

import java.util.Objects;

import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

/**
 * Thin typed access to a Fabric attachment owned by the caller.
 *
 * <p>The caller creates the {@link AttachmentType} and decides whether it is
 * persistent. This store only delegates attachment access and does not add a
 * cache, save pipeline, or alternate representation.</p>
 *
 * @param <T> the attachment value type
 */
public final class PersistentAttachmentStore<T> {
	private final AttachmentType<T> type;

	public PersistentAttachmentStore(AttachmentType<T> type) {
		this.type = Objects.requireNonNull(type, "type");
	}

	/** Returns the attached value, or the attachment type's default value. */
	public T get(AttachmentTarget target) {
		return Objects.requireNonNull(target, "target").getAttached(type);
	}

	/** Sets the attached value and lets Fabric mark the target for persistence. */
	public void set(AttachmentTarget target, T value) {
		Objects.requireNonNull(target, "target").setAttached(type, value);
	}

	/** Removes the attached value from the target. */
	public void remove(AttachmentTarget target) {
		Objects.requireNonNull(target, "target").removeAttached(type);
	}

	/** Returns the caller-owned attachment type used by this store. */
	public AttachmentType<T> type() {
		return type;
	}
}
