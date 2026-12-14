package com.cleanroommc.modularui.screen.rendering;

import com.cleanroommc.modularui.widget.sizer.Area;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import java.util.ArrayDeque;

/** Depth-only GPU scratch space for nested scenes, not used by flat GUI cards. */
final class DepthBackup {
    private static final ArrayDeque<DepthBackup> FREE = new ArrayDeque<>();
    private final int fbo = GL30.glGenFramebuffers();
    private final int buffer = GL30.glGenRenderbuffers();
    private int width, height, format, samples;

    static DepthBackup save(Area clip) {
        int samples = GL11.glGetInteger(GL13.GL_SAMPLES);
        int bits = GL11.glGetInteger(GL11.GL_DEPTH_BITS);
        int type;
        if (bits == 24) type = GL11.glGetInteger(GL11.GL_STENCIL_BITS) > 0 ? GL30.GL_DEPTH24_STENCIL8 : GL14.GL_DEPTH_COMPONENT24;
        else if (bits == 16) type = GL14.GL_DEPTH_COMPONENT16;
        else if (bits == 32) type = GL11.glGetInteger(GL11.GL_STENCIL_BITS) > 0 ? GL30.GL_DEPTH32F_STENCIL8 : GL30.GL_DEPTH_COMPONENT32F;
        else throw new IllegalStateException("Unsupported GUI depth precision: " + bits);
        DepthBackup slot = FREE.isEmpty() ? new DepthBackup() : FREE.pop();
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int renderbuffer = GL11.glGetInteger(GL30.GL_RENDERBUFFER_BINDING);
        try {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, slot.fbo);
            if (slot.width < clip.width || slot.height < clip.height || slot.format != type || slot.samples != samples) {
                GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, slot.buffer);
                if (samples > 0) GL30.glRenderbufferStorageMultisample(GL30.GL_RENDERBUFFER, samples, type, clip.width, clip.height);
                else GL30.glRenderbufferStorage(GL30.GL_RENDERBUFFER, type, clip.width, clip.height);
                GL30.glFramebufferRenderbuffer(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_RENDERBUFFER, slot.buffer);
                GL11.glDrawBuffer(GL11.GL_NONE);
                GL11.glReadBuffer(GL11.GL_NONE);
                if (GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE)
                    throw new IllegalStateException("Incomplete GUI depth backup");
                slot.width = clip.width;
                slot.height = clip.height;
                slot.format = type;
                slot.samples = samples;
            }
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, draw);
            GL30.glBlitFramebuffer(clip.x, clip.y, clip.ex(), clip.ey(), 0, 0, clip.width, clip.height, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
            return slot;
        } catch (RuntimeException | Error e) {
            slot.delete();
            throw e;
        } finally {
            GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, renderbuffer);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
        }
    }

    void restore(Area clip) {
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        try {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fbo);
            GL30.glBlitFramebuffer(0, 0, clip.width, clip.height, clip.x, clip.y, clip.ex(), clip.ey(), GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        } finally {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            if (FREE.size() < 4 && (long) width * height * Math.max(1, samples) <= 4194304) FREE.push(this);
            else delete();
        }
    }

    private void delete() {
        GL30.glDeleteFramebuffers(fbo);
        GL30.glDeleteRenderbuffers(buffer);
    }
}
