package cc.sirrus.modernconfig.core;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Map;

/**
 * Resolves the Minecraft instance and config directory both during normal Forge runtime
 * and during early LaunchWrapper / Mixin plugin startup (before Forge Loader initializes).
 */
public final class ConfigPathResolver {
    private ConfigPathResolver() {}

    /**
     * Resolves the {@code config} directory using Forge Loader when available, falling back
     * to LaunchWrapper state, JVM system properties, and finally {@code user.dir} (Cleanroom dev).
     */
    public static Path resolveConfigDir() {
        Path forgeDir = resolveFromForgeLoader();
        if (forgeDir != null) {
            return forgeDir;
        }
        return resolveInstanceDir().resolve("config");
    }

    /**
     * Resolves the machine-wide system configuration directory shared across instances.
     * Overrideable via {@code -Dmodernconfig.systemDir=...}.
     */
    public static Path resolveSystemConfigDir() {
        Path override = pathFromValue(System.getProperty("modernconfig.systemDir"));
        if (override != null) {
            return override;
        }
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            String appData = System.getenv("APPDATA");
            if (appData != null && !appData.trim().isEmpty()) {
                return Paths.get(appData).toAbsolutePath().normalize().resolve("sirrus-modernconfig");
            }
        } else if (os.contains("mac")) {
            String home = System.getProperty("user.home");
            if (home != null && !home.trim().isEmpty()) {
                return Paths.get(home, "Library", "Application Support", "sirrus-modernconfig")
                        .toAbsolutePath().normalize();
            }
        } else {
            String xdg = System.getenv("XDG_CONFIG_HOME");
            if (xdg != null && !xdg.trim().isEmpty()) {
                return Paths.get(xdg).toAbsolutePath().normalize().resolve("sirrus-modernconfig");
            }
        }
        String home = System.getProperty("user.home", ".");
        return Paths.get(home, ".config", "sirrus-modernconfig").toAbsolutePath().normalize();
    }

    /**
     * Resolves the Minecraft instance root directory without requiring Forge Loader initialization.
     */
    public static Path resolveInstanceDir() {
        Path launchDir = resolveFromLaunchWrapper();
        if (launchDir != null) {
            return launchDir;
        }
        for (String property : new String[]{"minecraft.gameDir", "fml.gameDir", "gameDir"}) {
            Path path = pathFromValue(System.getProperty(property));
            if (path != null) {
                return path;
            }
        }
        // Cleanroom's development launcher omits --gameDir and uses the JVM working directory.
        Path workingDir = pathFromValue(System.getProperty("user.dir"));
        if (workingDir != null) {
            return workingDir;
        }
        throw new IllegalStateException("Minecraft instance directory is unavailable from launcher state");
    }

    private static Path resolveFromForgeLoader() {
        try {
            Class<?> loaderClass = Class.forName("net.minecraftforge.fml.common.Loader");
            Object loader = loaderClass.getMethod("instance").invoke(null);
            if (loader != null) {
                Object configDir = loaderClass.getMethod("getConfigDir").invoke(loader);
                if (configDir instanceof File) {
                    return ((File) configDir).toPath().toAbsolutePath().normalize();
                }
            }
        } catch (Throwable ignored) {
            // Early boot / unit tests outside Forge runtime.
        }
        return null;
    }

    private static Path resolveFromLaunchWrapper() {
        try {
            Class<?> launch = Class.forName("net.minecraft.launchwrapper.Launch");
            Object home = launch.getField("minecraftHome").get(null);
            Path homePath = pathFromValue(home);
            if (homePath != null) {
                return homePath;
            }
            Object blackboard = launch.getField("blackboard").get(null);
            if (blackboard instanceof Map) {
                Map<?, ?> values = (Map<?, ?>) blackboard;
                Path path = pathFromValue(values.get("gameDir"));
                if (path == null) {
                    path = pathFromValue(values.get("minecraftHome"));
                }
                if (path == null) {
                    Object launchArgs = values.get("launchArgs");
                    if (launchArgs instanceof Map) {
                        path = pathFromValue(((Map<?, ?>) launchArgs).get("gameDir"));
                    } else if (launchArgs instanceof String[]) {
                        String[] args = (String[]) launchArgs;
                        for (int i = 0; i + 1 < args.length; i++) {
                            if ("--gameDir".equals(args[i])) {
                                path = pathFromValue(args[i + 1]);
                                break;
                            }
                        }
                    }
                }
                if (path != null) {
                    return path;
                }
            }
        } catch (Throwable ignored) {
            // Not running under LaunchWrapper (e.g. unit tests).
        }
        return null;
    }

    private static Path pathFromValue(Object value) {
        if (value instanceof File) {
            return ((File) value).toPath().toAbsolutePath().normalize();
        }
        if (value instanceof Path) {
            return ((Path) value).toAbsolutePath().normalize();
        }
        if (value != null && !value.toString().trim().isEmpty()) {
            return Paths.get(value.toString()).toAbsolutePath().normalize();
        }
        return null;
    }
}
