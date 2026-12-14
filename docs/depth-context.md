# Depth and paint order in UF

A widget can declare a depth policy for its normal draw subtree. The foreground pass (including tooltips) is separate. Java defaults and computed CSS use the same policy; removing a rule restores the Java baseline.

```xml
<mui:container xmlns:mui="urn:mui" id="card">
    <mui:container id="scene" />
    <mui:button id="favorite" />
</mui:container>
```

```css
#scene { depth-context: isolated-3d; }
#favorite { depth-context: overlay; z-index: 2; }
```

Use `.depthMode(DepthMode.ISOLATED_3D).zIndex(1)` on Java widgets. CSS does not create a renderer: mount the custom widget or register its draw callback as usual. For only part of a widget, use the local-coordinate API instead of declaring a second isolated scene:

```java
context.draw3D(0, 0, width, height, () -> {
    drawGround();
    drawPlayer();
});
```

- `auto` keeps the surrounding pass. Legacy sibling groups keep the separate background pass.
- `flat` disables depth testing and writes; `overlay` also paints after non-overlay siblings.
- `isolated-3d` starts with depth 1 and uses LEQUAL. A top-level flat GUI lends the clipped region of its depth buffer. Nested scenes save and restore the parent depth on the GPU, using a bounded pool of depth-only renderbuffers. The existing stencil remains active. No color texture or CPU pixel copy is needed.
- `preserve-3d` shares the active scene depth (including writes) or starts an isolated scene if there is no parent scene. `context.drawDepth(DepthMode.PRESERVE_3D, x, y, w, h, callback)` is the callback form.
- `z-index` is a signed integer local to siblings, not a geometry offset. Equal values retain insertion order. Paint and pointer traversal use the same order; layout, DOM order and keyboard navigation do not change. Overlays are local, not global portals.

Scopes restore depth enable, write mask, function, clear value, scissor enable and rectangle on exit, including exceptions. Use Minecraft's GlStateManager for cached state. Renderers still own shader, blend, matrix, texture and framebuffer changes and must restore these before returning. This API targets the main Minecraft GUI framebuffer and GUI scale. Transformed bounds use an axis-aligned rectangle, intersected with the current GL scissor; use UF stencil for nonrectangular shapes. Nested depth backup requires GL 3 framebuffer blits and compatible depth formats. Depth scopes alone do not implement order-independent transparency.

## Isolated color layers

```css
#card {
    isolation: isolate;
    opacity: 75%;
    filter: blur(1.5px) saturate(125%) contrast(1.1);
}
```

`isolation: isolate` forces a transparent RGBA8 surface with independent depth and stencil. `opacity` below 1 or a nonempty filter chain implies isolation even with `isolation: auto`. The widget background, body, local overlay and children render once. Filters execute left-to-right. Group opacity is applied once when blending the result over the parent, not independently on each child. Foreground tooltips stay outside the group. A layer is a flattening boundary even for `preserve-3d`.

```java
var style = LayerStyle.NONE.opacity(.75f).filter("grayscale(50%) brightness(125%)");
context.drawLayer(style, 0, 0, width, height, () -> drawContents());
// Widget builder equivalent:
widget.isolate(true).opacity(.75f).filter("grayscale(50%) brightness(125%)");
```

Supported filters: `blur(px)` (Gaussian, horizontal and vertical), `hue-rotate(deg)`, and numeric/percentage `brightness`, `contrast`, `grayscale`, `invert`, `opacity`, `saturate`, `sepia`. Use `none` to remove filters. Limit: 16 functions, blur sigma up to 32 logical pixels, gain up to 16. Invalid CSS leaves the original Java property unchanged. No custom GLSL or external URLs are accepted from stylesheets.

This is a bounded GUI compositor, not a browser engine. Output is clipped to transformed widget bounds and the parent scissor/stencil, including blur edges. Add padding for soft edges. Filters operate on this subtree, not the scene behind it. Color passes use the GUI pixel grid, scissored to the layer rectangle. Idle surfaces are pooled up to 128 MiB and six entries; active nested layers require additional VRAM. The normal `auto` path does not allocate a surface. Custom drawing should use straight-alpha inputs and source-over blending with separate alpha factors (ONE, ONE_MINUS_SRC_ALPHA); avoid replacing destination alpha. The final composite consumes premultiplied pixels.
