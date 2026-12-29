package unlegit.focus.core.font;

import java.awt.*;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public final class FontUtils {

    private static final int SCALED_CACHE_LIMIT = 24;

    private static final int FONT_CACHE_LIMIT = 256;

    private static final Map<String, CustomFontRenderer> fontCache = new LinkedHashMap<String, CustomFontRenderer>(64, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, CustomFontRenderer> eldest) {
            return size() > FONT_CACHE_LIMIT;
        }
    };

    private static final Map<String, CustomFontRenderer> scaledFontCache =
            new LinkedHashMap<String, CustomFontRenderer>(16, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CustomFontRenderer> eldest) {
                    return size() > SCALED_CACHE_LIMIT;
                }
            };

    private FontUtils() {
    }

    public static CustomFontRenderer getFont(String name, int size) {
        return fetch(name, size, CustomFontRenderer.computeResolution());
    }

    public static CustomFontRenderer getFont(String name, int size, float resolutionScale) {
        return fetch(name, size, CustomFontRenderer.computeResolution() * quantize(resolutionScale));
    }

    public static CustomFontRenderer getFontExact(String name, int size, float resolutionScale) {
        return fetch(name, size, CustomFontRenderer.computeResolution() * Math.max(1.0F, resolutionScale));
    }

    private static CustomFontRenderer fetch(String name, int size, float resolution) {
        String cacheKey = name + "|" + size + "|" + resolution;

        CustomFontRenderer cached = fontCache.get(cacheKey);

        if (cached != null) {
            return cached;
        }

        CustomFontRenderer font = new CustomFontRenderer(name, size, Font.PLAIN, true, false, resolution);
        fontCache.put(cacheKey, font);
        return font;
    }

    public static CustomFontRenderer getScaledFont(String name, int size, float scale) {
        return getScaledFont(name, size, scale, 1.0F);
    }

    public static CustomFontRenderer getScaledFont(String name, int size, float scale, float resolutionScale) {
        float resolution = CustomFontRenderer.computeResolution() * quantize(resolutionScale);
        String cacheKey = name + "|" + size + "|" + scale + "|" + resolution;

        synchronized (scaledFontCache) {
            if (scaledFontCache.containsKey(cacheKey)) {
                return scaledFontCache.get(cacheKey);
            }

            CustomFontRenderer original = getFont(name, size);

            if (original == null) {
                return null;
            }

            float newSize = original.getFont().getSize() * scale;

            CustomFontRenderer scaled = new CustomFontRenderer(original.getNameFontTTF(), newSize,
                    Font.PLAIN, true, false, resolution);
            scaledFontCache.put(cacheKey, scaled);
            return scaled;
        }
    }

    private static float quantize(float resolutionScale) {
        if (resolutionScale <= 1.0F) {
            return 1.0F;
        }

        return Math.min(1.5F, Math.round(resolutionScale * 4.0F) / 4.0F);
    }

    public static void clearScaledFontCache() {
        synchronized (scaledFontCache) {
            scaledFontCache.clear();
        }
    }
}