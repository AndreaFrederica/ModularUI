package cc.sirrus.modernconfig.ui.widget;

import net.minecraft.client.gui.Gui;

import java.util.function.Supplier;

/** Compact on/off indicator for a settings row. */
public class ToggleIndicator implements ButtonContent {
    private final Supplier<Boolean> selected;

    public ToggleIndicator(Supplier<Boolean> selected) {
        this.selected = selected;
    }

    @Override
    public void draw(TextButton button) {
        draw(button.getArea().w(), button.getArea().h(), SettingsTheme.isSodium(button.getContext()));
    }

    public void draw(int width, int height, boolean sodium) {
        int size = Math.min(12, Math.max(8, height - 8));
        int x = width - size - 6;
        int y = (height - size) / 2;
        if (sodium) {
            boolean on = selected.get();
            int color = on ? SettingsTheme.ACCENT : 0xFFFFFFFF;
            Gui.drawRect(x, y, x + size, y + 1, color);
            Gui.drawRect(x, y + size - 1, x + size, y + size, color);
            Gui.drawRect(x, y + 1, x + 1, y + size - 1, color);
            Gui.drawRect(x + size - 1, y + 1, x + size, y + size - 1, color);
            if (on) Gui.drawRect(x + 2, y + 2, x + size - 2, y + size - 2, color);
            return;
        }
        int border = selected.get() ? 0xFF00DCE8 : 0xFFE0E0E0;
        Gui.drawRect(x, y, x + size, y + size, border);
        Gui.drawRect(x + 2, y + 2, x + size - 2, y + size - 2, 0xFF090909);
        if (selected.get()) Gui.drawRect(x + 4, y + 4, x + size - 4, y + size - 4, 0xFF00DCE8);
    }
}
