package unlegit.focus.core.rendering.lwjgl;

import lombok.Getter;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/**
 * LWJGL 2 compatible polling keyboard backed by GLFW callbacks.
 *
 * <p>Minecraft 1.8.9 drives input with {@code while (Keyboard.next())} over a
 * queue of events whose codes are LWJGL 2 key codes. GLFW instead reports its
 * own key enumeration and, unlike LWJGL 2, delivers characters through a
 * separate callback. This class reconciles the two:</p>
 *
 * <ul>
 *   <li>GLFW key tokens are translated to legacy LWJGL 2 codes on the way in,
 *       so existing key bindings and key code constants keep their meaning.</li>
 *   <li>Events are queued and drained by {@link #next()}, preserving the
 *       LWJGL 2 call pattern.</li>
 *   <li>The character callback writes into the most recently queued key event,
 *       reproducing LWJGL 2's combined {@code getEventKey()} /
 *       {@code getEventCharacter()} pairing. GLFW always fires the character
 *       callback immediately after the key callback for the same press.</li>
 *   <li>{@code GLFW_REPEAT} is gated behind {@link #enableRepeatEvents(boolean)}
 *       to match {@code Keyboard.enableRepeatEvents}.</li>
 * </ul>
 */
public final class Keyboard
{
    public static final int KEY_NONE = 0;
    public static final int KEY_ESCAPE = 1, KEY_1 = 2, KEY_2 = 3, KEY_3 = 4, KEY_4 = 5, KEY_5 = 6, KEY_6 = 7, KEY_7 = 8, KEY_8 = 9, KEY_9 = 10, KEY_0 = 11;
    public static final int KEY_MINUS = 12, KEY_EQUALS = 13, KEY_BACK = 14, KEY_TAB = 15, KEY_Q = 16, KEY_W = 17, KEY_E = 18, KEY_R = 19, KEY_T = 20, KEY_Y = 21, KEY_U = 22, KEY_I = 23, KEY_O = 24, KEY_P = 25, KEY_LBRACKET = 26, KEY_RBRACKET = 27, KEY_RETURN = 28, KEY_LCONTROL = 29;
    public static final int KEY_A = 30, KEY_S = 31, KEY_D = 32, KEY_F = 33, KEY_G = 34, KEY_H = 35, KEY_J = 36, KEY_K = 37, KEY_L = 38, KEY_SEMICOLON = 39, KEY_APOSTROPHE = 40, KEY_GRAVE = 41, KEY_LSHIFT = 42, KEY_BACKSLASH = 43, KEY_Z = 44, KEY_X = 45, KEY_C = 46, KEY_V = 47, KEY_B = 48, KEY_N = 49, KEY_M = 50, KEY_COMMA = 51, KEY_PERIOD = 52, KEY_SLASH = 53, KEY_RSHIFT = 54, KEY_MULTIPLY = 55, KEY_LMENU = 56, KEY_SPACE = 57, KEY_CAPITAL = 58;
    public static final int KEY_F1 = 59, KEY_F2 = 60, KEY_F3 = 61, KEY_F4 = 62, KEY_F5 = 63, KEY_F6 = 64, KEY_F7 = 65, KEY_F8 = 66, KEY_F9 = 67, KEY_F10 = 68, KEY_NUMLOCK = 69, KEY_SCROLL = 70, KEY_NUMPAD7 = 71, KEY_NUMPAD8 = 72, KEY_NUMPAD9 = 73, KEY_SUBTRACT = 74, KEY_NUMPAD4 = 75, KEY_NUMPAD5 = 76, KEY_NUMPAD6 = 77, KEY_ADD = 78, KEY_NUMPAD1 = 79, KEY_NUMPAD2 = 80, KEY_NUMPAD3 = 81, KEY_NUMPAD0 = 82, KEY_DECIMAL = 83;
    public static final int KEY_NUMPADENTER = 156, KEY_RCONTROL = 157, KEY_BACKSPACE = KEY_BACK;
    public static final int KEY_F11 = 87, KEY_F12 = 88, KEY_F13 = 100, KEY_F14 = 101, KEY_F15 = 102, KEY_NUMPADEQUALS = 141, KEY_NUMPADCOMMA = 179, KEY_DIVIDE = 181, KEY_SYSRQ = 183, KEY_RMENU = 184, KEY_PAUSE = 197, KEY_HOME = 199, KEY_UP = 200, KEY_PRIOR = 201, KEY_LEFT = 203, KEY_RIGHT = 205, KEY_END = 207, KEY_DOWN = 208, KEY_NEXT = 209, KEY_INSERT = 210, KEY_DELETE = 211, KEY_LWIN = 219, KEY_RWIN = 220, KEY_APPS = 221, KEY_LMETA = 223, KEY_RMETA = 224;

    private static final ArrayDeque<Event> EVENTS = new ArrayDeque<Event>();
    private static final Map<Integer, Integer> GLFW_TO_LEGACY = new HashMap<Integer, Integer>();
    private static final Map<Integer, Integer> LEGACY_TO_GLFW = new HashMap<Integer, Integer>();
    private static final Map<Integer, String> NAMES = new HashMap<Integer, String>();
    private static long window;
    private static Event current;
    private static Event lastKey;
    @Getter
    private static boolean created;
    private static boolean repeat;

    static
    {
        map(GLFW.GLFW_KEY_ESCAPE, KEY_ESCAPE, "ESC");
        map(GLFW.GLFW_KEY_GRAVE_ACCENT, KEY_GRAVE, "GRAVE");
        map(GLFW.GLFW_KEY_TAB, KEY_TAB, "TAB");
        map(GLFW.GLFW_KEY_ENTER, KEY_RETURN, "RETURN");
        map(GLFW.GLFW_KEY_BACKSPACE, KEY_BACK, "BACK");
        map(GLFW.GLFW_KEY_SPACE, KEY_SPACE, "SPACE");
        map(GLFW.GLFW_KEY_CAPS_LOCK, KEY_CAPITAL, "CAPITAL");
        map(GLFW.GLFW_KEY_NUM_LOCK, KEY_NUMLOCK, "NUMLOCK");
        map(GLFW.GLFW_KEY_SCROLL_LOCK, KEY_SCROLL, "SCROLL");
        map(GLFW.GLFW_KEY_PAUSE, KEY_PAUSE, "PAUSE");
        map(GLFW.GLFW_KEY_PRINT_SCREEN, KEY_SYSRQ, "SYSRQ");

        map(GLFW.GLFW_KEY_MINUS, KEY_MINUS, "MINUS");
        map(GLFW.GLFW_KEY_EQUAL, KEY_EQUALS, "EQUALS");
        map(GLFW.GLFW_KEY_LEFT_BRACKET, KEY_LBRACKET, "LBRACKET");
        map(GLFW.GLFW_KEY_RIGHT_BRACKET, KEY_RBRACKET, "RBRACKET");
        map(GLFW.GLFW_KEY_BACKSLASH, KEY_BACKSLASH, "BACKSLASH");
        map(GLFW.GLFW_KEY_SEMICOLON, KEY_SEMICOLON, "SEMICOLON");
        map(GLFW.GLFW_KEY_APOSTROPHE, KEY_APOSTROPHE, "APOSTROPHE");
        map(GLFW.GLFW_KEY_COMMA, KEY_COMMA, "COMMA");
        map(GLFW.GLFW_KEY_PERIOD, KEY_PERIOD, "PERIOD");
        map(GLFW.GLFW_KEY_SLASH, KEY_SLASH, "SLASH");

        map(GLFW.GLFW_KEY_LEFT_CONTROL, KEY_LCONTROL, "LCONTROL");
        map(GLFW.GLFW_KEY_RIGHT_CONTROL, KEY_RCONTROL, "RCONTROL");
        map(GLFW.GLFW_KEY_LEFT_SHIFT, KEY_LSHIFT, "LSHIFT");
        map(GLFW.GLFW_KEY_RIGHT_SHIFT, KEY_RSHIFT, "RSHIFT");
        map(GLFW.GLFW_KEY_LEFT_ALT, KEY_LMENU, "LMENU");
        map(GLFW.GLFW_KEY_RIGHT_ALT, KEY_RMENU, "RMENU");
        map(GLFW.GLFW_KEY_LEFT_SUPER, KEY_LWIN, "LWIN");
        map(GLFW.GLFW_KEY_RIGHT_SUPER, KEY_RWIN, "RWIN");
        map(GLFW.GLFW_KEY_MENU, KEY_APPS, "APPS");

        map(GLFW.GLFW_KEY_UP, KEY_UP, "UP");
        map(GLFW.GLFW_KEY_DOWN, KEY_DOWN, "DOWN");
        map(GLFW.GLFW_KEY_LEFT, KEY_LEFT, "LEFT");
        map(GLFW.GLFW_KEY_RIGHT, KEY_RIGHT, "RIGHT");
        map(GLFW.GLFW_KEY_INSERT, KEY_INSERT, "INSERT");
        map(GLFW.GLFW_KEY_DELETE, KEY_DELETE, "DELETE");
        map(GLFW.GLFW_KEY_HOME, KEY_HOME, "HOME");
        map(GLFW.GLFW_KEY_END, KEY_END, "END");
        map(GLFW.GLFW_KEY_PAGE_UP, KEY_PRIOR, "PAGEUP");
        map(GLFW.GLFW_KEY_PAGE_DOWN, KEY_NEXT, "PAGEDOWN");

        int[] digits = {KEY_0, KEY_1, KEY_2, KEY_3, KEY_4, KEY_5, KEY_6, KEY_7, KEY_8, KEY_9};

        for (int i = 0; i < digits.length; i++)
        {
            map(GLFW.GLFW_KEY_0 + i, digits[i], String.valueOf(i));
        }

        int[] letters = {KEY_A, KEY_B, KEY_C, KEY_D, KEY_E, KEY_F, KEY_G, KEY_H, KEY_I, KEY_J, KEY_K, KEY_L, KEY_M, KEY_N, KEY_O, KEY_P, KEY_Q, KEY_R, KEY_S, KEY_T, KEY_U, KEY_V, KEY_W, KEY_X, KEY_Y, KEY_Z};

        for (int i = 0; i < letters.length; i++)
        {
            map(GLFW.GLFW_KEY_A + i, letters[i], String.valueOf((char) ('A' + i)));
        }

        int[] functionKeys = {KEY_F1, KEY_F2, KEY_F3, KEY_F4, KEY_F5, KEY_F6, KEY_F7, KEY_F8, KEY_F9, KEY_F10, KEY_F11, KEY_F12, KEY_F13, KEY_F14, KEY_F15};

        for (int i = 0; i < functionKeys.length; i++)
        {
            map(GLFW.GLFW_KEY_F1 + i, functionKeys[i], "F" + (i + 1));
        }

        int[] keypads = {KEY_NUMPAD0, KEY_NUMPAD1, KEY_NUMPAD2, KEY_NUMPAD3, KEY_NUMPAD4, KEY_NUMPAD5, KEY_NUMPAD6, KEY_NUMPAD7, KEY_NUMPAD8, KEY_NUMPAD9};

        for (int i = 0; i < keypads.length; i++)
        {
            map(GLFW.GLFW_KEY_KP_0 + i, keypads[i], "NUMPAD" + i);
        }

        map(GLFW.GLFW_KEY_KP_DECIMAL, KEY_DECIMAL, "DECIMAL");
        map(GLFW.GLFW_KEY_KP_DIVIDE, KEY_DIVIDE, "DIVIDE");
        map(GLFW.GLFW_KEY_KP_MULTIPLY, KEY_MULTIPLY, "MULTIPLY");
        map(GLFW.GLFW_KEY_KP_SUBTRACT, KEY_SUBTRACT, "SUBTRACT");
        map(GLFW.GLFW_KEY_KP_ADD, KEY_ADD, "ADD");
        map(GLFW.GLFW_KEY_KP_ENTER, KEY_NUMPADENTER, "NUMPADENTER");
        map(GLFW.GLFW_KEY_KP_EQUAL, KEY_NUMPADEQUALS, "NUMPADEQUALS");
    }

    private Keyboard()
    {
    }

    private static void map(int glfw, int legacy, String name)
    {
        GLFW_TO_LEGACY.put(glfw, legacy);
        LEGACY_TO_GLFW.put(legacy, glfw);
        NAMES.put(legacy, name);
    }

    static void create(long handle)
    {
        window = handle;
        created = true;

        GLFW.glfwSetKeyCallback(window, (w, key, scan, action, mods) ->
        {
            Integer legacy = GLFW_TO_LEGACY.get(key);

            if (legacy == null || (action == GLFW.GLFW_REPEAT && !repeat))
            {
                return;
            }

            lastKey = new Event(legacy, action != GLFW.GLFW_RELEASE, action == GLFW.GLFW_REPEAT, '\0');
            EVENTS.add(lastKey);
        });

        GLFW.glfwSetCharCallback(window, (w, code) ->
        {
            if (lastKey != null)
            {
                lastKey.character = (char) code;
            }
        });
    }

    static void destroy()
    {
        EVENTS.clear();
        created = false;
        window = 0L;
        current = null;
        lastKey = null;
    }

    public static boolean next()
    {
        return (current = EVENTS.poll()) != null;
    }

    public static int getEventKey()
    {
        return current == null ? KEY_NONE : current.key;
    }

    public static boolean getEventKeyState()
    {
        return current != null && current.state;
    }

    public static char getEventCharacter()
    {
        return current == null ? 0 : current.character;
    }

    public static boolean isRepeatEvent()
    {
        return current != null && current.repeat;
    }

    public static boolean isKeyDown(int key)
    {
        Integer glfw = LEGACY_TO_GLFW.get(key);
        return created && glfw != null && GLFW.glfwGetKey(window, glfw) == GLFW.GLFW_PRESS;
    }

    public static void enableRepeatEvents(boolean value)
    {
        repeat = value;
    }

    public static int getKeyIndex(String name)
    {
        for (Map.Entry<Integer, String> entry : NAMES.entrySet())
        {
            if (entry.getValue().equalsIgnoreCase(name))
            {
                return entry.getKey();
            }
        }

        return KEY_NONE;
    }

    public static String getKeyName(int key)
    {
        String name = NAMES.get(key);
        return name == null ? (key == KEY_NONE ? "NONE" : "KEY_" + key) : name;
    }

    private static final class Event
    {
        private final int key;
        private final boolean state;
        private final boolean repeat;
        private char character;

        private Event(int key, boolean state, boolean repeat, char character)
        {
            this.key = key;
            this.state = state;
            this.repeat = repeat;
            this.character = character;
        }
    }
}