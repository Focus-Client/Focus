package unlegit.focus.core.gui.main;

import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import unlegit.focus.Focus;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.font.FontUtils;
import unlegit.focus.core.gui.alt.screens.AltManagerScreen;
import unlegit.focus.core.gui.main.status.StatusWindow;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.rendering.lwjgl.Mouse;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.math.MathUtils;
import unlegit.focus.utilities.impl.misc.Date;
import unlegit.focus.utilities.impl.render.Render2DUtils;
import unlegit.focus.utilities.impl.render.ShaderUtils;

import java.awt.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class MainMenuScreen extends GuiScreen {

    private static final String ICON_SETTINGS = "F";
    private static final String ICON_QUIT = "I";
    private static final float ICON_MARGIN = 2f;
    private static final float GAP = 2f;
    // 1.0f is the most non-ew looking value -unlegit
    private static final float SNOW_HEIGHT = 1.0f;
    private static final float SNOW_HEAD_START_SECONDS = 10.0f;
    private static final ShaderUtils GLINT_SHADER = new ShaderUtils(ShaderUtils.GLINT_FRAGMENT);
    // omg mac I added your suggestion of bg cycling!
    private static final String BG_FOLDER = "focus/gui/menu/bg_";
    private static final String[] BG_EXTENSIONS = {"png", "jpg", "jpeg"};
    private static final float BG_FADE_MS = 500f;
    private static final StatusWindow STATUS_WINDOW = new StatusWindow(198.0f, 106.0f, 2.0f, 21.0f);

    private final List<MenuButton> buttons = new ArrayList<>();
    private final List<MenuSnow> snowList = new ArrayList<>();
    private final List<ResourceLocation> backgrounds = new ArrayList<>();
    private final long initTime = System.currentTimeMillis();

    private MenuButton settingsButton;
    private MenuButton quitButton;

    private float animX;
    private float animY;

    private ScaledResolution sr;
    private String currentLine;

    private long lastSnowWave;
    private int snowSpawnValue = 25;
    private boolean isDecember;
    private ResourceLocation bgLocation;
    private ResourceLocation prevBgLocation;
    private float bgFade = 1f;

    private final String[] lines = {
            "One at a time, works for me.",
            "Focus on what matters.",
            "Become who you want to be.",
            "Never back down, never give up.",
            "The only limit is your imagination.",
            "Enjoy the ride, not just the destination.",
            "Make every moment count.",
            "With great power comes great responsibility.",
            "Push yourself to the limit, and then go beyond.",
            "The best way to predict the future is to create it.",
            "Once you have a goal, you have a direction.",
            "Dream big, work hard, keep going.",
            "Every step of real movement is more important than a dozen programmes.", // - karl marx
            "The harder you work for something, the greater you'll feel when you achieve it.",
            "Success is not how high you have climbed, but how you make a positive difference to the world.",
            "The only limit to our realization of tomorrow will be our doubts of today.",
            "Don't be afraid to give up the good to go for the great.",
            "The future belongs to those who believe in the beauty of their dreams."
    };

    @Override
    public void initGui() {
        Random rng = new Random();
        currentLine = lines[rng.nextInt(lines.length)];

        buttons.clear();
        buttons.add(new MenuButton("Singleplayer", () -> mc.displayGuiScreen(new GuiSelectWorld(this))));
        buttons.add(new MenuButton("Multiplayer", () -> mc.displayGuiScreen(new GuiMultiplayer(this))));
        buttons.add(new MenuButton("Account Manager", () -> mc.displayGuiScreen(new AltManagerScreen())));

        settingsButton = new MenuButton("", () -> mc.displayGuiScreen(new GuiOptions(this, mc.gameSettings)));
        quitButton = new MenuButton("", () -> mc.shutdown()).mutedText();

        isDecember = Date.getMonth().equalsIgnoreCase("december");

        loadBackgrounds();
        applySavedBackground();
        saveBackground();

        if (isDecember) {
            snowList.clear();
            snowSpawnValue = 20;
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        sr = new ScaledResolution(mc);

        if (isDecember) {
            // pps, falls faster later in month
            // genius idea purrorcode
            float fall = 120f * ((float) Math.clamp(Date.getDayOfMonth(), 18, 31) / 31);
            float drift = width / 10f;
            // anti lagspike
            float seconds = Math.min(Render2DUtils.delta, 100f) / 1000f;

            updateSnow(drift, fall, seconds);

            long snowWaveDelay = 500;
            if (lastSnowWave == 0) {
                // run the snow animation about 10 seconds ahead so snow is already falling on open
                float step = snowWaveDelay / 1000f;
                int steps = (int) (SNOW_HEAD_START_SECONDS * 1000f / snowWaveDelay);

                for (int i = 0; i < steps; i++) {
                    updateSnow(drift, fall, step);
                    spawnSnowWave(drift, fall, snowWaveDelay);
                }

                lastSnowWave = System.currentTimeMillis();
            } else if (System.currentTimeMillis() - lastSnowWave >= snowWaveDelay) {
                spawnSnowWave(drift, fall, snowWaveDelay);
                lastSnowWave = System.currentTimeMillis();
            }
        }

        Gui.drawRect(0, 0, width, height, 0xFF000000);

        if (bgFade < 1f && prevBgLocation != null) {
            Render2DUtils.drawImage(prevBgLocation, 0, 0, width, height);
            Render2DUtils.drawImage(bgLocation, 0, 0, width, height, bgFade);
            bgFade = Math.min(1f, bgFade + Math.min(Render2DUtils.delta, 100f) / BG_FADE_MS);
        } else {
            Render2DUtils.drawImage(bgLocation, 0, 0, width, height);
        }

        if (GLINT_SHADER.program != -1) {
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GLINT_SHADER.use();
            GLINT_SHADER.uniformf("u_resolution", (float) width * 4.0f * sr.getScaleFactor(), (float) height * sr.getScaleFactor());
            GLINT_SHADER.uniformf("u_time", (System.currentTimeMillis() - initTime) / 1000f);
            GLINT_SHADER.uniformf("u_color", 0.741f, 0.643f, 0.741f, 0.50f);
            GLINT_SHADER.uniformf("u_speed", 0.25f);
            GLINT_SHADER.uniformf("u_angle", 59.0f);
            GLINT_SHADER.uniformf("u_width", 0.75f);
            GLINT_SHADER.uniformf("u_softness", 0.50f);
            ShaderUtils.drawQuads(0, 0, width, height);
            GLINT_SHADER.stop();
            GlStateManager.disableBlend();
        }

        float w = sr.getScaledWidth();
        float h = sr.getScaledHeight();

        float mx = (mouseX - w / 2f) * 0.01f;
        float my = (mouseY - h / 2f) * 0.01f;
        float follow = 1f - (float) Math.pow(0.95, Math.min(Render2DUtils.delta, 100f) * 30f / 1000f);
        animX += (mx - animX) * follow;
        animY += (my - animY) * follow;

        drawContent(w, h, mouseX, mouseY, w / 2f);

        STATUS_WINDOW.draw(mouseX, mouseY, sr);

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void loadBackgrounds() {
        backgrounds.clear();

        for (int i = 1; ; i++) {
            ResourceLocation location = findBackground(i);

            if (location == null) {
                break;
            }

            backgrounds.add(location);
        }

        if (bgLocation == null || !backgrounds.contains(bgLocation)) {
            bgLocation = backgrounds.get(0);
            prevBgLocation = null;
            bgFade = 1f;
        }
    }

    private void applySavedBackground() {
        Focus.INSTANCE.getMenuConfig().loadFromFile();

        int saved = Focus.INSTANCE.getMenuConfig().getBackground();
        if (saved >= 0 && saved < backgrounds.size()) {
            bgLocation = backgrounds.get(saved);
            prevBgLocation = null;
            bgFade = 1f;
        }
    }

    private void saveBackground() {
        Focus.INSTANCE.getMenuConfig().setBackground(backgrounds.indexOf(bgLocation));
        Focus.INSTANCE.getMenuConfig().saveToFile();
    }

    @Override
    public void onGuiClosed() {
        saveBackground();
    }

    private ResourceLocation findBackground(int index) {
        for (String extension : BG_EXTENSIONS) {
            ResourceLocation location = new ResourceLocation(BG_FOLDER + index + "." + extension);

            try {
                if (mc.getResourceManager().getResource(location) != null) {
                    return location;
                }
            } catch (IOException ignored) {
            }
        }

        return null;
    }

    private void cycleBackground() {
        int next = (backgrounds.indexOf(bgLocation) + 1) % backgrounds.size();

        prevBgLocation = bgLocation;
        bgLocation = backgrounds.get(next);
        bgFade = 0f;
        saveBackground();
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_SPACE && backgrounds.size() > 1) {
            cycleBackground();
            return;
        }

        super.keyTyped(typedChar, keyCode);
    }

    private void updateSnow(float drift, float fall, float seconds) {
        snowList.forEach(snow -> {
            snow.setX(snow.getX() + drift * seconds);
            snow.setY(snow.getY() + fall * seconds);
        });
    }

    private void spawnSnowWave(float drift, float fall, long delay) {
        // start from top
        float reach = drift * height / fall;
        float band = fall * delay / 1000f;

        for (int i = 1; i < snowSpawnValue; i++) {
            snowList.add(new MenuSnow((float) MathUtils.getRandom(-reach, width),
                    (float) MathUtils.getRandom(-band - SNOW_HEIGHT, -SNOW_HEIGHT)));
        }

        snowList.removeIf(snow -> snow.getY() >= height || snow.getX() >= width);
    }

    private void drawContent(float w, float h, float mouseX, float mouseY, float center) {
        float scale = (float) sr.getScaleFactor() / 2;
        CustomFontRenderer font = FontUtils.getScaledFont("focus", 24, scale);
        CustomFontRenderer bFont = FontUtils.getScaledFont("focus-bold", 24, scale);
        CustomFontRenderer font2 = FontUtils.getScaledFont("focus", 16, scale);
        CustomFontRenderer buttonFont = FontUtils.getScaledFont("focus", 14, scale);

        if (font == null || bFont == null || font2 == null || buttonFont == null) {
            return;
        }

        CustomFontRenderer logoFont = FontUtils.getFont("focus-bold", 64);

        float logoSize = 64.0f;
        float logoX = center - logoSize / 2f;

        float buttonHeight = buttonFont.getHeight() + 10f;
        float buttonsHeight = buttons.size() * buttonHeight + (buttons.size() - 1) * GAP;
        float totalHeight = logoFont.getHeight() + GAP + font2.getHeight() + GAP + buttonsHeight;

        float logoY = h / 2f - totalHeight / 2f;
        float lineY = logoY + logoFont.getHeight() - GAP * 2;
        float buttonsY = lineY + font2.getHeight() + GAP;

        if (isDecember) {
            for (MenuSnow snow : snowList) {
                Gui.drawRect2(snow.getX(), snow.getY(), SNOW_HEIGHT, SNOW_HEIGHT, Color.white.getRGB());
            }
        }

        String firstLetter = "§l" + Focus.NAME.charAt(0);
        logoFont.drawStringWithShadow(firstLetter, logoX - 11, logoY, ColorUtils.getColor().getRGB());
        logoFont.drawStringWithShadow(new ChatComponentText(Focus.NAME.substring(1)).getFormattedText(),
                logoX + logoFont.getStringWidth(firstLetter) - 12, logoY, 0xFFFFFFFF);

        font2.drawCenteredString(currentLine, center, lineY, MenuTheme.TEXT.getRGB());

        drawButtons(buttonFont, center, buttonsY, buttonHeight, mouseX, mouseY);
        drawIconButtons(buttonFont, w, mouseX, mouseY);

        font2.drawString(Focus.VERSION + " from", 2, h - font2.getHeight() - 2, MenuTheme.TEXT_MUTE.getRGB());
        font2.drawString(Date.getDate(), 2 + font2.getStringWidth(Focus.VERSION + " from "),
                h - font2.getHeight() - 2, MenuTheme.TEXT.getRGB());

        String creditPrefix = "brought to you by: ";
        String credit = "focus development (unlegit, sunsuke & purrorcode)";
        float creditX = w - font2.getStringWidth(creditPrefix + credit) - 2;
        float creditY = h - font2.getHeight() - 2;

        font2.drawString(creditPrefix, creditX, creditY, MenuTheme.TEXT_MUTE.getRGB());
        font2.drawString(credit, creditX + font2.getStringWidth(creditPrefix), creditY, MenuTheme.TEXT.getRGB());
    }

    private void drawButtons(CustomFontRenderer font, float center, float startY, float buttonHeight, float mx, float my) {
        float columnWidth = 0f;
        for (MenuButton b : buttons) {
            columnWidth = Math.max(columnWidth, b.getLayoutWidth(font.getStringWidth(b.label)));
        }

        float x = center - columnWidth / 2f;
        float y = startY;

        for (MenuButton b : buttons) {
            float textWidth = font.getStringWidth(b.label);

            b.layoutBox(x, y, columnWidth, buttonHeight);
            b.updateHover(mx, my);
            b.renderBox();

            font.drawString(b.label, b.x + (b.width - textWidth) / 2f, b.y + 5f, b.getTextColor());

            y += buttonHeight + GAP;
        }
    }

    private void drawIconButtons(CustomFontRenderer font, float w, float mx, float my) {
        CustomFontRenderer iconFont = FontUtils.getFont("icons", 26);
        float size = font.getHeight() + 10f;

        drawIconButton(settingsButton, ICON_SETTINGS, iconFont, ICON_MARGIN, ICON_MARGIN, size, mx, my);
        drawIconButton(quitButton, ICON_QUIT, iconFont, w - size - ICON_MARGIN, ICON_MARGIN, size, mx, my);
    }

    private void drawIconButton(MenuButton b, String glyph, CustomFontRenderer iconFont,
                                float x, float y, float size, float mx, float my) {
        b.layoutBox(x, y, size, size);
        b.updateHover(mx, my);
        b.renderBox();

        if (iconFont == null) {
            return;
        }

        float gx = b.x + (b.width - iconFont.getStringWidth(glyph)) / 2f + 1;
        if (glyph.equals(ICON_QUIT)) {
            gx += 0.4f;
        }
        float gy = b.y + (b.height - iconFont.getHeight()) / 2f;
        iconFont.drawString(glyph, gx, gy, b.getTextColor());
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();

        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) {
            return;
        }

        int mouseX = Mouse.getEventX() * width / mc.displayWidth;
        int mouseY = height - Mouse.getEventY() * height / mc.displayHeight - 1;

        STATUS_WINDOW.mouseScrolled(mouseX, mouseY, wheel);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (STATUS_WINDOW.mouseClicked(mouseX, mouseY, mouseButton)) {
            return;
        }

        if (mouseButton == 0) {
            if (settingsButton.isHovered(mouseX, mouseY)) {
                settingsButton.mouseClicked();
                return;
            }
            if (quitButton.isHovered(mouseX, mouseY)) {
                quitButton.mouseClicked();
                return;
            }
            for (MenuButton button : buttons) {
                if (button.isHovered(mouseX, mouseY)) {
                    button.mouseClicked();
                    return;
                }
            }
        }

        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        STATUS_WINDOW.mouseReleased(state);
        super.mouseReleased(mouseX, mouseY, state);
    }
}
