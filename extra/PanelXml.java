package cc.sirrus.muiextra;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class PanelXml implements AutoCloseable {
    public final MuiElement root;
    public void close() { root.getOwnerDocument().close(); }
    public static PanelXml project(MuiElement root, MuiCascade css) {
        if (!root.isConnected()) throw new IllegalArgumentException("Expected connected root");
        return new PanelXml(root,css);
    }
    public final String id;
    public final int width, height;
    public final boolean closeButton;
    public final List<String> labels;

    public final int padding, gap;
    public final List<Integer> colors;

    private static int pixels(MuiComputedStyle style, String key, int fallback) {
        String raw = style.getString(key);
        if (raw == null) return fallback;
        int size = Integer.parseInt(raw.replaceFirst("px$", ""));
        if (size < 0 || size > 4096) throw new IllegalArgumentException(key);
        return size;
    }

    private PanelXml(MuiElement root, MuiCascade css) {
        this.root = root;
        id = root.getAttributes().getOrDefault("id", "");
        if (!root.getTagName().equals("panel") || id.isEmpty()) throw new IllegalArgumentException("Expected named panel");
        width = dimension(root, "width");
        height = dimension(root, "height");
        MuiMediaEnvironment env = new MuiMediaEnvironment(width, height);
        MuiComputedStyle style = css.compute(root, env);
        padding = pixels(style, "padding", 8);
        gap = pixels(style, "gap", 4);
        List<Integer> tints = new ArrayList<>();
        List<String> lines = new ArrayList<>();
        List<Control> items = new ArrayList<>();
        layout(root, css, env, padding, padding, width - 2 * padding, gap, items, 0);
        controls = Collections.unmodifiableList(items);
        for (Control c : items) if (c.tag.equals("label")) {
            lines.add(c.text);
            tints.add(c.color);
        }
        closeButton = items.stream().anyMatch(c -> "close".equals(c.action));
        colors = Collections.unmodifiableList(tints);
        labels = Collections.unmodifiableList(lines);
    }

    public final List<Control> controls;

    public static final class Control {
        public final MuiElement node;
        public final String tag, text, action, id;
        public final int x, y, width, height;
        public final Integer color;
        public final List<Control> children;
        public final int contentHeight;
        Control(MuiElement e, String tag, MuiComputedStyle style, int x, int y, int w, int h, List<Control> children, int contentHeight) {
            this.children = Collections.unmodifiableList(children);
            this.contentHeight = contentHeight;

            node = e;
            this.tag = tag;
            this.x = x; this.y = y; width = w; height = h;
            Map<String,String> attrs = e.getAttributes();
            id = attrs.getOrDefault("id", "");
            action = attrs.getOrDefault("action", "");
            text = attrs.getOrDefault("text", attrs.getOrDefault("value", !e.getTextContent().isEmpty() ? e.getTextContent() : "close".equals(action) ? "Close" : action));
            if (tag.equals("button") && action.isEmpty()) throw new IllegalArgumentException("Missing action");
            if (tag.equals("text-field") && id.isEmpty() && !attrs.containsKey("bind")) throw new IllegalArgumentException("Missing field id");
            if (tag.equals("label") && !attrs.containsKey("text") && text.isEmpty()) throw new IllegalArgumentException("Missing text");
            String tint = style.getString("color");
            if (tint != null && !tint.matches("#[a-fA-F0-9]{6}")) throw new IllegalArgumentException("Expected #RRGGBB");
            color = tint == null ? null : Integer.valueOf(0xff000000 | Integer.parseInt(tint.substring(1), 16));
        }
    }

    private static int size(MuiElement e, MuiComputedStyle style, String key, int fallback) {
        int value = pixels(style, key, e.getAttributes().containsKey(key) ? dimension(e,key) : fallback);
        if (value < 1 || value > 4096) throw new IllegalArgumentException(key);
        return value;
    }

    private static int layout(MuiElement parent, MuiCascade css, MuiMediaEnvironment env, int x, int y,
                              int available, int gap, List<Control> items, int depth) {
        if (depth > 64) throw new IllegalArgumentException("Layout too deep");
        String kind = parent.getTagName().replaceFirst("^mui:", "");
        List<MuiNode> elements = new ArrayList<>();
        for (MuiNode n : parent.getChildNodes()) {
            if (n instanceof MuiText && n.getTextContent().trim().isEmpty()) continue;
            elements.add(n);
        }
        int count = elements.size();
        if (count == 0) return 0;
        int cols = kind.equals("row") ? count : kind.equals("grid") ? dimension(parent,"columns") : 1;
        int cell = (available - (cols - 1) * gap) / cols;
        int top = y, line = 0, i = 0;
        for (MuiNode node : elements) {
            if (!(node instanceof MuiElement)) throw new IllegalArgumentException("Expected element");
            if (i > 0 && i % cols == 0) { top += line + gap; line = 0; }
            int left = x + (i++ % cols) * (cell + gap);
            MuiElement e = (MuiElement)node;
            MuiComputedStyle style = css.compute(e, env);
            String tag = e.getTagName().replaceFirst("^mui:", "");
            if (tag.equals("text")) tag = "label";
            int w = size(e, style, "width", tag.equals("button") ? Math.min(60,cell) : cell);
            int h;
            switch (tag) {
                case "container": case "row": case "column": case "grid":
                    int pad = pixels(style,"padding",0);
                    int inner = layout(e,css,env,left+pad,top+pad,w-2*pad,pixels(style,"gap",gap),items,depth+1);
                    h = size(e,style,"height",Math.max(1,inner+2*pad));
                    break;
                case "scroll": case "list": case "category-list": case "slot-group":
                    List<Control> children = new ArrayList<>();
                    int inset = pixels(style,"padding",0);
                    int extent = layout(e,css,env,inset,inset,w-2*inset-(tag.equals("slot-group") ? 0 : 14),
                            pixels(style,"gap",gap),children,depth+1)+2*inset;
                    h = size(e,style,"height",Math.max(1,extent));
                    items.add(new Control(e,tag,style,left,top,w,h,children,extent));
                    break;
                case "label": case "button": case "text-field": case "slider": case "progress":
                case "toggle": case "cycle-button": case "item-display": case "fluid-display":
                case "item-slot": case "fluid-slot": case "code-editor": case "text-editor": case "scrolling-text":
                    for (MuiNode child : e.getChildNodes()) if (!(child instanceof MuiText)) throw new IllegalArgumentException("Expected leaf");
                    h = size(e,style,"height",tag.equals("label") ? 10 : 18);
                    items.add(new Control(e,tag,style,left,top,w,h,Collections.emptyList(),0));
                    break;
                default: throw new IllegalArgumentException("Unsupported element " + tag);
            }
            line = Math.max(line,h);
        }
        return top + line - y;
    }

    private static int dimension(MuiElement e, String key) {
        int value = Integer.parseInt(e.getAttributes().get(key));
        if (value < 1 || value > 4096) throw new IllegalArgumentException(key);
        return value;
    }

    public static PanelXml read(InputStream input) throws IOException {
        return read(input, MuiCssStylesheetParser.parse(""));
    }

    public static PanelXml read(InputStream input, MuiCascade css) throws IOException {
        Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8);
        StringBuilder xml = new StringBuilder();
        char[] buffer = new char[4096];
        for (int count; (count = reader.read(buffer)) != -1;) {
            if (xml.length() + count > 256 * 1024) throw new IOException("Panel source too large");
            xml.append(buffer, 0, count);
        }
        MuiDocument doc = new MuiDocument();
        try {
            MuiDocumentCompiler compiler = new MuiDocumentCompiler(new MuiComponentRegistry(), (owner,path) -> null);
            return project(compiler.compile("modularuiextra",xml.toString(),doc),css);
        } catch (RuntimeException error) {
            doc.close();
            throw error;
        }
    }
}
