package cc.sirrus.modernconfig.api;

import cc.sirrus.modernconfig.core.ConfigPathResolver;
import cc.sirrus.modernconfig.internal.nightconfig.core.file.CommentedFileConfig;
import cc.sirrus.modernconfig.internal.nightconfig.toml.TomlFormat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Multi-instance boot-time Mixin switch store.
 * Safe to invoke inside {@code IMixinConfigPlugin.shouldApplyMixin} before Forge Loader initializes.
 */
public final class MixinConfig implements AutoCloseable {
    private static final Map<Path, MixinConfig> INSTANCES = new ConcurrentHashMap<>();

    private final Path path;
    private final Object lock = new Object();
    private CommentedFileConfig file;

    private MixinConfig(Path path) {
        this.path = path.toAbsolutePath().normalize();
    }

    /** Opens or retrieves the shared MixinConfig for {@code <configDir>/<fileName>}. */
    public static MixinConfig open(String ownerId, String fileName) {
        String id = ConfigFile.validateId(ownerId);
        String name = (fileName == null || fileName.isEmpty()) ? id + "-mixins.toml" : fileName;
        if (!name.matches("[A-Za-z0-9_.-]+\\.toml")) {
            throw new IllegalArgumentException("MixinConfig fileName must be a simple .toml file: " + name);
        }
        return openAt(ConfigPathResolver.resolveConfigDir().resolve(name));
    }

    /** Opens or retrieves the shared MixinConfig at an explicit path (ideal for unit tests). */
    public static MixinConfig openAt(Path path) {
        Path normalized = path.toAbsolutePath().normalize();
        return INSTANCES.computeIfAbsent(normalized, MixinConfig::new);
    }

    private void ensureOpen() {
        if (file != null) return;
        try {
            Path parent = path.getParent();
            if (parent != null) Files.createDirectories(parent);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot create MixinConfig directory: " + path.getParent(), e);
        }
        CommentedFileConfig config = CommentedFileConfig.builder(path, TomlFormat.instance())
                .preserveInsertionOrder()
                .sync()
                .build();
        try {
            config.load();
            file = config;
        } catch (RuntimeException e) {
            config.close();
            throw e;
        }
    }

    /**
     * Queries whether a mixin should be applied. If no entry exists yet, records {@code true}
     * with its fully qualified class name comment and flushes immediately to disk.
     */
    public boolean enabled(String mixinClassName) {
        synchronized (lock) {
            ensureOpen();
            String simple = simpleName(mixinClassName);
            String simpleKey = "mixins." + simple;
            Object value = lookupOverride(mixinClassName);
            if (value == null) value = file.get(simpleKey);
            if (value == null) {
                value = Boolean.TRUE;
                file.set(simpleKey, value);
                file.setComment(simpleKey, " " + mixinClassName);
                if (file.getComment("mixins") == null) {
                    file.setComment("mixins", " Boot-time Mixin switches; restart required.\n"
                            + " true = allow, false = disable. Compatibility checks still apply.\n"
                            + " Defaults are added for mixins checked by participating plugins.\n"
                            + " Fully qualified class names take precedence over simple names.");
                }
                file.save();
            }
            return !(value instanceof Boolean) || (Boolean) value;
        }
    }

    /**
     * Read-only query for diagnostics/UI screens. Never creates or modifies entries on disk.
     */
    public boolean isEnabled(String mixinClassName) {
        synchronized (lock) {
            ensureOpen();
            String simple = simpleName(mixinClassName);
            Object value = lookupOverride(mixinClassName);
            if (value == null) value = file.get("mixins." + simple);
            return !(value instanceof Boolean) || (Boolean) value;
        }
    }

    public void setEnabled(String mixinClassName, boolean enabled) {
        synchronized (lock) {
            ensureOpen();
            List<String> quotedKey = Arrays.asList("mixins", mixinClassName);
            if (file.contains(quotedKey)) {
                file.set(quotedKey, enabled);
                return;
            }
            String simple = simpleName(mixinClassName);
            String key = file.contains("mixins." + mixinClassName)
                    ? "mixins." + mixinClassName
                    : "mixins." + simple;
            file.set(key, enabled);
            if (file.getComment(key) == null) {
                file.setComment(key, " " + mixinClassName);
            }
        }
    }

    private Object lookupOverride(String mixinClassName) {
        Object quoted = file.get(Arrays.asList("mixins", mixinClassName));
        if (quoted != null) return quoted;
        return file.get("mixins." + mixinClassName);
    }

    public void save() {
        synchronized (lock) {
            if (file != null) file.save();
        }
    }

    public Path path() {
        return path;
    }

    @Override
    public void close() {
        synchronized (lock) {
            if (file != null) {
                file.close();
                file = null;
            }
            INSTANCES.remove(path, this);
        }
    }

    private static String simpleName(String mixinClassName) {
        int dot = mixinClassName.lastIndexOf('.');
        return dot >= 0 ? mixinClassName.substring(dot + 1) : mixinClassName;
    }
}
