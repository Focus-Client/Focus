package unlegit.focus.core.rendering.lwjgl;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.glfw.GLFWFramebufferSizeCallback;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryStack;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;

/**
 * LWJGL 2 compatible window abstraction implemented on top of GLFW.
 *
 * <p>The client targets Minecraft 1.8.9, whose display code is written against
 * the LWJGL 2 {@code Display} static API. Rather than rewriting every call
 * site, this class exposes that same surface and forwards it to GLFW. GLFW owns
 * the real window; {@code getWidth}/{@code getHeight} report the current
 * framebuffer size so resize handling keeps working.</p>
 */
public final class Display
{
    private static final String DEFAULT_TITLE = "Focus";
    private static final Logger LOGGER = LogManager.getLogger("Display");
    private static final String ICON_RESOURCE = "/assets/minecraft/focus/gui/logo.png";

    private static long window;
    private static boolean created;
    private static boolean glfwInitialized;
    private static boolean wayland;
    private static boolean fullscreen;
    private static int windowedX = Integer.MIN_VALUE;
    private static int windowedY = Integer.MIN_VALUE;
    private static boolean resizable = true;
    private static boolean resized;
    private static DisplayMode requestedMode = new DisplayMode(854, 480);
    private static DisplayMode currentMode = requestedMode;
    private static GLFWFramebufferSizeCallback framebufferCallback;

    private Display()
    {
    }

    public static void create() throws LWJGLException
    {
        create(new PixelFormat(), new ContextAttribs());
    }

    public static void create(PixelFormat format) throws LWJGLException
    {
        create(format, new ContextAttribs());
    }

    public static void create(PixelFormat format, ContextAttribs attributes) throws LWJGLException
    {
        if (created)
        {
            return;
        }

        if (!ensureGlfw())
        {
            throw new LWJGLException("Unable to initialize GLFW");
        }

        GLFW.glfwDefaultWindowHints();
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_RESIZABLE, resizable ? GLFW.GLFW_TRUE : GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_DEPTH_BITS, format.depthBits());

        // with display scaling on (normal on Wayland and macOS) the framebuffer is bigger than the window,
        // and Minecraft assumes they're the same size, so mouse clicks land in the wrong place
        GLFW.glfwWindowHint(GLFW.GLFW_SCALE_FRAMEBUFFER, GLFW.GLFW_FALSE);

        if (format.samples() > 0)
        {
            GLFW.glfwWindowHint(GLFW.GLFW_SAMPLES, format.samples());
        }

        if (attributes.debug())
        {
            GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_DEBUG_CONTEXT, GLFW.GLFW_TRUE);
        }

        // Minecraft 1.8.9 renders with the fixed-function pipeline and
        // immediate mode, which requires a compatibility profile context.
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, attributes.majorVersion());
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, attributes.minorVersion());
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_ANY_PROFILE);

        GLFWVidMode desktop = GLFW.glfwGetVideoMode(GLFW.glfwGetPrimaryMonitor());

        int width = requestedMode.getWidth();
        int height = requestedMode.getHeight();
        long monitor = fullscreen ? GLFW.glfwGetPrimaryMonitor() : 0L;

        if (fullscreen && desktop != null)
        {
            width = desktop.width();
            height = desktop.height();
            currentMode = new DisplayMode(width, height,
                    desktop.redBits() + desktop.greenBits() + desktop.blueBits(),
                    desktop.refreshRate());
        }

        window = GLFW.glfwCreateWindow(width, height, DEFAULT_TITLE, monitor, 0L);

        if (window == 0L)
        {
            throw new LWJGLException("Unable to create GLFW window");
        }

        // Wayland doesn't let apps place their window, the compositor does
        if (!wayland && !fullscreen && windowedX == Integer.MIN_VALUE && windowedY == Integer.MIN_VALUE && desktop != null)
        {
            GLFW.glfwSetWindowPos(window,
                    Math.max(0, (desktop.width() - width) / 2),
                    Math.max(0, (desktop.height() - height) / 2));
        }

        GLFW.glfwMakeContextCurrent(window);

        // Must happen after the context is current and before any GL call.
        GL.createCapabilities();

        Keyboard.create(window);
        Mouse.create(window);

        framebufferCallback = GLFW.glfwSetFramebufferSizeCallback(window, (handle, w, h) ->
        {
            currentMode = new DisplayMode(Math.max(1, w), Math.max(1, h),
                    currentMode.getBitsPerPixel(), currentMode.getFrequency());
            resized = true;
        });

        GLFW.glfwSwapInterval(0);
        GLFW.glfwShowWindow(window);
        created = true;

        loadClientIcon();
    }

    public static boolean isCreated()
    {
        return created;
    }

    public static boolean exists()
    {
        return created;
    }

    public static long getWindow()
    {
        return window;
    }

    public static int getWidth()
    {
        return currentMode.getWidth();
    }

    public static int getHeight()
    {
        return currentMode.getHeight();
    }

    public static boolean isActive()
    {
        return created && GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE;
    }

    public static boolean isCloseRequested()
    {
        return created && GLFW.glfwWindowShouldClose(window);
    }

    /** Reads and clears the pending-resize latch, matching LWJGL 2 semantics. */
    public static boolean wasResized()
    {
        boolean value = resized;
        resized = false;
        return value;
    }

    public static DisplayMode getDisplayMode()
    {
        return currentMode;
    }

    public static DisplayMode getDesktopDisplayMode()
    {
        if (!ensureGlfw())
        {
            return currentMode;
        }

        long monitor = GLFW.glfwGetPrimaryMonitor();

        if (monitor == 0L)
        {
            return currentMode;
        }

        GLFWVidMode mode = GLFW.glfwGetVideoMode(monitor);
        return mode == null ? currentMode : new DisplayMode(mode.width(), mode.height(),
                mode.redBits() + mode.greenBits() + mode.blueBits(), mode.refreshRate());
    }

    public static DisplayMode[] getAvailableDisplayModes()
    {
        if (!ensureGlfw())
        {
            return new DisplayMode[] {currentMode};
        }

        long monitor = GLFW.glfwGetPrimaryMonitor();

        if (monitor == 0L)
        {
            return new DisplayMode[] {currentMode};
        }

        GLFWVidMode.Buffer modes = GLFW.glfwGetVideoModes(monitor);

        if (modes == null)
        {
            return new DisplayMode[] {getDesktopDisplayMode()};
        }

        DisplayMode[] result = new DisplayMode[modes.remaining()];

        for (int i = 0; i < result.length; i++)
        {
            GLFWVidMode mode = modes.get(i);
            result[i] = new DisplayMode(mode.width(), mode.height(),
                    mode.redBits() + mode.greenBits() + mode.blueBits(), mode.refreshRate());
        }

        return result;
    }

    public static void setDisplayMode(DisplayMode mode)
    {
        requestedMode = mode;

        if (created && !fullscreen)
        {
            resize(mode.getWidth(), mode.getHeight());
        }
    }

    public static void setFullscreen(boolean value)
    {
        if (created && value && !wayland)
        {
            try (MemoryStack stack = MemoryStack.stackPush())
            {
                IntBuffer x = stack.mallocInt(1);
                IntBuffer y = stack.mallocInt(1);
                GLFW.glfwGetWindowPos(window, x, y);
                windowedX = x.get(0);
                windowedY = y.get(0);
            }
        }

        fullscreen = value;

        if (!created)
        {
            return;
        }

        if (value)
        {
            long monitor = GLFW.glfwGetPrimaryMonitor();

            if (monitor == 0L)
            {
                return;
            }

            GLFWVidMode mode = GLFW.glfwGetVideoMode(monitor);

            if (mode == null)
            {
                return;
            }

            GLFW.glfwSetWindowMonitor(window, monitor, 0, 0, mode.width(), mode.height(), mode.refreshRate());
            currentMode = new DisplayMode(mode.width(), mode.height(),
                    mode.redBits() + mode.greenBits() + mode.blueBits(), mode.refreshRate());
        }
        else
        {
            int x = windowedX == Integer.MIN_VALUE ? 0 : windowedX;
            int y = windowedY == Integer.MIN_VALUE ? 0 : windowedY;
            GLFW.glfwSetWindowMonitor(window, 0L, x, y, requestedMode.getWidth(), requestedMode.getHeight(), 0);
            currentMode = requestedMode;
        }

        resized = true;
    }

    public static void setResizable(boolean value)
    {
        resizable = value;

        if (created)
        {
            GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_RESIZABLE, value ? GLFW.GLFW_TRUE : GLFW.GLFW_FALSE);
        }
    }

    public static void setTitle(String title)
    {
        if (created)
        {
            GLFW.glfwSetWindowTitle(window, title);
        }
    }

    public static void setLocation(int x, int y)
    {
        if (created && !wayland)
        {
            GLFW.glfwSetWindowPos(window, x, y);
        }
    }

    public static void setVSyncEnabled(boolean enabled)
    {
        if (created)
        {
            GLFW.glfwMakeContextCurrent(window);
            GLFW.glfwSwapInterval(enabled ? 1 : 0);
        }
    }

    /**
     * @param icons raw RGBA buffers, each holding a square {@code size * size} image
     */
    public static void setIcon(ByteBuffer[] icons)
    {
        if (!created || icons == null || icons.length == 0)
        {
            return;
        }

        GLFWImage.Buffer images = GLFWImage.malloc(icons.length);

        try
        {
            for (int i = 0; i < icons.length; i++)
            {
                ByteBuffer data = icons[i];
                int pixels = data == null ? 0 : data.remaining() / 4;
                int size = (int) Math.sqrt(pixels);

                if (size > 0 && size * size == pixels)
                {
                    images.position(i).width(size).height(size).pixels(data);
                }
            }

            // position(i) above selects each struct without advancing the
            // buffer's write position, so flip() would produce an empty range.
            images.position(0).limit(icons.length);
            if (!wayland)
            {
                // Wayland takes the icon from the .desktop file instead
                GLFW.glfwSetWindowIcon(window, images);
            }
        }
        finally
        {
            images.free();
        }
    }

    public static void update()
    {
        if (!created)
        {
            return;
        }

        GLFW.glfwPollEvents();
        GLFW.glfwSwapBuffers(window);
    }

    public static void sync(int fps)
    {
        // LWJGL 2's frame limiter (taken from Radiant), it accounts for the time the frame took to render
        Sync.sync(fps);
    }

    public static void destroy()
    {
        if (!created)
        {
            return;
        }

        Keyboard.destroy();
        Mouse.destroy();

        if (framebufferCallback != null)
        {
            framebufferCallback.free();
            framebufferCallback = null;
        }

        GLFW.glfwDestroyWindow(window);
        GLFW.glfwTerminate();

        window = 0L;
        created = false;
        glfwInitialized = false;
    }

    private static boolean ensureGlfw()
    {
        if (glfwInitialized)
        {
            return true;
        }

        // without this every GLFW failure is silent
        GLFW.glfwSetErrorCallback((error, description) ->
                LOGGER.warn("GLFW error {}: {}", String.format("0x%X", error), GLFWErrorCallback.getDescription(description)));

        // GLFW 3.4 picks native Wayland whenever it can. Wayland doesn't let apps move their window or
        // set an icon, and needs libdecor for a title bar, so go through XWayland when it's there.
        // -Dfocus.wayland=true to use native Wayland anyway.
        if (!Boolean.getBoolean("focus.wayland") && System.getenv("DISPLAY") != null
                && GLFW.glfwPlatformSupported(GLFW.GLFW_PLATFORM_X11))
        {
            GLFW.glfwInitHint(GLFW.GLFW_PLATFORM, GLFW.GLFW_PLATFORM_X11);
        }

        glfwInitialized = GLFW.glfwInit();

        if (glfwInitialized)
        {
            wayland = GLFW.glfwGetPlatform() == GLFW.GLFW_PLATFORM_WAYLAND;
            LOGGER.info("GLFW {} on {}", GLFW.glfwGetVersionString(), wayland ? "Wayland" : "X11/other");
        }

        return glfwInitialized;
    }

    private static void resize(int width, int height)
    {
        boolean decorated = !"true".equalsIgnoreCase(System.getProperty("org.lwjgl.opengl.Window.undecorated", "false"));
        GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_DECORATED, decorated ? GLFW.GLFW_TRUE : GLFW.GLFW_FALSE);
        GLFW.glfwSetWindowSize(window, Math.max(1, width), Math.max(1, height));
        currentMode = new DisplayMode(Math.max(1, width), Math.max(1, height),
                currentMode.getBitsPerPixel(), currentMode.getFrequency());
        resized = true;
    }

    /** Applies the bundled Focus logo to the window at creation time. */
    private static void loadClientIcon()
    {
        try (InputStream input = Display.class.getResourceAsStream(ICON_RESOURCE))
        {
            if (input == null)
            {
                return;
            }

            BufferedImage source = ImageIO.read(input);

            if (source == null)
            {
                return;
            }

            setIcon(new ByteBuffer[] {toIconPixels(source, 64), toIconPixels(source, 32)});
        }
        catch (Throwable ignored)
        {
            // A missing or unsupported icon must never prevent the client
            // window from starting. Native images can lack optional AWT
            // classes, which surface as Errors rather than Exceptions.
        }
    }

    private static ByteBuffer toIconPixels(BufferedImage source, int size)
    {
        BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = scaled.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics.drawImage(source, 0, 0, size, size, null);
        graphics.dispose();

        ByteBuffer pixels = ByteBuffer.allocateDirect(size * size * 4);

        for (int y = 0; y < size; y++)
        {
            for (int x = 0; x < size; x++)
            {
                int argb = scaled.getRGB(x, y);
                pixels.put((byte) ((argb >> 16) & 0xFF));
                pixels.put((byte) ((argb >> 8) & 0xFF));
                pixels.put((byte) (argb & 0xFF));
                pixels.put((byte) ((argb >> 24) & 0xFF));
            }
        }

        return pixels.flip();
    }
}