package unlegit.focus.utilities.impl.render;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

public class ShaderUtils {

    public int program;

    public ShaderUtils(String fragment) {
        this(fragment, VERTEX);
    }

    public ShaderUtils(String fragment, String vertex) {
        int f = GL20.glCreateShader(35632);
        int v = GL20.glCreateShader(35633);
        GL20.glShaderSource(f, fragment);
        GL20.glShaderSource(v, vertex);
        GL20.glCompileShader(f);
        GL20.glCompileShader(v);
        if (!this.compiled(f) || !this.compiled(v)) {
            this.program = -1;
            return;
        }
        this.program = GL20.glCreateProgram();
        GL20.glAttachShader(this.program, f);
        GL20.glAttachShader(this.program, v);
        GL20.glValidateProgram(this.program);
        GL20.glLinkProgram(this.program);
        GL20.glDeleteShader(f);
        GL20.glDeleteShader(v);
    }

    public boolean compiled(int n) {
        return GL20.glGetShaderi(n, 35713) == 1;
    }

    public void use() {
        GL20.glUseProgram(this.program);
    }

    public void stop() {
        GL20.glUseProgram(0);
    }

    public void uniformf(String name, float... v) {
        int loc = GL20.glGetUniformLocation(this.program, name);
        switch (v.length) {
            case 1: GL20.glUniform1f(loc, v[0]); break;
            case 2: GL20.glUniform2f(loc, v[0], v[1]); break;
            case 3: GL20.glUniform3f(loc, v[0], v[1], v[2]); break;
            case 4: GL20.glUniform4f(loc, v[0], v[1], v[2], v[3]); break;
        }
    }

    public void uniformi(String name, int v) {
        GL20.glUniform1i(GL20.glGetUniformLocation(this.program, name), v);
    }

    public static void drawQuads(float x, float y, float width, float height) {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0); GL11.glVertex2f(x, y);
        GL11.glTexCoord2f(0, 1); GL11.glVertex2f(x, y + height);
        GL11.glTexCoord2f(1, 1); GL11.glVertex2f(x + width, y + height);
        GL11.glTexCoord2f(1, 0); GL11.glVertex2f(x + width, y);
        GL11.glEnd();
    }

    public static final String VERTEX = "#version 120\n\nvoid main() {\n    gl_TexCoord[0] = gl_MultiTexCoord0;\n    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;\n}";

    public static final String GLINT_FRAGMENT = "#version 120\n\n" +
            "uniform vec2 u_resolution;\n" +
            "uniform float u_time;\n" +
            "uniform vec4 u_color;\n" +
            "uniform float u_speed;\n" +
            "uniform float u_angle;\n" +
            "uniform float u_width;\n" +
            "uniform float u_softness;\n\n" +
            "void main() {\n" +
            "    vec2 st = gl_FragCoord.xy / u_resolution.xy;\n" +
            "    float rad = radians(u_angle);\n" +
            "    vec2 dir = vec2(cos(rad), sin(rad));\n" +
            "    float d = dot(st, dir);\n" +
            "    float pos = mod(u_time * u_speed, 2.5) - 0.75;\n" +
            "    float dist = abs(d - pos);\n" +
            "    float halfW = u_width * 0.5;\n" +
            "    float intensity = smoothstep(halfW + u_softness, halfW - u_softness, dist);\n" +
            "    gl_FragColor = vec4(u_color.rgb, u_color.a * intensity);\n" +
            "}";
}