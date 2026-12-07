package cc.sirrus.modernconfig.api;

import cc.sirrus.modernconfig.core.ConfigBackend;
import cc.sirrus.modernconfig.core.ConfigPathResolver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Layered directory loader for structured manifest collections (such as GPU / SoC hardware
 * matching rules in JSON5/JSON). Scans files in deterministic sorted order across:
 * built-in defaults -> pack layer -> user layer.
 */
public final class ConfigDirectory {
    private final String ownerId;
    private final Path userDirectory;
    private final Path packDirectory;
    private final List<Entry> entries;
    private final Map<String, Object> merged;

    private ConfigDirectory(String ownerId, Path userDirectory, Path packDirectory,
                            List<Entry> entries, Map<String, Object> merged) {
        this.ownerId = ownerId;
        this.userDirectory = userDirectory;
        this.packDirectory = packDirectory;
        this.entries = Collections.unmodifiableList(entries);
        this.merged = Collections.unmodifiableMap(merged);
    }

    public static Builder builder(String ownerId, String relativeSubDir) {
        return new Builder(ownerId, relativeSubDir);
    }

    public String ownerId() {
        return ownerId;
    }

    public Path userDirectory() {
        return userDirectory;
    }

    public Path packDirectory() {
        return packDirectory;
    }

    /** Ordered manifest entries across all layers (defaults -> pack -> user). */
    public List<Entry> entries() {
        return entries;
    }

    /** Deep-merged map view across all loaded entries (maps merge recursively; lists append or replace). */
    public Map<String, Object> merged() {
        return merged;
    }

    public enum Layer {
        DEFAULT,
        SYSTEM,
        PACK,
        USER
    }

    public static final class Entry {
        private final String name;
        private final Layer layer;
        private final Path sourcePath;
        private final Map<String, Object> data;

        public Entry(String name, Layer layer, Path sourcePath, Map<String, Object> data) {
            this.name = name;
            this.layer = layer;
            this.sourcePath = sourcePath;
            this.data = Collections.unmodifiableMap(new LinkedHashMap<>(data));
        }

        public String name() { return name; }
        public Layer layer() { return layer; }
        public Path sourcePath() { return sourcePath; }
        public Map<String, Object> data() { return data; }
    }

    public static final class Builder {
        private final String ownerId;
        private final String relativeSubDir;
        private Path baseDirectory;
        private boolean appendLists = true;
        private final List<Entry> defaults = new ArrayList<>();

        private Builder(String ownerId, String relativeSubDir) {
            this.ownerId = ConfigFile.validateId(ownerId);
            if (relativeSubDir == null || relativeSubDir.trim().isEmpty()) {
                throw new IllegalArgumentException("relativeSubDir must not be empty");
            }
            this.relativeSubDir = relativeSubDir.trim();
        }

        public Builder baseDirectory(Path baseDirectory) {
            this.baseDirectory = baseDirectory;
            return this;
        }

        /** When true (default), lists under the same key concatenate across layers; when false, later layers replace. */
        public Builder appendLists(boolean appendLists) {
            this.appendLists = appendLists;
            return this;
        }

        public Builder addDefault(String name, Map<String, Object> data) {
            if (name != null && data != null) {
                defaults.add(new Entry(name, Layer.DEFAULT, null, data));
            }
            return this;
        }

        public ConfigDirectory load() {
            Path root = baseDirectory != null ? baseDirectory : ConfigPathResolver.resolveConfigDir();
            Path sysDir = ConfigPathResolver.resolveSystemConfigDir().resolve(relativeSubDir).toAbsolutePath().normalize();
            Path userDir = root.resolve(relativeSubDir).toAbsolutePath().normalize();
            Path packDir = root.resolve("pack-" + ownerId).resolve(relativeSubDir).toAbsolutePath().normalize();

            List<Entry> all = new ArrayList<>(defaults);
            scanLayer(sysDir, Layer.SYSTEM, all);
            scanLayer(packDir, Layer.PACK, all);
            scanLayer(userDir, Layer.USER, all);

            Map<String, Object> merged = new LinkedHashMap<>();
            for (Entry entry : all) {
                mergeInto(merged, entry.data(), appendLists);
            }
            return new ConfigDirectory(ownerId, userDir, packDir, all, merged);
        }

        private static void scanLayer(Path dir, Layer layer, List<Entry> out) {
            if (!Files.isDirectory(dir)) return;
            List<Path> files = new ArrayList<>();
            try (Stream<Path> stream = Files.list(dir)) {
                stream.filter(Files::isRegularFile)
                        .filter(p -> ConfigFormat.isSupportedFileName(p.getFileName().toString()))
                        .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                        .forEach(files::add);
            } catch (IOException e) {
                throw new IllegalStateException("Failed to scan config directory " + dir, e);
            }
            for (Path file : files) {
                try (ConfigBackend backend = ConfigBackend.create(file, ConfigFormat.AUTO, false)) {
                    backend.load();
                    out.add(new Entry(file.getFileName().toString(), layer, file, backend.toMap()));
                }
            }
        }

        @SuppressWarnings("unchecked")
        private static void mergeInto(Map<String, Object> target, Map<String, Object> source, boolean appendLists) {
            for (Map.Entry<String, Object> entry : source.entrySet()) {
                String key = entry.getKey();
                Object incoming = entry.getValue();
                Object existing = target.get(key);
                if (existing instanceof Map && incoming instanceof Map) {
                    Map<String, Object> mergedChild = new LinkedHashMap<>((Map<String, Object>) existing);
                    mergeInto(mergedChild, (Map<String, Object>) incoming, appendLists);
                    target.put(key, mergedChild);
                } else if (appendLists && existing instanceof List && incoming instanceof List) {
                    List<Object> combined = new ArrayList<>((List<Object>) existing);
                    combined.addAll((List<Object>) incoming);
                    target.put(key, combined);
                } else {
                    target.put(key, incoming);
                }
            }
        }
    }
}
