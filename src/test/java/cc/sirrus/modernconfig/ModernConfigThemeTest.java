package cc.sirrus.modernconfig;

import cc.sirrus.modernconfig.ui.widget.SettingsFrame;
import cc.sirrus.modernconfig.ui.widget.SettingsTheme;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ModernConfigThemeTest {
    @Test void sharedThemesShipInModularUi() {
        for (boolean sodium : new boolean[]{true, false}) {
            String id = SettingsTheme.id(sodium);
            assertNotNull(getClass().getResource("/assets/modularui/themes/" + id + ".json"), id);
        }
        assertNotEquals(SettingsTheme.SODIUM, SettingsTheme.LEGACY);
    }

    @Test void scaledLayoutsReserveFooterAndScrollbar() {
        for (int width : new int[]{320, 426, 640, 854, 1280}) {
            for (int height : new int[]{240, 336, 480, 720}) {
                for (boolean layers : new boolean[]{true, false}) {
                    SettingsFrame frame = new SettingsFrame(width, height, layers);
                    assertTrue(frame.viewWidth >= 180);
                    assertTrue(frame.viewX - frame.left >= 98);
                    assertEquals(width - frame.left, frame.viewX + frame.viewWidth);
                    assertEquals(frame.footerY - 6, frame.top + 26 + frame.body);
                    assertEquals(height - frame.top, frame.footerY + 20);
                }
            }
        }
    }
}
