package cc.sirrus.modernconfig.api;

/** Selects how a configuration file is stored and overlaid. */
public enum ConfigStorage {
    /** A single dedicated file in the config directory. */
    INDEPENDENT,
    /** Read-only pack defaults (pack-<ownerId>.<ext>) overlaid by the writable user file. */
    LAYERED,
    /** A prefixed sub-table mounted inside a parent ConfigFile. */
    MOUNTED
}
