package unlegit.focus.modules.impl.visual.hud;

import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.annotations.EventPriority;
import unlegit.focus.core.events.impl.client.KeyPressEvent;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.input.LeftClickEvent;
import unlegit.focus.core.events.impl.player.input.PlayerKillEvent;
import unlegit.focus.core.events.impl.player.input.RightClickEvent;
import unlegit.focus.core.events.impl.render.Render2DEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.components.impl.FadeComponent;
import unlegit.focus.modules.impl.visual.HudModule;
import unlegit.focus.modules.impl.visual.hud.element.*;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;

public final class HudElementManager {

    private static final float FADE_MILLIS = 200.0F;
    private static final float MAX_FRAME_SECONDS = 0.1F;

    private final List<HudElement> elements = new ArrayList<>();
    private final Map<HudElement, Float> elementAlpha = new IdentityHashMap<>();

    private float hudAlpha;
    private long lastFrameNanos;
    private boolean cleanedUp = true;

    public HudElementManager() {
        register(new WatermarkElement());
        register(new ArrayListElement());
        register(new TabGuiElement());
        register(new SessionInfoElement());
        register(new InfoTextElement());
        register(new TargetHudElement());
        register(new EventTimersElement());
        register(new MediaInfoElement());
        register(new PlayerInfoElement());
    }

    public void register(HudElement element) {
        elements.add(element);
        elementAlpha.put(element, 0.0F);
    }

    public void unregister(HudElement element) {
        elements.remove(element);
        elementAlpha.remove(element);
    }

    public void reset() {
        for (HudElement element : elements) {
            element.reset();
            elementAlpha.put(element, 0.0F);
        }
    }

    public void disable() {
        for (HudElement element : elements) {
            element.disable();
        }
    }

    @EventLink(EventPriority.HIGH)
    public void onRender2D(Render2DEvent event) {
        HudModule hud = HudModule.instance();
        if (hud == null) {
            return;
        }
        render(hud, event);
    }

    public void render(HudModule hud, Render2DEvent event) {
        long now = System.nanoTime();
        float delta = lastFrameNanos == 0L ? 0.016F
                : Math.min((now - lastFrameNanos) / 1_000_000_000.0F, MAX_FRAME_SECONDS);
        lastFrameNanos = now;
        float step = delta * 1000.0F / FADE_MILLIS;

        boolean active = hud.isEnabled();
        hudAlpha = approach(hudAlpha, active ? 1.0F : 0.0F, step);

        if (active) {
            cleanedUp = false;
        }

        if (!active && hudAlpha <= 0.0F) {
            if (!cleanedUp) {
                cleanedUp = true;
                DraggableHudElement.clear();
                disable();
            }
            return;
        }

        if (mc.thePlayer == null || mc.gameSettings.showDebugInfo) {
            return;
        }

        DraggableHudElement.update();
        DraggableHudElement.renderOverlay();
        DraggableHudElement.renderGuides();

        HudContext context = new HudContext(hud, event);
        for (HudElement element : elements) {
            float alpha = hudAlpha * updateElement(element, hud, step);
            if (alpha <= 0.0F) {
                continue;
            }
            float previous = FadeComponent.pushMultiplier(alpha);
            try {
                element.render(context);
            } finally {
                FadeComponent.restoreMultiplier(previous);
            }
        }

        DraggableHudElement.renderContext();
    }

    private float updateElement(HudElement element, HudModule hud, float step) {
        float current = elementAlpha.getOrDefault(element, 0.0F);
        boolean enabled = element.isEnabled(hud);
        float next = approach(current, enabled ? 1.0F : 0.0F, step);
        elementAlpha.put(element, next);

        if (!enabled && current > 0.0F && next <= 0.0F) {
            element.disable();
        }

        return next;
    }

    private static float approach(float value, float target, float step) {
        if (value < target) {
            return Math.min(target, value + step);
        }
        return Math.max(target, value - step);
    }

    public List<Rectangle2D> notificationAreas() {
        List<Rectangle2D> areas = new ArrayList<>();

        for (HudElement element : elements) {
            areas.addAll(element.notificationAreas());
        }

        return areas;
    }

    public void handleKeyPress(KeyPressEvent event) {
        for (HudElement element : elements) {
            element.onKeyPress(event);
        }
    }

    public void handleWorldJoin(WorldJoinEvent event) {
        for (HudElement element : elements) {
            element.onWorldJoin(event);
        }
    }

    public void handleServerPacket(ServerPacketEvent event) {
        for (HudElement element : elements) {
            element.onServerPacket(event);
        }
    }

    public void handlePlayerKill(PlayerKillEvent event) {
        for (HudElement element : elements) {
            element.onPlayerKill(event);
        }
    }

    public void handleLeftClick(LeftClickEvent event) {
        for (HudElement element : elements) {
            element.onLeftClick(event);
        }
    }

    public void handleRightClick(RightClickEvent event) {
        for (HudElement element : elements) {
            element.onRightClick(event);
        }
    }

    public void handleScroll(int mouseX, int mouseY, int wheelDelta) {
        for (HudElement element : elements) {
            element.onScroll(mouseX, mouseY, wheelDelta);
        }
    }
}
