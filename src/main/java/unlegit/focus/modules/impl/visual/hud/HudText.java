package unlegit.focus.modules.impl.visual.hud;

import unlegit.focus.core.font.CustomFontRenderer;

public final class HudText {

    private HudText() {
    }

    public static String fit(CustomFontRenderer font, String text, float maxWidth) {
        return fit(font, text, maxWidth, "...");
    }

    public static String fit(CustomFontRenderer font, String text, float maxWidth, String suffix) {
        if (maxWidth <= 0.0F || text.isEmpty()) {
            return "";
        }

        if (font.getStringWidthF(text) <= maxWidth) {
            return text;
        }

        float suffixWidth = font.getStringWidthF(suffix);

        if (suffixWidth > maxWidth) {
            return "";
        }

        StringBuilder builder = new StringBuilder(text.length());
        float width = suffixWidth;

        for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);
            float characterWidth = font.charWidthF(character);

            if (width + characterWidth > maxWidth) {
                break;
            }

            builder.append(character);
            width += characterWidth;
        }

        return builder.append(suffix).toString();
    }

    public static String truncate(CustomFontRenderer font, String text, float maxWidth) {
        String result = text;

        while (result.length() > 1 && font.getStringWidth(result) > maxWidth) {
            result = result.substring(0, result.length() - 1);
        }

        return result;
    }
}
