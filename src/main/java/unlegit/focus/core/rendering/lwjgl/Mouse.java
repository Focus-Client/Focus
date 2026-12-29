package unlegit.focus.core.rendering.lwjgl;

import lombok.Getter;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;

/**
 * LWJGL 2 compatible polling mouse backed by GLFW callbacks.
 *
 * <p>Three behaviours from LWJGL 2 are deliberately preserved because vanilla
 * GUI code depends on them:</p>
 *
 * <ul>
 *   <li><b>Y is flipped.</b> LWJGL 2 reports the cursor from the bottom-left of
 *       the window, GLFW from the top-left. Events are converted on the way in
 *       so {@code getEventY()} keeps its original orientation.</li>
 *   <li><b>Motion events are synthesised.</b> LWJGL 2 pushes an event with
 *       {@code getEventButton() == -1} whenever the cursor moves. Vanilla
 *       {@code GuiScreen.handleMouseInput} relies on those to implement slider
 *       dragging, so they are recreated here rather than dropped.</li>
 *   <li><b>Programmatic warps are suppressed.</b> GLFW echoes a cursor position
 *       callback in response to {@code glfwSetCursorPos}; that echo is swallowed
 *       so {@code MouseHelper} and freecam warps do not inject a phantom
 *       delta.</li>
 * </ul>
 */
public final class Mouse
{
    private static final ArrayDeque<Event> EVENTS = new ArrayDeque<Event>();
    private static long window;
    @Getter
    private static boolean created;
    private static boolean suppressNextMotion;
    private static double x;
    private static double y;
    private static double dx;
    private static double dy;
    private static Event current;

    private Mouse()
    {
    }

    static void create(long handle)
    {
        window = handle;
        created = true;
        suppressNextMotion = false;

        GLFW.glfwSetCursorPosCallback(window, (w, xpos, ypos) ->
        {
            double oldX = x;
            double oldY = y;
            x = xpos;
            y = Display.getHeight() - ypos - 1;

            double moveX = x - oldX;
            double moveY = y - oldY;

            if (suppressNextMotion)
            {
                suppressNextMotion = false;
                return;
            }

            dx += moveX;
            dy += moveY;

            if (moveX != 0.0 || moveY != 0.0)
            {
                EVENTS.add(new Event((int) x, (int) y, -1, false, 0));
            }
        });

        GLFW.glfwSetMouseButtonCallback(window, (w, button, action, mods) ->
                EVENTS.add(new Event((int) x, (int) y, button, action == GLFW.GLFW_PRESS, 0)));

        GLFW.glfwSetScrollCallback(window, (w, xoff, yoff) ->
                EVENTS.add(new Event((int) x, (int) y, -1, false, (int) (yoff * 120))));
    }

    static void destroy()
    {
        EVENTS.clear();
        current = null;
        created = false;
        suppressNextMotion = false;
        dx = dy = 0.0;
        window = 0L;
    }

    public static boolean next()
    {
        return (current = EVENTS.poll()) != null;
    }

    public static int getButtonCount()
    {
        return GLFW.GLFW_MOUSE_BUTTON_LAST + 1;
    }

    public static int getEventButton()
    {
        return current == null ? -1 : current.button;
    }

    public static boolean getEventButtonState()
    {
        return current != null && current.state;
    }

    public static int getEventX()
    {
        return current == null ? getX() : current.x;
    }

    public static int getEventY()
    {
        return current == null ? getY() : current.y;
    }

    public static int getEventDWheel()
    {
        return current == null ? 0 : current.wheel;
    }

    public static int getX()
    {
        return (int) x;
    }

    public static int getY()
    {
        return (int) y;
    }

    public static int getDWheel()
    {
        int value = 0;

        for (Event event : EVENTS)
        {
            value += event.wheel;
        }

        return value;
    }

    public static int getDX()
    {
        int value = (int) dx;
        dx = 0.0;
        return value;
    }

    public static int getDY()
    {
        int value = (int) dy;
        dy = 0.0;
        return value;
    }

    public static boolean isButtonDown(int button)
    {
        return created && GLFW.glfwGetMouseButton(window, button) == GLFW.GLFW_PRESS;
    }

    public static boolean isInsideWindow()
    {
        return Display.isActive();
    }

    public static void setCursorPosition(int xpos, int ypos)
    {
        if (created)
        {
            x = xpos;
            y = Display.getHeight() - ypos - 1;
            dx = dy = 0.0;
            suppressNextMotion = true;
            GLFW.glfwSetCursorPos(window, xpos, Display.getHeight() - ypos - 1);
        }
    }

    public static void setGrabbed(boolean value)
    {
        if (created)
        {
            dx = dy = 0.0;

            if (value)
            {
                x = Display.getWidth() / 2.0;
                y = Display.getHeight() / 2.0;
                suppressNextMotion = true;
            }

            GLFW.glfwSetInputMode(window, GLFW.GLFW_CURSOR,
                    value ? GLFW.GLFW_CURSOR_DISABLED : GLFW.GLFW_CURSOR_NORMAL);
        }
    }

    public static boolean isGrabbed()
    {
        return created && GLFW.glfwGetInputMode(window, GLFW.GLFW_CURSOR) == GLFW.GLFW_CURSOR_DISABLED;
    }

    private static final class Event
    {
        private final int x;
        private final int y;
        private final int button;
        private final int wheel;
        private final boolean state;

        private Event(int x, int y, int button, boolean state, int wheel)
        {
            this.x = x;
            this.y = y;
            this.button = button;
            this.state = state;
            this.wheel = wheel;
        }
    }
}