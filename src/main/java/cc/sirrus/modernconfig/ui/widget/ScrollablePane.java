package cc.sirrus.modernconfig.ui.widget;

import com.cleanroommc.modularui.api.layout.ILayoutWidget;
import com.cleanroommc.modularui.api.navigation.NavigationAction;
import com.cleanroommc.modularui.api.navigation.NavigationAxis;
import com.cleanroommc.modularui.api.navigation.NavigationInfo;
import com.cleanroommc.modularui.api.navigation.NavigationRole;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.widget.ScrollWidget;
import com.cleanroommc.modularui.widget.scroll.VerticalScrollData;

/** Reusable scroll viewport that restores its initial position exactly once. */
public class ScrollablePane extends ScrollWidget<ScrollablePane> implements ILayoutWidget {
    private final IWidget content;
    private int contentWidth;
    private int contentHeight;
    private boolean restored;
    private int lastWindowScrollY = Integer.MIN_VALUE;
    private int lastWindowHeight = Integer.MIN_VALUE;

    public ScrollablePane(IWidget content) {
        super(new VerticalScrollData());
        this.content = content;
        navigationInfo(NavigationInfo.builder(NavigationRole.SCROLL_VIEW)
                .actions(NavigationAction.SCROLL_UP, NavigationAction.SCROLL_DOWN)
                .primaryAxis(NavigationAxis.VERTICAL)
                .focusable(false)
                .build());
        child(content);
    }

    public ScrollWidget<?> widget() {
        return this;
    }

    public void layout(int x, int y, int width, int height, int contentWidth, int contentHeight) {
        this.contentWidth = Math.max(0, contentWidth);
        this.contentHeight = Math.max(0, contentHeight);
        SettingsLayout.place(this, x, y, width, height);
    }

    @Override
    public boolean layoutWidgets() {
        int width = Math.min(contentWidth, Math.max(0, getArea().w()));
        SettingsLayout.place(content, 0, 0, width, contentHeight);
        getScrollArea().getScrollY().setScrollSize(contentHeight);
        syncVisibleWindow(true);
        return true;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        syncVisibleWindow(false);
    }

    @Override
    public void preDraw(ModularGuiContext context, boolean transformed) {
        if (!transformed) {
            syncVisibleWindow(false);
        }
        super.preDraw(context, transformed);
    }

    private void syncVisibleWindow(boolean force) {
        if (!(content instanceof VirtualWindow)) return;
        int scrollY = getScrollY();
        int viewportHeight = Math.max(0, getArea().h());
        if (!force && scrollY == lastWindowScrollY && viewportHeight == lastWindowHeight) {
            return;
        }
        lastWindowScrollY = scrollY;
        lastWindowHeight = viewportHeight;
        ((VirtualWindow) content).updateVisibleWindow(scrollY, scrollY + viewportHeight);
    }

    public void restoreScrollOnce(int scrollY) {
        if (!restored) {
            getScrollArea().getScrollY().scrollTo(getScrollArea(), scrollY);
            restored = true;
            syncVisibleWindow(true);
        }
    }
}
