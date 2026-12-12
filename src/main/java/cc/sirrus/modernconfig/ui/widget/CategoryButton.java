package cc.sirrus.modernconfig.ui.widget;

import com.cleanroommc.modularui.api.navigation.NavigationAction;
import com.cleanroommc.modularui.api.navigation.NavigationAxis;
import com.cleanroommc.modularui.api.navigation.NavigationInfo;
import com.cleanroommc.modularui.api.navigation.NavigationRole;

import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import net.minecraft.client.gui.Gui;
import java.util.function.Supplier;

/** Navigation-rail button with the shared selected-page treatment. */
public class CategoryButton extends TextButton {
    private int accent;
    private final java.util.function.BooleanSupplier selected;

    public CategoryButton(Supplier<String> label, java.util.function.BooleanSupplier selected) {
        super(label, false);
        this.selected = selected;
        active(selected);
        navigationInfo(NavigationInfo.builder(NavigationRole.TAB)
                .label(label)
                .actions(NavigationAction.ACTIVATE)
                .group("settings.tabs")
                .primaryAxis(NavigationAxis.VERTICAL)
                .build());
    }

    void groupAccent(int color) { accent = color; }

    @Override public void drawBackground(ModularGuiContext context,
                                         WidgetThemeEntry<?> theme) {
        if (accent == 0) {
            super.drawBackground(context, theme);
            return;
        }
        Gui.drawRect(0, 0, getArea().w(), getArea().h(), isHovering() ? 0xAF333744 : 0x98000000);
        if (selected.getAsBoolean()) Gui.drawRect(0, 0, 2, getArea().h(), accent);
    }

    @Override protected int textColor() {
        return accent == 0 || isHovering() ? 0xFFFFFF : selected.getAsBoolean() ? accent : ((accent & 0xFEFEFE) >> 1) + 0x444444;
    }

    @Override
    protected int textInset() {
        return 12;
    }
}
