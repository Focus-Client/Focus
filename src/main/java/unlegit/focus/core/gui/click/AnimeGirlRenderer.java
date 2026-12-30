package unlegit.focus.core.gui.click;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import unlegit.focus.modules.impl.visual.ClickGuiModule;
import unlegit.focus.utilities.impl.render.Render2DUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

public final class AnimeGirlRenderer {

    private static final double MARGIN = 6.0D;
    private static final double MIN_ALPHA = 0.02D;
    private static final String DIRECTORY = "assets/minecraft/focus/gui/anime/";
    private static final Map<ClickGuiModule.AnimeGirl, Portrait> PORTRAITS =
            new EnumMap<>(ClickGuiModule.AnimeGirl.class);

    private AnimeGirlRenderer() {
    }

    public static void render(ClickGuiModule.AnimeGirl girl, double right, double bottom, double alpha) {
        if (girl == null || girl == ClickGuiModule.AnimeGirl.NONE || alpha <= MIN_ALPHA) {
            return;
        }

        Portrait portrait = portrait(girl);

        if (portrait == null) {
            return;
        }

        float scale = switch (girl) {
            case AKAME -> 0.5F;
            case MIYABI -> 0.2F;
            default -> 0.25F;
        };

        float width = portrait.width * scale;
        float height = portrait.height * scale;
        float x = (float) (right - MARGIN - width);
        float y = (float) (bottom - height) + 12.0F;

        if (girl == ClickGuiModule.AnimeGirl.YURI) {
            x -= 24.0F;
        }

        if (girl == ClickGuiModule.AnimeGirl.MIYABI) {
            y += 8.0F;
        }

        Render2DUtils.drawImage(portrait.location, x, y, width, height, (float) Math.min(1.0D, alpha));
    }

    private static Portrait portrait(ClickGuiModule.AnimeGirl girl) {
        if (PORTRAITS.containsKey(girl)) {
            Portrait cached = PORTRAITS.get(girl);

            if (cached == null || Minecraft.getMinecraft().getTextureManager().getTexture(cached.location) != null) {
                return cached;
            }
        }

        Portrait loaded = load(girl);

        PORTRAITS.put(girl, loaded);
        return loaded;
    }

    private static Portrait load(ClickGuiModule.AnimeGirl girl) {
        String resource = DIRECTORY + girl.name().toLowerCase(Locale.ROOT) + ".png";

        try (InputStream stream = AnimeGirlRenderer.class.getClassLoader().getResourceAsStream(resource)) {
            if (stream == null) {
                return null;
            }

            BufferedImage image = ImageIO.read(stream);

            if (image == null) {
                return null;
            }

            ResourceLocation location = new ResourceLocation("focus", "anime_girl_" + System.nanoTime());
            Minecraft.getMinecraft().getTextureManager().loadTexture(location, new DynamicTexture(image));

            return new Portrait(location, image.getWidth(), image.getHeight());
        } catch (Exception exception) {
            return null;
        }
    }

    private record Portrait(ResourceLocation location, int width, int height) {
    }
}
