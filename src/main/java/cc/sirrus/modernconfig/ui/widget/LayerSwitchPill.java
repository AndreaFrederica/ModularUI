package cc.sirrus.modernconfig.ui.widget;

import cc.sirrus.modernconfig.api.ConfigLayer;
import com.cleanroommc.modularui.api.navigation.INavigationActionHandler;
import com.cleanroommc.modularui.api.navigation.NavigationAction;
import com.cleanroommc.modularui.api.navigation.NavigationActionResult;
import com.cleanroommc.modularui.api.navigation.NavigationInfo;
import com.cleanroommc.modularui.api.navigation.NavigationRole;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.Rectangle;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Platform;
import com.cleanroommc.modularui.widget.Widget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.resources.I18n;
import org.jetbrains.annotations.NotNull;

import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Compact 3-segment slider-style pill for switching the active configuration layer:
 * {@link ConfigLayer#SYSTEM} | {@link ConfigLayer#PACK} | {@link ConfigLayer#USER}.
 */
public class LayerSwitchPill extends Widget<LayerSwitchPill> implements Interactable, INavigationActionHandler {
    private static final ConfigLayer[] LAYERS = {
            ConfigLayer.SYSTEM,
            ConfigLayer.PACK,
            ConfigLayer.USER
    };
    private static final int TRACK_BG = 0xC80D1520;
    private static final int BORDER_COLOR = 0x905B6F86;
    private static final int THUMB_SYSTEM = 0xDDD97706;
    private static final int THUMB_PACK = 0xDD7C3AED;
    private static final int THUMB_USER = 0xDD0099A8;
    private static final int TEXT_ACTIVE = 0xFFFFFFFF;
    private static final int TEXT_INACTIVE = 0xFFA6B4C4;

    private final Supplier<ConfigLayer> getter;
    private final Consumer<ConfigLayer> setter;
    private final Function<ConfigLayer, Path> pathResolver;
    private float animatedIndex;

    public LayerSwitchPill(Supplier<ConfigLayer> getter, Consumer<ConfigLayer> setter,
                           Function<ConfigLayer, Path> pathResolver) {
        this.getter = getter;
        this.setter = setter;
        this.pathResolver = pathResolver;
        this.animatedIndex = indexOf(getter.get());
        navigationInfo(NavigationInfo.builder(NavigationRole.CYCLE)
                .label(() -> "Config Layer: " + labelFor(getter.get()))
                .actions(NavigationAction.ACTIVATE, NavigationAction.INCREMENT, NavigationAction.DECREMENT)
                .build());
        tooltipDynamic(tooltip -> {
            ConfigLayer active = getter.get();
            tooltip.addLine(localize("modernconfig.layer.tooltip.header", "Config Layer: ") + labelFor(active));
            if (pathResolver != null) {
                Path p = pathResolver.apply(active);
                if (p != null) {
                    tooltip.addLine("§7" + p.getFileName());
                }
            }
            tooltip.addLine("§8" + localize("modernconfig.layer.tooltip.hint", "System < Pack < User"));
        });
    }

    @Override
    public @NotNull Result onMousePressed(int mouseButton) {
        if (mouseButton != 0 && mouseButton != 1) return Result.IGNORE;
        int w = Math.max(1, getArea().w());
        if (mouseButton == 1) {
            selectIndex((indexOf(getter.get()) + 1) % LAYERS.length);
            return Result.SUCCESS;
        }
        int relX = getContext().getMouseX();
        int idx = Math.max(0, Math.min(LAYERS.length - 1, (relX * LAYERS.length) / w));
        selectIndex(idx);
        return Result.SUCCESS;
    }

    @Override
    public NavigationActionResult onNavigationAction(NavigationAction action) {
        int cur = indexOf(getter.get());
        if (action == NavigationAction.ACTIVATE || action == NavigationAction.INCREMENT) {
            selectIndex((cur + 1) % LAYERS.length);
            return NavigationActionResult.CHANGED;
        }
        if (action == NavigationAction.DECREMENT) {
            selectIndex((cur + LAYERS.length - 1) % LAYERS.length);
            return NavigationActionResult.CHANGED;
        }
        return NavigationActionResult.IGNORED;
    }

    private void selectIndex(int idx) {
        ConfigLayer target = LAYERS[idx];
        if (target != getter.get()) {
            setter.accept(target);
        }
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().w();
        int h = getArea().h();
        if (w <= 2 || h <= 2) return;

        ConfigLayer active = getter.get();
        int targetIdx = indexOf(active);
        animatedIndex += (targetIdx - animatedIndex) * 0.35f;
        if (Math.abs(targetIdx - animatedIndex) < 0.01f) {
            animatedIndex = targetIdx;
        }

        // Outer border & track
        new Rectangle().color(BORDER_COLOR).cornerRadius(3).draw(context, 0, 0, w, h, widgetTheme.getTheme());
        new Rectangle().color(TRACK_BG).cornerRadius(2).draw(context, 1, 1, w - 2, h - 2, widgetTheme.getTheme());

        // Sliding active thumb
        float segW = (w - 4) / (float) LAYERS.length;
        int thumbX = 2 + Math.round(animatedIndex * segW);
        int thumbW = Math.max(4, Math.round(segW));
        new Rectangle().color(thumbColor(active)).cornerRadius(2)
                .draw(context, thumbX, 2, thumbW, Math.max(2, h - 4), widgetTheme.getTheme());

        // Segment labels
        Platform.setupDrawFont();
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        int textY = Math.max(0, (h - font.FONT_HEIGHT) / 2);
        for (int i = 0; i < LAYERS.length; i++) {
            String text = labelFor(LAYERS[i]);
            int segLeft = 2 + Math.round(i * segW);
            int maxW = Math.max(4, Math.round(segW) - 2);
            String visible = font.trimStringToWidth(text, maxW);
            int textX = segLeft + Math.max(0, (Math.round(segW) - font.getStringWidth(visible)) / 2);
            font.drawString(visible, textX, textY, i == targetIdx ? TEXT_ACTIVE : TEXT_INACTIVE);
        }
    }

    private static int thumbColor(ConfigLayer layer) {
        if (layer == ConfigLayer.SYSTEM) return THUMB_SYSTEM;
        if (layer == ConfigLayer.PACK) return THUMB_PACK;
        return THUMB_USER;
    }

    private static int indexOf(ConfigLayer layer) {
        if (layer == ConfigLayer.SYSTEM) return 0;
        if (layer == ConfigLayer.PACK) return 1;
        return 2;
    }

    public static String labelFor(ConfigLayer layer) {
        if (layer == ConfigLayer.SYSTEM) return localize("modernconfig.layer.system", "Sys");
        if (layer == ConfigLayer.PACK) return localize("modernconfig.layer.pack", "Pack");
        return localize("modernconfig.layer.user", "User");
    }

    private static String localize(String key, String fallback) {
        String translated = I18n.format(key);
        return translated.equals(key) ? fallback : translated;
    }
}
