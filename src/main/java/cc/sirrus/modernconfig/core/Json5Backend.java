package cc.sirrus.modernconfig.core;

import cc.sirrus.modernconfig.api.ConfigFormat;
import cc.sirrus.modernconfig.internal.json5.Json5;
import cc.sirrus.modernconfig.internal.json5.Json5Array;
import cc.sirrus.modernconfig.internal.json5.Json5Element;
import cc.sirrus.modernconfig.internal.json5.Json5Null;
import cc.sirrus.modernconfig.internal.json5.Json5Object;
import cc.sirrus.modernconfig.internal.json5.Json5Primitive;
import cc.sirrus.modernconfig.internal.json5.config.Json5Options;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Full-spec JSON5 and strict JSON backend backed by relocated json5-java (downgraded to Java 8).
 * Preserves insertion order and per-key comments in JSON5 mode, and emits strict standard JSON in JSON mode.
 */
public final class Json5Backend implements ConfigBackend {
    private static final Json5 JSON5_CODEC = new Json5(Json5Options.builder()
            .parseComments()
            .writeComments()
            .trailingComma()
            .allowNaN()
            .allowInfinity()
            .indentFactor(2)
            .insertFinalNewline()
            .build());

    private static final Json5 JSON_READER = new Json5(Json5Options.builder()
            .parseComments()
            .allowNaN()
            .allowInfinity()
            .build());

    private static final Json5 JSON_WRITER = new Json5(Json5Options.builder()
            .indentFactor(2)
            .insertFinalNewline()
            .build());

    private final Path path;
    private final ConfigFormat format;
    private final boolean createIfMissing;
    private Json5Object root = new Json5Object();

    public Json5Backend(Path path, ConfigFormat format, boolean createIfMissing) {
        this.path = path.toAbsolutePath().normalize();
        this.format = format == ConfigFormat.JSON ? ConfigFormat.JSON : ConfigFormat.JSON5;
        this.createIfMissing = createIfMissing;
        if (createIfMissing) {
            try {
                Path parent = this.path.getParent();
                if (parent != null) Files.createDirectories(parent);
                if (!Files.exists(this.path)) {
                    Files.write(this.path, "{}\n".getBytes(StandardCharsets.UTF_8));
                }
            } catch (IOException e) {
                throw new IllegalStateException("Could not create config file " + this.path, e);
            }
        }
    }

    @Override
    public Path path() {
        return path;
    }

    @Override
    public ConfigFormat format() {
        return format;
    }

    @Override
    public void load() {
        if (!Files.isRegularFile(path)) {
            root = new Json5Object();
            return;
        }
        try {
            String content = new String(Files.readAllBytes(path), StandardCharsets.UTF_8).trim();
            if (content.isEmpty()) {
                root = new Json5Object();
                return;
            }
            Json5 parser = format == ConfigFormat.JSON ? JSON_READER : JSON5_CODEC;
            Json5Element parsed = parser.parse(content);
            if (parsed == null || parsed.isJson5Null()) {
                root = new Json5Object();
            } else if (parsed.isJson5Object()) {
                root = parsed.getAsJson5Object();
            } else {
                throw new IllegalStateException("Root JSON5 element in " + path + " must be an object");
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read config file " + path, e);
        }
    }

    @Override
    public void save() {
        try {
            Path parent = path.getParent();
            if (parent != null) Files.createDirectories(parent);
            Json5 writer = format == ConfigFormat.JSON ? JSON_WRITER : JSON5_CODEC;
            String serialized = writer.serialize(root);
            Files.write(path, serialized.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("Could not save config file " + path, e);
        }
    }

    @Override
    public boolean contains(String key) {
        return findElement(key) != null;
    }

    @Override
    public Object get(String key) {
        Json5Element element = findElement(key);
        return element == null ? null : toJavaValue(element);
    }

    @Override
    public void set(String key, Object value) {
        String[] parts = splitKey(key);
        Json5Object parent = navigateOrCreateParent(parts);
        String leaf = parts[parts.length - 1];
        Json5Element existing = parent.get(leaf);
        String previousComment = existing != null && existing.hasComment() ? existing.getComment() : null;
        Json5Element next = toJson5Element(value);
        if (previousComment != null && !next.hasComment()) {
            next.setComment(previousComment);
        }
        parent.add(leaf, next);
    }

    @Override
    public Object remove(String key) {
        String[] parts = splitKey(key);
        Json5Object parent = navigateParent(parts);
        if (parent == null) return null;
        Json5Element removed = parent.remove(parts[parts.length - 1]);
        return removed == null ? null : toJavaValue(removed);
    }

    @Override
    public void setComment(String key, String comment) {
        Json5Element element = findElement(key);
        if (element != null) {
            element.setComment(comment);
        }
    }

    @Override
    public String getComment(String key) {
        Json5Element element = findElement(key);
        return element != null && element.hasComment() ? element.getComment() : null;
    }

    @Override
    public Map<String, Object> toMap() {
        return toJavaMap(root);
    }

    @Override
    public Set<String> leafKeys() {
        Set<String> result = new LinkedHashSet<>();
        collectLeafKeys("", root, result);
        return result;
    }

    @Override
    public void close() {
        // File handle is not kept open between load/save calls.
    }

    private Json5Element findElement(String key) {
        String[] parts = splitKey(key);
        Json5Object parent = navigateParent(parts);
        if (parent == null) return null;
        return parent.get(parts[parts.length - 1]);
    }

    private Json5Object navigateParent(String[] parts) {
        Json5Object current = root;
        for (int i = 0; i < parts.length - 1; i++) {
            Json5Element next = current.get(parts[i]);
            if (next == null || !next.isJson5Object()) {
                return null;
            }
            current = next.getAsJson5Object();
        }
        return current;
    }

    private Json5Object navigateOrCreateParent(String[] parts) {
        Json5Object current = root;
        for (int i = 0; i < parts.length - 1; i++) {
            Json5Element next = current.get(parts[i]);
            if (next == null || !next.isJson5Object()) {
                Json5Object created = new Json5Object();
                if (next != null && next.hasComment()) {
                    created.setComment(next.getComment());
                }
                current.add(parts[i], created);
                current = created;
            } else {
                current = next.getAsJson5Object();
            }
        }
        return current;
    }

    private static String[] splitKey(String key) {
        return key.split("\\.");
    }

    private static void collectLeafKeys(String prefix, Json5Object obj, Set<String> out) {
        for (Map.Entry<String, Json5Element> entry : obj.entrySet()) {
            String full = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
            Json5Element val = entry.getValue();
            if (val != null && val.isJson5Object()) {
                collectLeafKeys(full, val.getAsJson5Object(), out);
            } else {
                out.add(full);
            }
        }
    }

    public static Json5Element toJson5Element(Object value) {
        if (value == null) return Json5Primitive.fromNull();
        if (value instanceof Json5Element) return ((Json5Element) value).deepCopy();
        if (value instanceof Boolean) return Json5Primitive.fromBoolean((Boolean) value);
        if (value instanceof Number) return Json5Primitive.fromNumber((Number) value);
        if (value instanceof Character) return Json5Primitive.fromCharacter((Character) value);
        if (value instanceof Enum<?>) return Json5Primitive.fromString(((Enum<?>) value).name());
        if (value instanceof String) return Json5Primitive.fromString((String) value);
        if (value instanceof Map<?, ?>) {
            Json5Object obj = new Json5Object();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                if (entry.getKey() != null) {
                    obj.add(entry.getKey().toString(), toJson5Element(entry.getValue()));
                }
            }
            return obj;
        }
        if (value instanceof Iterable<?>) {
            Json5Array arr = new Json5Array();
            for (Object item : (Iterable<?>) value) {
                arr.add(toJson5Element(item));
            }
            return arr;
        }
        return Json5Primitive.fromString(value.toString());
    }

    public static Object toJavaValue(Json5Element element) {
        if (element == null || element.isJson5Null()) return null;
        if (element.isJson5Object()) return toJavaMap(element.getAsJson5Object());
        if (element.isJson5Array()) {
            Json5Array array = element.getAsJson5Array();
            List<Object> list = new ArrayList<>(array.size());
            for (Json5Element item : array) {
                list.add(toJavaValue(item));
            }
            return list;
        }
        if (element.isJson5Primitive()) {
            Json5Primitive p = element.getAsJson5Primitive();
            if (p.isBoolean()) return p.getAsBoolean();
            if (p.isNumber()) return p.getAsNumber();
            return p.getAsString();
        }
        return element.getAsString();
    }

    public static Map<String, Object> toJavaMap(Json5Object obj) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (Map.Entry<String, Json5Element> entry : obj.entrySet()) {
            map.put(entry.getKey(), toJavaValue(entry.getValue()));
        }
        return map;
    }
}
