package unlegit.focus.scripting.api;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ResourceLocation;
import org.angelscript.ScriptCallback;
import org.angelscript.ScriptGeneric;
import org.lwjgl.opengl.GL11;
import unlegit.focus.core.font.FontUtils;
import unlegit.focus.core.rendering.lwjgl.math.Vector3f;
import unlegit.focus.utilities.impl.math.MathUtils;
import unlegit.focus.utilities.impl.render.EspUtils;
import unlegit.focus.utilities.impl.render.MinecraftAlphaUtils;
import unlegit.focus.utilities.impl.render.Render2DUtils;
import unlegit.focus.utilities.impl.render.Render3DUtils;
import unlegit.focus.utilities.impl.render.ScaleUtils;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class RenderApi extends ApiSource {

    @Override
    public String namespace() {
        return "render";
    }

    private static AxisAlignedBB box(ScriptGeneric g) {
        return new AxisAlignedBB(g.getArgDouble(0), g.getArgDouble(1), g.getArgDouble(2),
                g.getArgDouble(3), g.getArgDouble(4), g.getArgDouble(5));
    }

    private static Vector3f project(ScriptGeneric g) {
        return EspUtils.projectOn2D((float) g.getArgDouble(0), (float) g.getArgDouble(1),
                (float) g.getArgDouble(2), new ScaledResolution(mc).getScaleFactor());
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("void rect(double, double, double, double, int)",
                g -> Gui.drawRect2(g.getArgDouble(0), g.getArgDouble(1), g.getArgDouble(2), g.getArgDouble(3), g.getArgDWord(4)));
        fn.accept("void gradient(double, double, double, double, bool, int, int)",
                g -> Render2DUtils.drawGradientRect(g.getArgDouble(0), g.getArgDouble(1), g.getArgDouble(2), g.getArgDouble(3),
                        boolArg(g, 4), g.getArgDWord(5), g.getArgDWord(6)));
        fn.accept("void centerGradient(double, double, double, double, int, int)",
                g -> Render2DUtils.drawCenteredGradientRect(g.getArgDouble(0), g.getArgDouble(1), g.getArgDouble(2), g.getArgDouble(3),
                        g.getArgDWord(4), g.getArgDWord(5)));
        fn.accept("void borderedRect(float, float, float, float, float, int, int)",
                g -> Render2DUtils.drawBorderedRect(g.getArgFloat(0), g.getArgFloat(1), g.getArgFloat(2), g.getArgFloat(3),
                        g.getArgFloat(4), g.getArgDWord(5), g.getArgDWord(6), true, true, true, true));
        fn.accept("void text(const string &in, float, float, int)",
                g -> mc.fontRendererObj.drawStringWithShadow(g.getArgString(0), g.getArgFloat(1), g.getArgFloat(2), g.getArgDWord(3)));
        fn.accept("int textWidth(const string &in)", g -> g.setReturnDWord(mc.fontRendererObj.getStringWidth(g.getArgString(0))));
        fn.accept("int textHeight()", g -> g.setReturnDWord(mc.fontRendererObj.FONT_HEIGHT));
        fn.accept("void fontText(const string &in, const string &in, int, float, float, int)",
                g -> FontUtils.getFont(g.getArgString(1), g.getArgDWord(2))
                        .drawStringWithShadow(g.getArgString(0), g.getArgFloat(3), g.getArgFloat(4), g.getArgDWord(5)));
        fn.accept("float fontTextWidth(const string &in, const string &in, int)",
                g -> g.setReturnFloat(FontUtils.getFont(g.getArgString(1), g.getArgDWord(2)).getStringWidthF(g.getArgString(0))));
        fn.accept("void image(const string &in, float, float, float, float)",
                g -> Render2DUtils.drawImage(new ResourceLocation(g.getArgString(0)),
                        g.getArgFloat(1), g.getArgFloat(2), g.getArgFloat(3), g.getArgFloat(4)));
        fn.accept("void progressBar(float, float, float, float, float, float)",
                g -> Render2DUtils.drawProgressBar(g.getArgFloat(0), g.getArgFloat(2), g.getArgFloat(3),
                        g.getArgFloat(4), g.getArgFloat(5)));
        fn.accept("float interpolate(float, float, float)",
                g -> g.setReturnFloat(MathUtils.interpolate(g.getArgFloat(0), g.getArgFloat(1), g.getArgFloat(2))));
        fn.accept("float interpolateAngle(float, float, float)",
                g -> g.setReturnFloat(MathUtils.interpolateAngle(g.getArgFloat(0), g.getArgFloat(1), g.getArgFloat(2))));
        fn.accept("float alpha()", g -> g.setReturnFloat(MinecraftAlphaUtils.get()));
        fn.accept("void setAlpha(float)", g -> MinecraftAlphaUtils.set(g.getArgFloat(0)));
        fn.accept("void resetAlpha()", g -> MinecraftAlphaUtils.reset());
        fn.accept("float scale()", g -> g.setReturnFloat(ScaleUtils.getScale(mc)));
        fn.accept("void scissor(float, float, float, float)",
                g -> {
                    GL11.glEnable(GL11.GL_SCISSOR_TEST);
                    ScaleUtils.applyScissor(mc, g.getArgFloat(0), g.getArgFloat(1), g.getArgFloat(2), g.getArgFloat(3));
                });
        fn.accept("void endScissor()", g -> GL11.glDisable(GL11.GL_SCISSOR_TEST));
        fn.accept("int screenWidth()", g -> g.setReturnDWord(new ScaledResolution(mc).getScaledWidth()));
        fn.accept("int screenHeight()", g -> g.setReturnDWord(new ScaledResolution(mc).getScaledHeight()));
        fn.accept("double camX()", g -> g.setReturnDouble(mc.getRenderManager().renderPosX));
        fn.accept("double camY()", g -> g.setReturnDouble(mc.getRenderManager().renderPosY));
        fn.accept("double camZ()", g -> g.setReturnDouble(mc.getRenderManager().renderPosZ));
        fn.accept("void box(double, double, double, double, double, double)", g ->
                Render3DUtils.drawBoundingBox(box(g)));
        fn.accept("void outlinedBox(double, double, double, double, double, double)", g ->
                Render3DUtils.drawOutlinedBoundingBox(box(g)));
        fn.accept("void playerPosition(double, double, double)", g ->
                Render3DUtils.renderPlayerPosition(g.getArgDouble(0), g.getArgDouble(1), g.getArgDouble(2)));
        fn.accept("void rotated2D(float, float, float, float, double)", g ->
                Render2DUtils.customRotatedObject2D(g.getArgFloat(0), g.getArgFloat(1), g.getArgFloat(2), g.getArgFloat(3), g.getArgDouble(4)));
        fn.accept("bool inView(Entity@)", g -> {
            Entity entity = EntityType.arg(g, 0);
            bool(g, entity != null && EspUtils.isInView(entity));
        });
        fn.accept("float screenX(double, double, double)", g -> {
            Vector3f point = project(g);
            g.setReturnFloat(point == null ? Float.NaN : point.x);
        });
        fn.accept("float screenY(double, double, double)", g -> {
            Vector3f point = project(g);
            g.setReturnFloat(point == null ? Float.NaN : point.y);
        });
        fn.accept("float screenDepth(double, double, double)", g -> {
            Vector3f point = project(g);
            g.setReturnFloat(point == null ? Float.NaN : point.z);
        });
    }
}
