package net.optifine;

import net.minecraft.src.Config;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GLUtil;
import unlegit.focus.core.rendering.lwjgl.ContextAttribs;
import unlegit.focus.core.rendering.lwjgl.Display;
import unlegit.focus.core.rendering.lwjgl.LWJGLException;
import unlegit.focus.core.rendering.lwjgl.PixelFormat;

public class GlDebugHandler
{
    public static void createDisplayDebug() throws LWJGLException
    {
        ContextAttribs contextattribs = (new ContextAttribs()).withDebug(true);
        Display.create((new PixelFormat()).withDepthBits(24), contextattribs);

        // LWJGL 3 removed the ARBDebugOutput entry points; GLUtil installs the
        // same callback through whichever of KHR_debug / ARB_debug_output the
        // driver exposes.
        if (GL.getCapabilities().GL_KHR_debug || GL.getCapabilities().GL_ARB_debug_output)
        {
            GLUtil.setupDebugMessageCallback();
        }
    }

    public static void handleMessage(int source, int type, int id, int severity, String message)
    {
        if (!message.contains("glBindFramebuffer"))
        {
            if (!message.contains("Wide lines"))
            {
                if (!message.contains("shader recompiled"))
                {
                    Config.dbg("[LWJGL] source: " + getSource(source) + ", type: " + getType(type) + ", id: " + id + ", severity: " + getSeverity(severity) + ", message: " + message);
                    (new Throwable("StackTrace")).printStackTrace();
                }
            }
        }
    }

    public static String getSource(int source)
    {
        switch (source)
        {
            case 33350:
                return "API";

            case 33351:
                return "WIN";

            case 33352:
                return "SHADER";

            case 33353:
                return "EXT";

            case 33354:
                return "APP";

            case 33355:
                return "OTHER";

            default:
                return getUnknown(source);
        }
    }

    public static String getType(int type)
    {
        switch (type)
        {
            case 33356:
                return "ERROR";

            case 33357:
                return "DEPRECATED";

            case 33358:
                return "UNDEFINED";

            case 33359:
                return "PORTABILITY";

            case 33360:
                return "PERFORMANCE";

            case 33361:
                return "OTHER";

            default:
                return getUnknown(type);
        }
    }

    public static String getSeverity(int severity)
    {
        switch (severity)
        {
            case 37190:
                return "HIGH";

            case 37191:
                return "MEDIUM";

            case 37192:
                return "LOW";

            default:
                return getUnknown(severity);
        }
    }

    private static String getUnknown(int token)
    {
        return "Unknown (0x" + Integer.toHexString(token).toUpperCase() + ")";
    }
}
