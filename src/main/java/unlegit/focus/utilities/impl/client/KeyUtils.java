package unlegit.focus.utilities.impl.client;

import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.utilities.Utility;
import unlegit.focus.utilities.impl.datatypes.collections.BiMap;

public final class KeyUtils extends Utility {

    public static final int MOUSE_KEY_OFFSET = -100;

    // key mapping for lwjgl i found on a gist, put into kayasaka, ported over to existing keyutils
    private static final BiMap<Integer, String> keyNames = new BiMap<>(256);

    static {
        keyNames.put(0, "KEY_NONE");
        keyNames.put(1, "KEY_ESCAPE");
        keyNames.put(2, "KEY_1");
        keyNames.put(3, "KEY_2");
        keyNames.put(4, "KEY_3");
        keyNames.put(5, "KEY_4");
        keyNames.put(6, "KEY_5");
        keyNames.put(7, "KEY_6");
        keyNames.put(8, "KEY_7");
        keyNames.put(9, "KEY_8");
        keyNames.put(10, "KEY_9");
        keyNames.put(11, "KEY_0");
        keyNames.put(12, "KEY_MINUS");
        keyNames.put(13, "KEY_EQUALS");
        keyNames.put(14, "KEY_BACK");
        keyNames.put(15, "KEY_TAB");
        keyNames.put(16, "KEY_Q");
        keyNames.put(17, "KEY_W");
        keyNames.put(18, "KEY_E");
        keyNames.put(19, "KEY_R");
        keyNames.put(20, "KEY_T");
        keyNames.put(21, "KEY_Y");
        keyNames.put(22, "KEY_U");
        keyNames.put(23, "KEY_I");
        keyNames.put(24, "KEY_O");
        keyNames.put(25, "KEY_P");
        keyNames.put(26, "KEY_LBRACKET");
        keyNames.put(27, "KEY_RBRACKET");
        keyNames.put(28, "KEY_RETURN");
        keyNames.put(29, "KEY_LCONTROL");
        keyNames.put(30, "KEY_A");
        keyNames.put(31, "KEY_S");
        keyNames.put(32, "KEY_D");
        keyNames.put(33, "KEY_F");
        keyNames.put(34, "KEY_G");
        keyNames.put(35, "KEY_H");
        keyNames.put(36, "KEY_J");
        keyNames.put(37, "KEY_K");
        keyNames.put(38, "KEY_L");
        keyNames.put(39, "KEY_SEMICOLON");
        keyNames.put(40, "KEY_APOSTROPHE");
        keyNames.put(41, "KEY_GRAVE");
        keyNames.put(42, "KEY_LSHIFT");
        keyNames.put(43, "KEY_BACKSLASH");
        keyNames.put(44, "KEY_Z");
        keyNames.put(45, "KEY_X");
        keyNames.put(46, "KEY_C");
        keyNames.put(47, "KEY_V");
        keyNames.put(48, "KEY_B");
        keyNames.put(49, "KEY_N");
        keyNames.put(50, "KEY_M");
        keyNames.put(51, "KEY_COMMA");
        keyNames.put(52, "KEY_PERIOD");
        keyNames.put(53, "KEY_SLASH");
        keyNames.put(54, "KEY_RSHIFT");
        keyNames.put(55, "KEY_MULTIPLY");
        keyNames.put(56, "KEY_LMENU");
        keyNames.put(57, "KEY_SPACE");
        keyNames.put(58, "KEY_CAPITAL");
        keyNames.put(59, "KEY_F1");
        keyNames.put(60, "KEY_F2");
        keyNames.put(61, "KEY_F3");
        keyNames.put(62, "KEY_F4");
        keyNames.put(63, "KEY_F5");
        keyNames.put(64, "KEY_F6");
        keyNames.put(65, "KEY_F7");
        keyNames.put(66, "KEY_F8");
        keyNames.put(67, "KEY_F9");
        keyNames.put(68, "KEY_F10");
        keyNames.put(69, "KEY_NUMLOCK");
        keyNames.put(70, "KEY_SCROLL");
        keyNames.put(71, "KEY_NUMPAD7");
        keyNames.put(72, "KEY_NUMPAD8");
        keyNames.put(73, "KEY_NUMPAD9");
        keyNames.put(74, "KEY_SUBTRACT");
        keyNames.put(75, "KEY_NUMPAD4");
        keyNames.put(76, "KEY_NUMPAD5");
        keyNames.put(77, "KEY_NUMPAD6");
        keyNames.put(78, "KEY_ADD");
        keyNames.put(79, "KEY_NUMPAD1");
        keyNames.put(80, "KEY_NUMPAD2");
        keyNames.put(81, "KEY_NUMPAD3");
        keyNames.put(82, "KEY_NUMPAD0");
        keyNames.put(83, "KEY_DECIMAL");
        keyNames.put(87, "KEY_F11");
        keyNames.put(88, "KEY_F12");
        keyNames.put(100, "KEY_F13");
        keyNames.put(101, "KEY_F14");
        keyNames.put(102, "KEY_F15");
        keyNames.put(103, "KEY_F16");
        keyNames.put(104, "KEY_F17");
        keyNames.put(105, "KEY_F18");
        keyNames.put(112, "KEY_KANA");
        keyNames.put(113, "KEY_F19");
        keyNames.put(121, "KEY_CONVERT");
        keyNames.put(123, "KEY_NOCONVERT");
        keyNames.put(125, "KEY_YEN");
        keyNames.put(141, "KEY_NUMPADEQUALS");
        keyNames.put(144, "KEY_CIRCUMFLEX");
        keyNames.put(145, "KEY_AT");
        keyNames.put(146, "KEY_COLON");
        keyNames.put(147, "KEY_UNDERLINE");
        keyNames.put(148, "KEY_KANJI");
        keyNames.put(149, "KEY_STOP");
        keyNames.put(150, "KEY_AX");
        keyNames.put(151, "KEY_UNLABELED");
        keyNames.put(156, "KEY_NUMPADENTER");
        keyNames.put(157, "KEY_RCONTROL");
        keyNames.put(167, "KEY_SECTION");
        keyNames.put(179, "KEY_NUMPADCOMMA");
        keyNames.put(181, "KEY_DIVIDE");
        keyNames.put(183, "KEY_SYSRQ");
        keyNames.put(184, "KEY_RMENU");
        keyNames.put(196, "KEY_FUNCTION");
        keyNames.put(197, "KEY_PAUSE");
        keyNames.put(199, "KEY_HOME");
        keyNames.put(200, "KEY_UP");
        keyNames.put(201, "KEY_PRIOR");
        keyNames.put(203, "KEY_LEFT");
        keyNames.put(205, "KEY_RIGHT");
        keyNames.put(207, "KEY_END");
        keyNames.put(208, "KEY_DOWN");
        keyNames.put(209, "KEY_NEXT");
        keyNames.put(210, "KEY_INSERT");
        keyNames.put(211, "KEY_DELETE");
        keyNames.put(218, "KEY_CLEAR");
        keyNames.put(219, "KEY_LMETA");
        keyNames.put(220, "KEY_RMETA");
        keyNames.put(221, "KEY_APPS");
        keyNames.put(222, "KEY_POWER");
        keyNames.put(223, "KEY_SLEEP");
    }

    public static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1).toLowerCase();
    }

    public static String findKeyString(int code) {
        return keyNames.get(code);
    }

    public static int findKeycode(String name) {
        Integer code = keyNames.inverse(name);
        return code == null ? -1 : code;
    }

    private KeyUtils() {
    }

    public static int mouseButtonToKeyCode(int button) {
        return button + MOUSE_KEY_OFFSET;
    }

    public static boolean isMouseKey(int key) {
        return key < 0;
    }

    public static boolean isModifier(int key) {
        switch (key) {
            case Keyboard.KEY_LSHIFT:
            case Keyboard.KEY_RSHIFT:
            case Keyboard.KEY_LCONTROL:
            case Keyboard.KEY_RCONTROL:
            case Keyboard.KEY_LMENU:
            case Keyboard.KEY_RMENU:
            case Keyboard.KEY_LMETA:
            case Keyboard.KEY_RMETA:
                return true;
            default:
                return false;
        }
    }

    public static boolean sameKey(int first, int second) {
        return first == second;
    }

    public static int getBindableKey(int keyCode) {
        return keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_DELETE
                ? Keyboard.KEY_NONE
                : keyCode;
    }

    public static String getKeyName(int key) {
        if (key == Keyboard.KEY_NONE) {
            return "None";
        }

        if (key < 0) {
            return getMouseButtonName(key - MOUSE_KEY_OFFSET);
        }

        switch (key) {
            case Keyboard.KEY_LSHIFT:
                return "LSHIFT";
            case Keyboard.KEY_RSHIFT:
                return "RSHIFT";
            case Keyboard.KEY_LCONTROL:
                return "LCTRL";
            case Keyboard.KEY_RCONTROL:
                return "RCTRL";
            case Keyboard.KEY_LMENU:
                return "LALT";
            case Keyboard.KEY_RMENU:
                return "RALT";
            case Keyboard.KEY_LMETA:
                return "LMETA";
            case Keyboard.KEY_RMETA:
                return "RMETA";
            case Keyboard.KEY_CAPITAL:
                return "CAPS";
            case Keyboard.KEY_SCROLL:
                return "SCROLL";
            default:
                String name = Keyboard.getKeyName(key);
                return name == null ? "Unknown" : name;
        }
    }

    private static String getMouseButtonName(int button) {
        switch (button) {
            case 0:
                return "LMB";
            case 1:
                return "RMB";
            case 2:
                return "MMB";
            default:
                return "Mouse " + (button + 1);
        }
    }

    public static int stringToKey(String keyName) {
        if (keyName == null) {
            return Keyboard.KEY_NONE;
        }

        String name = keyName.trim().toUpperCase();

        switch (name) {
            case "LMB":
            case "MOUSE0":
            case "MOUSE 0":
                return mouseButtonToKeyCode(0);
            case "RMB":
            case "MOUSE1":
            case "MOUSE 1":
                return mouseButtonToKeyCode(1);
            case "MMB":
            case "MIDDLE":
            case "MOUSE2":
            case "MOUSE 2":
                return mouseButtonToKeyCode(2);
            case "MOUSE3":
            case "MOUSE 3":
                return mouseButtonToKeyCode(3);
            case "MOUSE4":
            case "MOUSE 4":
                return mouseButtonToKeyCode(4);
            case "MOUSE5":
            case "MOUSE 5":
                return mouseButtonToKeyCode(5);

            case "LSHIFT":
            case "SHIFT":
                return Keyboard.KEY_LSHIFT;
            case "LCONTROL":
            case "CTRL":
            case "CONTROL":
                return Keyboard.KEY_LCONTROL;
            case "LALT":
            case "LMENU":
            case "ALT":
            case "MENU":
                return Keyboard.KEY_LMENU;
            case "RALT": return Keyboard.KEY_RMENU;

            case "NONE":
            case "UNBOUND": return Keyboard.KEY_NONE;
            case "CAPS": return Keyboard.KEY_CAPITAL;

            case "ENTER": return Keyboard.KEY_RETURN;
            case "BACKSPACE": return Keyboard.KEY_BACK;

            case "PAGE_UP": return Keyboard.KEY_PRIOR;
            case "PAGE_DOWN": return Keyboard.KEY_NEXT;

            default:
                break;
        }

        int mapped = findKeycode("KEY_" + name);
        if (mapped != -1) {
            return mapped;
        }

        int key = Keyboard.getKeyIndex(keyName.trim());
        return key <= 0 ? Keyboard.KEY_NONE : key;
    }
}