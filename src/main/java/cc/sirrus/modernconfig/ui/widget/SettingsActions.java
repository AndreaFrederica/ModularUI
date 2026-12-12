package cc.sirrus.modernconfig.ui.widget;

import com.cleanroommc.modularui.api.layout.ILayoutWidget;
import com.cleanroommc.modularui.widget.ParentWidget;
import net.minecraft.client.resources.I18n;

/** Reusable action strip. Apply commits without closing, Confirm commits and exits. */
public final class SettingsActions extends ParentWidget<SettingsActions> implements ILayoutWidget {
    private final TextButton cancel, apply, confirm;

    public SettingsActions(Runnable cancel, Runnable apply, Runnable confirm) {
        this(cancel, apply, confirm, () -> true);
    }

    public SettingsActions(Runnable cancel, Runnable apply, Runnable confirm, java.util.function.BooleanSupplier dirty) {
        child(this.cancel = button("gui.cancel", cancel));
        child(this.apply = new TextButton(() -> I18n.format("modernconfig.apply"), true) {
            @Override protected int textColor() { return dirty.getAsBoolean() ? 0xFFFFFF : 0x888888; }
            @Override public void drawBackground(com.cleanroommc.modularui.screen.viewport.ModularGuiContext context,
                    com.cleanroommc.modularui.theme.WidgetThemeEntry<?> theme) {
                if (dirty.getAsBoolean()) super.drawBackground(context, theme);
                else net.minecraft.client.gui.Gui.drawRect(0, 0, getArea().w(), getArea().h(), 0x66000000);
            }
        }.onMousePressed(mouse -> {
            if (mouse != 0 || !dirty.getAsBoolean()) return false;
            apply.run();
            return true;
        }));
        child(this.confirm = button("modernconfig.confirm", confirm));
    }

    private static TextButton button(String key, Runnable action) {
        return new TextButton(() -> I18n.format(key), true).onMousePressed(mouse -> {
            if (mouse != 0) return false;
            action.run();
            return true;
        });
    }

    public static int preferredWidth(int available) { return Math.min(203, Math.max(0, available)); }

    @Override public boolean layoutWidgets() {
        int width = getArea().w(), h = getArea().h();
        int slot = Math.max(0, (width - 8) / 3);
        SettingsLayout.place(cancel, 0, 0, slot, h);
        SettingsLayout.place(apply, slot + 4, 0, slot, h);
        SettingsLayout.place(confirm, 2 * slot + 8, 0, width - 2 * slot - 8, h);
        return true;
    }
}
