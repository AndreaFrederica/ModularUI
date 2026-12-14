package com.cleanroommc.modularui.widget;

import com.cleanroommc.modularui.screen.rendering.DepthMode;
import com.cleanroommc.modularui.screen.rendering.LayerStyle;
import com.cleanroommc.modularui.api.GuiAxis;
import com.cleanroommc.modularui.api.layout.IViewport;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.widget.sizer.ResizeNode;
import com.cleanroommc.modularui.widgets.layout.IExpander;

import net.minecraft.client.renderer.GlStateManager;

import com.google.common.base.Joiner;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Contract;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;

@ApiStatus.Internal
class InternalWidgetTree {

    @Contract("_,_,_,_,false -> !null")
    @SuppressWarnings("unchecked")
    static <T extends IWidget> T findChildAt(IWidget parent, Class<T> type, String[] path, int index, boolean nullable) {
        String current = path[index];
        boolean isLast = index == path.length - 1;
        for (IWidget widget : parent.getChildren()) {
            if (widget.isName(current)) {
                if (isLast) {
                    if (!widget.isType(type)) {
                        throw new ClassCastException("Found widget at '" +
                                Joiner.on('/').join(Arrays.copyOfRange(path, 0, index + 1)) + "' with type '" +
                                widget.getClass().getName() + "', but expected type '" + type.getName() + "'.");
                    }
                    return (T) widget;
                }
                T result = findChildAt(widget, type, path, index + 1, nullable);
                if (result != null) return result;
            }
        }
        if (!nullable) {
            throw new NoSuchElementException("Expected to find widget at '" +
                    Joiner.on('/').join(Arrays.copyOfRange(path, 0, index + 1)) + "', but none was found.");
        }
        return null;
    }

    static void drawTree(IWidget parent, ModularGuiContext context, boolean ignoreEnabled, boolean drawBackground) {
        if (!parent.isEnabled() && !ignoreEnabled) return;
        if (parent.requiresResize()) {
            WidgetTree.resizeInternal(parent.resizer(), false);
        }

        context.pushMatrix();
        try {
            parent.transform(context);
            LayerStyle layer = parent.getLayerStyle();
            DepthMode mode = parent.getDepthMode();
            if (layer.enabled()) {
                int w = parent.getArea().w(), h = parent.getArea().h();
                // A flattened subtree starts a new space even inside a preserve-3d parent.
                context.drawLayer(layer, 0, 0, w, h, () -> context.drawDepth(
                        mode == DepthMode.PRESERVE_3D ? DepthMode.ISOLATED_3D : mode, 0, 0, w, h,
                        () -> drawTransformed(parent, context, ignoreEnabled, drawBackground)));
                return;
            }
            if (mode == DepthMode.AUTO) drawTransformed(parent, context, ignoreEnabled, drawBackground);
            else context.drawDepth(mode, 0, 0, parent.getArea().w(), parent.getArea().h(),
                    () -> drawTransformed(parent, context, ignoreEnabled, drawBackground));
        } finally {
            context.popMatrix();
        }
    }

    private static void drawTransformed(IWidget parent, ModularGuiContext context, boolean ignoreEnabled, boolean drawBackground) {
        float alpha = parent.getPanel().getAlpha();
        IViewport viewport = parent instanceof IViewport ? (IViewport) parent : null;
        boolean canBeSeen = parent.canBeSeen(context);

        if (canBeSeen) {
            GlStateManager.pushMatrix();
            try {
                context.applyToOpenGl();
                GlStateManager.color(1f, 1f, 1f, alpha);
                WidgetThemeEntry<?> theme = parent.getWidgetTheme(parent.getPanel().getTheme());
                if (drawBackground) parent.drawBackground(context, theme);
                parent.draw(context, theme);
                parent.drawOverlay(context, theme);
                if (viewport != null) {
                    GlStateManager.color(1f, 1f, 1f, alpha);
                    viewport.preDraw(context, false);
                }
            } finally {
                GlStateManager.popMatrix();
            }
        }
        if (viewport == null) {
            drawChildren(parent, context, ignoreEnabled);
            return;
        }
        context.pushViewport(viewport, parent.getArea());
        try {
            viewport.transformChildren(context);
            if (canBeSeen) viewportHook(viewport, context, true, true);
            try {
                drawChildren(parent, context, ignoreEnabled);
            } finally {
                if (canBeSeen) {
                    GlStateManager.color(1f, 1f, 1f, alpha);
                    viewportHook(viewport, context, false, true);
                }
            }
        } finally {
            context.popViewport(viewport);
            if (canBeSeen) viewportHook(viewport, context, false, false);
        }
    }

    private static void viewportHook(IViewport viewport, ModularGuiContext context, boolean before, boolean transformed) {
        GlStateManager.pushMatrix();
        try {
            context.applyToOpenGl();
            if (before) viewport.preDraw(context, transformed);
            else viewport.postDraw(context, transformed);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private static void drawChildren(IWidget parent, ModularGuiContext context, boolean ignoreEnabled) {
        List<IWidget> children = parent.getPaintChildren();
        // Keep NEA's separate background pass only for legacy siblings. An explicit layer paints atomically.
        boolean separate = children.size() > 1;
        for (IWidget child : children) {
            if (child.getLayerStyle().enabled() || child.getZIndex() != 0 || child.getDepthMode() != DepthMode.AUTO) {
                separate = false;
                break;
            }
        }
        if (separate) for (IWidget child : children) drawBackground(child, context, ignoreEnabled);
        for (IWidget child : children) drawTree(child, context, false, !separate);
    }

    static void drawBackground(IWidget parent, ModularGuiContext context, boolean ignoreEnabled) {
        if (!parent.isEnabled() && !ignoreEnabled) return;

        float alpha = parent.getPanel().getAlpha();

        context.pushMatrix();
        try {
            parent.transform(context);
            if (!parent.canBeSeen(context)) return;
            GlStateManager.pushMatrix();
            try {
                context.applyToOpenGl();
                GlStateManager.color(1f, 1f, 1f, alpha);
                parent.drawBackground(context, parent.getWidgetTheme(parent.getPanel().getTheme()));
            } finally {
                GlStateManager.popMatrix();
            }
        } finally {
            context.popMatrix();
        }
    }

    static void drawTreeForeground(IWidget parent, ModularGuiContext context) {
        if (!parent.isEnabled()) return;
        IViewport viewport = parent instanceof IViewport viewport1 ? viewport1 : null;
        context.pushMatrix();
        parent.transform(context);

        if (parent.canBeSeen(context)) {
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.enableBlend();
            parent.drawForeground(context);
        }

        List<IWidget> children = parent.getPaintChildren();
        if (!children.isEmpty()) {
            if (viewport != null) {
                context.pushViewport(viewport, parent.getArea());
                viewport.transformChildren(context);
            }
            children.forEach(widget -> drawTreeForeground(widget, context));
            if (viewport != null) context.popViewport(viewport);
        }
        context.popMatrix();
    }

    static boolean resize(ResizeNode resizer, boolean init, boolean onOpen, boolean isParentLayout) {
        boolean alreadyCalculated = false;
        // first try to resize this widget
        boolean isLayout = resizer.isLayout();
        if (init) {
            resizer.initResizing(onOpen);
            if (!isLayout) resizer.setLayoutDone(true);
        } else {
            // if this is not the first time check if this widget is already resized
            alreadyCalculated = resizer.isFullyCalculated(isParentLayout);
        }
        boolean selfFullyCalculated = resizer.isSelfFullyCalculated() || resizer.resize(isParentLayout);

        GuiAxis expandAxis = resizer instanceof IExpander expander ? expander.getExpandAxis() : null;
        // now resize all children and collect children which could not be fully calculated
        List<ResizeNode> anotherResize = Collections.emptyList();
        if (!resizer.areChildrenCalculated() && !resizer.getChildren().isEmpty()) {
            anotherResize = new ArrayList<>();
            for (ResizeNode child : resizer.getChildren()) {
                if (init) child.checkExpanded(expandAxis);
                if (!resize(child, init, onOpen, isLayout)) {
                    anotherResize.add(child);
                }
            }
        }

        boolean shouldLayout = init || !resizer.areChildrenCalculated() || !resizer.isLayoutDone();

        if (shouldLayout || !selfFullyCalculated) {
            boolean layoutSuccessful = true;
            // we need to keep track of which widgets are not yet fully calculated, so we can call onResized on those which later are
            // fully calculated
            BitSet state = getCalculatedState(anotherResize, isLayout);
            if (isLayout && shouldLayout) {
                layoutSuccessful = resizer.layoutChildren();
            }

            // post resize this widget if possible
            resizer.postResize();

            if (isLayout && shouldLayout) {
                layoutSuccessful &= resizer.postLayoutChildren();
                if (!selfFullyCalculated) resizer.postResize();
            }
            if (shouldLayout) resizer.setLayoutDone(layoutSuccessful);
            checkFullyCalculated(anotherResize, state, isLayout);
        }

        // now fully resize all children which needs it
        if (!anotherResize.isEmpty()) {
            for (int i = 0; i < anotherResize.size(); i++) {
                if (resize(anotherResize.get(i), false, onOpen, isLayout)) {
                    anotherResize.remove(i--);
                }
            }
        }
        resizer.setChildrenResized(anotherResize.isEmpty());
        selfFullyCalculated = resizer.isFullyCalculated(isParentLayout);

        if (selfFullyCalculated && !alreadyCalculated) resizer.onResized();

        return selfFullyCalculated;
    }

    private static BitSet getCalculatedState(List<ResizeNode> children, boolean isLayout) {
        if (children.isEmpty()) return null;
        BitSet state = new BitSet();
        for (int i = 0; i < children.size(); i++) {
            ResizeNode widget = children.get(i);
            if (widget.isFullyCalculated(isLayout)) {
                state.set(i);
            }
        }
        return state;
    }

    private static void checkFullyCalculated(List<ResizeNode> children, BitSet state, boolean isLayout) {
        if (children.isEmpty() || state == null) return;
        int j = 0;
        for (int i = 0; i < children.size(); i++) {
            ResizeNode widget = children.get(i);
            if (!state.get(j) && widget.isFullyCalculated(isLayout)) {
                widget.onResized();
                state.set(j);
                children.remove(i--);
            }
            j++;
        }
    }
}
