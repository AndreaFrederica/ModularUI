package cc.sirrus.modernconfig.ui.widget;

import com.cleanroommc.modularui.api.GuiAxis;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.layout.ILayoutWidget;
import com.cleanroommc.modularui.api.navigation.NavigationAction;
import com.cleanroommc.modularui.api.navigation.NavigationAxis;
import com.cleanroommc.modularui.api.navigation.NavigationInfo;
import com.cleanroommc.modularui.api.navigation.NavigationRole;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.SliderWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import net.minecraft.client.Minecraft;

import java.util.function.Supplier;

/** A dynamic label and slider assembled as one consistently sized settings control. */
public class LabeledSlider extends ParentWidget<LabeledSlider>
        implements ILayoutWidget, PreferredHeight {
    private final TextWidget label;
    private final SliderWidget slider;

    public LabeledSlider(Supplier<String> text, SliderWidget slider) {
        this.label = new TextWidget(IKey.dynamic(text)).alignment(Alignment.CenterLeft).color(0xA9B5C5);
        this.slider = slider;
        navigationInfo(NavigationInfo.builder(NavigationRole.GROUP).focusable(false).build());
        slider.navigationInfo(NavigationInfo.builder(NavigationRole.SLIDER)
                .label(text)
                .actions(NavigationAction.INCREMENT, NavigationAction.DECREMENT)
                .primaryAxis(NavigationAxis.HORIZONTAL)
                .build());
        child(label);
        child(slider);
    }

    @Override
    public int preferredHeight() {
        return Minecraft.getMinecraft().fontRenderer.FONT_HEIGHT + 3 + 6 + 20;
    }

    @Override
    public boolean layoutWidgets() {
        int labelHeight = Minecraft.getMinecraft().fontRenderer.FONT_HEIGHT + 3;
        SettingsLayout.place(label, 0, 0, getArea().w(), labelHeight);
        SettingsLayout.place(slider, 0, labelHeight + 6, getArea().w(), 20);
        if (getArea().h() <= 0) getArea().setSize(GuiAxis.Y, preferredHeight());
        return true;
    }
}
