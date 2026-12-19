package cc.sirrus.muiextra;

import cc.sirrus.modernconfig.api.ConfigFile;
import cc.sirrus.modernconfig.core.ConfigValueParser;
import cc.sirrus.modernconfig.schema.*;
import java.util.*;

/** A form owns its draft, the caller owns the file. Only changed keys are written. */
public final class ConfigDraft {
    private final ConfigSchema schema;
    private final ConfigFile file;
    private final Map<String,String> initial = new LinkedHashMap<>();
    private final Map<String,String> values = new LinkedHashMap<>();

    public ConfigDraft(ConfigSchema schema, ConfigFile file) {
        this.schema = schema;
        this.file = file;
        for (ConfigCategory category : schema.categories()) for (ConfigOption<?> opt : category.options())
            initial.put(opt.key(), format(opt, opt.readFrom(file)));
        discard();
    }
    public String get(String key) { return values.get(key); }
    public void edit(String key, String value) {
        if (!values.containsKey(key)) throw new IllegalArgumentException(key);
        values.put(key, Objects.requireNonNull(value));
    }
    public void discard() { values.putAll(initial); }
    public void defaults() {
        for (String key : values.keySet()) {
            ConfigOption<?> opt = schema.option(key);
            edit(key, format(opt, opt.defaultValue()));
        }
    }
    public void cycle(String key) {
        ConfigOption<?> option = schema.option(key);
        if (option.type() == ConfigOptionType.BOOLEAN) edit(key, String.valueOf(!Boolean.parseBoolean(get(key))));
        else {
            Object[] options = option.enumClass().getEnumConstants();
            for (int i = 0; i < options.length; ++i) if (((Enum<?>)options[i]).name().equals(get(key))) {
                edit(key, ((Enum<?>)options[(i+1)%options.length]).name());
                return;
            }
            throw new IllegalArgumentException(key);
        }
    }
    @SuppressWarnings("unchecked")
    private static String format(ConfigOption<?> opt, Object value) {
        switch (opt.type()) {
            case STRING_LIST: return ConfigValueParser.joinDelimitedList((List<String>)value);
            case COLOR: return ConfigValueParser.formatColor((Integer)value, opt.includeAlpha());
            case ENUM: return ((Enum<?>)value).name();
            default: return String.valueOf(value);
        }
    }
    private static Object parse(ConfigOption<?> opt, String raw) {
        String text = raw.trim();
        Number n;
        switch (opt.type()) {
            case BOOLEAN:
                if (!text.equalsIgnoreCase("true") && !text.equalsIgnoreCase("false")) throw new IllegalArgumentException();
                return Boolean.valueOf(text);
            case STRING: return raw;
            case STRING_LIST: return ConfigValueParser.parseDelimitedList(raw);
            case COLOR:
                if (!text.matches(opt.includeAlpha() ? "#[a-fA-F0-9]{8}" : "#[a-fA-F0-9]{6}")) throw new IllegalArgumentException();
                return ConfigValueParser.parseColor(text, 0);
            case ENUM:
                for (Object e : opt.enumClass().getEnumConstants()) if (((Enum<?>)e).name().equals(text)) return e;
                throw new IllegalArgumentException();
            case INT: n = Integer.valueOf(text); break;
            case LONG: n = Long.valueOf(text); break;
            case FLOAT: n = Float.valueOf(text); break;
            case DOUBLE: n = Double.valueOf(text); break;
            default: throw new IllegalArgumentException();
        }
        if (!Double.isFinite(n.doubleValue())) throw new IllegalArgumentException();
        java.math.BigDecimal value = new java.math.BigDecimal(n.toString());
        if ((opt.min() != null && value.compareTo(new java.math.BigDecimal(opt.min().toString())) < 0) ||
            (opt.max() != null && value.compareTo(new java.math.BigDecimal(opt.max().toString())) > 0)) throw new IllegalArgumentException();
        return n;
    }
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void save() {
        Map<ConfigOption, Object> changes = new LinkedHashMap<>();
        for (String key : values.keySet()) if (!values.get(key).equals(initial.get(key))) {
            ConfigOption<?> opt = schema.option(key);
            try { changes.put(opt, parse(opt, get(key))); }
            catch (IllegalArgumentException ex) { throw new IllegalArgumentException(key, ex); }
        }
        for (Map.Entry<ConfigOption,Object> change : changes.entrySet()) change.getKey().writeTo(file, change.getValue());
        file.save();
        initial.putAll(values);
    }
}
