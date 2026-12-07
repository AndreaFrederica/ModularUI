package cc.sirrus.modernconfig.core;

import cc.sirrus.modernconfig.api.ConfigFormat;
import cc.sirrus.modernconfig.internal.nightconfig.core.Config;
import cc.sirrus.modernconfig.internal.nightconfig.core.UnmodifiableConfig;
import cc.sirrus.modernconfig.internal.nightconfig.core.file.CommentedFileConfig;
import cc.sirrus.modernconfig.internal.nightconfig.toml.TomlFormat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** NightConfig-backed TOML storage preserving comments and insertion order. */
public final class TomlBackend implements ConfigBackend {
    private final Path path;
    private final boolean createIfMissing;
    private CommentedFileConfig config;

    public TomlBackend(Path path, boolean createIfMissing) {
        this.path = path.toAbsolutePath().normalize();
        this.createIfMissing = createIfMissing;
        openHandle();
    }

    private void openHandle() {
        if (createIfMissing) {
            try {
                Path parent = path.getParent();
                if (parent != null) Files.createDirectories(parent);
                if (!Files.exists(path)) Files.createFile(path);
            } catch (IOException e) {
                throw new IllegalStateException("Could not create TOML config file " + path, e);
            }
        }
        this.config = CommentedFileConfig.builder(path, TomlFormat.instance())
                .preserveInsertionOrder()
                .sync()
                .build();
    }

    @Override
    public Path path() {
        return path;
    }

    @Override
    public ConfigFormat format() {
        return ConfigFormat.TOML;
    }

    @Override
    public void load() {
        if (config == null) openHandle();
        if (Files.isRegularFile(path)) {
            config.load();
        }
    }

    @Override
    public void save() {
        if (config == null) openHandle();
        try {
            Path parent = path.getParent();
            if (parent != null) Files.createDirectories(parent);
        } catch (IOException e) {
            throw new IllegalStateException("Could not create parent directory for " + path, e);
        }
        config.save();
    }

    @Override
    public boolean contains(String key) {
        return config != null && config.contains(key);
    }

    @Override
    public Object get(String key) {
        if (config == null) return null;
        return unwrap(config.get(key));
    }

    @Override
    public void set(String key, Object value) {
        if (config == null) openHandle();
        config.set(key, wrap(value));
    }

    @Override
    public Object remove(String key) {
        if (config == null) return null;
        return unwrap(config.remove(key));
    }

    @Override
    public void setComment(String key, String comment) {
        if (config == null) openHandle();
        config.setComment(key, comment);
    }

    @Override
    public String getComment(String key) {
        return config == null ? null : config.getComment(key);
    }

    @Override
    public Map<String, Object> toMap() {
        if (config == null) return Collections.emptyMap();
        return unwrapMap(config);
    }

    @Override
    public Set<String> leafKeys() {
        Set<String> result = new LinkedHashSet<>();
        if (config != null) {
            collectLeafKeys("", config, result);
        }
        return result;
    }

    @Override
    public void close() {
        if (config != null) {
            config.close();
            config = null;
        }
    }

    private static void collectLeafKeys(String prefix, UnmodifiableConfig cfg, Set<String> out) {
        for (UnmodifiableConfig.Entry entry : cfg.entrySet()) {
            String key = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
            Object val = entry.getRawValue();
            if (val instanceof UnmodifiableConfig) {
                collectLeafKeys(key, (UnmodifiableConfig) val, out);
            } else {
                out.add(key);
            }
        }
    }

    private static Object wrap(Object value) {
        if (value instanceof Enum<?>) {
            return ((Enum<?>) value).name();
        }
        if (value instanceof Map<?, ?>) {
            Config sub = TomlFormat.newConfig();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    sub.set(Collections.singletonList(entry.getKey().toString()), wrap(entry.getValue()));
                }
            }
            return sub;
        }
        if (value instanceof List<?>) {
            List<Object> list = new ArrayList<>();
            for (Object item : (List<?>) value) {
                if (item != null) list.add(wrap(item));
            }
            return list;
        }
        return value;
    }

    private static Object unwrap(Object value) {
        if (value instanceof UnmodifiableConfig) {
            return unwrapMap((UnmodifiableConfig) value);
        }
        if (value instanceof List<?>) {
            List<Object> list = new ArrayList<>();
            for (Object item : (List<?>) value) {
                list.add(unwrap(item));
            }
            return list;
        }
        return value;
    }

    private static Map<String, Object> unwrapMap(UnmodifiableConfig cfg) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (UnmodifiableConfig.Entry entry : cfg.entrySet()) {
            map.put(entry.getKey(), unwrap(entry.getRawValue()));
        }
        return map;
    }
}
