package cc.sirrus.modernconfig.schema;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Logical grouping of configuration options within a {@link ConfigSchema}. */
public final class ConfigCategory {
    private final String id;
    private final String titleKey;
    private final String descriptionKey;
    private final List<ConfigOption<?>> options;

    ConfigCategory(String id, String titleKey, String descriptionKey, List<ConfigOption<?>> options) {
        this.id = id;
        this.titleKey = titleKey;
        this.descriptionKey = descriptionKey;
        this.options = Collections.unmodifiableList(new ArrayList<>(options));
    }

    public String id() { return id; }
    public String titleKey() { return titleKey; }
    public String descriptionKey() { return descriptionKey; }
    public List<ConfigOption<?>> options() { return options; }
}
