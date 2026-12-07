package cc.sirrus.modernconfig.schema;

import cc.sirrus.modernconfig.api.ConfigFile;
import cc.sirrus.modernconfig.core.ConfigValueParser;

import java.util.Collections;
import java.util.List;

/** Immutable metadata descriptor for one configuration option. Zero UI dependencies. */
public final class ConfigOption<T> {
    private final String key;
    private final ConfigOptionType type;
    private final T defaultValue;
    private final Number min;
    private final Number max;
    private final Class<?> enumClass;
    private final boolean includeAlpha;
    private final String comment;
    private final String translationKey;
    private final boolean requiresRestart;

    ConfigOption(String key, ConfigOptionType type, T defaultValue, Number min, Number max,
                 Class<?> enumClass, boolean includeAlpha, String comment,
                 String translationKey, boolean requiresRestart) {
        this.key = key;
        this.type = type;
        this.defaultValue = defaultValue;
        this.min = min;
        this.max = max;
        this.enumClass = enumClass;
        this.includeAlpha = includeAlpha;
        this.comment = comment == null ? "" : comment;
        this.translationKey = translationKey == null ? key : translationKey;
        this.requiresRestart = requiresRestart;
    }

    public String key() { return key; }
    public ConfigOptionType type() { return type; }
    public T defaultValue() { return defaultValue; }
    public Number min() { return min; }
    public Number max() { return max; }
    public Class<?> enumClass() { return enumClass; }
    public boolean includeAlpha() { return includeAlpha; }
    public String comment() { return comment; }
    public String translationKey() { return translationKey; }
    public boolean requiresRestart() { return requiresRestart; }

    /** Writes the default value and comment into {@code file} if absent. */
    public void defineIn(ConfigFile file) {
        Object serializedDefault = type == ConfigOptionType.COLOR && defaultValue instanceof Number
                ? ConfigValueParser.formatColor(((Number) defaultValue).intValue(), includeAlpha)
                : defaultValue;
        file.define(key, serializedDefault, comment);
    }

    /** Reads this option's typed value from {@code file}. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public T readFrom(ConfigFile file) {
        switch (type) {
            case BOOLEAN:
                return (T) Boolean.valueOf(file.getBoolean(key, (Boolean) defaultValue));
            case INT:
                return (T) Integer.valueOf(file.getInt(key, ((Number) defaultValue).intValue(),
                        min != null ? min.intValue() : Integer.MIN_VALUE,
                        max != null ? max.intValue() : Integer.MAX_VALUE));
            case LONG:
                return (T) Long.valueOf(file.getLong(key, ((Number) defaultValue).longValue(),
                        min != null ? min.longValue() : Long.MIN_VALUE,
                        max != null ? max.longValue() : Long.MAX_VALUE));
            case FLOAT:
                return (T) Float.valueOf(file.getFloat(key, ((Number) defaultValue).floatValue(),
                        min != null ? min.floatValue() : -Float.MAX_VALUE,
                        max != null ? max.floatValue() : Float.MAX_VALUE));
            case DOUBLE:
                return (T) Double.valueOf(file.getDouble(key, ((Number) defaultValue).doubleValue(),
                        min != null ? min.doubleValue() : -Double.MAX_VALUE,
                        max != null ? max.doubleValue() : Double.MAX_VALUE));
            case STRING:
                return (T) file.getString(key, (String) defaultValue);
            case STRING_LIST:
                return (T) file.getStringList(key, defaultValue instanceof List
                        ? (List<String>) defaultValue : Collections.emptyList());
            case ENUM:
                return (T) file.getEnum(key, (Class<Enum>) enumClass, (Enum) defaultValue);
            case COLOR:
                return (T) Integer.valueOf(file.getColor(key, ((Number) defaultValue).intValue()));
            default:
                throw new IllegalStateException("Unsupported option type: " + type);
        }
    }

    /** Writes a typed value to {@code file}. */
    public void writeTo(ConfigFile file, T value) {
        if (type == ConfigOptionType.COLOR && value instanceof Number) {
            file.set(key, ConfigValueParser.formatColor(((Number) value).intValue(), includeAlpha));
        } else {
            file.set(key, value);
        }
    }
}
