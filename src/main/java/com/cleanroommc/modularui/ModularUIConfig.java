package com.cleanroommc.modularui;

import cc.sirrus.modernconfig.api.ConfigFile;
import cc.sirrus.modernconfig.api.ConfigStorage;
import cc.sirrus.modernconfig.api.ModernConfigApi;
import cc.sirrus.modernconfig.core.ConfigValueParser;
import cc.sirrus.modernconfig.schema.ConfigSchema;
import com.cleanroommc.modularui.screen.RichTooltip;
import net.minecraftforge.fml.relauncher.FMLLaunchHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ModularUI configuration backed by {@code cc.sirrus.modernconfig} ({@code config/modularui.toml}).
 * Retains all original public static fields for 100% binary compatibility with dependent mods,
 * and automatically migrates legacy {@code config/modularui.cfg} on first load.
 */
public class ModularUIConfig {

    public enum SettingsStyle { SODIUM, LEGACY }
    public static SettingsStyle settingsStyle = SettingsStyle.SODIUM;

    public static synchronized void setSettingsStyle(SettingsStyle style) {
        ConfigFile target = file();
        if (settingsStyle == style) return;
        target.set("general.settingsTheme", style);
        target.save();
        settingsStyle = style;
    }

    public static int defaultScrollSpeed = 30;
    public static boolean smoothProgressBar = false;
    public static RichTooltip.Pos tooltipPos = RichTooltip.Pos.NEXT_TO_MOUSE;
    public static boolean escRestoreLastText = false;
    public static boolean guiDebugMode = FMLLaunchHandler.isDeobfuscatedEnvironment();
    public static boolean useDarkThemeByDefault = false;
    public static boolean enableTestGuis = FMLLaunchHandler.isDeobfuscatedEnvironment();
    public static boolean enableTestOverlays = false;
    public static boolean replaceVanillaTooltips = false;
    public static String modNameFormat = "§9§o";

    private static final ConfigSchema SCHEMA = ConfigSchema.builder(ModularUI.ID, "modularui.config.title")
            .category("general", "modularui.config.general")
            .enumOption("general.settingsTheme", SettingsStyle.class, SettingsStyle.SODIUM,
                    "Appearance of ModernConfig settings screens.", "modernconfig.theme", false)
            .intOption("general.defaultScrollSpeed", 30, 1, 100,
                    "Amount of pixels scrolled.", "modularui.config.defaultScrollSpeed", false)
            .boolOption("general.smoothProgressBar", false,
                    "If progress bar should step in texture pixels or screen pixels.", "modularui.config.smoothProgressBar", false)
            .enumOption("general.tooltipPos", RichTooltip.Pos.class, RichTooltip.Pos.NEXT_TO_MOUSE,
                    "Default tooltip position around the widget or its panel.", "modularui.config.tooltipPos", false)
            .boolOption("general.escRestoreLastText", false,
                    "If true, pressing ESC in a text field restores the last text instead of confirming.", "modularui.config.escRestoreLastText", false)
            .boolOption("general.useDarkThemeByDefault", false,
                    "If true and not specified otherwise, screens try to use the 'vanilla_dark' theme.", "modularui.config.useDarkThemeByDefault", false)
            .endCategory()
            .category("tooltip", "modularui.config.tooltip")
            .boolOption("tooltip.replaceVanillaTooltips", false,
                    "If true, vanilla tooltips are replaced with ModularUI's RichTooltip.", "modularui.config.replaceVanillaTooltips", false)
            .stringOption("tooltip.modNameFormat", "§9§o",
                    "The format prefix of the mod name tooltip line. Default (Blue and Italic): §9§o", "modularui.config.modNameFormat", false)
            .endCategory()
            .category("debug", "modularui.config.debug")
            .boolOption("debug.guiDebugMode", FMLLaunchHandler.isDeobfuscatedEnvironment(),
                    "If true, widget outlines and widget information are drawn.", "modularui.config.guiDebugMode", false)
            .boolOption("debug.enableTestGuis", FMLLaunchHandler.isDeobfuscatedEnvironment(),
                    "Enables a test block, test item with a test gui and opening a gui by right clicking a diamond.", "modularui.config.enableTestGuis", true)
            .boolOption("debug.enableTestOverlays", false,
                    "Enables a test overlay shown on title screen and watermark shown on every GuiContainer.", "modularui.config.enableTestOverlays", true)
            .endCategory()
            .build();

    private static ConfigFile file;

    public static ConfigSchema schema() {
        return SCHEMA;
    }

    public static synchronized ConfigFile file() {
        if (file == null) {
            load();
        }
        return file;
    }

    public static synchronized void load() {
        if (file == null) {
            file = ModernConfigApi.builder(ModularUI.ID)
                    .storage(ConfigStorage.LAYERED)
                    .fileName("modularui.toml")
                    .migration(ModularUIConfig::migrateLegacyCfgIfNeeded)
                    .open();
            SCHEMA.applyDefaults(file);
            file.save();
            file.addReloadListener(ignored -> syncFromFile());
        }
        syncFromFile();
    }

    public static synchronized void syncFromFile() {
        if (file == null) return;
        defaultScrollSpeed = file.getInt("general.defaultScrollSpeed", 30, 1, 100);
        settingsStyle = file.getEnum("general.settingsTheme", SettingsStyle.class, SettingsStyle.SODIUM);
        smoothProgressBar = file.getBoolean("general.smoothProgressBar", false);
        tooltipPos = file.getEnum("general.tooltipPos", RichTooltip.Pos.class, RichTooltip.Pos.NEXT_TO_MOUSE);
        escRestoreLastText = file.getBoolean("general.escRestoreLastText", false);
        useDarkThemeByDefault = file.getBoolean("general.useDarkThemeByDefault", false);
        replaceVanillaTooltips = file.getBoolean("tooltip.replaceVanillaTooltips", false);
        modNameFormat = file.getString("tooltip.modNameFormat", "§9§o");
        guiDebugMode = file.getBoolean("debug.guiDebugMode", FMLLaunchHandler.isDeobfuscatedEnvironment());
        enableTestGuis = file.getBoolean("debug.enableTestGuis", FMLLaunchHandler.isDeobfuscatedEnvironment());
        enableTestOverlays = file.getBoolean("debug.enableTestOverlays", false);
    }

    public static synchronized void save() {
        ConfigFile f = file();
        f.set("general.settingsTheme", settingsStyle);
        f.set("general.defaultScrollSpeed", defaultScrollSpeed);
        f.set("general.smoothProgressBar", smoothProgressBar);
        f.set("general.tooltipPos", tooltipPos);
        f.set("general.escRestoreLastText", escRestoreLastText);
        f.set("general.useDarkThemeByDefault", useDarkThemeByDefault);
        f.set("tooltip.replaceVanillaTooltips", replaceVanillaTooltips);
        f.set("tooltip.modNameFormat", modNameFormat);
        f.set("debug.guiDebugMode", guiDebugMode);
        f.set("debug.enableTestGuis", enableTestGuis);
        f.set("debug.enableTestOverlays", enableTestOverlays);
        f.save();
    }

    /** One-time import of legacy Forge {@code modularui.cfg} into {@code modularui.toml}. */
    private static void migrateLegacyCfgIfNeeded(Path targetToml, cc.sirrus.modernconfig.api.ConfigFormat format)
            throws IOException {
        if (Files.isRegularFile(targetToml)) {
            return;
        }
        Path legacyCfg = targetToml.getParent().resolve("modularui.cfg");
        if (!Files.isRegularFile(legacyCfg)) {
            return;
        }
        Map<String, String> legacy = parseSimpleForgeCfg(Files.readAllLines(legacyCfg, StandardCharsets.UTF_8));
        if (legacy.isEmpty()) {
            return;
        }
        StringBuilder toml = new StringBuilder();
        toml.append("# Migrated automatically from legacy modularui.cfg\n\n");
        toml.append("[general]\n");
        if (legacy.containsKey("defaultScrollSpeed")) {
            toml.append("defaultScrollSpeed = ")
                    .append(ConfigValueParser.parseInt(legacy.get("defaultScrollSpeed"), 30, 1, 100)).append('\n');
        }
        if (legacy.containsKey("smoothProgressBar")) {
            toml.append("smoothProgressBar = ").append(Boolean.parseBoolean(legacy.get("smoothProgressBar"))).append('\n');
        }
        if (legacy.containsKey("tooltipPos")) {
            RichTooltip.Pos pos = ConfigValueParser.parseEnum(legacy.get("tooltipPos"),
                    RichTooltip.Pos.class, RichTooltip.Pos.NEXT_TO_MOUSE);
            toml.append("tooltipPos = \"").append(pos.name()).append("\"\n");
        }
        if (legacy.containsKey("escRestoreLastText")) {
            toml.append("escRestoreLastText = ").append(Boolean.parseBoolean(legacy.get("escRestoreLastText"))).append('\n');
        }
        if (legacy.containsKey("useDarkThemeByDefault")) {
            toml.append("useDarkThemeByDefault = ").append(Boolean.parseBoolean(legacy.get("useDarkThemeByDefault"))).append('\n');
        }
        toml.append("\n[tooltip]\n");
        if (legacy.containsKey("replaceVanillaTooltips")) {
            toml.append("replaceVanillaTooltips = ").append(Boolean.parseBoolean(legacy.get("replaceVanillaTooltips"))).append('\n');
        }
        if (legacy.containsKey("modNameFormat")) {
            String escaped = legacy.get("modNameFormat").replace("\\", "\\\\").replace("\"", "\\\"");
            toml.append("modNameFormat = \"").append(escaped).append("\"\n");
        }
        toml.append("\n[debug]\n");
        if (legacy.containsKey("guiDebugMode")) {
            toml.append("guiDebugMode = ").append(Boolean.parseBoolean(legacy.get("guiDebugMode"))).append('\n');
        }
        if (legacy.containsKey("enableTestGuis")) {
            toml.append("enableTestGuis = ").append(Boolean.parseBoolean(legacy.get("enableTestGuis"))).append('\n');
        }
        if (legacy.containsKey("enableTestOverlays")) {
            toml.append("enableTestOverlays = ").append(Boolean.parseBoolean(legacy.get("enableTestOverlays"))).append('\n');
        }
        Files.createDirectories(targetToml.getParent());
        Files.write(targetToml, toml.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static Map<String, String> parseSimpleForgeCfg(List<String> lines) {
        Map<String, String> values = new LinkedHashMap<>();
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("{") || trimmed.startsWith("}")) {
                continue;
            }
            int colon = trimmed.indexOf(':');
            int eq = trimmed.indexOf('=');
            if (colon > 0 && eq > colon) {
                String key = trimmed.substring(colon + 1, eq).trim();
                String val = trimmed.substring(eq + 1).trim();
                values.put(key, val);
            }
        }
        return values;
    }
}
