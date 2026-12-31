package madoku.craft.core.json;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Typed JSON file storage for module-owned configuration.
 *
 * <p>The store has no global cache, schema envelope, migration layer, or
 * runtime persistence behavior. The owning feature supplies the codec and
 * defaults. Invalid files are logged and replaced in memory by defaults, but
 * the invalid user file is not overwritten.</p>
 *
 * @param <T> the typed configuration value
 */
public final class JsonFileStore<T> {
	private static final Logger LOGGER = LoggerFactory.getLogger(JsonFileStore.class);
	private static final Gson GSON = new GsonBuilder()
		.setPrettyPrinting()
		.disableHtmlEscaping()
		.create();

	private final Path file;
	private final Codec<T> codec;
	private final Supplier<T> defaults;

	public JsonFileStore(Path file, Codec<T> codec, Supplier<T> defaults) {
		this.file = Objects.requireNonNull(file, "file").toAbsolutePath().normalize();
		this.codec = Objects.requireNonNull(codec, "codec");
		this.defaults = Objects.requireNonNull(defaults, "defaults");
	}

	/** Creates a store using the standard Madoku module configuration path. */
	public static <T> JsonFileStore<T> configuration(
		String moduleId,
		String configurationId,
		Codec<T> codec,
		Supplier<T> defaults
	) {
		return new JsonFileStore<>(JsonFilePath.configuration(moduleId, configurationId), codec, defaults);
	}

	/** Loads the current value, creating a missing file from the feature defaults. */
	public T load() throws IOException {
		T defaultValue = requireDefaults();
		if (!Files.isRegularFile(file)) {
			save(defaultValue);
			return defaultValue;
		}

		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			JsonElement json = JsonParser.parseReader(reader);
			return decode(json, "Failed to decode JSON configuration " + file);
		} catch (IOException | RuntimeException exception) {
			LOGGER.error("Failed to load JSON configuration {}; using defaults for this lifecycle.", file, exception);
			return defaultValue;
		}
	}

	/** Writes a typed value atomically to the configuration file. */
	public void save(T value) throws IOException {
		T safeValue = Objects.requireNonNull(value, "value");
		JsonElement json = encode(safeValue, "Failed to encode JSON configuration " + file);
		Path parent = file.getParent();
		if (parent == null) {
			throw new IOException("JSON configuration has no parent directory: " + file);
		}
		Files.createDirectories(parent);
		Path temporary = Files.createTempFile(parent, file.getFileName().toString(), ".tmp");
		try {
			try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
				GSON.toJson(json, writer);
			}
			try {
				Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException exception) {
				Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temporary);
		}
	}

	/** Returns the normalized target path. */
	public Path file() {
		return file;
	}

	/** Returns the codec owned by the feature using this store. */
	public Codec<T> codec() {
		return codec;
	}

	private T requireDefaults() {
		return Objects.requireNonNull(defaults.get(), "defaults supplier returned null");
	}

	private T decode(JsonElement json, String operation) throws IOException {
		List<String> errors = new java.util.ArrayList<>();
		Optional<T> decoded = codec.parse(JsonOps.INSTANCE, json).resultOrPartial(errors::add);
		if (decoded.isEmpty()) {
			throw new IOException(operation + ": " + String.join("; ", errors));
		}
		return decoded.get();
	}

	private JsonElement encode(T value, String operation) throws IOException {
		List<String> errors = new java.util.ArrayList<>();
		Optional<JsonElement> encoded = codec.encodeStart(JsonOps.INSTANCE, value).resultOrPartial(errors::add);
		if (encoded.isEmpty()) {
			throw new IOException(operation + ": " + String.join("; ", errors));
		}
		return encoded.get();
	}
}
