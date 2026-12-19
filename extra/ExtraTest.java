package cc.sirrus.muiextra;

import cc.sirrus.modernconfig.api.*;
import cc.sirrus.modernconfig.schema.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ExtraTest {
    enum Mode { FIRST, SECOND }
    private ConfigSchema schema() {
        return ConfigSchema.builder("qa", "Settings").category("main", "Main")
                .boolOption("enabled", false, "", "", false)
                .intOption("count", 1, 0, 5, "", "", false)
                .longOption("large", 0L, 0L, Long.MAX_VALUE, "", "", false)
                .floatOption("speed", 1f, 0f, 2f, "", "", false)
                .doubleOption("scale", 1d, 0d, 4d, "", "", false)
                .stringOption("name", "old", "", "", false)
                .stringListOption("items", Collections.emptyList(), "", "", false)
                .enumOption("mode", Mode.class, Mode.FIRST, "", "", false)
                .colorOption("accent", 0xff000000, true, "", "", false).endCategory().build();
    }
    private ConfigFile open(Path root) { return ModernConfigApi.builder("qa").directory(root).fileName("qa.toml").open(); }
    @Test void typedValuesPersist(@TempDir Path root) {
        try (ConfigFile file = open(root)) {
            ConfigDraft d = new ConfigDraft(schema(), file);
            d.cycle("enabled"); d.cycle("mode"); d.edit("count", "4"); d.edit("large", Long.toString(Long.MAX_VALUE));
            d.edit("speed", "0.25"); d.edit("scale", "1.5"); d.edit("name", "case"); d.edit("items", "red;blue"); d.edit("accent", "#FF112233");
            d.save();
        }
        try (ConfigFile file = open(root)) {
            ConfigDraft d = new ConfigDraft(schema(), file);
            assertEquals("true", d.get("enabled")); assertEquals("SECOND", d.get("mode")); assertEquals("4", d.get("count"));
            assertEquals(Long.toString(Long.MAX_VALUE), d.get("large")); assertEquals("0.25", d.get("speed")); assertEquals("1.5", d.get("scale"));
            assertEquals("case", d.get("name")); assertEquals("#FF112233", d.get("accent"));
            assertEquals(Arrays.asList("red","blue"), file.getStringList("items", Collections.emptyList()));
        }
    }
    @Test void invalidInputCannotPartiallyApply(@TempDir Path root) {
        try (ConfigFile file = open(root)) {
            ConfigDraft d = new ConfigDraft(schema(), file);
            d.cycle("enabled"); d.edit("count", "6");
            assertThrows(IllegalArgumentException.class, d::save);
            assertFalse(file.contains("enabled")); d.discard(); assertEquals("false",d.get("enabled"));
            d.edit("speed", "NaN"); assertThrows(IllegalArgumentException.class, d::save);
            d.defaults(); assertEquals("1.0",d.get("speed"));
        }
    }
    @Test void protocolIdentity() {
        MuiProtocolPlan plan = MuiProtocolXmlParser.parse("<protocol id='qa:screen' schema-version='1'><handler key='state' type='value' version='1'/><slot key='input' type='item' version='1' ordinal='0'/></protocol>");
        assertTrue(plan.matches(MuiProtocolPlan.builder("qa:screen",1).handler("state","value",1).slot("input","item",1,0).build()));
        assertFalse(plan.matches(MuiProtocolPlan.builder("qa:screen",2).handler("state","value",1).slot("input","item",1,0).build()));
    }
    @Test void captureReleasedWhenRemoved() {
        try (MuiDocument doc = new MuiDocument()) {
            MuiElement root = MuiXmlParser.parse("<panel><button/></panel>", doc);
            MuiElement child = root.querySelector("button");
            child.setPointerCapture(1); assertTrue(child.hasPointerCapture(1));
            child.remove(); assertFalse(child.hasPointerCapture(1));
        }
    }
}
