package cc.sirrus.modernconfig.schema;

import cc.sirrus.modernconfig.api.ConfigFile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * UI-independent declarative schema describing categories and typed options for a mod's config.
 * Can populate defaults into any {@link ConfigFile} and be rendered automatically by UI bridges.
 */
public final class ConfigSchema {
    private final String ownerId;
    private final String titleKey;
    private final List<ConfigCategory> categories;
    private final Map<String, ConfigOption<?>> optionsByKey;

    private ConfigSchema(String ownerId, String titleKey, List<ConfigCategory> categories) {
        this.ownerId = ownerId;
        this.titleKey = titleKey;
        this.categories = Collections.unmodifiableList(new ArrayList<>(categories));
        Map<String, ConfigOption<?>> byKey = new LinkedHashMap<>();
        for (ConfigCategory cat : categories) {
            for (ConfigOption<?> opt : cat.options()) {
                byKey.put(opt.key(), opt);
            }
        }
        this.optionsByKey = Collections.unmodifiableMap(byKey);
    }

    public static Builder builder(String ownerId, String titleKey) {
        return new Builder(ownerId, titleKey);
    }

    public String ownerId() { return ownerId; }
    public String titleKey() { return titleKey; }
    public List<ConfigCategory> categories() { return categories; }
    public ConfigOption<?> option(String key) { return optionsByKey.get(key); }

    /** Defines all missing defaults and comments from this schema into {@code file}. */
    public void applyDefaults(ConfigFile file) {
        for (ConfigCategory category : categories) {
            for (ConfigOption<?> option : category.options()) {
                option.defineIn(file);
            }
        }
    }

    public static final class Builder {
        private final String ownerId;
        private final String titleKey;
        private final List<ConfigCategory> categories = new ArrayList<>();

        private Builder(String ownerId, String titleKey) {
            this.ownerId = ownerId;
            this.titleKey = titleKey;
        }

        public CategoryBuilder category(String id, String titleKey) {
            return category(id, titleKey, "");
        }

        public CategoryBuilder category(String id, String titleKey, String descriptionKey) {
            return new CategoryBuilder(this, id, titleKey, descriptionKey);
        }

        public ConfigSchema build() {
            return new ConfigSchema(ownerId, titleKey, categories);
        }
    }

    public static final class CategoryBuilder {
        private final Builder parent;
        private final String id;
        private final String titleKey;
        private final String descriptionKey;
        private final List<ConfigOption<?>> options = new ArrayList<>();

        private CategoryBuilder(Builder parent, String id, String titleKey, String descriptionKey) {
            this.parent = parent;
            this.id = id;
            this.titleKey = titleKey;
            this.descriptionKey = descriptionKey;
        }

        public CategoryBuilder boolOption(String key, boolean defaultValue, String comment,
                                          String translationKey, boolean requiresRestart) {
            options.add(new ConfigOption<>(key, ConfigOptionType.BOOLEAN, defaultValue,
                    null, null, null, false, comment, translationKey, requiresRestart));
            return this;
        }

        public CategoryBuilder intOption(String key, int defaultValue, int min, int max,
                                         String comment, String translationKey, boolean requiresRestart) {
            options.add(new ConfigOption<>(key, ConfigOptionType.INT, defaultValue,
                    min, max, null, false, comment, translationKey, requiresRestart));
            return this;
        }

        public CategoryBuilder longOption(String key, long defaultValue, long min, long max,
                                          String comment, String translationKey, boolean requiresRestart) {
            options.add(new ConfigOption<>(key, ConfigOptionType.LONG, defaultValue,
                    min, max, null, false, comment, translationKey, requiresRestart));
            return this;
        }

        public CategoryBuilder floatOption(String key, float defaultValue, float min, float max,
                                           String comment, String translationKey, boolean requiresRestart) {
            options.add(new ConfigOption<>(key, ConfigOptionType.FLOAT, defaultValue,
                    min, max, null, false, comment, translationKey, requiresRestart));
            return this;
        }

        public CategoryBuilder doubleOption(String key, double defaultValue, double min, double max,
                                            String comment, String translationKey, boolean requiresRestart) {
            options.add(new ConfigOption<>(key, ConfigOptionType.DOUBLE, defaultValue,
                    min, max, null, false, comment, translationKey, requiresRestart));
            return this;
        }

        public CategoryBuilder stringOption(String key, String defaultValue, String comment,
                                            String translationKey, boolean requiresRestart) {
            options.add(new ConfigOption<>(key, ConfigOptionType.STRING, defaultValue,
                    null, null, null, false, comment, translationKey, requiresRestart));
            return this;
        }

        public CategoryBuilder stringListOption(String key, List<String> defaultValue, String comment,
                                                String translationKey, boolean requiresRestart) {
            options.add(new ConfigOption<>(key, ConfigOptionType.STRING_LIST, defaultValue,
                    null, null, null, false, comment, translationKey, requiresRestart));
            return this;
        }

        public <E extends Enum<E>> CategoryBuilder enumOption(String key, Class<E> enumClass, E defaultValue,
                                                              String comment, String translationKey,
                                                              boolean requiresRestart) {
            options.add(new ConfigOption<>(key, ConfigOptionType.ENUM, defaultValue,
                    null, null, enumClass, false, comment, translationKey, requiresRestart));
            return this;
        }

        public CategoryBuilder colorOption(String key, int defaultArgb, boolean includeAlpha,
                                           String comment, String translationKey, boolean requiresRestart) {
            options.add(new ConfigOption<>(key, ConfigOptionType.COLOR, defaultArgb,
                    null, null, null, includeAlpha, comment, translationKey, requiresRestart));
            return this;
        }

        public Builder endCategory() {
            parent.categories.add(new ConfigCategory(id, titleKey, descriptionKey, options));
            return parent;
        }
    }
}
