package cc.sirrus.modernconfig.api;

import java.io.IOException;
import java.nio.file.Path;

/** Hook invoked before initial load to migrate legacy files or repair malformed syntax. */
@FunctionalInterface
public interface ConfigMigration {
    void migrate(Path targetPath, ConfigFormat format) throws IOException;
}
