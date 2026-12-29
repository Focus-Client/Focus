package unlegit.focus.components.impl;

import lombok.NonNull;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import org.jspecify.annotations.Nullable;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.annotations.EventPriority;
import unlegit.focus.core.events.impl.client.GameStopEvent;
import unlegit.focus.core.events.impl.render.Render2DEvent;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.font.FontUtils;
import unlegit.focus.core.gui.BgColors;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.modules.impl.visual.HudModule;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.client.TimerUtils;
import unlegit.focus.utilities.impl.render.Render2DUtils;

import java.awt.Color;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;

public final class NotificationComponent {

    private static final int DEFAULT_DELAY = 2_000;
    private static final int MAX_NOTIFICATIONS = 32;
    private static final double ROW_SPACING = 1.5;
    private static final double ROW_HEIGHT = 26;
    private static final double OFFSET = ROW_HEIGHT + 2;
    private static final double ANIMATION_SPEED = 38.0;
    private static final double EXIT_ANIMATION_SPEED = 34.0;
    private static final double EXIT_REFLOW = 50;
    private static final double BASE_Y = 65;
    private static final double RENDER_Y_OFFSET = 46;
    private static final double OBSTACLE_GAP = -2;

    private static final Color NOTIFICATION_BG = BgColors.MAIN;
    private static final List<Notification> NOTIFICATIONS = new CopyOnWriteArrayList<>();

    @EventLink(value = EventPriority.VERY_HIGH)
    public void onRender(Render2DEvent event) {
        if (mc.currentScreen == null) {
            render();
        }
    }

    @EventLink
    public void onGameStop(GameStopEvent event) {
        NOTIFICATIONS.clear();
    }

    public void renderScreen() {
        render();
    }

    private void render() {
        if (NOTIFICATIONS.isEmpty()) {
            return;
        }

        update();
        draw();
    }

    private void update() {
        double delta = Math.min(Math.max(Render2DUtils.delta, 1), 50) / 1000.0;
        double animation = 1.0 - Math.exp(-ANIMATION_SPEED * delta);
        double exitAnimation = 1.0 - Math.exp(-EXIT_ANIMATION_SPEED * delta);

        double maxWidth = 0;
        int minIndex = Integer.MAX_VALUE;
        int maxIndex = -1;

        for (int index = 0; index < NOTIFICATIONS.size(); index++) {
            Notification notification = NOTIFICATIONS.get(index);

            if (notification.isExiting()) {
                continue;
            }

            maxWidth = Math.max(maxWidth, widthOf(notification));
            minIndex = Math.min(minIndex, index);
            maxIndex = Math.max(maxIndex, index);
        }

        double bottomOffset = hudOffset(maxWidth, minIndex, maxIndex);

        for (int index = 0; index < NOTIFICATIONS.size(); index++) {
            Notification notification = NOTIFICATIONS.get(index);
            double width = widthOf(notification);

            if (!notification.isInitialized()) {
                notification.setInitialized(true);
                notification.setX(-width);
                notification.setY(-OFFSET);
                notification.getTimer().reset();
            }

            if (notification.isExiting()) {
                notification.setX(approach(notification.getX(), -width - OFFSET, exitAnimation));
                notification.setY(approach(notification.getY(), -OFFSET, exitAnimation));

                if (notification.getX() <= -width - OFFSET + EXIT_REFLOW
                        && notification.getY() <= -OFFSET + EXIT_REFLOW) {
                    remove(notification);
                }
                continue;
            }

            double targetY = BASE_Y + index * (ROW_HEIGHT + ROW_SPACING) + bottomOffset;
            notification.setX(approach(notification.getX(), width, animation));
            notification.setY(approach(notification.getY(), targetY, animation));

            if (notification.isEntering()
                    && Math.abs(notification.getX() - width) < 0.5
                    && Math.abs(notification.getY() - targetY) < 0.5) {
                notification.setEntering(false);
                notification.getTimer().reset();
            }

            if (!notification.isEntering()
                    && notification.getTimer().hasTimeElapsed(notification.getDelay())) {
                notification.setExiting(true);
            }
        }
    }

    private static double widthOf(Notification notification) {
        CustomFontRenderer titleFont = FontUtils.getFont("focus-bold", 18);
        CustomFontRenderer messageFont = FontUtils.getFont("focus", 18);
        String title = notification.getCallReason() == null
                ? "Notification"
                : notification.getCallReason();

        return Math.max(
                messageFont.getStringWidth(notification.getMessage()),
                titleFont.getStringWidth(title)
        ) + 12;
    }

    private static double hudOffset(double notificationWidth, int minIndex, int maxIndex) {
        if (maxIndex < 0) {
            return 0;
        }

        HudModule hud = HudModule.instance();

        if (hud == null || !hud.isEnabled()) {
            return 0;
        }

        List<Rectangle2D> obstacles = hud.notificationAreas();

        if (obstacles.isEmpty()) {
            return 0;
        }

        ScaledResolution resolution = new ScaledResolution(mc);
        double screenWidth = resolution.getScaledWidth();
        double screenHeight = resolution.getScaledHeight();
        double bandLeft = screenWidth - notificationWidth + 2;
        double bandRight = screenWidth + 2;
        double stackBottom = screenHeight - BASE_Y + RENDER_Y_OFFSET + ROW_HEIGHT
                - minIndex * (ROW_HEIGHT + ROW_SPACING);
        double stackHeight = ROW_HEIGHT + (maxIndex - minIndex) * (ROW_HEIGHT + ROW_SPACING);

        double offset = 0;
        boolean shifted;

        do {
            shifted = false;

            for (Rectangle2D obstacle : obstacles) {
                if (obstacle.getMaxX() <= bandLeft || obstacle.getMinX() >= bandRight) {
                    continue;
                }

                double lower = stackBottom - (obstacle.getMaxY() + OBSTACLE_GAP) - stackHeight;
                double upper = stackBottom - (obstacle.getMinY() - OBSTACLE_GAP);

                if (upper <= 0 || offset <= lower || offset >= upper) {
                    continue;
                }

                offset = upper;
                shifted = true;
            }
        } while (shifted);

        return Math.max(0, Math.min(offset, stackBottom - stackHeight));
    }

    private static double approach(double current, double target, double amount) {
        return current + (target - current) * amount;
    }

    public static void pop(@NonNull String message, int delay) {
        Notification notification = new Notification(message, delay);

        for (Notification previous : NOTIFICATIONS) {
            if (notification.getMessage().equalsIgnoreCase(previous.getMessage())) {
                previous.getTimer().reset();
                previous.setExiting(false);
                return;
            }
        }

        notification.getTimer().reset();
        add(notification);
    }

    public static void pop(@NonNull String callReason, @NonNull String message, int delay) {
        Notification notification = new Notification(callReason, message, delay);
        notification.getTimer().reset();
        add(notification);
    }

    public static void pop(@NonNull String message) {
        pop(message, DEFAULT_DELAY);
    }

    public static void pop(@NonNull String callReason, @NonNull String message) {
        pop(callReason, message, DEFAULT_DELAY);
    }

    private static void add(@NonNull Notification notification) {
        while (NOTIFICATIONS.size() >= MAX_NOTIFICATIONS) {
            NOTIFICATIONS.remove(0);
        }
        NOTIFICATIONS.add(notification);
    }

    private static void remove(@Nullable Notification notification) {
        NOTIFICATIONS.remove(notification);
    }

    private void draw() {
        ScaledResolution resolution = new ScaledResolution(mc);

        for (Notification notification : NOTIFICATIONS) {
            renderNotification(notification, resolution);
        }
    }

    private void renderNotification(Notification notification, ScaledResolution resolution) {
        float padding = 4;
        float x = (float) notification.getX();
        float y = (float) (resolution.getScaledHeight() - notification.getY() + 38);

        String title = notification.getCallReason() == null ? "Notification" : notification.getCallReason();
        String message = notification.getMessage();

        CustomFontRenderer titleFont = FontUtils.getFont("focus-bold", 18);
        CustomFontRenderer font = FontUtils.getFont("focus", 18);
        float titleWidth = titleFont.getStringWidth(title);
        float messageWidth = font.getStringWidth(message);
        float width = Math.max(titleWidth, messageWidth) + padding * 2;

        float left = resolution.getScaledWidth() - x + 2;
        Color accent = ColorUtils.getColor();

        Gui.drawRect2(left, y, width, 26, NOTIFICATION_BG.getRGB());
        Render2DUtils.drawCenteredGradientRect(left, y - 0.5f, left + width, y + 1.0f + font.getHeight(),
                accent.darker().getRGB(), accent.darker().darker().getRGB());

        font.drawStringWithShadow(title,
                (float) GuiDraw.centerX(left, width, font.getStringWidthF(title)),
                y + 0.5f,
                Color.WHITE.getRGB());
        font.drawStringWithShadow(message, left + padding + 0.5f, y + 14, Color.WHITE.getRGB());
    }

    public static final class Notification {

        private final String message;
        private final int delay;
        private final TimerUtils timer = new TimerUtils();
        private String callReason;
        private boolean initialized;
        private boolean entering = true;
        private boolean exiting;
        private double x;
        private double y;

        public Notification(String message, int delay) {
            this.message = message;
            this.delay = delay;
        }

        public Notification(String callReason, String message, int delay) {
            this.callReason = callReason;
            this.message = message;
            this.delay = delay;
        }

        public String getMessage() {
            return message;
        }

        public TimerUtils getTimer() {
            return timer;
        }

        public int getDelay() {
            return delay;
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

        public boolean isEntering() {
            return entering;
        }

        public void setEntering(boolean entering) {
            this.entering = entering;
        }

        public boolean isExiting() {
            return exiting;
        }

        public void setExiting(boolean exiting) {
            this.exiting = exiting;
        }

        public boolean isInitialized() {
            return initialized;
        }

        public void setInitialized(boolean initialized) {
            this.initialized = initialized;
        }

        public String getCallReason() {
            return callReason;
        }
    }
}
