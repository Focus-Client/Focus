package unlegit.focus.modules.impl.visual;

import net.minecraft.network.play.server.S03PacketTimeUpdate;
import net.minecraft.network.play.server.S2BPacketChangeGameState;
import net.minecraft.util.MathHelper;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.Focus;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ColorSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;

import java.time.LocalTime;

public class AtmosphereModule extends Module {
    public AtmosphereModule() {
        super("Atmosphere", "Changes visual world properties.", ModuleCategory.VISUAL);
    }

    public enum Weather {
        CLEAR("Clear"),
        RAIN("Rain"),
        RAIN_AND_THUNDER("Rain & Thunder"),
        SNOW("Snow"),
        NETHER("Nether"),
        END("End");

        public final String name;

        Weather(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public static final BoolSetting useRealTime = bool("Use Real Time", false);
    public static final NumberSetting time = number("Time", 6000.0f, 0.0f, 24000.0f, 100.0f, () -> !useRealTime.getValue());
    public static final ModeSetting<Weather> weather = mode("Weather", Weather.CLEAR);
    public static final BoolSetting particlesOnly = bool("Particles Only", false, () -> weather.getValue() != Weather.CLEAR);
    public static final BoolSetting clientColorLightMap = bool("Client Color Light Map", false);

    public static final BoolSetting fogTint = bool("Fog Tint", false);
    public static final ColorSetting fogColor = color("Fog Color", new java.awt.Color(120, 90, 200).getRGB(), fogTint::getValue);
    public static final NumberSetting fogStrength = number("Fog Strength", 0.5, 0.0, 1.0, 0.05, fogTint::getValue);

    private float rain;
    private float thunder;
    private boolean forcing;

    @EventLink
    public void onTick(TickEvent event) {
        if (mc.theWorld == null) {
            forcing = false;
            return;
        }

        if (!useRealTime.getValue()) {
            mc.theWorld.setWorldTime(time.getValue().longValue());
        } else {
            final LocalTime localTime = LocalTime.now();
            final int hour = localTime.getHour();
            final int minute = localTime.getMinute();

            final long totalMinutes = hour * 60L + minute;
            long minecraftTime = (totalMinutes * 1000L / 1440L) * 24L;
            final long newTime = (minecraftTime + 18000L) % 24000L;

            mc.theWorld.setWorldTime(newTime);
        }

        Weather value = weather.getValue();

        if (!forcing) {
            store();
            forcing = true;
        }

        if (value == Weather.CLEAR || value == Weather.NETHER || value == Weather.END || particlesOnly.getValue()) {
            mc.theWorld.setRainStrength(0.0F);
            mc.theWorld.setThunderStrength(0.0F);
            return;
        }

        mc.theWorld.setRainStrength(1.0F);
        mc.theWorld.setThunderStrength(value == Weather.RAIN_AND_THUNDER ? 1.0F : 0.0F);
    }

    // entityrenderer
    public static boolean needsWeatherParticles() {
        if (Focus.INSTANCE == null) {
            return false;
        }

        AtmosphereModule module = Focus.INSTANCE.getModuleManager().getModule(AtmosphereModule.class);

        if (module == null || !module.isEnabled() || !module.particlesOnly.getValue()) {
            return false;
        }

        Weather value = weather.getValue();
        return value == Weather.RAIN || value == Weather.RAIN_AND_THUNDER || value == Weather.SNOW;
    }

    public static boolean forceThunder() {
        return needsWeatherParticles() && weatherParticles() == Weather.RAIN_AND_THUNDER;
    }

    public static Weather weatherParticles() {
        AtmosphereModule module = Focus.INSTANCE.getModuleManager().getModule(AtmosphereModule.class);
        return module == null ? Weather.CLEAR : weather.getValue();
    }

    public static boolean forceSnow() {
        return needsWeatherParticles() && weatherParticles() == Weather.SNOW;
    }

    public static Weather skyWeather() {
        if (Focus.INSTANCE == null) {
            return Weather.CLEAR;
        }

        AtmosphereModule module = Focus.INSTANCE.getModuleManager().getModule(AtmosphereModule.class);

        if (module == null || !module.isEnabled() || module.particlesOnly.getValue()) {
            return Weather.CLEAR;
        }

        Weather value = module.weather.getValue();
        return value == Weather.NETHER || value == Weather.END ? value : Weather.CLEAR;
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        if (mc.theWorld == null) return;

        if (event.getPacket() instanceof S03PacketTimeUpdate) {
            event.setCancelled(true);
            return;
        }

        if (event.getPacket() instanceof S2BPacketChangeGameState packet) {
            float value = MathHelper.clamp_float(packet.func_149137_d(), -4.0F, 4.0F);

            switch (packet.getGameState()) {
                case 1: rain = 0.0F; break;
                case 2: rain = 1.0F; break;
                case 7: rain = value; break;
                case 8: thunder = value; break;
            }
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();

        if (forcing) {
            restore();
        }
    }

    // calld by EntityRenderer
    public static void tintFog(float[] rgb) {
        if (Focus.INSTANCE == null) {
            return;
        }

        AtmosphereModule module = Focus.INSTANCE.getModuleManager().getModule(AtmosphereModule.class);

        if (module == null || !module.isEnabled() || !module.fogTint.getValue()) {
            return;
        }

        java.awt.Color tint = module.fogColor.getColor();
        float amount = module.fogStrength.getValue().floatValue();

        rgb[0] = rgb[0] * (1.0F - amount) + (tint.getRed() / 255.0F) * amount;
        rgb[1] = rgb[1] * (1.0F - amount) + (tint.getGreen() / 255.0F) * amount;
        rgb[2] = rgb[2] * (1.0F - amount) + (tint.getBlue() / 255.0F) * amount;
    }

    private void store() {
        rain = mc.theWorld.getRainStrength(1.0F);
        thunder = rain > 0.0F ? mc.theWorld.getThunderStrength(1.0F) / rain : 0.0F;
    }

    private void restore() {
        forcing = false;

        if (mc.theWorld == null) return;

        mc.theWorld.setRainStrength(rain);
        mc.theWorld.setThunderStrength(rain * thunder);
    }
}
