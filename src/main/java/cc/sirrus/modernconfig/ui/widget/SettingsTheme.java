package cc.sirrus.modernconfig.ui.widget;

import com.cleanroommc.modularui.ModularUIConfig;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;

/** Resolve custom drawing from the active screen, not a global preview flag. */
public final class SettingsTheme {
    public static final String SODIUM = "modernconfig_sodium";
    public static final String LEGACY = "modernconfig_legacy";
    public static final int ACCENT = 0xFFE294A7;

    private SettingsTheme() {}

    public static boolean sodium() {
        return ModularUIConfig.settingsStyle == ModularUIConfig.SettingsStyle.SODIUM;
    }

    public static String id(boolean sodium) { return sodium ? SODIUM : LEGACY; }

    public static void save(boolean sodium) {
        ModularUIConfig.setSettingsStyle(sodium ? ModularUIConfig.SettingsStyle.SODIUM : ModularUIConfig.SettingsStyle.LEGACY);
    }

    public static boolean isSodium(ModularGuiContext context) {
        return SODIUM.equals(context.getTheme().getId());
    }
}
