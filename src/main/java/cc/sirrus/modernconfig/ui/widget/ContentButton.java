package cc.sirrus.modernconfig.ui.widget;

import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;

import java.util.function.Supplier;

/** Text button with a reusable right-side indicator. */
public class ContentButton extends TextButton {
    private final ButtonContent content;

    public ContentButton(Supplier<String> label, boolean centered, ButtonContent content) {
        super(label, centered);
        this.content = content;
    }

    @Override protected int rightInset() { return 22; }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        super.draw(context, widgetTheme);
        content.draw(this);
    }
}
