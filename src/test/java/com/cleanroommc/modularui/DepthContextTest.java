package com.cleanroommc.modularui;

import com.cleanroommc.modularui.api.dom.MuiDocument;
import com.cleanroommc.modularui.api.layout.IViewport;
import com.cleanroommc.modularui.markup.MuiXmlParser;
import com.cleanroommc.modularui.screen.rendering.DepthMode;
import com.cleanroommc.modularui.screen.rendering.LayerStyle;
import com.cleanroommc.modularui.screen.viewport.GuiViewportStack;
import com.cleanroommc.modularui.style.MuiCssStylesheetParser;
import com.cleanroommc.modularui.style.MuiStyleApplier;
import com.cleanroommc.modularui.utils.HoveredWidgetList;
import com.cleanroommc.modularui.utils.ObjectList;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class DepthContextTest {
    @BeforeAll static void bootstrap() { Bootstrap.perform(); }

    @Test void styleRemovalRestoresJavaPolicy() {
        var node = MuiXmlParser.parse("<mui:container xmlns:mui='urn:mui' id='scene'/>", new MuiDocument());
        var style = MuiCssStylesheetParser.parse("#scene { depth-context: isolated-3d; z-index: 9; }");
        var widget = new ParentWidget<>().depthMode(DepthMode.PRESERVE_3D).zIndex(-1);
        var applier = new MuiStyleApplier();
        applier.apply(node, widget, style.compute(node));
        assertEquals(DepthMode.ISOLATED_3D, widget.getDepthMode());
        assertEquals(9, widget.getZIndex());
        applier.remove(node, widget);
        assertEquals(DepthMode.PRESERVE_3D, widget.getDepthMode());
        assertEquals(-1, widget.getZIndex());
    }

    @Test void hitTestingTracksStablePaintOrderWithoutChangingLayout() {
        var parent = new ParentWidget<>();
        var a = new ButtonWidget<>();
        var b = new ButtonWidget<>();
        var c = new ButtonWidget<>();
        for (var widget : Arrays.asList(a, b, c)) {
            widget.getArea().set(0, 0, 20, 20);
            parent.child(widget);
        }
        assertSame(parent.getChildren(), parent.getPaintChildren());
        a.zIndex(5);
        assertEquals(Arrays.asList(b, c, a), parent.getPaintChildren());
        assertSame(a, top(parent));
        b.depthMode(DepthMode.OVERLAY).zIndex(-10);
        assertEquals(Arrays.asList(c, a, b), parent.getPaintChildren());
        assertSame(b, top(parent));
        assertEquals(Arrays.asList(a, b, c), parent.getChildren());
    }

    @Test void layerCssAndJavaBaselineAreIndependent() {
        var node = MuiXmlParser.parse("<mui:container xmlns:mui='urn:mui' id='card'/>", new MuiDocument());
        var style = MuiCssStylesheetParser.parse("#card { isolation: isolate; opacity: 45%; filter: blur(2px) saturate(125%) hue-rotate(-45deg); }");
        var widget = new ParentWidget<>().opacity(.3f).filter("sepia(1)");
        var original = widget.getLayerStyle();
        var applier = new MuiStyleApplier();
        applier.apply(node, widget, style.compute(node));
        assertTrue(widget.getLayerStyle().isolated);
        assertEquals(.45f, widget.getLayerStyle().opacity, .0001f);
        assertEquals(3, widget.getLayerStyle().filterCount());
        applier.apply(node, widget, MuiCssStylesheetParser.parse("#card { filter: none; opacity: 1; }").compute(node));
        assertFalse(widget.getLayerStyle().enabled());
        applier.remove(node, widget);
        assertSame(original, widget.getLayerStyle());
    }

    @Test void filtersRejectInvalidChainsAndBoundCost() {
        assertFalse(LayerStyle.NONE.enabled());
        assertTrue(LayerStyle.NONE.isolate(true).enabled());
        assertEquals(0f, LayerStyle.NONE.opacity(-1).opacity);
        assertEquals(1f, LayerStyle.NONE.opacity(2).opacity);
        assertThrows(IllegalArgumentException.class, () -> LayerStyle.NONE.opacity(Float.NaN));
        for (String invalid : Arrays.asList("blur(-1px)", "brightness(1px)", "blur(1%)", "grayscale(1) unknown(1)",
                "contrast(NaN)", "hue-rotate(25px)", "blur(1px) garbage", "url(file)", String.join(" ", java.util.Collections.nCopies(17, "invert(1)")))) {
            assertThrows(IllegalArgumentException.class, () -> LayerStyle.NONE.filter(invalid));
        }
        assertEquals(9, LayerStyle.NONE.filter("blur(1px) contrast(125%) brightness(1) saturate(1) hue-rotate(180deg) "
                + "invert(100%) opacity(.25) grayscale(.5) sepia(0)").filterCount());
    }

    private static Object top(ParentWidget<?> parent) {
        var stack = new GuiViewportStack();
        stack.pushMatrix();
        var hits = new HoveredWidgetList(ObjectList.create());
        IViewport.getChildrenAt(parent, stack, hits, 5, 5);
        return hits.peek();
    }
}
