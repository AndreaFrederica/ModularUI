package cc.sirrus.modernconfig.api;

import cc.sirrus.modernconfig.core.ConfigPathResolver;

import java.nio.file.Path;

/** Entry point for opening TOML, JSON5, and JSON configuration files. */
public final class ModernConfigApi {
    private ModernConfigApi() {}

    public static Builder builder(String ownerId) {
        return new Builder(ownerId);
    }

    public static final class Builder {
        private final String ownerId;
        private ConfigStorage storage = ConfigStorage.INDEPENDENT;
        private ConfigFormat format = ConfigFormat.AUTO;
        private String fileName;
        private Path directory;
        private Path systemDirectory;
        private ConfigFile mountedParent;
        private String mountPrefix;
        private ConfigMigration migration;

        private Builder(String ownerId) {
            this.ownerId = ConfigFile.validateId(ownerId);
        }

        public Builder storage(ConfigStorage storage) {
            if (storage == null) throw new IllegalArgumentException("storage must not be null");
            this.storage = storage;
            return this;
        }

        public Builder format(ConfigFormat format) {
            if (format == null) throw new IllegalArgumentException("format must not be null");
            this.format = format;
            return this;
        }

        public Builder fileName(String fileName) {
            this.fileName = ConfigFile.validateFileName(fileName);
            return this;
        }

        /** Overrides the target config directory (useful for subdirectories and unit tests). */
        public Builder directory(Path directory) {
            this.directory = directory;
            return this;
        }

        /** Overrides the machine-wide system configuration directory (useful for unit tests). */
        public Builder systemDirectory(Path systemDirectory) {
            this.systemDirectory = systemDirectory;
            return this;
        }

        /** Mounts this view under a prefixed sub-table of an existing parent ConfigFile. */
        public Builder mountOn(ConfigFile parent, String prefix) {
            if (parent == null) throw new IllegalArgumentException("parent must not be null");
            this.storage = ConfigStorage.MOUNTED;
            this.mountedParent = parent;
            this.mountPrefix = prefix;
            return this;
        }

        /** Registers a pre-load migration hook (e.g. legacy .cfg import or syntax repair). */
        public Builder migration(ConfigMigration migration) {
            this.migration = migration;
            return this;
        }

        public ConfigFile open() {
            if (storage == ConfigStorage.MOUNTED) {
                String effectivePrefix = mountPrefix != null ? mountPrefix : "extensions." + ownerId;
                return new ConfigFile(ownerId, storage, format, null, null, null,
                        mountedParent, effectivePrefix, null);
            }
            ConfigFormat effectiveFormat = format == ConfigFormat.AUTO
                    ? (fileName != null ? format.resolve(fileName) : ConfigFormat.TOML)
                    : format;
            String effectiveFileName = fileName != null
                    ? fileName
                    : ownerId + effectiveFormat.extension();
            Path effectiveDir = directory != null ? directory : ConfigPathResolver.resolveConfigDir();
            return new ConfigFile(ownerId, storage, effectiveFormat, effectiveDir, systemDirectory,
                    effectiveFileName, null, null, migration);
        }
    }
}
