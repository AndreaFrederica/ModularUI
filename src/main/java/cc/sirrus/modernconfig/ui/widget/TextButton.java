package cc.sirrus.modernconfig.ui.widget;

import java.util.function.Supplier;

public class TextButton extends SettingsButton<TextButton> {
    public TextButton(Supplier<String> label, boolean centered) {
        super(label, centered);
    }
}
