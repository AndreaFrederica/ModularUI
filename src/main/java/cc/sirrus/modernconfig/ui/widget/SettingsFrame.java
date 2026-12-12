package cc.sirrus.modernconfig.ui.widget;

import com.cleanroommc.modularui.api.widget.IWidget;

/** Common Sodium geometry, in scaled GUI pixels. The rail reserves a separate scrollbar lane. */
public final class SettingsFrame {
    public final int left, top, inner, body, viewX, viewWidth, footerY;
    private final int rail, pill;

    public SettingsFrame(int width, int height, boolean layers) {
        left = Math.max(6, Math.min(52, width / 19));
        top = Math.max(6, Math.min(22, height / 21));
        inner = Math.max(0, width - 2 * left);
        body = Math.max(0, height - 2 * top - 52);
        rail = Math.max(88, Math.min(164, inner / 4));
        pill = layers ? Math.min(132, Math.max(96, inner / 4)) : 0;
        viewX = left + rail + 10;
        viewWidth = Math.max(0, inner - rail - 10);
        footerY = height - top - 20;
    }

    public void layout(IWidget search, IWidget layers, ScrollablePane sidebar, int tabsHeight) {
        if (layers != null) SettingsLayout.place(layers, left + inner - pill, top, pill, 20);
        SettingsLayout.place(search, left, top, inner - (pill == 0 ? 0 : pill + 4), 20);
        sidebar.layout(left, top + 26, rail + 8, body, rail, tabsHeight);
    }
}
