package cc.sirrus.modernconfig.ui.widget;

import com.cleanroommc.modularui.api.layout.ILayoutWidget;
import com.cleanroommc.modularui.widget.ParentWidget;

import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Platform;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import java.util.Set;
import java.util.HashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import com.cleanroommc.modularui.widget.ScrollWidget;
import com.cleanroommc.modularui.api.navigation.NavigationAction;
import com.cleanroommc.modularui.api.navigation.NavigationAxis;
import com.cleanroommc.modularui.api.navigation.NavigationInfo;
import com.cleanroommc.modularui.api.navigation.NavigationRole;

/** Reusable vertical settings-tab navigation with one selected route. */
public class SettingsTabs extends ParentWidget<SettingsTabs> implements ILayoutWidget {
    private static final int ROW_HEIGHT = 24;
    private static final int GAP = 4;
    private final List<CategoryButton> buttons = new ArrayList<>();
    private final List<ModHeader> headers = new ArrayList<>();
    private final boolean grouped;
    private int height;
    private int selectedTop;
    private int selectedGroupTop;
    private final List<Tab> tabs;
    private final Set<String> collapsed;

    public SettingsTabs(List<Tab> tabs, IntConsumer scrollListener) {
        this(tabs, scrollListener, new HashSet<>());
    }

    public SettingsTabs(List<Tab> tabs, IntConsumer scrollListener, Set<String> collapsed) {
        this.tabs = tabs;
        this.collapsed = collapsed;
        navigationInfo(NavigationInfo.builder(NavigationRole.TAB_LIST)
                .group("settings.tabs")
                .primaryAxis(NavigationAxis.VERTICAL)
                .focusable(false)
                .build());
        grouped = !tabs.isEmpty() && tabs.get(0).group != null;
        int order = 0;
        int accent = 0;
        int groupIndex = 0;
        for (Tab tab : tabs) {
            CategoryButton button = new CategoryButton(tab.label, tab.selected);
            ModHeader header = null;
            if (tab.group != null) {
                accent = ModHeader.COLORS[groupIndex++ % ModHeader.COLORS.length];
                header = new ModHeader(tab.group, tab.groupName, tab.icon, accent);
                header.navigationInfo(NavigationInfo.builder(NavigationRole.BUTTON).label(() -> tab.groupName == null ? tab.group : tab.groupName)
                        .group("settings.tabs").order(order++).actions(NavigationAction.ACTIVATE).build());
                header.onMousePressed(mouse -> {
                    if (mouse != 0) return false;
                    if (!collapsed.add(tab.group)) collapsed.remove(tab.group);
                    arrange(true);
                    if (getParent() instanceof ScrollablePane) {
                        ScrollablePane pane = (ScrollablePane) getParent();
                        pane.resizeContent(height, initialScroll(pane.getScrollY(), pane.getArea().h()));
                        scrollListener.accept(pane.getScrollY());
                    }
                    return true;
                });
                child(header);
            }
            headers.add(header);
            if (grouped) button.groupAccent(accent);
            button.navigationInfo(NavigationInfo.builder(NavigationRole.TAB)
                    .label(tab.label)
                    .actions(NavigationAction.ACTIVATE)
                    .group("settings.tabs")
                    .order(order++)
                    .primaryAxis(NavigationAxis.VERTICAL)
                    .build());
            button.onMousePressed(mouseButton -> {
                if (!button.isEnabled()) return false;
                if (getParent() instanceof ScrollWidget) {
                    ScrollWidget<?> scroll = (ScrollWidget<?>) getParent();
                    scrollListener.accept(scroll.getScrollArea().getScrollY().getScroll());
                }
                tab.action.run();
                return true;
            });
            buttons.add(button);
            child(button);
        }
        arrange(false);
    }

    public int preferredHeight() { return height; }

    public int initialScroll(int previous, int viewport) {
        int row = grouped ? 18 : ROW_HEIGHT;
        if (viewport <= 0) return previous;
        if (grouped && previous == 0 && selectedGroupTop > 0) previous = selectedGroupTop;
        return Math.max(selectedTop + row - viewport, Math.min(previous, selectedTop));
    }

    @Override public boolean layoutWidgets() {
        arrange(true);
        return true;
    }

    private void arrange(boolean place) {
        int y = 0, groupTop = 0;
        boolean hidden = false;
        for (int i = 0; i < buttons.size(); i++) {
            ModHeader header = headers.get(i);
            if (header != null) {
                if (y > 0) y += 4;
                groupTop = y;
                hidden = collapsed.contains(tabs.get(i).group);
                header.folded = hidden;
                if (place) SettingsLayout.place(header, 0, y, getArea().w(), 22);
                y += 22;
            }
            if (tabs.get(i).selected.getAsBoolean()) {
                selectedTop = hidden ? groupTop : y;
                selectedGroupTop = groupTop;
            }
            buttons.get(i).setEnabled(!hidden);
            if (hidden) {
                if (place) SettingsLayout.place(buttons.get(i), 0, y, getArea().w(), 0);
                continue;
            }
            if (place) SettingsLayout.place(buttons.get(i), 0, y, getArea().w(), grouped ? 18 : ROW_HEIGHT);
            y += grouped ? 18 : ROW_HEIGHT + GAP;
        }
        height = y;
    }

    private static final class ModHeader extends ButtonWidget<ModHeader> {
        private boolean folded;
        private static final int[] COLORS = {0xFFE294A7, 0xFFE7C882, 0xFF83D8D1, 0xFFB3ADFF};
        private final int accent;
        private final String name, version;
        private final ResourceLocation icon;

        ModHeader(String id, String title, ResourceLocation logo, int accent) {
            this.accent = accent;
            ModContainer mod = Loader.instance().getIndexedModList().get(id);
            name = title != null ? title : mod == null ? id : mod.getName();
            version = mod == null ? "" : mod.getVersion();
            icon = logo;
        }

        @Override public void draw(ModularGuiContext context, WidgetThemeEntry<?> theme) {
            Minecraft mc = Minecraft.getMinecraft();
            Gui.drawRect(0, 0, getArea().w(), 22, 0xBD000000);
            if (icon != null) {
                GlStateManager.color(1, 1, 1, 1);
                GlStateManager.enableBlend();
                mc.getTextureManager().bindTexture(icon);
                Gui.drawModalRectWithCustomSizedTexture(4, 4, 0, 0, 14, 14, 14, 14);
            }
            Platform.setupDrawFont();
            int x = icon == null ? 6 : 22;
            int width = Math.max(1, getArea().w() - x - 14);
            int end = getArea().w() - 7;
            Gui.drawRect(end - 3, 10, end + 4, 11, accent);
            if (folded) Gui.drawRect(end, 7, end + 1, 14, accent);
            mc.fontRenderer.drawString(mc.fontRenderer.trimStringToWidth(name, width), x, version.isEmpty() ? 7 : 2, accent);
            mc.fontRenderer.drawString(mc.fontRenderer.trimStringToWidth(version, width), x, 12, 0xFFBBBBBB);
        }
    }

    public static final class Tab {
        private String group, groupName;
        private ResourceLocation icon;

        public Tab group(String modId, String name, ResourceLocation icon) {
            this.group = modId;
            this.groupName = name;
            this.icon = icon;
            return this;
        }

        public final java.util.function.Supplier<String> label;
        public final java.util.function.BooleanSupplier selected;
        public final Runnable action;
        public Tab(java.util.function.Supplier<String> label, boolean selected, Runnable action) {
            this(label, () -> selected, action);
        }
        public Tab(java.util.function.Supplier<String> label, java.util.function.BooleanSupplier selected, Runnable action) {
            this.label = label; this.selected = selected; this.action = action;
        }
    }
}
