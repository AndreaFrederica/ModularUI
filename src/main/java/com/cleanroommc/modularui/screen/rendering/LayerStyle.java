package com.cleanroommc.modularui.screen.rendering;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Immutable computed group effects. Parsed at style time, never in the draw loop. */
public final class LayerStyle {
    private static final Pattern FUNCTION = Pattern.compile("([a-z-]+)\\(\\s*([-+]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+))(px|%|deg)?\\s*\\)");
    public static final LayerStyle NONE = new LayerStyle(false, 1, Collections.emptyList());
    public final boolean isolated;
    public final float opacity;
    final List<Filter> filters;

    enum Kind {
        BLUR(0), BRIGHTNESS(1), CONTRAST(2), GRAYSCALE(3), SATURATE(4), INVERT(5), SEPIA(6), HUE_ROTATE(7), OPACITY(8);
        final int shaderId;
        Kind(int shaderId) { this.shaderId = shaderId; }
    }
    static final class Filter {
        final Kind kind;
        final float value;
        Filter(Kind kind, float value) { this.kind = kind; this.value = value; }
    }

    private LayerStyle(boolean isolated, float opacity, List<Filter> filters) {
        this.isolated = isolated;
        this.opacity = opacity;
        this.filters = filters;
    }

    public boolean enabled() { return isolated || opacity < 1 || !filters.isEmpty(); }
    public int filterCount() { return filters.size(); }
    public LayerStyle isolate(boolean value) { return new LayerStyle(value, opacity, filters); }
    public LayerStyle opacity(float value) {
        if (!Float.isFinite(value)) throw new IllegalArgumentException("Non-finite opacity");
        return new LayerStyle(isolated, Math.max(0, Math.min(1, value)), filters);
    }

    public LayerStyle filter(String text) {
        String source = text.trim().toLowerCase(Locale.ROOT);
        if (source.equals("none")) return new LayerStyle(isolated, opacity, Collections.emptyList());
        List<Filter> chain = new ArrayList<>();
        Matcher matcher = FUNCTION.matcher(source);
        int start = 0;
        while (matcher.find()) {
            if (!source.substring(start, matcher.start()).trim().isEmpty() || chain.size() == 16)
                throw new IllegalArgumentException("Invalid filter chain");
            Kind kind = Kind.valueOf(matcher.group(1).replace('-', '_').toUpperCase(Locale.ROOT));
            float value = Float.parseFloat(matcher.group(2));
            String unit = matcher.group(3);
            if (!Float.isFinite(value) || (value < 0 && kind != Kind.HUE_ROTATE)) throw new IllegalArgumentException("Invalid filter value");
            if (kind == Kind.BLUR || kind == Kind.HUE_ROTATE) {
                if (!(kind == Kind.BLUR ? "px" : "deg").equals(unit) && !(unit == null && value == 0))
                    throw new IllegalArgumentException("Expected px or deg");
                value = kind == Kind.BLUR ? Math.min(value, 32) : (float) Math.toRadians(value % 360);
            } else {
                if ("%".equals(unit)) value /= 100;
                else if (unit != null) throw new IllegalArgumentException("Expected ratio or percent");
                value = Math.min(value, kind == Kind.CONTRAST || kind == Kind.BRIGHTNESS || kind == Kind.SATURATE ? 16 : 1);
            }
            chain.add(new Filter(kind, value));
            start = matcher.end();
        }
        if (chain.isEmpty() || start != source.length()) throw new IllegalArgumentException("Invalid filter chain");
        return new LayerStyle(isolated, opacity, Collections.unmodifiableList(chain));
    }
}
