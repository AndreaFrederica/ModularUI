package cc.sirrus.modernconfig.ui.screen;

import cc.sirrus.modernconfig.api.ConfigFile;
import cc.sirrus.modernconfig.api.ConfigLayer;
import cc.sirrus.modernconfig.api.ConfigStorage;
import cc.sirrus.modernconfig.core.ConfigValueParser;
import cc.sirrus.modernconfig.schema.ConfigCategory;
import cc.sirrus.modernconfig.schema.ConfigOption;
import cc.sirrus.modernconfig.schema.ConfigSchema;
import cc.sirrus.modernconfig.ui.widget.ColorPickerButton;
import cc.sirrus.modernconfig.ui.widget.ContentButton;
import cc.sirrus.modernconfig.ui.widget.DecimalSlider;
import cc.sirrus.modernconfig.ui.widget.DoubleValue;
import cc.sirrus.modernconfig.ui.widget.LabeledTextField;
import cc.sirrus.modernconfig.ui.widget.LayerSwitchPill;
import cc.sirrus.modernconfig.ui.widget.OptionDropdown;
import cc.sirrus.modernconfig.ui.widget.OptionsGrid;
import cc.sirrus.modernconfig.ui.widget.ScrollablePane;
import cc.sirrus.modernconfig.ui.widget.SectionDivider;
import cc.sirrus.modernconfig.ui.widget.SettingsLayout;
import cc.sirrus.modernconfig.ui.widget.SettingsSearch;
import cc.sirrus.modernconfig.ui.widget.StringValue;
import cc.sirrus.modernconfig.ui.widget.TextButton;
import cc.sirrus.modernconfig.ui.widget.ToggleIndicator;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.layout.ILayoutWidget;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.Rectangle;
import com.cleanroommc.modularui.factory.ClientGUI;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Schema-driven modern configuration screen built on ModularUI and {@code cc.sirrus.modernconfig.ui.widget}.
 * Maintains a local draft so Cancel discards changes and Save persists & applies them atomically.
 */
@SideOnly(Side.CLIENT)
public final class ModernConfigScreen {
    private static final int BACKDROP = 0xDC0B1017;
    private static final int HEADER_BG = 0xE6111822;
    private static final int BUTTON_BG = 0xB0000000;
    private static final int BUTTON_HOVER = 0xB8333333;
    private static final int ACCENT_BG = 0xCC0D6E7A;
    private static final int ACCENT_HOVER = 0xEE118A99;

    private ModernConfigScreen() {}

    public static ModularScreen create(ConfigSchema schema, ConfigFile file, Runnable onSave, GuiScreen parent) {
        return create(schema, file, onSave, parent, true);
    }

    public static ModularScreen create(ConfigSchema schema, ConfigFile file, Runnable onSave,
                                       GuiScreen parent, boolean pausesGame) {
        Map<String, Object> draft = new LinkedHashMap<>();
        for (ConfigCategory cat : schema.categories()) {
            for (ConfigOption<?> opt : cat.options()) {
                draft.put(opt.key(), opt.readFrom(file));
            }
        }
        ScaledResolution sr = new ScaledResolution(Minecraft.getMinecraft());
        int panelW = Math.max(320, Math.min(640, sr.getScaledWidth() - 32));
        int panelH = Math.max(220, Math.min(420, sr.getScaledHeight() - 32));

        ModularPanel panel = ModularPanel.defaultPanel(schema.ownerId() + "_config", panelW, panelH)
                .background(new Rectangle().color(BACKDROP));

        RootLayout root = new RootLayout(schema, file, draft, onSave, panel, parent);
        root.sizeRel(1f, 1f);
        panel.child(root);

        ModularScreen screen = new ModularScreen(schema.ownerId(), panel);
        screen.openParentOnClose(parent != null);
        screen.pausesGame(pausesGame);
        return screen;
    }

    public static void open(ConfigSchema schema, ConfigFile file, Runnable onSave, GuiScreen parent) {
        open(schema, file, onSave, parent, true);
    }

    public static void open(ConfigSchema schema, ConfigFile file, Runnable onSave,
                            GuiScreen parent, boolean pausesGame) {
        ClientGUI.open(create(schema, file, onSave, parent, pausesGame));
    }

    /** Wraps a {@link ModularScreen} as a Forge {@link GuiScreen} for {@code IModGuiFactory}. */
    public static GuiScreen asGuiScreen(GuiScreen parent, ModularScreen screen) {
        return new ForgeConfigBridge(parent, screen);
    }

    private static String localize(String key, String fallback) {
        if (key == null || key.isEmpty()) return fallback;
        String translated = I18n.format(key);
        return translated.equals(key) ? fallback : translated;
    }

    private static String humanizeKey(String key) {
        int dot = key.lastIndexOf('.');
        String leaf = dot >= 0 ? key.substring(dot + 1) : key;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < leaf.length(); i++) {
            char c = leaf.charAt(i);
            if (i == 0) {
                out.append(Character.toUpperCase(c));
            } else if (c == '_' || c == '-') {
                out.append(' ');
            } else if (Character.isUpperCase(c) && Character.isLowerCase(leaf.charAt(i - 1))) {
                out.append(' ').append(c);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static final class RootLayout extends ParentWidget<RootLayout> implements ILayoutWidget {
        private final ConfigSchema schema;
        private final ConfigFile file;
        private final Map<String, Object> draft;
        private final TextWidget title;
        private final TextFieldWidget searchField;
        private final LayerSwitchPill layerSwitch;
        private final OptionsGrid grid;
        private final ScrollablePane scroll;
        private final TextButton cancelButton;
        private final TextButton saveButton;

        private RootLayout(ConfigSchema schema, ConfigFile file, Map<String, Object> draft,
                           Runnable onSave, ModularPanel panel, GuiScreen parent) {
            this.schema = schema;
            this.file = file;
            this.draft = draft;
            SettingsSearch.query("");

            String titleText = localize(schema.titleKey(), humanizeKey(schema.ownerId()) + " Settings");
            this.title = new TextWidget(IKey.str(titleText))
                    .alignment(Alignment.CenterLeft)
                    .color(0xFFE6ECF3);
            this.title.background(new Rectangle().color(HEADER_BG));

            this.searchField = new TextFieldWidget()
                    .hintText(localize("modernconfig.search.hint", "Search..."))
                    .value(new StringValue(
                            SettingsSearch::query,
                            q -> {
                                SettingsSearch.query(q);
                                relayoutSubtree(this);
                            }));

            if (file.storage() == ConfigStorage.LAYERED) {
                this.layerSwitch = new LayerSwitchPill(
                        file::activeLayer,
                        nextLayer -> {
                            file.activeLayer(nextLayer);
                            reloadDraftFromFile();
                        },
                        file::pathFor);
            } else {
                this.layerSwitch = null;
            }

            this.grid = new OptionsGrid(240, 26, 6, true).filterBySearch(true);
            populateOptions(schema, draft);
            this.scroll = new ScrollablePane(grid);

            this.cancelButton = new TextButton(() -> localize("gui.cancel", "Cancel"), true)
                    .background(new Rectangle().color(BUTTON_BG))
                    .hoverBackground(new Rectangle().color(BUTTON_HOVER))
                    .onMousePressed(btn -> {
                        SettingsSearch.query("");
                        panel.closeIfOpen();
                        if (parent != null) Minecraft.getMinecraft().displayGuiScreen(parent);
                        return true;
                    });

            this.saveButton = new TextButton(() -> localize("gui.done", "Save & Apply"), true)
                    .background(new Rectangle().color(ACCENT_BG))
                    .hoverBackground(new Rectangle().color(ACCENT_HOVER))
                    .onMousePressed(btn -> {
                        commitDraft(schema, file, draft, onSave);
                        SettingsSearch.query("");
                        panel.closeIfOpen();
                        if (parent != null) Minecraft.getMinecraft().displayGuiScreen(parent);
                        return true;
                    });

            child(title);
            child(searchField);
            if (layerSwitch != null) child(layerSwitch);
            child(scroll);
            child(cancelButton);
            child(saveButton);
        }

        private void reloadDraftFromFile() {
            for (ConfigCategory cat : schema.categories()) {
                for (ConfigOption<?> opt : cat.options()) {
                    draft.put(opt.key(), opt.readFrom(file));
                }
            }
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        private void populateOptions(ConfigSchema schema, Map<String, Object> draft) {
            for (ConfigCategory cat : schema.categories()) {
                String catTitle = localize(cat.titleKey(), humanizeKey(cat.id()));
                grid.add(new SectionDivider(catTitle, 1));
                for (ConfigOption<?> opt : cat.options()) {
                    String baseLabel = localize(opt.translationKey(), humanizeKey(opt.key()));
                    String displayLabel = opt.requiresRestart() ? baseLabel + " *" : baseLabel;
                    switch (opt.type()) {
                        case BOOLEAN: {
                            ContentButton toggle = new ContentButton(
                                    () -> displayLabel,
                                    false,
                                    new ToggleIndicator(() -> Boolean.TRUE.equals(draft.get(opt.key()))));
                            toggle.background(new Rectangle().color(BUTTON_BG))
                                    .hoverBackground(new Rectangle().color(BUTTON_HOVER))
                                    .onMousePressed(btn -> {
                                        boolean cur = Boolean.TRUE.equals(draft.get(opt.key()));
                                        draft.put(opt.key(), !cur);
                                        return true;
                                    });
                            if (!opt.comment().isEmpty()) {
                                toggle.tooltip(t -> t.addLine(opt.comment()));
                            }
                            SettingsSearch.register(toggle, () -> displayLabel, opt.key(), opt.comment());
                            grid.add(toggle);
                            break;
                        }
                        case INT:
                        case LONG:
                        case FLOAT:
                        case DOUBLE: {
                            boolean integral = opt.type() == cc.sirrus.modernconfig.schema.ConfigOptionType.INT
                                    || opt.type() == cc.sirrus.modernconfig.schema.ConfigOptionType.LONG;
                            double min = opt.min() != null ? opt.min().doubleValue() : 0.0;
                            double max = opt.max() != null ? opt.max().doubleValue() : 100.0;
                            DecimalSlider slider = new DecimalSlider(
                                    () -> displayLabel,
                                    () -> {
                                        Number n = (Number) draft.get(opt.key());
                                        if (n == null) return "0";
                                        return integral ? String.valueOf(n.longValue())
                                                : String.format(Locale.ROOT, "%.2f", n.doubleValue());
                                    });
                            slider.bounds(min, max).value(new DoubleValue(
                                    () -> {
                                        Number n = (Number) draft.get(opt.key());
                                        return n == null ? min : n.doubleValue();
                                    },
                                    val -> {
                                        switch (opt.type()) {
                                            case INT:
                                                draft.put(opt.key(), (int) Math.round(val));
                                                break;
                                            case LONG:
                                                draft.put(opt.key(), Math.round(val));
                                                break;
                                            case FLOAT:
                                                draft.put(opt.key(), val.floatValue());
                                                break;
                                            default:
                                                draft.put(opt.key(), val);
                                                break;
                                        }
                                    }));
                            if (!opt.comment().isEmpty()) {
                                slider.tooltip(t -> t.addLine(opt.comment()));
                            }
                            SettingsSearch.register(slider, () -> displayLabel, opt.key(), opt.comment());
                            grid.add(slider);
                            break;
                        }
                        case ENUM: {
                            Class<Enum> enumCls = (Class<Enum>) opt.enumClass();
                            List<String> names = new ArrayList<>();
                            for (Enum<?> constant : enumCls.getEnumConstants()) {
                                names.add(constant.name());
                            }
                            OptionDropdown dropdown = new OptionDropdown(
                                    opt.key(),
                                    () -> displayLabel,
                                    () -> String.valueOf(draft.get(opt.key())),
                                    selected -> draft.put(opt.key(),
                                            ConfigValueParser.parseEnum(selected, enumCls, (Enum) opt.defaultValue())),
                                    names,
                                    ModernConfigScreen::humanizeKey,
                                    false);
                            dropdown.background(new Rectangle().color(BUTTON_BG))
                                    .hoverBackground(new Rectangle().color(BUTTON_HOVER));
                            if (!opt.comment().isEmpty()) {
                                dropdown.tooltip(t -> t.addLine(opt.comment()));
                            }
                            SettingsSearch.register(dropdown, () -> displayLabel, opt.key(), opt.comment());
                            grid.add(dropdown);
                            break;
                        }
                        case COLOR: {
                            ColorPickerButton picker = new ColorPickerButton(
                                    opt.key(),
                                    () -> displayLabel,
                                    () -> {
                                        Number n = (Number) draft.get(opt.key());
                                        return n == null ? 0xFFFFFFFF : n.intValue();
                                    },
                                    color -> draft.put(opt.key(), color),
                                    opt.includeAlpha(),
                                    null);
                            picker.background(new Rectangle().color(BUTTON_BG))
                                    .hoverBackground(new Rectangle().color(BUTTON_HOVER));
                            if (!opt.comment().isEmpty()) {
                                picker.tooltip(t -> t.addLine(opt.comment()));
                            }
                            SettingsSearch.register(picker, () -> displayLabel, opt.key(), opt.comment());
                            grid.add(picker);
                            break;
                        }
                        case STRING:
                        case STRING_LIST: {
                            boolean isList = opt.type() == cc.sirrus.modernconfig.schema.ConfigOptionType.STRING_LIST;
                            TextFieldWidget field = new TextFieldWidget()
                                    .value(new StringValue(
                                            () -> {
                                                Object v = draft.get(opt.key());
                                                if (isList && v instanceof List) {
                                                    return ConfigValueParser.joinDelimitedList((List<String>) v);
                                                }
                                                return v == null ? "" : v.toString();
                                            },
                                            str -> draft.put(opt.key(),
                                                    isList ? ConfigValueParser.parseDelimitedList(str) : str)));
                            LabeledTextField labeled = new LabeledTextField(displayLabel, field);
                            if (!opt.comment().isEmpty()) {
                                labeled.tooltip(t -> t.addLine(opt.comment()));
                            }
                            SettingsSearch.register(labeled, () -> displayLabel, opt.key(), opt.comment());
                            grid.add(labeled);
                            break;
                        }
                    }
                }
            }
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        private static void commitDraft(ConfigSchema schema, ConfigFile file,
                                        Map<String, Object> draft, Runnable onSave) {
            for (ConfigCategory cat : schema.categories()) {
                for (ConfigOption opt : cat.options()) {
                    Object val = draft.get(opt.key());
                    if (val != null) {
                        opt.writeTo(file, val);
                    }
                }
            }
            file.save();
            if (onSave != null) {
                onSave.run();
            }
        }

        private static void relayoutSubtree(IWidget widget) {
            if (widget == null) return;
            if (widget instanceof ILayoutWidget) {
                ((ILayoutWidget) widget).layoutWidgets();
            }
            for (IWidget child : widget.getChildren()) {
                relayoutSubtree(child);
            }
        }

        @Override
        public boolean layoutWidgets() {
            int w = getArea().w();
            int h = getArea().h();
            int headerH = 26;
            int footerH = 32;
            int pad = 10;

            int rightCursor = w - pad;
            if (layerSwitch != null) {
                int pillW = Math.min(138, Math.max(96, w / 4));
                rightCursor -= pillW;
                SettingsLayout.place(layerSwitch, rightCursor, 4, pillW, 18);
                rightCursor -= 6;
            }
            int searchW = Math.min(130, Math.max(76, w / 4));
            rightCursor -= searchW;
            SettingsLayout.place(searchField, rightCursor, 4, searchW, 18);
            SettingsLayout.place(title, pad, 0, Math.max(40, rightCursor - pad - 6), headerH);

            int contentW = Math.max(0, w - pad * 2);
            int contentH = Math.max(0, h - headerH - footerH - pad);
            int preferredH = Math.max(contentH, grid.preferredHeight(contentW - 8));
            scroll.layout(pad, headerH + 4, contentW, contentH, Math.max(0, contentW - 8), preferredH);

            int btnW = 96;
            int btnH = 20;
            int btnY = Math.max(headerH + 4, h - footerH + 6);
            SettingsLayout.place(saveButton, Math.max(pad, w - pad - btnW), btnY, btnW, btnH);
            SettingsLayout.place(cancelButton, Math.max(pad, w - pad - btnW * 2 - 8), btnY, btnW, btnH);
            return true;
        }
    }

    private static final class ForgeConfigBridge extends GuiScreen {
        private final GuiScreen parent;
        private final ModularScreen screen;
        private boolean opened;

        private ForgeConfigBridge(GuiScreen parent, ModularScreen screen) {
            this.parent = parent;
            this.screen = screen;
        }

        @Override
        public void initGui() {
            if (!opened) {
                opened = true;
                ClientGUI.open(screen);
            } else {
                Minecraft.getMinecraft().displayGuiScreen(parent);
            }
        }
    }
}
