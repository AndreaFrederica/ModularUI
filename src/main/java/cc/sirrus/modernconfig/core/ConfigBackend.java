package cc.sirrus.modernconfig.core;

import cc.sirrus.modernconfig.api.ConfigFormat;

import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

/** Internal storage backend contract implemented by TOML and JSON5/JSON adapters. */
public interface ConfigBackend extends AutoCloseable {
    Path path();

    ConfigFormat format();

    void load();

    void save();

    boolean contains(String key);

    Object get(String key);

    void set(String key, Object value);

    Object remove(String key);

    void setComment(String key, String comment);

    String getComment(String key);

    /** Returns top-level or flattened entry snapshot for promotion/serialization. */
    Map<String, Object> toMap();

    /** Returns all leaf dotted keys currently present in this backend. */
    Set<String> leafKeys();

    @Override
    void close();

    static ConfigBackend create(Path path, ConfigFormat format, boolean createIfMissing) {
        ConfigFormat resolved = format.resolve(path.getFileName().toString());
        if (resolved == ConfigFormat.TOML) {
            return new TomlBackend(path, createIfMissing);
        }
        return new Json5Backend(path, resolved, createIfMissing);
    }
}
