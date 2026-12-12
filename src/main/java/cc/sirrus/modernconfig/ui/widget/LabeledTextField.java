package cc.sirrus.modernconfig.ui.widget;

import com.cleanroommc.modularui.api.layout.ILayoutWidget;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.cleanroommc.modularui.utils.Alignment;
import net.minecraft.client.Minecraft;
import com.cleanroommc.modularui.api.navigation.NavigationAction;
import com.cleanroommc.modularui.api.navigation.NavigationInfo;
import com.cleanroommc.modularui.api.navigation.NavigationRole;

/** A settings-form field with a consistently styled label above the editor. */
public class LabeledTextField extends ParentWidget<LabeledTextField>
        implements ILayoutWidget, PreferredHeight {
    private static final int EDITOR_HEIGHT = 18;
    private static final int BOTTOM_PADDING = 8;
    private final TextWidget label;
    private final String text;
    private String visibleText;
    private boolean inline;
    private final TextFieldWidget field;

    public LabeledTextField(String text, TextFieldWidget field) {
        this.text = this.visibleText = text;
        this.label = new TextWidget(IKey.dynamic(() -> visibleText)).alignment(Alignment.CenterLeft).color(0xA9B5C5);
        this.field = field;
        navigationInfo(NavigationInfo.builder(NavigationRole.GROUP).focusable(false).build());
        field.navigationInfo(NavigationInfo.builder(NavigationRole.TEXT_INPUT)
                .label(() -> text)
                .actions(NavigationAction.ACTIVATE, NavigationAction.BEGIN_EDIT,
                        NavigationAction.END_EDIT)
                .build());
        child(label);
        child(field);
        SettingsSearch.register(this, () -> text, "text", "field");
    }

    public void inline(boolean inline) {
        this.inline = inline;
        label.color(inline ? 0xFFFFFF : 0xA9B5C5);
    }

    @Override
    public int preferredHeight() {
        return Minecraft.getMinecraft().fontRenderer.FONT_HEIGHT + 3 + 4 + EDITOR_HEIGHT + BOTTOM_PADDING;
    }

    @Override
    public boolean layoutWidgets() {
        int width = getArea().w();
        if (inline) {
            int split = width / 2;
            visibleText = Minecraft.getMinecraft().fontRenderer.trimStringToWidth(text, Math.max(1, split - 10));
            SettingsLayout.place(label, 5, 0, split - 10, EDITOR_HEIGHT);
            SettingsLayout.place(field, split, 0, width - split, EDITOR_HEIGHT);
            return true;
        }
        visibleText = text;
        int labelHeight = Minecraft.getMinecraft().fontRenderer.FONT_HEIGHT + 3;
        SettingsLayout.place(label, 0, 0, width, labelHeight);
        SettingsLayout.place(field, 0, labelHeight + 4, width,
                Math.max(EDITOR_HEIGHT, getArea().h() - labelHeight - 4 - BOTTOM_PADDING));
        return true;
    }
}
