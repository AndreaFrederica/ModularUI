package cc.sirrus.modernconfig.api;

import cc.sirrus.modernconfig.core.ConfigBackend;
import cc.sirrus.modernconfig.core.ConfigValueParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A typed, comment-preserving configuration store supporting TOML, JSON5, and JSON,
 * as well as independent, pack-layered, and sub-table mounted storage modes.
 */
public final class ConfigFile implements AutoCloseable {
    private final String ownerId;
    private final ConfigStorage storage;
    private final ConfigFormat format;
    private final Path path;
    private final String prefix;
    private final ConfigFile mountedParent;
    private final List<ConfigReloadListener> reloadListeners = new CopyOnWriteArrayList<>();

    private ConfigBackend userBackend;
    private ConfigBackend packBackend;
    private ConfigBackend systemBackend;
    private ConfigLayer activeLayer = ConfigLayer.USER;

    ConfigFile(String ownerId, ConfigStorage storage, ConfigFormat format,
               Path directory, Path systemDirectory, String fileName, ConfigFile mountedParent,
               String mountPrefix, ConfigMigration migration) {
        this.ownerId = ownerId;
        this.storage = storage;
        if (storage == ConfigStorage.MOUNTED) {
            if (mountedParent == null) {
                throw new IllegalArgumentException("MOUNTED storage requires a parent ConfigFile");
            }
            this.mountedParent = mountedParent;
            this.format = mountedParent.format();
            this.path = mountedParent.path();
            String cleanPrefix = mountPrefix == null ? "" : mountPrefix.trim();
            while (cleanPrefix.startsWith(".")) cleanPrefix = cleanPrefix.substring(1);
            while (cleanPrefix.endsWith(".")) cleanPrefix = cleanPrefix.substring(0, cleanPrefix.length() - 1);
            this.prefix = cleanPrefix.isEmpty() ? "" : cleanPrefix + ".";
            return;
        }
        this.mountedParent = null;
        String validFile = validateFileName(fileName);
        this.format = format.resolve(validFile);
        this.path = directory.toAbsolutePath().normalize().resolve(validFile);
        this.prefix = "";

        if (migration != null) {
            try {
                migration.migrate(this.path, this.format);
            } catch (IOException e) {
                throw new IllegalStateException("Config migration failed for " + this.path, e);
            }
        }

        this.userBackend = ConfigBackend.create(this.path, this.format, true);
        this.userBackend.load();

        if (storage == ConfigStorage.LAYERED) {
            Path packPath = this.path.getParent().resolve("pack-" + ownerId + this.format.extension());
            this.packBackend = ConfigBackend.create(packPath, this.format, false);
            if (Files.isRegularFile(packPath)) {
                this.packBackend.load();
            }
            Path sysDir = systemDirectory != null
                    ? systemDirectory.toAbsolutePath().normalize()
                    : cc.sirrus.modernconfig.core.ConfigPathResolver.resolveSystemConfigDir();
            Path sysPath = sysDir.resolve(validFile);
            this.systemBackend = ConfigBackend.create(sysPath, this.format, false);
            if (Files.isRegularFile(sysPath)) {
                this.systemBackend.load();
            }
        }
    }

    public String ownerId() {
        return ownerId;
    }

    public ConfigStorage storage() {
        return storage;
    }

    public ConfigFormat format() {
        return format;
    }

    public Path path() {
        return pathFor(activeLayer());
    }

    /** Returns the active editing layer ({@link ConfigLayer#USER} for non-layered files). */
    public synchronized ConfigLayer activeLayer() {
        if (mountedParent != null) return mountedParent.activeLayer();
        return storage == ConfigStorage.LAYERED ? activeLayer : ConfigLayer.USER;
    }

    /** Switches the active editing/read layer for {@link ConfigStorage#LAYERED} files. */
    public synchronized ConfigFile activeLayer(ConfigLayer layer) {
        if (layer == null) throw new IllegalArgumentException("layer must not be null");
        if (mountedParent != null) {
            mountedParent.activeLayer(layer);
            return this;
        }
        if (storage == ConfigStorage.LAYERED) {
            this.activeLayer = layer;
        }
        return this;
    }

    /** Returns the backing file path for the requested layer. */
    public synchronized Path pathFor(ConfigLayer layer) {
        if (mountedParent != null) return mountedParent.pathFor(layer);
        if (storage == ConfigStorage.LAYERED) {
            if (layer == ConfigLayer.SYSTEM && systemBackend != null) return systemBackend.path();
            if (layer == ConfigLayer.PACK && packBackend != null) return packBackend.path();
        }
        return path;
    }

    private ConfigBackend targetBackend() {
        if (storage == ConfigStorage.LAYERED) {
            if (activeLayer == ConfigLayer.SYSTEM && systemBackend != null) return systemBackend;
            if (activeLayer == ConfigLayer.PACK && packBackend != null) return packBackend;
        }
        return userBackend;
    }

    public synchronized boolean getBoolean(String key, boolean defaultValue) {
        Object value = getRaw(key, defaultValue);
        return value instanceof Boolean ? (Boolean) value : defaultValue;
    }

    public synchronized int getInt(String key, int defaultValue, int min, int max) {
        Object value = getRaw(key, defaultValue);
        int parsed = value instanceof Number ? ((Number) value).intValue() : defaultValue;
        return ConfigValueParser.clamp(parsed, min, max);
    }

    public synchronized long getLong(String key, long defaultValue, long min, long max) {
        Object value = getRaw(key, defaultValue);
        long parsed = value instanceof Number ? ((Number) value).longValue() : defaultValue;
        return ConfigValueParser.clamp(parsed, min, max);
    }

    public synchronized float getFloat(String key, float defaultValue, float min, float max) {
        Object value = getRaw(key, defaultValue);
        float parsed = value instanceof Number ? ((Number) value).floatValue() : defaultValue;
        if (!Float.isFinite(parsed)) parsed = defaultValue;
        return ConfigValueParser.clamp(parsed, min, max);
    }

    public synchronized double getDouble(String key, double defaultValue, double min, double max) {
        Object value = getRaw(key, defaultValue);
        double parsed = value instanceof Number ? ((Number) value).doubleValue() : defaultValue;
        if (!Double.isFinite(parsed)) parsed = defaultValue;
        return ConfigValueParser.clamp(parsed, min, max);
    }

    public synchronized String getString(String key, String defaultValue) {
        Object value = getRaw(key, defaultValue);
        return value instanceof String ? (String) value : defaultValue;
    }

    public synchronized <E extends Enum<E>> E getEnum(String key, Class<E> enumClass, E defaultValue) {
        Object value = getRaw(key, defaultValue);
        return ConfigValueParser.parseEnum(value, enumClass, defaultValue);
    }

    public synchronized int getColor(String key, int defaultArgb) {
        Object value = getRaw(key, null);
        return value == null ? defaultArgb : ConfigValueParser.parseColor(value, defaultArgb);
    }

    public synchronized List<String> getStringList(String key, List<String> defaultValue) {
        Object value = getRaw(key, defaultValue);
        if (!(value instanceof List<?>)) {
            return defaultValue == null ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(defaultValue));
        }
        List<String> result = new ArrayList<>();
        for (Object item : (List<?>) value) {
            if (item != null) result.add(item.toString());
        }
        return Collections.unmodifiableList(result);
    }

    /** Returns a nested object map (ideal for structured JSON5/JSON or TOML sub-tables). */
    @SuppressWarnings("unchecked")
    public synchronized Map<String, Object> getMap(String key) {
        Object value = getRaw(key, null);
        if (!(value instanceof Map<?, ?>)) {
            return Collections.emptyMap();
        }
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
            if (entry.getKey() != null) {
                copy.put(entry.getKey().toString(), entry.getValue());
            }
        }
        return Collections.unmodifiableMap(copy);
    }

    /** Returns a list of nested object maps (ideal for JSON5/JSON rule arrays such as GPU/SoC manifests). */
    public synchronized List<Map<String, Object>> getMapList(String key) {
        Object value = getRaw(key, null);
        if (!(value instanceof List<?>)) {
            return Collections.emptyList();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : (List<?>) value) {
            if (item instanceof Map<?, ?>) {
                Map<String, Object> copy = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : ((Map<?, ?>) item).entrySet()) {
                    if (entry.getKey() != null) {
                        copy.put(entry.getKey().toString(), entry.getValue());
                    }
                }
                result.add(Collections.unmodifiableMap(copy));
            }
        }
        return Collections.unmodifiableList(result);
    }

    /** Returns an untyped value (Boolean, Number, String, List, Map). */
    public synchronized Object getValue(String key, Object defaultValue) {
        return getRaw(key, defaultValue);
    }

    public synchronized boolean contains(String key) {
        checkKey(key);
        if (mountedParent != null) {
            return mountedParent.contains(fullKey(key));
        }
        if (activeLayer == ConfigLayer.USER && userBackend.contains(key)) return true;
        if ((activeLayer == ConfigLayer.USER || activeLayer == ConfigLayer.PACK)
                && packBackend != null && packBackend.contains(key)) return true;
        return systemBackend != null && systemBackend.contains(key);
    }

    public synchronized boolean containsUser(String key) {
        checkKey(key);
        if (mountedParent != null) {
            return mountedParent.containsUser(fullKey(key));
        }
        return userBackend.contains(key);
    }

    public synchronized ConfigFile set(String key, Object value) {
        checkKey(key);
        if (value == null) throw new IllegalArgumentException("Config value must not be null");
        Object normalized = normalizeInput(value);
        if (mountedParent != null) {
            mountedParent.set(fullKey(key), normalized);
            return this;
        }
        targetBackend().set(key, normalized);
        return this;
    }

    /** Adds a default only when the key is absent across all active layers, and optionally records a comment. */
    public synchronized ConfigFile define(String key, Object defaultValue, String comment) {
        checkKey(key);
        if (defaultValue == null) throw new IllegalArgumentException("Default value must not be null");
        if (!contains(key)) {
            set(key, defaultValue);
        }
        if (comment != null && !comment.isEmpty()) {
            setComment(key, comment);
        }
        return this;
    }

    public synchronized ConfigFile setComment(String key, String comment) {
        checkKey(key);
        if (mountedParent != null) {
            mountedParent.setComment(fullKey(key), comment);
            return this;
        }
        targetBackend().setComment(key, comment);
        return this;
    }

    public synchronized String getComment(String key) {
        checkKey(key);
        if (mountedParent != null) {
            return mountedParent.getComment(fullKey(key));
        }
        String comment = activeLayer == ConfigLayer.USER ? userBackend.getComment(key) : null;
        if (comment == null && (activeLayer == ConfigLayer.USER || activeLayer == ConfigLayer.PACK)
                && packBackend != null) {
            comment = packBackend.getComment(key);
        }
        if (comment == null && systemBackend != null) {
            comment = systemBackend.getComment(key);
        }
        return comment;
    }

    public synchronized Object remove(String key) {
        checkKey(key);
        if (mountedParent != null) {
            return mountedParent.remove(fullKey(key));
        }
        return targetBackend().remove(key);
    }

    public synchronized Set<String> keys() {
        if (mountedParent != null) {
            Set<String> all = mountedParent.keys();
            Set<String> filtered = new LinkedHashSet<>();
            for (String k : all) {
                if (k.startsWith(prefix)) {
                    filtered.add(k.substring(prefix.length()));
                }
            }
            return Collections.unmodifiableSet(filtered);
        }
        Set<String> result = new LinkedHashSet<>();
        if (systemBackend != null) result.addAll(systemBackend.leafKeys());
        if ((activeLayer == ConfigLayer.USER || activeLayer == ConfigLayer.PACK) && packBackend != null) {
            result.addAll(packBackend.leafKeys());
        }
        if (activeLayer == ConfigLayer.USER) {
            result.addAll(userBackend.leafKeys());
        }
        return Collections.unmodifiableSet(result);
    }

    public synchronized Map<String, Object> toMap() {
        if (mountedParent != null) {
            String section = prefix.endsWith(".") ? prefix.substring(0, prefix.length() - 1) : prefix;
            return section.isEmpty() ? mountedParent.toMap() : mountedParent.getMap(section);
        }
        Map<String, Object> merged = new LinkedHashMap<>();
        if (systemBackend != null) {
            deepMergeInto(merged, systemBackend.toMap());
        }
        if ((activeLayer == ConfigLayer.USER || activeLayer == ConfigLayer.PACK) && packBackend != null) {
            deepMergeInto(merged, packBackend.toMap());
        }
        if (activeLayer == ConfigLayer.USER) {
            deepMergeInto(merged, userBackend.toMap());
        }
        return Collections.unmodifiableMap(merged);
    }

    public synchronized void save() {
        if (mountedParent != null) {
            mountedParent.save();
            return;
        }
        targetBackend().save();
    }

    public void reload() {
        synchronized (this) {
            if (mountedParent != null) {
                mountedParent.reload();
                return;
            }
            userBackend.load();
            if (packBackend != null && Files.isRegularFile(packBackend.path())) {
                packBackend.load();
            }
            if (systemBackend != null && Files.isRegularFile(systemBackend.path())) {
                systemBackend.load();
            }
        }
        for (ConfigReloadListener listener : reloadListeners) {
            listener.onReload(this);
        }
    }

    public void addReloadListener(ConfigReloadListener listener) {
        if (listener != null) {
            reloadListeners.add(listener);
        }
    }

    public void removeReloadListener(ConfigReloadListener listener) {
        if (listener != null) {
            reloadListeners.remove(listener);
        }
    }

    /** Copies all user-layer entries into the pack-default layer (pack-<ownerId>.<ext>). */
    public synchronized void promoteUserToPack() {
        if (storage != ConfigStorage.LAYERED || packBackend == null) {
            throw new IllegalStateException("Configuration is not layered");
        }
        for (String key : userBackend.leafKeys()) {
            Object val = userBackend.get(key);
            if (val != null) {
                packBackend.set(key, val);
                String comment = userBackend.getComment(key);
                if (comment != null && !comment.isEmpty()) {
                    packBackend.setComment(key, comment);
                }
            }
        }
        packBackend.save();
    }

    @Override
    public synchronized void close() {
        if (userBackend != null) {
            userBackend.close();
            userBackend = null;
        }
        if (packBackend != null) {
            packBackend.close();
            packBackend = null;
        }
        if (systemBackend != null) {
            systemBackend.close();
            systemBackend = null;
        }
    }

    private Object getRaw(String key, Object defaultValue) {
        checkKey(key);
        if (mountedParent != null) {
            return mountedParent.getRaw(fullKey(key), defaultValue);
        }
        if (activeLayer == ConfigLayer.USER && userBackend.contains(key)) {
            Object val = userBackend.get(key);
            return val != null ? val : defaultValue;
        }
        if ((activeLayer == ConfigLayer.USER || activeLayer == ConfigLayer.PACK)
                && packBackend != null && packBackend.contains(key)) {
            Object val = packBackend.get(key);
            return val != null ? val : defaultValue;
        }
        if (systemBackend != null && systemBackend.contains(key)) {
            Object val = systemBackend.get(key);
            return val != null ? val : defaultValue;
        }
        return defaultValue;
    }

    private String fullKey(String key) {
        return prefix + key;
    }

    private static Object normalizeInput(Object value) {
        if (value instanceof List<?>) {
            return new ArrayList<>((List<?>) value);
        }
        if (value instanceof Enum<?>) {
            return ((Enum<?>) value).name();
        }
        return value;
    }

    @SuppressWarnings("unchecked")
    private static void deepMergeInto(Map<String, Object> target, Map<String, Object> source) {
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            Object existing = target.get(entry.getKey());
            Object incoming = entry.getValue();
            if (existing instanceof Map && incoming instanceof Map) {
                Map<String, Object> mergedChild = new LinkedHashMap<>((Map<String, Object>) existing);
                deepMergeInto(mergedChild, (Map<String, Object>) incoming);
                target.put(entry.getKey(), mergedChild);
            } else {
                target.put(entry.getKey(), incoming);
            }
        }
    }

    static String validateId(String id) {
        if (id == null || !id.matches("[a-zA-Z0-9_.-]+")) {
            throw new IllegalArgumentException("ownerId must match [a-zA-Z0-9_.-]+");
        }
        return id.toLowerCase(Locale.ROOT);
    }

    static String validateFileName(String name) {
        if (name == null || !name.matches("[A-Za-z0-9_.-]+\\.(toml|json5|json)")) {
            throw new IllegalArgumentException(
                    "fileName must be a simple .toml, .json5, or .json file name: " + name);
        }
        return name;
    }

    private static void checkKey(String key) {
        if (key == null || key.isEmpty() || key.startsWith(".") || key.endsWith(".") || key.contains("..")) {
            throw new IllegalArgumentException("Invalid config key: " + key);
        }
    }
}
