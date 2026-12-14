package com.cleanroommc.modularui.screen.rendering;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE;
import static org.lwjgl.opengl.GL30.*;

/** Same pixel grid as the GUI so third-party scissor, stencil and depth coordinates stay valid. */
final class LayerSurface implements AutoCloseable {
    private static final ArrayDeque<LayerSurface> FREE = new ArrayDeque<>();
    private static long cachedBytes;
    final int fbo = glGenFramebuffers();
    final int color = glGenTextures();
    final int depth;
    final int width, height;
    private final long bytes;

    static LayerSurface acquire(int width, int height, boolean scene) {
        for (var it = FREE.iterator(); it.hasNext();) {
            LayerSurface entry = it.next();
            if (entry.width != width || entry.height != height) {
                it.remove(); cachedBytes -= entry.bytes; entry.delete();
            } else if ((entry.depth != 0) == scene) {
                it.remove(); cachedBytes -= entry.bytes;
                return entry;
            }
        }
        return new LayerSurface(width, height, scene);
    }

    private LayerSurface(int w, int h, boolean scene) {
        width = w; height = h; bytes = (long) w * h * (scene ? 8 : 4);
        depth = scene ? glGenRenderbuffers() : 0;
        int texture = glGetInteger(GL_TEXTURE_BINDING_2D);
        int rb = glGetInteger(GL_RENDERBUFFER_BINDING);
        int draw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        try {
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, fbo);
            glBindTexture(GL_TEXTURE_2D, color);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, (ByteBuffer) null);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
            glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, color, 0);
            if (scene) {
                glBindRenderbuffer(GL_RENDERBUFFER, depth);
                glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH24_STENCIL8, w, h);
                glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER, GL_DEPTH_STENCIL_ATTACHMENT, GL_RENDERBUFFER, depth);
            }
            if (glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE)
                throw new IllegalStateException("Incomplete UF color layer");
        } catch (RuntimeException | Error failure) {
            delete(); throw failure;
        } finally {
            glBindTexture(GL_TEXTURE_2D, texture);
            glBindRenderbuffer(GL_RENDERBUFFER, rb);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw);
        }
    }

    @Override public void close() {
        if (cachedBytes + bytes > 128L * 1024 * 1024 || FREE.size() >= 6) delete();
        else { FREE.addFirst(this); cachedBytes += bytes; }
    }

    private void delete() {
        glDeleteFramebuffers(fbo);
        glDeleteTextures(color);
        if (depth != 0) glDeleteRenderbuffers(depth);
    }
}
