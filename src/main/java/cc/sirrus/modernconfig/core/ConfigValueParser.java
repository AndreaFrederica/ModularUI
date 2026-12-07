package cc.sirrus.modernconfig.core;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Shared validation, clamping, color, enum, and list parsing helpers. */
public final class ConfigValueParser {
    private ConfigValueParser() {}

    public static int parseInt(String value, int fallback, int min, int max) {
        if (value == null) return clamp(fallback, min, max);
        try {
            return clamp(Integer.parseInt(value.trim()), min, max);
        } catch (NumberFormatException e) {
            return clamp(fallback, min, max);
        }
    }

    public static long parseLong(String value, long fallback, long min, long max) {
        if (value == null) return clamp(fallback, min, max);
        try {
            return clamp(Long.parseLong(value.trim()), min, max);
        } catch (NumberFormatException e) {
            return clamp(fallback, min, max);
        }
    }

    public static float parseFloat(String value, float fallback, float min, float max) {
        if (value == null) return clamp(fallback, min, max);
        try {
            float parsed = Float.parseFloat(value.trim());
            if (!Float.isFinite(parsed)) return clamp(fallback, min, max);
            return clamp(parsed, min, max);
        } catch (NumberFormatException e) {
            return clamp(fallback, min, max);
        }
    }

    public static double parseDouble(String value, double fallback, double min, double max) {
        if (value == null) return clamp(fallback, min, max);
        try {
            double parsed = Double.parseDouble(value.trim());
            if (!Double.isFinite(parsed)) return clamp(fallback, min, max);
            return clamp(parsed, min, max);
        } catch (NumberFormatException e) {
            return clamp(fallback, min, max);
        }
    }

    /**
     * Parses a color from a Number or hex string (#RGB, #RRGGBB, #AARRGGBB, 0xRRGGBB, 0xAARRGGBB).
     * Six-digit hex strings default to full alpha (0xFF000000).
     */
    public static int parseColor(Object value, int fallback) {
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        if (!(value instanceof String)) {
            return fallback;
        }
        String raw = ((String) value).trim();
        if (raw.isEmpty()) return fallback;
        if (raw.startsWith("#")) {
            raw = raw.substring(1);
        } else if (raw.startsWith("0x") || raw.startsWith("0X")) {
            raw = raw.substring(2);
        }
        try {
            if (raw.length() == 3) {
                int r = Integer.parseInt(raw.substring(0, 1), 16);
                int g = Integer.parseInt(raw.substring(1, 2), 16);
                int b = Integer.parseInt(raw.substring(2, 3), 16);
                return 0xFF000000 | (r * 17 << 16) | (g * 17 << 8) | (b * 17);
            }
            if (raw.length() == 6) {
                return 0xFF000000 | (int) Long.parseLong(raw, 16);
            }
            if (raw.length() == 8) {
                return (int) Long.parseLong(raw, 16);
            }
        } catch (NumberFormatException ignored) {
            return fallback;
        }
        return fallback;
    }

    /** Formats an ARGB integer as {@code #AARRGGBB} or {@code #RRGGBB}. */
    public static String formatColor(int argb, boolean includeAlpha) {
        if (includeAlpha) {
            return String.format(Locale.ROOT, "#%08X", argb);
        }
        return String.format(Locale.ROOT, "#%06X", argb & 0xFFFFFF);
    }

    /** Case-insensitive enum lookup supporting hyphen/underscore normalization. */
    public static <E extends Enum<E>> E parseEnum(Object value, Class<E> enumClass, E fallback) {
        if (value == null) return fallback;
        if (enumClass.isInstance(value)) return enumClass.cast(value);
        String name = value.toString().trim();
        if (name.isEmpty()) return fallback;
        String normalized = name.replace('-', '_');
        for (E constant : enumClass.getEnumConstants()) {
            if (constant.name().equalsIgnoreCase(name) || constant.name().equalsIgnoreCase(normalized)) {
                return constant;
            }
        }
        return fallback;
    }

    /** Splits a comma- or semicolon-delimited string into deduplicated trimmed entries. */
    public static List<String> parseDelimitedList(String value) {
        Set<String> items = new LinkedHashSet<>();
        if (value != null) {
            for (String part : value.split("[,;]")) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) {
                    items.add(trimmed);
                }
            }
        }
        return new ArrayList<>(items);
    }

    public static String joinDelimitedList(List<String> items) {
        return items == null || items.isEmpty() ? "" : String.join(", ", items);
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static long clamp(long value, long min, long max) {
        return Math.max(min, Math.min(max, value));
    }

    public static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
