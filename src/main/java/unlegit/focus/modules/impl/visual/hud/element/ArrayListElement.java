package unlegit.focus.modules.impl.visual.hud.element;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import unlegit.focus.Focus;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.BgColors;
import unlegit.focus.core.gui.GuiScale;
import unlegit.focus.components.impl.FadeComponent;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.visual.HudModule;
import unlegit.focus.modules.impl.visual.hud.HudContext;
import unlegit.focus.modules.impl.visual.hud.HudElement;
import unlegit.focus.utilities.impl.client.ColorUtils;

import java.awt.*;
import java.util.*;
import java.util.List;

public final class ArrayListElement implements HudElement {

    private static final Comparator<Entry> WIDTH_DESC = (a, b) -> Float.compare(b.width, a.width);
    private static final int CANCELLED_RGB = new Color(90, 90, 90).getRGB();
    private static final int SUFFIX_RGB = new Color(170, 170, 170).getRGB();
    private static final float CANCEL_FADE_MS = 260.0F;
    private static final long MAX_FRAME_MS = 100L;
    private static final long ANIM_MS = 600L;
    private static final float MIN_VISIBLE_ALPHA = 0.04F;
    private static final float ENTER_X_OFFSET = 3.5F;
    private static final float EXIT_X_OFFSET = 4.0F;
    private static final float Y_SLIDE = 16.0F;

    private final Map<Module, Entry> states = new HashMap<>();
    private final List<Entry> entries = new ArrayList<>();

    private long frameNow;
    private long lastFrame;

    @Override
    public boolean isEnabled(HudModule hud) {
        return HudModule.arrayList.getValue();
    }

    @Override
    public void render(HudContext context) {
        HudModule hud = context.hud();
        float right = new ScaledResolution(context.minecraft()).getScaledWidth();

        GuiScale.push(right, 0.0D, context.scale());

        try {
            renderEntries(context, hud);
        } finally {
            GuiScale.pop();
        }
    }

    private void renderEntries(HudContext context, HudModule hud) {
        frameNow = System.currentTimeMillis();
        long delta = lastFrame == 0L ? 0L : Math.min(MAX_FRAME_MS, frameNow - lastFrame);
        lastFrame = frameNow;

        CustomFontRenderer font = context.font();
        int count = collect(hud, font);
        if (count == 0) {
            return;
        }

        ScaledResolution sr = new ScaledResolution(context.minecraft());
        float right = sr.getScaledWidth();
        int mcScale = sr.getScaleFactor();
        float scale = context.scale();
        float effectiveScale = mcScale * scale;

        float pixel = 1.0F / effectiveScale;
        float line = Math.max(pixel, Math.round(0.5F * effectiveScale) * pixel);
        float strip = Math.max(pixel, Math.round(1.0F * effectiveScale) * pixel);

        float height = Math.round((font.getHeight() + 1.0F) / pixel) * pixel;
        float startY = 0.0F;
        boolean background = HudModule.arrayListOptions.isSelected(HudModule.ArrayListOptions.BACKGROUND);
        boolean outline = HudModule.arrayListOptions.isSelected(HudModule.ArrayListOptions.Outline);
        boolean sideLine = HudModule.arrayListOptions.isSelected(HudModule.ArrayListOptions.SIDE_LINE) && !outline;
        float backgroundAlpha = HudModule.backgroundAlpha.getValue().floatValue();

        updatePositions(count, right, startY, height, sideLine);

        Entry lastVisible = null;
        for (int i = count - 1; i >= 0; i--) {
            if (!entries.get(i).removing) {
                lastVisible = entries.get(i);
                break;
            }
        }

        float sideLineBottom = startY;
        for (int i = 0; i < count; i++) {
            Entry entry = entries.get(i);
            float alpha = FadeComponent.alpha(entry);
            if (alpha < MIN_VISIBLE_ALPHA) {
                continue;
            }

            float x = right - Math.round((right - entry.x.value(frameNow)) / pixel) * pixel;
            float y = Math.round(entry.y.value(frameNow) / pixel) * pixel;
            float padLeft = Math.round(1.0F / pixel) * pixel;

            entry.cancelled = approach(entry.cancelled, entry.module.isCancelled() ? 1.0F : 0.0F, delta / CANCEL_FADE_MS);

            int lineColor = ColorUtils.applyOpacity(color(i), alpha);
            int textColor = ColorUtils.applyOpacity(ColorUtils.interpolateColor(color(i), CANCELLED_RGB, entry.cancelled), alpha);
            int suffixColor = ColorUtils.applyOpacity(ColorUtils.interpolateColor(SUFFIX_RGB, CANCELLED_RGB, entry.cancelled), alpha);
            boolean isLast = entry == lastVisible;

            if (background) {
                Gui.drawRect(
                        x - padLeft,
                        y,
                        right,
                        y + height,
                        ColorUtils.applyOpacity(BgColors.MAIN_FULL_ALPHA.getRGB(), backgroundAlpha * alpha)
                );
            }

            float textX = "mc".equals(font.getNameFontTTF()) ? x + 1.0F : x + 1.5F;
            font.drawStringWithShadow(entry.name, textX, y, textColor);
            if (entry.suffix != null) {
                font.drawStringWithShadow(entry.suffix, textX + entry.prefixWidth, y, suffixColor);
            }

            if (outline) {
                Gui.drawRect(
                        x - padLeft - line,
                        y,
                        x - padLeft,
                        isLast ? y + height + line : y + height,
                        lineColor
                );

                if (!entry.removing) {
                    float snappedEdge = right - Math.round((right - entry.edge.value(frameNow)) / pixel) * pixel;
                    float start = x - padLeft - line;
                    float end = isLast
                            ? Math.min(right, snappedEdge)
                            : Math.min(right, snappedEdge - padLeft);

                    if (end - start > 0.0F) {
                        Gui.drawRect(
                                start,
                                y + height,
                                end,
                                y + height + line,
                                lineColor
                        );
                    }
                }
            }

            sideLineBottom = Math.max(sideLineBottom, y);
            if (sideLine) {
                Gui.drawRect2(right - strip, sideLineBottom, strip, height, lineColor);
            }
        }
    }

    private int collect(HudModule hud, CustomFontRenderer font) {
        entries.clear();
        boolean onlyImportant = HudModule.arrayListOptions.isSelected(HudModule.ArrayListOptions.ONLY_IMPORTANT);
        for (Module module : Focus.INSTANCE.getModuleManager().getModules()) {
            Entry entry = states.computeIfAbsent(module, Entry::new);
            boolean shown = module.isVisible() && !(onlyImportant && module.getCategory() == ModuleCategory.VISUAL);
            if (shown) {
                String suffix = module.getSuffix();
                entry.name = module.getLabel();
                entry.suffix = suffix;
                if (suffix == null) {
                    entry.prefixWidth = 0.0F;
                    entry.width = font.getStringWidth(entry.name);
                } else {
                    entry.prefixWidth = font.getStringWidth(entry.name + " ");
                    entry.width = font.getStringWidth(entry.name + " " + suffix);
                }
                entry.removing = false;
                entry.active = true;
            } else if (entry.active) {
                if (entry.removing && !FadeComponent.visible(entry)) {
                    entry.reset();
                } else {
                    entry.removing = true;
                }
            }
            if (entry.active) {
                entries.add(entry);
            }
        }
        entries.sort(WIDTH_DESC);
        return entries.size();
    }

    private void updatePositions(int count, float right, float startY, float height, boolean sideLineOffset) {
        float pad = sideLineOffset ? 3 : 1;
        int row = 0;
        for (int i = 0; i < count; i++) {
            Entry entry = entries.get(i);
            float rowY = startY + row * height;
            float targetX = entry.removing ? right + EXIT_X_OFFSET : right - entry.width - pad;
            float targetY = entry.removing ? rowY - Y_SLIDE : rowY;
            if (entry.removing) {
                FadeComponent.fadeOut(entry);
            } else {
                FadeComponent.fadeIn(entry);
            }

            if (entry.x == null) {
                entry.x = new Tween(right + ENTER_X_OFFSET, frameNow);
            }
            if (entry.y == null) {
                entry.y = new Tween(rowY - Y_SLIDE, frameNow);
            }
            entry.x.target(targetX, frameNow, ANIM_MS);
            entry.y.target(targetY, frameNow, ANIM_MS);

            if (!entry.removing) {
                row++;
            }
        }

        float nextEdge = right;
        for (int i = count - 1; i >= 0; i--) {
            Entry entry = entries.get(i);
            if (entry.removing) {
                continue;
            }
            if (entry.edge == null) {
                entry.edge = new Tween(nextEdge, frameNow);
            }
            entry.edge.target(nextEdge, frameNow, ANIM_MS);
            nextEdge = right - entry.width - pad;
        }
    }

    private int color(int visibleIndex) {
        return ColorUtils.getArrayColor(visibleIndex).getRGB();
    }

    private static float approach(float value, float target, float step) {
        if (value < target) {
            return Math.min(target, value + step);
        }

        return Math.max(target, value - step);
    }

    private static float easeOutExpo(float progress) {
        return progress >= 1.0F ? 1.0F : 1.0F - (float) Math.pow(2.0D, -10.0D * progress);
    }

    private static final class Tween {
        private float from;
        private float to;
        private long start;
        private long duration = ANIM_MS;

        private Tween(float initial, long now) {
            this.from = initial;
            this.to = initial;
            this.start = now;
        }

        private float value(long now) {
            float progress = Math.min(1.0F, (float) (now - start) / duration);
            return from + (to - from) * easeOutExpo(progress);
        }

        private void target(float newTarget, long now, long newDuration) {
            if (newTarget != to) {
                from = value(now);
                to = newTarget;
                start = now;
                duration = newDuration;
            }
        }

        private boolean finished(long now) {
            return now - start >= duration;
        }
    }

    private static final class Entry {
        private final Module module;
        private String name;
        private String suffix;
        private float prefixWidth;
        private float width;
        private boolean active;
        private boolean removing;
        private float cancelled;
        private Tween x;
        private Tween y;
        private Tween edge;

        private Entry(Module module) {
            this.module = module;
        }

        private void reset() {
            active = false;
            removing = false;
            cancelled = 0.0F;
            FadeComponent.reset(this);
            x = null;
            y = null;
            edge = null;
        }
    }
}