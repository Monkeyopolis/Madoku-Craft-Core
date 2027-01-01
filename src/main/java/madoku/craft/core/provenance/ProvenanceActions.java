package madoku.craft.core.provenance;

import java.util.Objects;
import java.util.regex.Pattern;

import net.minecraft.resources.Identifier;

/** Validates namespaced action identifiers used by provenance records. */
public final class ProvenanceActions {
	private static final Pattern KEBAB_CASE = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");

	private ProvenanceActions() {
	}

	/** Parses and validates a namespaced lowercase kebab-case action identifier. */
	public static Identifier parse(String value) {
		Identifier identifier = Identifier.tryParse(value);
		if (identifier == null) {
			throw new IllegalArgumentException("Invalid provenance action identifier: " + value);
		}
		return require(identifier);
	}

	/** Validates and returns an action identifier. */
	public static Identifier require(Identifier identifier) {
		Identifier checked = Objects.requireNonNull(identifier, "action");
		if (!KEBAB_CASE.matcher(checked.getNamespace()).matches() || !isPath(checked.getPath())) {
			throw new IllegalArgumentException(
				"Provenance actions must use lowercase kebab-case identifiers: " + checked
			);
		}
		return checked;
	}

	private static boolean isPath(String path) {
		if (path == null || path.isBlank()) {
			return false;
		}
		for (String segment : path.split("/", -1)) {
			if (!KEBAB_CASE.matcher(segment).matches()) {
				return false;
			}
		}
		return true;
	}
}
