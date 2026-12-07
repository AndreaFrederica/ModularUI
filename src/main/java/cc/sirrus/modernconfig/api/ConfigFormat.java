package cc.sirrus.modernconfig.api;

import java.util.Locale;

/** Supported configuration file formats. */
public enum ConfigFormat {
    /** Infer format from the file extension (.toml, .json5, .json). Defaults to TOML. */
    AUTO(""),
    /** Comment-preserving TOML powered by NightConfig. */
    TOML(".toml"),
    /** Full JSON5 specification with comment preservation powered by json5-java. */
    JSON5(".json5"),
    /** Standard JSON output (accepts comments on read, writes strict JSON). */
    JSON(".json");

    private final String extension;

    ConfigFormat(String extension) {
        this.extension = extension;
    }

    public String extension() {
        return extension;
    }

    /** Resolves AUTO against the given file name, or returns this concrete format. */
    public ConfigFormat resolve(String fileName) {
        if (this != AUTO) {
            return this;
        }
        if (fileName != null) {
            String lower = fileName.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".json5")) return JSON5;
            if (lower.endsWith(".json")) return JSON;
            if (lower.endsWith(".toml")) return TOML;
        }
        return TOML;
    }

    /** Returns true if the given file name ends with a supported configuration extension. */
    public static boolean isSupportedFileName(String fileName) {
        if (fileName == null) return false;
        String lower = fileName.toLowerCase(Locale.ROOT);
        return lower.endsWith(".toml") || lower.endsWith(".json5") || lower.endsWith(".json");
    }
}
