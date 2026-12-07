package cc.sirrus.modernconfig.ui.screen;

import cc.sirrus.modernconfig.api.ConfigFile;
import cc.sirrus.modernconfig.schema.ConfigSchema;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.client.IModGuiFactory;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.Collections;
import java.util.Set;

/** Reusable Forge Mod List {@link IModGuiFactory} backed by {@link ModernConfigScreen}. */
@SideOnly(Side.CLIENT)
public abstract class ModernConfigGuiFactory implements IModGuiFactory {
    protected abstract ConfigSchema schema();

    protected abstract ConfigFile configFile();

    protected Runnable onSave() {
        return null;
    }

    @Override
    public void initialize(Minecraft minecraftInstance) {}

    @Override
    public boolean hasConfigGui() {
        return true;
    }

    @Override
    public GuiScreen createConfigGui(GuiScreen parentScreen) {
        return ModernConfigScreen.asGuiScreen(parentScreen,
                ModernConfigScreen.create(schema(), configFile(), onSave(), parentScreen));
    }

    @Override
    public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() {
        return Collections.emptySet();
    }
}
