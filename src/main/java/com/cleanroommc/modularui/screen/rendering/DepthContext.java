package com.cleanroommc.modularui.screen.rendering;

import com.cleanroommc.modularui.screen.viewport.GuiContext;
import com.cleanroommc.modularui.widget.sizer.Area;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.IntBuffer;

/** Render-thread scopes for the main GUI framebuffer. Never clear a parent's live depth. */
public final class DepthContext {
    private static final IntBuffer BOX = BufferUtils.createIntBuffer(16);
    private static int scenes;

    private DepthContext() {}

    public static void draw(GuiContext context, DepthMode mode, int x, int y, int w, int h, Runnable paint) {
        if (mode == DepthMode.AUTO) {
            paint.run();
            return;
        }
        boolean flat = mode == DepthMode.FLAT || mode == DepthMode.OVERLAY;
        boolean isolate = !flat && (mode == DepthMode.ISOLATED_3D || scenes == 0);
        Area clip = null;
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        if (!flat) {
            if (w <= 0 || h <= 0) return;
            Minecraft mc = Minecraft.getMinecraft();
            int scale = new ScaledResolution(mc).getScaleFactor();
            Area bounds = new Area(x, y, w, h);
            bounds.transformAndRectanglerize(context);
            clip = new Area(bounds.x * scale, mc.displayHeight - bounds.ey() * scale, bounds.width * scale, bounds.height * scale);
            new Area(0, 0, mc.displayWidth, mc.displayHeight).clamp(clip);
        }
        BOX.clear();
        GL11.glGetInteger(GL11.GL_SCISSOR_BOX, BOX);
        Area previous = new Area(BOX.get(0), BOX.get(1), BOX.get(2), BOX.get(3));
        if (clip != null) {
            if (scissor) previous.clamp(clip);
            if (clip.isEmpty()) return;
        }
        boolean test = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean mask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int func = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        double clear = GL11.glGetDouble(GL11.GL_DEPTH_CLEAR_VALUE);
        DepthBackup backup = null;
        try {
            if (flat) {
                GlStateManager.disableDepth();
                GlStateManager.depthMask(false);
            } else {
                if (isolate && (scenes > 0 || test)) backup = DepthBackup.save(clip);
                applyClip(clip);
                GlStateManager.enableDepth();
                GlStateManager.depthMask(true);
                GlStateManager.depthFunc(GL11.GL_LEQUAL);
                if (isolate) clearDepth();
            }
            if (!flat) scenes++;
            try {
                paint.run();
            } finally {
                if (!flat) scenes--;
                if (isolate) {
                    applyClip(clip);
                    GlStateManager.depthMask(true);
                    if (backup != null) backup.restore(clip);
                    else clearDepth();
                }
            }
        } finally {
            GlStateManager.clearDepth(clear);
            GlStateManager.depthFunc(func);
            GlStateManager.depthMask(mask);
            if (test) GlStateManager.enableDepth(); else GlStateManager.disableDepth();
            applyClip(previous);
            if (!scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
    }

    private static void clearDepth() {
        GlStateManager.clearDepth(1);
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
    }

    private static void applyClip(Area a) {
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(a.x, a.y, a.width, a.height);
    }
}
