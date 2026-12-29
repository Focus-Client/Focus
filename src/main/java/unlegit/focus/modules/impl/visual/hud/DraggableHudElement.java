package unlegit.focus.modules.impl.visual.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import unlegit.focus.core.config.ConfigValues;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.font.FontUtils;
import unlegit.focus.core.rendering.lwjgl.Mouse;
import unlegit.focus.modules.impl.visual.HudModule;

import java.awt.Color;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public abstract class DraggableHudElement implements HudElement {

    private static final Map<String, DraggableHudElement> components = new LinkedHashMap<>();
    private static final Map<String, JsonObject> pendingPositions = new HashMap<>();

    private static final Minecraft mc = Minecraft.getMinecraft();

    private static String draggingComponent = null;
    private static double dragStartX, dragStartY;

    private static boolean prevLeftDown = false;
    private static boolean prevRightDown = false;
    private static boolean suppressDragUntilRelease = false;

    private static String contextTarget = null;
    private static String contextRender = null;
    private static float contextAlpha = 0f;
    private static double contextBoxX, contextBoxY;
    private static final double CONTEXT_WIDTH = 60;
    private static final double CONTEXT_HEIGHT = 16;
    private static final int MIN_TEXT_ALPHA = 5;

    private static final double SNAP_THRESHOLD = 2;
    private static final double SNAP_PREVIEW = 26;

    private static double guideAlphaLineX = 0;
    private static double guideAlphaLineY = 0;

    private static float overlayAlpha = 0f;
    private static long lastOverlayNanos;
    private static final float OVERLAY_FADE_SPEED = 10.0f;
    private static final int BG_MAX_ALPHA = 170;

    private double x, y, width, height, headerHeight;

    protected DraggableHudElement(String key, double x, double y,
                                  double width, double height, double headerHeight) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.headerHeight = headerHeight;
        components.put(key, this);
        JsonObject pending = pendingPositions.remove(key);

        if (pending != null) {
            load(pending);
        }
    }

    public double getX() {
        return x;
    }

    public void setX(double x) {
        this.x = x;
    }

    public double getY() {
        return y;
    }

    public void setY(double y) {
        this.y = y;
    }

    public double getWidth() {
        return width;
    }

    public void setWidth(double width) {
        this.width = width;
    }

    public double getHeight() {
        return height;
    }

    public void setHeight(double height) {
        this.height = height;
    }

    public double getHeaderHeight() {
        return headerHeight;
    }

    public void setHeaderHeight(double headerHeight) {
        this.headerHeight = headerHeight;
    }

    public void setSize(double width, double height) {
        this.width = width;
        this.height = height;
    }

    public JsonObject save() {
        JsonObject object = new JsonObject();
        object.addProperty("x", x);
        object.addProperty("y", y);
        return object;
    }

    public void load(JsonObject object) {
        if (object == null) {
            return;
        }

        if (object.has("Position") && object.get("Position").isJsonObject()) {
            object = object.getAsJsonObject("Position");
        }

        if (object.has("x")) {
            x = object.get("x").getAsDouble();
        }

        if (object.has("y")) {
            y = object.get("y").getAsDouble();
        }
    }

    public static JsonObject saveAll() {
        JsonObject object = new JsonObject();

        for (Map.Entry<String, DraggableHudElement> entry : components.entrySet()) {
            object.add(entry.getKey(), entry.getValue().save());
        }

        return object;
    }

    public static void loadAll(JsonObject object) {
        if (object == null) {
            return;
        }

        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            JsonObject saved = ConfigValues.readObject(entry.getValue());
            DraggableHudElement component = components.get(entry.getKey());

            if (component != null) {
                component.load(saved);
            } else {
                pendingPositions.put(entry.getKey(), saved);
            }
        }
    }

    protected static List<Rectangle2D> areas(DraggableHudElement... elements) {
        double scale = HudModule.scale();
        List<Rectangle2D> result = new ArrayList<>(elements.length);

        for (DraggableHudElement element : elements) {
            double width = element.getWidth() * scale;
            double height = element.getHeight() * scale;

            if (width <= 0.0D || height <= 0.0D) {
                continue;
            }

            result.add(new Rectangle2D.Double(element.getX(), element.getY(), width, height));
        }

        return result;
    }

    @Override
    public List<Rectangle2D> notificationAreas() {
        return areas(this);
    }

    private static double snapThreshold() {
        return SNAP_THRESHOLD * HudModule.scale();
    }

    private static double displayWidth(DraggableHudElement component) {
        return component.getWidth() * HudModule.scale();
    }

    private static double displayHeight(DraggableHudElement component) {
        return component.getHeight() * HudModule.scale();
    }

    public static void update() {
        if (mc.currentScreen instanceof GuiChat) {
            handleDragging();
        } else {
            draggingComponent = null;
            contextTarget = null;
            contextRender = null;
            contextAlpha = 0f;
            prevLeftDown = Mouse.isButtonDown(0);
            prevRightDown = Mouse.isButtonDown(1);
        }
    }

    public static void clear() {
        draggingComponent = null;
        contextTarget = null;
        contextRender = null;
        contextAlpha = 0f;
        overlayAlpha = 0f;
        lastOverlayNanos = 0L;
        suppressDragUntilRelease = false;
        prevLeftDown = false;
        prevRightDown = false;
        guideAlphaLineX = 0;
        guideAlphaLineY = 0;
    }

    public static void renderOverlay() {
        long now = System.nanoTime();
        float delta = lastOverlayNanos == 0L ? 0.016f
                : Math.min((now - lastOverlayNanos) / 1_000_000_000.0f, 0.1f);
        lastOverlayNanos = now;

        boolean inChat = mc.currentScreen instanceof GuiChat;
        float target = inChat && Mouse.isButtonDown(0) && draggingComponent != null ? 1f : 0f;
        overlayAlpha += (target - overlayAlpha) * (1.0f - (float) Math.exp(-OVERLAY_FADE_SPEED * delta));

        if (Math.abs(target - overlayAlpha) < 0.001f) {
            overlayAlpha = target;
        }

        if (overlayAlpha <= 0.001f) {
            return;
        }

        ScaledResolution sr = new ScaledResolution(mc);
        int width = sr.getScaledWidth();
        int height = sr.getScaledHeight();

        Gui.drawRect2(0, 0, width, height, ((int) (BG_MAX_ALPHA * overlayAlpha)) << 24);

        int gridColor = ((int) (128 * overlayAlpha) << 24) | 0xFFFFFF;
        Gui.drawRect2(width / 2.0f - 0.5f, 0, 1, height, gridColor);
        Gui.drawRect2(0, height / 2.0f - 0.5f, width, 1, gridColor);
    }

    public static void renderGuides() {
        if (mc.currentScreen instanceof GuiChat) {
            drawGuides(new ScaledResolution(mc));
        }
    }

    public static void renderContext() {
        if (contextAlpha > 0.01f && contextRender != null) {
            drawContextBox(new ScaledResolution(mc), contextAlpha);
        }
    }

    private static void handleDragging() {
        ScaledResolution sr = new ScaledResolution(mc);
        int mouseX = Mouse.getX() * sr.getScaledWidth() / mc.displayWidth;
        int mouseY = sr.getScaledHeight() - Mouse.getY() * sr.getScaledHeight() / mc.displayHeight - 1;
        boolean isLeftMouseDown = Mouse.isButtonDown(0);
        boolean isRightMouseDown = Mouse.isButtonDown(1);
        boolean leftClicked = isLeftMouseDown && !prevLeftDown;
        boolean rightClicked = isRightMouseDown && !prevRightDown;

        for (DraggableHudElement component : components.values()) {
            if (component.getWidth() <= 1 && component.getHeight() <= 1) {
                continue;
            }

            if (component.getX() > sr.getScaledWidth()) {
                component.setX(sr.getScaledWidth() - displayWidth(component));
            }

            if (component.getY() > sr.getScaledHeight()) {
                component.setY(sr.getScaledHeight() - displayHeight(component));
            }
        }

        if (rightClicked) {
            String hit = findComponentAt(mouseX, mouseY);

            if (hit != null) {
                contextTarget = hit;
                contextBoxX = clamp(mouseX + 6, 4, sr.getScaledWidth() - CONTEXT_WIDTH - 4);
                contextBoxY = clamp(mouseY + 6, 4, sr.getScaledHeight() - CONTEXT_HEIGHT - 4);
            } else {
                contextTarget = null;
            }
        }

        if (leftClicked && contextTarget != null) {
            if (isInsideContextBox(mouseX, mouseY)) {
                centerComponent(components.get(contextTarget), sr);
                suppressDragUntilRelease = true;
            }

            contextTarget = null;
        }

        if (draggingComponent != null) {
            if (isLeftMouseDown) {
                DraggableHudElement component = components.get(draggingComponent);

                if (component == null) {
                    draggingComponent = null;
                } else {
                    applyClamping(component, mouseX - dragStartX, mouseY - dragStartY, sr);
                }
            } else {
                draggingComponent = null;
            }
        } else if (isLeftMouseDown && !suppressDragUntilRelease) {
            List<Map.Entry<String, DraggableHudElement>> reversed = new ArrayList<>(components.entrySet());
            Collections.reverse(reversed);

            for (Map.Entry<String, DraggableHudElement> entry : reversed) {
                DraggableHudElement component = entry.getValue();

                if (component.getWidth() <= 1 && component.getHeight() <= 1) {
                    continue;
                }

                double x = component.getX();
                double y = component.getY();
                double width = displayWidth(component);
                double height = displayHeight(component);

                if (mouseX >= x - 2 && mouseX <= x + width + 2
                        && mouseY >= y - 2 && mouseY <= y + height + 2) {
                    draggingComponent = entry.getKey();
                    dragStartX = mouseX - component.getX();
                    dragStartY = mouseY - component.getY();
                    break;
                }
            }
        }

        if (!isLeftMouseDown) {
            suppressDragUntilRelease = false;
        }

        if (draggingComponent == null) {
            decayGuides();
        }

        if (contextTarget != null) {
            contextRender = contextTarget;
        }

        float targetAlpha = contextTarget != null ? 1f : 0f;
        contextAlpha += (targetAlpha - contextAlpha) * 0.25f;

        prevLeftDown = isLeftMouseDown;
        prevRightDown = isRightMouseDown;
    }

    private static String findComponentAt(double mouseX, double mouseY) {
        List<Map.Entry<String, DraggableHudElement>> reversed = new ArrayList<>(components.entrySet());
        Collections.reverse(reversed);

        for (Map.Entry<String, DraggableHudElement> entry : reversed) {
            DraggableHudElement component = entry.getValue();

            if (component.getWidth() <= 1 && component.getHeight() <= 1) {
                continue;
            }

            double x = component.getX();
            double y = component.getY();
            double width = displayWidth(component);
            double height = displayHeight(component);

            if (mouseX >= x - 2 && mouseX <= x + width + 2
                    && mouseY >= y - 2 && mouseY <= y + height + 2) {
                return entry.getKey();
            }
        }

        return null;
    }

    private static boolean isInsideContextBox(double mouseX, double mouseY) {
        return mouseX >= contextBoxX && mouseX <= contextBoxX + CONTEXT_WIDTH
                && mouseY >= contextBoxY && mouseY <= contextBoxY + CONTEXT_HEIGHT;
    }

    private static void centerComponent(DraggableHudElement component, ScaledResolution sr) {
        if (component == null) {
            return;
        }

        component.setX((sr.getScaledWidth() - displayWidth(component)) / 2.0);
        component.setY((sr.getScaledHeight() - displayHeight(component)) / 2.0);
    }

    private static void applyClamping(DraggableHudElement component, double rawX, double rawY, ScaledResolution sr) {
        double width = displayWidth(component);
        double height = displayHeight(component);

        double screenWidth = sr.getScaledWidth();
        double screenHeight = sr.getScaledHeight();
        double centerLineX = screenWidth / 2.0;
        double centerLineY = screenHeight / 2.0;

        double centerDistanceX = nearestCenterDistance(rawX, width, centerLineX);
        double centerDistanceY = nearestCenterDistance(rawY, height, centerLineY);
        guideAlphaLineX += (proximity(centerDistanceX) - guideAlphaLineX) * 0.3;
        guideAlphaLineY += (proximity(centerDistanceY) - guideAlphaLineY) * 0.3;

        component.setX(snapAxis(rawX, width, screenWidth, centerLineX));
        component.setY(snapAxis(rawY, height, screenHeight, centerLineY));
    }

    private static double snapAxis(double position, double size, double screenSize, double centerLine) {
        double[] snapPositions = {
                0.0,
                screenSize - size,
                centerLine,
                centerLine - size / 2.0,
                centerLine - size
        };

        double closest = position;
        double closestDistance = snapThreshold();

        for (double snapPosition : snapPositions) {
            double distance = Math.abs(position - snapPosition);

            if (distance <= closestDistance) {
                closest = snapPosition;
                closestDistance = distance;
            }
        }

        return closest;
    }

    private static double nearestCenterDistance(double position, double size, double centerLine) {
        return Math.min(
                Math.abs(position - centerLine),
                Math.min(
                        Math.abs(position + size / 2.0 - centerLine),
                        Math.abs(position + size - centerLine)));
    }

    private static double proximity(double distance) {
        if (distance >= SNAP_PREVIEW) {
            return 0;
        }

        return 1.0 - (distance / SNAP_PREVIEW);
    }

    private static void decayGuides() {
        guideAlphaLineX *= 0.8;
        guideAlphaLineY *= 0.8;
    }

    private static void drawGuides(ScaledResolution sr) {
        int w = sr.getScaledWidth();
        int h = sr.getScaledHeight();

        if (guideAlphaLineX > 0.01) {
            int cx = w / 2;
            Gui.drawRect(cx, 0, cx + 1, h, new Color(200, 200, 210, (int) (guideAlphaLineX * 70)).getRGB());
        }

        if (guideAlphaLineY > 0.01) {
            int cy = h / 2;
            Gui.drawRect(0, cy, w, cy + 1, new Color(200, 200, 210, (int) (guideAlphaLineY * 70)).getRGB());
        }
    }

    private static double clamp(double val, double min, double max) {
        return Math.max(min, Math.min(max, val));
    }

    private static void drawContextBox(ScaledResolution sr, float alpha) {
        int left = (int) contextBoxX;
        int top = (int) contextBoxY;
        int right = (int) (contextBoxX + CONTEXT_WIDTH);
        int bottom = (int) (contextBoxY + CONTEXT_HEIGHT);

        Gui.drawRect(left, top, right, bottom, new Color(68, 68, 68, (int) (alpha * 255)).getRGB());
        Gui.drawRect(left + 1, top + 1, right - 1, bottom - 1, new Color(28, 28, 28, (int) (alpha * 235)).getRGB());

        int textAlpha = Math.min(255, (int) (alpha * 255));

        if (textAlpha < MIN_TEXT_ALPHA) {
            return;
        }

        HudModule hud = HudModule.instance();
        boolean custom = hud == null || HudModule.customFont.getValue();
        String name = custom ? "focus" : "mc";
        CustomFontRenderer font = FontUtils.getScaledFont(name, 18, (float) sr.getScaleFactor() / 2.0f);

        if (font == null) {
            font = FontUtils.getFont(name, 18);
        }

        if (font == null) {
            return;
        }

        String label = "Center";
        float textWidth = font.getStringWidth(label);
        float textHeight = font.getHeight();
        float textX = (float) (contextBoxX + (CONTEXT_WIDTH - textWidth) / 2);
        float textY = (float) (contextBoxY + (CONTEXT_HEIGHT - textHeight) / 2);
        font.drawString(label, textX, textY, new Color(196, 199, 199, textAlpha).getRGB());
    }
}
