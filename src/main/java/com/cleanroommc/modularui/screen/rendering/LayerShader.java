package com.cleanroommc.modularui.screen.rendering;

import com.cleanroommc.modularui.widget.sizer.Area;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL20.*;
import static org.lwjgl.opengl.GL30.*;

/** GLSL 1.20 for the same compatibility profile as the 1.12 GUI. */
final class LayerShader {
    private static int program;
    private static int texel, bounds, axis, effect, amount;

    private static int compile(int type, String source) {
        int id = glCreateShader(type);
        glShaderSource(id, source);
        glCompileShader(id);
        if (glGetShaderi(id, GL_COMPILE_STATUS) == GL_FALSE) {
            String log = glGetShaderInfoLog(id, 4096);
            glDeleteShader(id);
            throw new IllegalStateException(log);
        }
        return id;
    }

    static void use() {
        if (program == 0) {
            String source;
            try (InputStream stream = LayerShader.class.getResourceAsStream("/assets/modularui/shaders/layer.frag")) {
                if (stream == null) throw new IllegalStateException("Missing UF layer shader");
                source = new Scanner(stream, StandardCharsets.UTF_8.name()).useDelimiter("\\A").next();
            } catch (IOException e) { throw new IllegalStateException(e); }
            int id = glCreateProgram();
            try {
                for (int type : new int[]{GL_VERTEX_SHADER, GL_FRAGMENT_SHADER}) {
                    int shader = compile(type, type == GL_VERTEX_SHADER ? "#version 120\nvoid main(){gl_Position=gl_Vertex;}" : source);
                    glAttachShader(id, shader);
                    glDeleteShader(shader);
                }
                glLinkProgram(id);
                if (glGetProgrami(id, GL_LINK_STATUS) == GL_FALSE) throw new IllegalStateException(glGetProgramInfoLog(id, 4096));
                texel = glGetUniformLocation(id, "texel");
                bounds = glGetUniformLocation(id, "bounds");
                axis = glGetUniformLocation(id, "axis");
                effect = glGetUniformLocation(id, "effect");
                amount = glGetUniformLocation(id, "amount");
                program = id;
            } finally { if (program == 0) glDeleteProgram(id); }
        }
        glUseProgram(program);
    }

    static void pass(LayerSurface input, int output, Area clip, LayerStyle.Kind kind, float value, boolean horizontal) {
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, output);
        glBindTexture(GL_TEXTURE_2D, input.color);
        glUniform2f(texel, 1f / input.width, 1f / input.height);
        glUniform4f(bounds, clip.x, clip.y, clip.ex(), clip.ey());
        glUniform2f(axis, horizontal ? 1 : 0, horizontal ? 0 : 1);
        glUniform1i(effect, kind.shaderId);
        glUniform1f(amount, value);
        glBegin(GL_TRIANGLES);
        glVertex2f(-1, -1); glVertex2f(3, -1); glVertex2f(-1, 3);
        glEnd();
    }
}
