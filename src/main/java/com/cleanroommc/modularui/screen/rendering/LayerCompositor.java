package com.cleanroommc.modularui.screen.rendering;

import com.cleanroommc.modularui.screen.viewport.GuiContext;
import com.cleanroommc.modularui.widget.sizer.Area;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import java.nio.IntBuffer;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL13.*;
import static org.lwjgl.opengl.GL14.*;
import static org.lwjgl.opengl.GL20.*;
import static org.lwjgl.opengl.GL30.*;

/** Flatten a subtree once. Input is straight alpha; intermediate and output pixels are premultiplied. */
public final class LayerCompositor {
    private static final IntBuffer SCISSOR = BufferUtils.createIntBuffer(16);
    private static int nesting;
    private LayerCompositor() {}
    public static boolean capturing() { return nesting != 0; }

    public static void draw(GuiContext context, LayerStyle style, int x, int y, int w, int h, Runnable paint) {
        if (!style.enabled()) { paint.run(); return; }
        if (style.opacity == 0 || w <= 0 || h <= 0) return;
        Minecraft mc = Minecraft.getMinecraft();
        int width = mc.displayWidth, height = mc.displayHeight;
        int scale = new ScaledResolution(mc).getScaleFactor();
        Area bounds = new Area(x, y, w, h);
        bounds.transformAndRectanglerize(context);
        Area clip = new Area(bounds.x * scale, height - bounds.ey() * scale, bounds.w() * scale, bounds.h() * scale);
        new Area(0, 0, width, height).clamp(clip);
        SCISSOR.clear();
        glGetInteger(GL_SCISSOR_BOX, SCISSOR);
        Area previous = new Area(SCISSOR.get(0), SCISSOR.get(1), SCISSOR.get(2), SCISSOR.get(3));
        boolean scissor = glIsEnabled(GL_SCISSOR_TEST);
        if (scissor) previous.clamp(clip);
        if (clip.isEmpty()) return;
        int draw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING), read = glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        int src = glGetInteger(GL_BLEND_SRC_RGB), dst = glGetInteger(GL_BLEND_DST_RGB);
        int srcA = glGetInteger(GL_BLEND_SRC_ALPHA), dstA = glGetInteger(GL_BLEND_DST_ALPHA);
        boolean blending = glIsEnabled(GL_BLEND), depth = glIsEnabled(GL_DEPTH_TEST), mask = glGetBoolean(GL_DEPTH_WRITEMASK);
        try (LayerSurface surface = LayerSurface.acquire(width, height, true)) {
            glBindFramebuffer(GL_FRAMEBUFFER, surface.fbo);
            glEnable(GL_SCISSOR_TEST);
            glScissor(clip.x, clip.y, clip.width, clip.height);
            // Seed the local stencil with UF's current nesting level. The original stencil clips the final pass.
            glPushAttrib(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT | GL_STENCIL_BUFFER_BIT);
            try {
                glColorMask(true, true, true, true);
                glDepthMask(true);
                glStencilMask(255);
                glClearStencil(glGetInteger(GL_STENCIL_REF));
                glClearDepth(1);
                glClearColor(0, 0, 0, 0);
                glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT | GL_STENCIL_BUFFER_BIT);
            } finally { glPopAttrib(); }
            GlStateManager.disableDepth();
            GlStateManager.depthMask(true);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            nesting++;
            try { paint.run(); } finally { nesting--; }
            composite(surface, draw, clip, style, scale);
        } finally {
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw);
            glBindFramebuffer(GL_READ_FRAMEBUFFER, read);
            glScissor(previous.x, previous.y, previous.width, previous.height);
            if (scissor) glEnable(GL_SCISSOR_TEST); else glDisable(GL_SCISSOR_TEST);
            GlStateManager.tryBlendFuncSeparate(src, dst, srcA, dstA);
            if (blending) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
            if (depth) GlStateManager.enableDepth(); else GlStateManager.disableDepth();
            GlStateManager.depthMask(mask);
        }
    }

    private static void composite(LayerSurface scene, int target, Area clip, LayerStyle style, int scale) {
        int program = glGetInteger(GL_CURRENT_PROGRAM), active = glGetInteger(GL_ACTIVE_TEXTURE);
        glActiveTexture(GL_TEXTURE0);
        int texture = glGetInteger(GL_TEXTURE_BINDING_2D);
        boolean stencil = glIsEnabled(GL_STENCIL_TEST);
        // No Minecraft calls inside this raw GL block: restoring the driver state also preserves its cache.
        glPushAttrib(GL_ENABLE_BIT | GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT | GL_VIEWPORT_BIT | GL_SCISSOR_BIT);
        try (LayerSurface scratch = style.filters.isEmpty() ? null : LayerSurface.acquire(scene.width, scene.height, false)) {
            glViewport(0, 0, scene.width, scene.height);
            glEnable(GL_SCISSOR_TEST);
            glScissor(clip.x, clip.y, clip.width, clip.height);
            glDisable(GL_DEPTH_TEST); glDisable(GL_ALPHA_TEST); glDisable(GL_CULL_FACE);
            glDisable(GL_BLEND); glDisable(GL_STENCIL_TEST);
            glDepthMask(false);
            LayerShader.use();
            LayerSurface input = scene, output = scratch;
            for (LayerStyle.Filter filter : style.filters) {
                boolean blur = filter.kind == LayerStyle.Kind.BLUR;
                if (blur && filter.value == 0) continue;
                for (int i = 0; i < (blur ? 2 : 1); i++) {
                    LayerShader.pass(input, output.fbo, clip, filter.kind, blur ? filter.value * scale : filter.value, i == 0);
                    LayerSurface swap = input; input = output; output = swap;
                }
            }
            if (stencil) glEnable(GL_STENCIL_TEST);
            glEnable(GL_BLEND);
            glBlendEquation(GL_FUNC_ADD);
            glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            LayerShader.pass(input, target, clip, LayerStyle.Kind.OPACITY, style.opacity, false);
        } finally {
            glUseProgram(program);
            glBindTexture(GL_TEXTURE_2D, texture);
            glActiveTexture(active);
            glPopAttrib();
        }
    }
}
