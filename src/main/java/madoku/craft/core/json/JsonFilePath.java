package madoku.craft.core.json;

import java.nio.file.Path;
import java.util.Locale;

import net.fabricmc.loader.api.FabricLoader;

/** Builds safe paths for Madoku-owned JSON configuration files. */
public final class JsonFilePath {
	private static final String ROOT_FOLDER = "madoku-craft";

	private JsonFilePath() {
	}

	/**
	 * Returns a module-owned configuration path under the Fabric config directory.
	 *
	 * <p>Both identifiers are normalized at this input boundary to lowercase
	 * kebab-case. The returned path cannot escape the Madoku configuration root.</p>
	 */
	public static Path configuration(String moduleId, String configurationId) {
		String module = normalizeSegment(moduleId, "module id");
		String configuration = normalizeSegment(configurationId, "configuration id");
		Path root = FabricLoader.getInstance().getConfigDir().resolve(ROOT_FOLDER).toAbsolutePath().normalize();
		Path file = root.resolve(module).resolve(configuration + ".json").normalize();
		if (!file.startsWith(root)) {
			throw new IllegalArgumentException("Configuration path must remain inside the Madoku config root.");
		}
		return file;
	}

	private static String normalizeSegment(String value, String label) {
		if (value == null || value.isBlank()) {
			throw new IllegalArgumentException(label + " must not be blank.");
		}
		String normalized = value.trim().toLowerCase(Locale.ROOT)
			.replace('_', '-').replace(' ', '-');
		while (normalized.contains("--")) {
			normalized = normalized.replace("--", "-");
		}
		if (!normalized.matches("[a-z0-9][a-z0-9-]*")) {
			throw new IllegalArgumentException(label + " must use lowercase kebab-case: " + value);
		}
		return normalized;
	}
}
