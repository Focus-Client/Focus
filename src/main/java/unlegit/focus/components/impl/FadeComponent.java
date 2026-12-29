package unlegit.focus.components.impl;

import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.annotations.EventPriority;
import unlegit.focus.core.events.impl.render.FadeEvent;
import unlegit.focus.core.events.impl.render.Render2DEvent;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;

public final class FadeComponent {

    private static final long DURATION_MS = 200L;
    private static final long MAX_FRAME_MS = 100L;

    private static final Map<Object, Fade> FADES = new WeakHashMap<>();
    private static final Map<Object, Consumer<Object>> RENDERERS = new IdentityHashMap<>();
    private static final Fade GUI_FADE = new Fade();

    private static float multiplier = 1.0F;

    public static void fadeIn(Object owner) {
        fade(owner).target(1.0F);
    }

    public static void fadeOut(Object owner) {
        fade(owner).target(0.0F);
    }

    public static float alpha(Object owner) {
        Fade fade = FADES.get(owner);
        return fade == null ? 0.0F : fade.alpha();
    }

    public static boolean visible(Object owner) {
        return alpha(owner) > 0.0F;
    }

    public static void reset(Object owner) {
        FADES.remove(owner);
    }

    public static void guiFadeIn() {
        GUI_FADE.snap(0.0F);
        GUI_FADE.target(1.0F);
    }

    public static void guiFadeOut() {
        GUI_FADE.target(0.0F);
    }

    public static float guiAlpha() {
        return GUI_FADE.alpha();
    }

    public static boolean guiVisible() {
        return guiAlpha() > 0.0F;
    }

    public static float multiplier() {
        return multiplier;
    }

    public static float pushMultiplier(float value) {
        float previous = multiplier;
        float clamped = value < 0.0F ? 0.0F : (value > 1.0F ? 1.0F : value);
        multiplier = previous * clamped;
        return previous;
    }

    public static void restoreMultiplier(float previous) {
        multiplier = previous;
    }

    @EventLink(value = EventPriority.VERY_HIGH)
    public void onRender2D(Render2DEvent event) {
        long now = System.currentTimeMillis();

        for (Object owner : FADES.keySet().toArray()) {
            Fade fade = FADES.get(owner);
            if (fade == null) {
                continue;
            }

            fade.update(now);

            if (fade.done()) {
                FADES.remove(owner);
                RENDERERS.remove(owner);
                continue;
            }

            if (fade.value <= 0.0F) {
                continue;
            }

            Consumer<Object> renderer = RENDERERS.get(owner);
            if (renderer == null) {
                continue;
            }

            float previous = multiplier;
            multiplier = fade.value;

            try {
                renderer.accept(new FadeEvent(fade.value));
            } catch (Throwable throwable) {
                throwable.printStackTrace();
            } finally {
                multiplier = previous;
            }
        }

        GUI_FADE.update(now);
    }

    private static Fade fade(Object owner) {
        Fade fade = FADES.get(owner);
        if (fade != null) {
            return fade;
        }

        Fade created = new Fade();
        FADES.put(owner, created);
        capture(owner);
        return created;
    }

    private static void capture(Object owner) {
        Consumer<Object> renderer = Focus.INSTANCE.getEventBus().listener(owner, FadeEvent.class);

        if (renderer != null) {
            RENDERERS.put(owner, renderer);
        }
    }

    private static final class Fade {
        private float value;
        private float target;
        private long updated = System.currentTimeMillis();

        private void target(float target) {
            this.target = target;
        }

        private void snap(float value) {
            this.value = value;
        }

        private float alpha() {
            update(System.currentTimeMillis());
            return value;
        }

        private void update(long now) {
            long elapsed = Math.min(now - updated, MAX_FRAME_MS);
            updated = now;

            float step = elapsed / (float) DURATION_MS;

            if (value < target) {
                value = Math.min(target, value + step);
            } else if (value > target) {
                value = Math.max(target, value - step);
            }
        }

        private boolean done() {
            return target <= 0.0F && value <= 0.0F;
        }
    }
}
