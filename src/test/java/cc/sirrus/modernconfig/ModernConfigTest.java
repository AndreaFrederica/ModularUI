package cc.sirrus.modernconfig;

import cc.sirrus.modernconfig.api.ConfigDirectory;
import cc.sirrus.modernconfig.api.ConfigFile;
import cc.sirrus.modernconfig.api.ConfigFormat;
import cc.sirrus.modernconfig.api.ConfigLayer;
import cc.sirrus.modernconfig.api.ConfigStorage;
import cc.sirrus.modernconfig.api.MixinConfig;
import cc.sirrus.modernconfig.api.ModernConfigApi;
import cc.sirrus.modernconfig.schema.ConfigOption;
import cc.sirrus.modernconfig.schema.ConfigSchema;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ModernConfigTest {

    enum SampleMode {
        FAST,
        FANCY,
        ULTRA_HIGH
    }

    @Test
    void tomlRoundTripPreservesCommentsAndTypes(@TempDir Path tempDir) throws Exception {
        try (ConfigFile cfg = ModernConfigApi.builder("sample")
                .directory(tempDir)
                .fileName("sample.toml")
                .open()) {
            cfg.define("general.enabled", true, "Master toggle")
                    .define("general.scrollSpeed", 30, "Pixels per scroll")
                    .define("general.mode", SampleMode.ULTRA_HIGH, "Render mode")
                    .define("general.accent", "#FF336699", "Accent color")
                    .define("general.tags", Arrays.asList("a", "b"), "Tag list");
            cfg.save();

            assertTrue(cfg.getBoolean("general.enabled", false));
            assertEquals(30, cfg.getInt("general.scrollSpeed", 10, 1, 100));
            assertEquals(SampleMode.ULTRA_HIGH, cfg.getEnum("general.mode", SampleMode.class, SampleMode.FAST));
            assertEquals(0xFF336699, cfg.getColor("general.accent", 0));
            assertEquals(Arrays.asList("a", "b"), cfg.getStringList("general.tags", Collections.emptyList()));
        }

        String raw = new String(Files.readAllBytes(tempDir.resolve("sample.toml")), StandardCharsets.UTF_8);
        assertTrue(raw.contains("Master toggle"), "TOML comment should be written to disk");
        assertTrue(raw.contains("Pixels per scroll"), "TOML comment should be written to disk");
    }

    @Test
    void fullJson5SpecWorksOnJava8WithCommentsAndNestedArrays(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("gpu-profiles.json5");
        String json5 = "{\n"
                + "  // Top-level GPU/SoC hardware profile manifest\n"
                + "  $schema: 'https://sirrus.cc/schemas/gpu-profiles.json',\n"
                + "  /* Multiline\n"
                + "     comment */\n"
                + "  hexColor: 0x336699,\n"
                + "  maxBudget: Infinity,\n"
                + "  fallbackWeight: NaN,\n"
                + "  note: 'Line one \\\nLine two',\n"
                + "  profiles: [\n"
                + "    {\n"
                + "      id: 'adreno-7xx',\n"
                + "      match: {\n"
                + "        rendererRegex: 'Adreno \\\\(TM\\\\) 7\\\\d\\\\d',\n"
                + "        vendor: 'Qualcomm',\n"
                + "      },\n"
                + "      overrides: {\n"
                + "        useDirectMemory: false,\n"
                + "        chunkThreads: 4,\n"
                + "      },\n"
                + "    },\n"
                + "  ],\n"
                + "}\n";
        Files.write(file, json5.getBytes(StandardCharsets.UTF_8));

        try (ConfigFile cfg = ModernConfigApi.builder("actinium")
                .directory(tempDir)
                .fileName("gpu-profiles.json5")
                .open()) {
            assertEquals(ConfigFormat.JSON5, cfg.format());
            assertEquals("https://sirrus.cc/schemas/gpu-profiles.json", cfg.getString("$schema", ""));
            assertEquals(0x336699, cfg.getInt("hexColor", 0, 0, Integer.MAX_VALUE));
            assertEquals(Double.POSITIVE_INFINITY, ((Number) cfg.getValue("maxBudget", 0.0)).doubleValue());
            assertTrue(Double.isNaN(((Number) cfg.getValue("fallbackWeight", 0.0)).doubleValue()));
            assertEquals("Line one Line two", cfg.getString("note", ""));

            List<Map<String, Object>> profiles = cfg.getMapList("profiles");
            assertEquals(1, profiles.size());
            assertEquals("adreno-7xx", profiles.get(0).get("id"));

            cfg.define("meta.version", 2, "Manifest schema version");
            cfg.save();
        }

        String saved = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        assertTrue(saved.contains("Manifest schema version"), "JSON5 output should retain added comments");
        assertTrue(saved.contains("Top-level GPU/SoC hardware profile manifest"), "Existing JSON5 comments should survive round-trip");
    }

    @Test
    void strictJsonWritesValidJsonWithoutComments(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("strict.json");
        Files.write(file, "{ /* comment on read */ \"enabled\": true, \"count\": 7 }\n".getBytes(StandardCharsets.UTF_8));

        try (ConfigFile cfg = ModernConfigApi.builder("strict")
                .directory(tempDir)
                .fileName("strict.json")
                .open()) {
            assertEquals(ConfigFormat.JSON, cfg.format());
            assertTrue(cfg.getBoolean("enabled", false));
            assertEquals(7, cfg.getInt("count", 0, 0, 100));
            cfg.define("added", "ok", "Should not appear in strict JSON");
            cfg.save();
        }

        String saved = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        assertFalse(saved.contains("/*"), "Strict JSON must not emit block comments");
        assertFalse(saved.contains("//"), "Strict JSON must not emit line comments");
        assertTrue(saved.contains("\"added\": \"ok\""));
    }

    @Test
    void layeredStorageOverlaysPackAndPromotesUser(@TempDir Path tempDir) throws Exception {
        Path packFile = tempDir.resolve("pack-uie.toml");
        Files.write(packFile, "scrollSpeed = 45\nonlyInPack = \"yes\"\n".getBytes(StandardCharsets.UTF_8));

        try (ConfigFile cfg = ModernConfigApi.builder("uie")
                .directory(tempDir)
                .storage(ConfigStorage.LAYERED)
                .fileName("uie.toml")
                .open()) {
            assertEquals(45, cfg.getInt("scrollSpeed", 30, 1, 100));
            assertEquals("yes", cfg.getString("onlyInPack", "no"));
            assertFalse(cfg.containsUser("scrollSpeed"));

            cfg.set("scrollSpeed", 60).save();
            assertTrue(cfg.containsUser("scrollSpeed"));
            assertEquals(60, cfg.getInt("scrollSpeed", 30, 1, 100));

            cfg.promoteUserToPack();
        }

        String promoted = new String(Files.readAllBytes(packFile), StandardCharsets.UTF_8);
        assertTrue(promoted.contains("scrollSpeed = 60"));
    }

    @Test
    void threeTierSystemPackUserLayersResolveAndWriteIndependently(@TempDir Path tempDir) throws Exception {
        Path sysDir = tempDir.resolve("system");
        Path instDir = tempDir.resolve("instance");
        Files.createDirectories(sysDir);
        Files.createDirectories(instDir);

        Files.write(sysDir.resolve("modularui.toml"), "scrollSpeed = 15\nonlySys = \"sysVal\"\n".getBytes(StandardCharsets.UTF_8));
        Files.write(instDir.resolve("pack-modularui.toml"), "scrollSpeed = 40\n".getBytes(StandardCharsets.UTF_8));

        try (ConfigFile cfg = ModernConfigApi.builder("modularui")
                .directory(instDir)
                .systemDirectory(sysDir)
                .storage(ConfigStorage.LAYERED)
                .fileName("modularui.toml")
                .open()) {
            // USER layer sees USER -> PACK -> SYSTEM
            assertEquals(ConfigLayer.USER, cfg.activeLayer());
            assertEquals(40, cfg.getInt("scrollSpeed", 30, 1, 100));
            assertEquals("sysVal", cfg.getString("onlySys", "none"));

            // Editing USER layer writes only to instance/modularui.toml
            cfg.set("scrollSpeed", 75).save();
            assertEquals(75, cfg.getInt("scrollSpeed", 30, 1, 100));

            // Switching to PACK layer ignores USER override and writes to pack-modularui.toml
            cfg.activeLayer(ConfigLayer.PACK);
            assertEquals(40, cfg.getInt("scrollSpeed", 30, 1, 100));
            cfg.set("scrollSpeed", 50).save();

            // Switching to SYSTEM layer ignores PACK & USER and writes to system/modularui.toml
            cfg.activeLayer(ConfigLayer.SYSTEM);
            assertEquals(15, cfg.getInt("scrollSpeed", 30, 1, 100));
            cfg.set("scrollSpeed", 22).save();
        }

        assertTrue(new String(Files.readAllBytes(sysDir.resolve("modularui.toml")), StandardCharsets.UTF_8)
                .contains("scrollSpeed = 22"));
        assertTrue(new String(Files.readAllBytes(instDir.resolve("pack-modularui.toml")), StandardCharsets.UTF_8)
                .contains("scrollSpeed = 50"));
        assertTrue(new String(Files.readAllBytes(instDir.resolve("modularui.toml")), StandardCharsets.UTF_8)
                .contains("scrollSpeed = 75"));
    }

    @Test
    void mountedSubTableDelegatesToParent(@TempDir Path tempDir) {
        try (ConfigFile parent = ModernConfigApi.builder("nfr")
                .directory(tempDir)
                .fileName("neofontrender.toml")
                .open();
             ConfigFile mounted = ModernConfigApi.builder("addon_a")
                     .mountOn(parent, "extensions.addon_a")
                     .open()) {
            mounted.define("flag", true, "Addon flag").save();
            assertTrue(parent.getBoolean("extensions.addon_a.flag", false));
            assertTrue(mounted.getBoolean("flag", false));
        }
    }

    @Test
    void mixinConfigSupportsLazyWriteReadOnlyDiagnosticsAndFullNameOverride(@TempDir Path tempDir) throws Exception {
        Path path = tempDir.resolve("actinium-mixins.toml");
        Files.write(path, "[mixins]\n\"com.example.MixinAlpha\" = false\n".getBytes(StandardCharsets.UTF_8));

        try (MixinConfig mc = MixinConfig.openAt(path)) {
            assertFalse(mc.enabled("com.example.MixinAlpha"));
            assertTrue(mc.isEnabled("com.example.MixinDiagnosticOnly"));
            String before = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
            assertFalse(before.contains("MixinDiagnosticOnly"), "isEnabled must not write to disk");

            assertTrue(mc.enabled("com.example.MixinActive"));
            String after = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
            assertTrue(after.contains("MixinActive = true"), "enabled must lazily persist queried mixin");
        }
    }

    @Test
    void configDirectoryMergesLayeredJson5Manifests(@TempDir Path tempDir) throws Exception {
        Path packDir = tempDir.resolve("pack-actinium").resolve("hardware");
        Path userDir = tempDir.resolve("hardware");
        Files.createDirectories(packDir);
        Files.createDirectories(userDir);

        Files.write(packDir.resolve("10-pack.json5"),
                "{ rules: [ { id: 'pack-rule', vendor: 'AMD' } ], flags: { a: true, b: false } }\n"
                        .getBytes(StandardCharsets.UTF_8));
        Files.write(userDir.resolve("20-user.json5"),
                "{ rules: [ { id: 'user-rule', vendor: 'NVIDIA' } ], flags: { b: true } }\n"
                        .getBytes(StandardCharsets.UTF_8));

        Map<String, Object> defaultData = new LinkedHashMap<>();
        defaultData.put("rules", Collections.singletonList(Collections.singletonMap("id", "default-rule")));

        ConfigDirectory dir = ConfigDirectory.builder("actinium", "hardware")
                .baseDirectory(tempDir)
                .addDefault("builtin", defaultData)
                .load();

        assertEquals(3, dir.entries().size());
        List<?> rules = (List<?>) dir.merged().get("rules");
        assertEquals(3, rules.size());
        @SuppressWarnings("unchecked")
        Map<String, Object> flags = (Map<String, Object>) dir.merged().get("flags");
        assertEquals(Boolean.TRUE, flags.get("a"));
        assertEquals(Boolean.TRUE, flags.get("b"));
    }

    @Test
    void schemaAppliesDefaultsAndReloadListenerFires(@TempDir Path tempDir) {
        ConfigSchema schema = ConfigSchema.builder("modularui", "modularui.config.title")
                .category("general", "modularui.config.general")
                .intOption("scrollSpeed", 30, 1, 100, "Scroll speed", "modularui.config.scrollSpeed", false)
                .enumOption("mode", SampleMode.class, SampleMode.FANCY, "Mode", "modularui.config.mode", true)
                .colorOption("accent", 0xFF112233, true, "Accent", "modularui.config.accent", false)
                .endCategory()
                .build();

        AtomicInteger reloads = new AtomicInteger();
        try (ConfigFile cfg = ModernConfigApi.builder("modularui")
                .directory(tempDir)
                .fileName("modularui.toml")
                .open()) {
            cfg.addReloadListener(f -> reloads.incrementAndGet());
            schema.applyDefaults(cfg);
            cfg.save();

            @SuppressWarnings("unchecked")
            ConfigOption<Integer> scrollOpt = (ConfigOption<Integer>) schema.option("scrollSpeed");
            assertEquals(30, scrollOpt.readFrom(cfg));
            scrollOpt.writeTo(cfg, 55);
            cfg.save();
            cfg.reload();
            assertEquals(1, reloads.get());
            assertEquals(55, scrollOpt.readFrom(cfg));
        }
    }
}
