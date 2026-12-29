package unlegit.focus.scripting.api;

import net.minecraft.client.renderer.GlStateManager;
import org.angelscript.ScriptCallback;
import org.lwjgl.opengl.GL11;
import unlegit.focus.utilities.impl.render.GlUtils;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class GlApi extends ApiSource {

    @Override
    public String namespace() {
        return "gl";
    }

    // raw ARGB -> immediate-mode vertex colour (GlStateManager's colour is cached
    // and won't apply between glBegin/glEnd, so set it with GL11 directly)
    private static void vertexColor(int argb) {
        GL11.glColor4f((argb >> 16 & 0xFF) / 255f, (argb >> 8 & 0xFF) / 255f,
                (argb & 0xFF) / 255f, (argb >> 24 & 0xFF) / 255f);
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("void push()", g -> GlStateManager.pushMatrix());
        fn.accept("void pop()", g -> GlStateManager.popMatrix());
        fn.accept("void translate(double, double, double)", g -> GlStateManager.translate(g.getArgDouble(0), g.getArgDouble(1), g.getArgDouble(2)));
        fn.accept("void scale(float, float, float)", g -> GlStateManager.scale(g.getArgFloat(0), g.getArgFloat(1), g.getArgFloat(2)));
        fn.accept("void rotate(float, float, float, float)",
                g -> GlStateManager.rotate(g.getArgFloat(0), g.getArgFloat(1), g.getArgFloat(2), g.getArgFloat(3)));
        fn.accept("void color(int)", g -> GlUtils.color(g.getArgDWord(0)));
        fn.accept("void resetColor()", g -> GlUtils.resetColor());
        fn.accept("void enableDepth()", g -> GlUtils.enableDepth());
        fn.accept("void disableDepth()", g -> GlUtils.disableDepth());
        fn.accept("void startBlend()", g -> GlUtils.startBlend());
        fn.accept("void endBlend()", g -> GlUtils.endBlend());
        fn.accept("void setup2D()", g -> GlUtils.setup2DRendering());
        fn.accept("void end2D()", g -> GlUtils.end2DRendering());
        fn.accept("void start3D()", g -> GlUtils.start3D());
        fn.accept("void stop3D()", g -> GlUtils.stop3D());
        fn.accept("void startRotate(float, float, float)", g -> GlUtils.startRotate(g.getArgFloat(0), g.getArgFloat(1), g.getArgFloat(2)));
        fn.accept("void endRotate()", g -> GlUtils.endRotate());
        fn.accept("void bindTexture(int)", g -> GlUtils.bindTexture(g.getArgDWord(0)));

        // --- immediate-mode 3D vertex drawing ---
        // gl::begin(gl::quads()); gl::vertex(x,y,z, argb); ... gl::end();
        fn.accept("void disableTexture()", g -> GlStateManager.disableTexture2D());
        fn.accept("void enableTexture()", g -> GlStateManager.enableTexture2D());
        fn.accept("void begin(int)", g -> GL11.glBegin(g.getArgDWord(0)));
        fn.accept("void end()", g -> GL11.glEnd());
        fn.accept("void vertex(double, double, double)",
                g -> GL11.glVertex3d(g.getArgDouble(0), g.getArgDouble(1), g.getArgDouble(2)));
        fn.accept("void vertex(double, double, double, int)", g -> {
            vertexColor(g.getArgDWord(3));
            GL11.glVertex3d(g.getArgDouble(0), g.getArgDouble(1), g.getArgDouble(2));
        });
        fn.accept("void color4(int)", g -> vertexColor(g.getArgDWord(0)));

        // primitive-mode constants
        fn.accept("int points()", g -> g.setReturnDWord(GL11.GL_POINTS));
        fn.accept("int lines()", g -> g.setReturnDWord(GL11.GL_LINES));
        fn.accept("int lineStrip()", g -> g.setReturnDWord(GL11.GL_LINE_STRIP));
        fn.accept("int lineLoop()", g -> g.setReturnDWord(GL11.GL_LINE_LOOP));
        fn.accept("int triangles()", g -> g.setReturnDWord(GL11.GL_TRIANGLES));
        fn.accept("int triangleStrip()", g -> g.setReturnDWord(GL11.GL_TRIANGLE_STRIP));
        fn.accept("int triangleFan()", g -> g.setReturnDWord(GL11.GL_TRIANGLE_FAN));
        fn.accept("int quads()", g -> g.setReturnDWord(GL11.GL_QUADS));
        fn.accept("int quadStrip()", g -> g.setReturnDWord(GL11.GL_QUAD_STRIP));
    }
}
