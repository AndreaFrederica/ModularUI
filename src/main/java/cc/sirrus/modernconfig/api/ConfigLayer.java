package cc.sirrus.modernconfig.api;

/**
 * Configuration precedence layers from lowest (broadest) to highest (most specific):
 * {@link #SYSTEM} (machine/OS-wide) -> {@link #PACK} (modpack defaults) -> {@link #USER} (instance/player overrides).
 */
public enum ConfigLayer {
    /** Machine-wide system configuration shared across Minecraft instances. */
    SYSTEM,
    /** Modpack-level default configuration ({@code config/pack-<ownerId>.<ext>}). */
    PACK,
    /** Per-instance user configuration ({@code config/<fileName>}). */
    USER
}
