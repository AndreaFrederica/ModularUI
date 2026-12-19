package cc.sirrus.modernconfig.ui.widget;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class HiddenLayoutTest {
    private void assertHidden(IWidget widget) {
        assertFalse(widget.isEnabled());
        assertTrue(widget.resizer().isXCalculated());
        assertTrue(widget.resizer().isYCalculated());
        assertFalse(widget.resizer().canRelayout(true));
        assertEquals(0, widget.getArea().h());
    }

    @Test void filteredThenRestored() {
        String original = SettingsSearch.query();
        try {
            SettingsSearch.query("missing");
            IWidget button = SettingsSearch.register(new ButtonWidget<>(), () -> "font");
            OptionsGrid grid = new OptionsGrid(0, 24, 0, true).filterBySearch(true).add(button);
            grid.getArea().set(0, 0, 300, 100);
            grid.layoutWidgets();
            assertHidden(button);
            SettingsSearch.query("");
            grid.layoutWidgets();
            assertEquals(24, button.getArea().h());
        } finally {
            SettingsSearch.query(original);
        }
    }

    @Test void collapsedThenExpanded() {
        Set<String> collapsed = new HashSet<>(Collections.singleton("mod"));
        SettingsTabs.Tab tab = new SettingsTabs.Tab(() -> "font", false, () -> {}).group("mod", "Mod", null);
        SettingsTabs tabs = new SettingsTabs(Collections.singletonList(tab), y -> {}, collapsed);
        tabs.getArea().set(0, 0, 140, 100);
        tabs.layoutWidgets();
        IWidget button = tabs.getChildren().get(1);
        assertHidden(button);
        collapsed.clear();
        tabs.layoutWidgets();
        assertTrue(button.isEnabled());
        assertEquals(18, button.getArea().h());
    }
}
