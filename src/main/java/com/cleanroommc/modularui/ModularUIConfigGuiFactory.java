package com.cleanroommc.modularui;

import cc.sirrus.modernconfig.api.ConfigFile;
import cc.sirrus.modernconfig.schema.ConfigSchema;
import cc.sirrus.modernconfig.ui.screen.ModernConfigGuiFactory;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Forge Mod List Config GUI factory opening ModularUI's modern configuration screen. */
@SideOnly(Side.CLIENT)
public final class ModularUIConfigGuiFactory extends ModernConfigGuiFactory {
    @Override
    protected ConfigSchema schema() {
        return ModularUIConfig.schema();
    }

    @Override
    protected ConfigFile configFile() {
        return ModularUIConfig.file();
    }

    @Override
    protected Runnable onSave() {
        return ModularUIConfig::syncFromFile;
    }
}
