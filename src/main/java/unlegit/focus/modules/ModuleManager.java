package unlegit.focus.modules;

import unlegit.focus.Focus;
import unlegit.focus.core.config.ModuleConfig;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.KeyPressEvent;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.modules.impl.combat.*;
import unlegit.focus.modules.impl.exploits.*;
import unlegit.focus.modules.impl.ghost.*;
import unlegit.focus.modules.impl.movement.*;
import unlegit.focus.modules.impl.player.*;
import unlegit.focus.modules.impl.visual.*;
import unlegit.focus.utilities.impl.client.KeyUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public final class ModuleManager {

    // no reflections what?! imagine not using reflections in 2026.

    private final List<Module> modules = new ArrayList<>();

    public ModuleManager() {
        register(new AtmosphereModule());
        register(new HackerDetectorModule());
        register(new AntiBotModule());
        register(new KillSoundsModule());
        register(new SprintModule());
        register(new KillAuraModule());
        register(new ScaffoldModule());
        register(new ClutchModule());
        register(new AutoToolModule());
        register(new ClickGuiModule());
        register(new CriticalsModule());
        register(new ModifierModule());
        register(new DisablerModule());
        register(new HudModule());
        register(new SpeedModule());
        register(new TimerModule());
        register(new FlightModule());
        register(new EspModule());
        register(new TrailsModule());
        register(new ItemPhysicsModule());
        register(new InvisSeeModule());
        register(new DamageParticlesModule());
        register(new AnimationsModule());
        register(new BlockHighlightModule());
        register(new CameraModule());
        register(new BlockInModule());
        register(new KeepSprintModule());
        register(new StealerModule());
        register(new NoSlowModule());
        register(new StepModule());
        register(new LongJumpModule());
        register(new VelocityModule());
        register(new SkinChangerModule());
        register(new AutoUseModule());
        register(new NoFallModule());
        register(new FreecamModule());
        register(new AntiVoidModule());
        register(new ManagerModule());
        register(new NoFlagRotateModule());
        register(new NickCheckerModule());
        register(new WaterWalkModule());
        register(new StasisModule());
        register(new BlockSwapModule());
        register(new LagRangeModule());
        register(new TimerRangeModule());
        register(new TickBaseModule());
        register(new BacktrackModule());
        register(new BedNukerModule());
        register(new BedDefenderModule());
        register(new AntiWebModule());
        register(new AutoProjectileModule());
        register(new AutoExtinguishModule());
        register(new DisplaceModule());
        register(new TrajectoriesModule());
        register(new BowAimbotModule());
        register(new WTapModule());
        register(new FastEatModule());
        register(new RegenerationModule());
        register(new MoreAttackPacketsModule());
        register(new PhaseModule());
        register(new AutoServerModule());
        register(new AntiAimModule());
        register(new AutoClickerModule());
        register(new MotionBlurModule());
        register(new CapeModule());
        register(new InfiniteAuraModule());
        register(new BlockHitModule());
        register(new EagleModule());
        register(new HitboxExpandModule());
        register(new ReachModule());
        register(new TriggerBotModule());
        register(new AimAssistModule());
        register(new HitSelectModule());
        register(new ChinaHatModule());
        register(new GuiMovementModule());

        sort();
        Focus.INSTANCE.getEventBus().subscribe(this);
    }

    public void sort() {
        modules.sort(Comparator.comparing(Module::getLabel, String.CASE_INSENSITIVE_ORDER));
    }

    public Module register(Module module) {
        modules.add(module);
        return module;
    }

    //for scripts only obv
    public void unregister(Module module) {
        if (module.isEnabled()) {
            module.setEnabled(false);
        }

        modules.remove(module);
    }

    @EventLink
    public void onKeyPress(KeyPressEvent event) {
        int key = event.getKey();

        if (key == Keyboard.KEY_NONE) {
            return;
        }

        for (Module module : modules) {
            if (KeyUtils.sameKey(module.getKey(), key)) {
                module.toggle();
            }
        }

        for (java.util.Map.Entry<String, Integer> entry : Focus.INSTANCE.getBindsConfig().getConfigBinds().entrySet()) {
            if (KeyUtils.sameKey(entry.getValue(), key)) {
                String name = entry.getKey();
                boolean loaded = new ModuleConfig(name).loadFromFile();
                Focus.Logger.chatLog(loaded
                        ? "Successfully loaded config " + name + "!"
                        : "Failed to load config " + name + ".");
            }
        }
    }

    public void postInit() {
        for (Module module : modules) {
            module.resetSettings();
        }
    }

    public List<Module> getModules() {
        return Collections.unmodifiableList(modules);
    }

    public List<Module> getModulesInCategory(ModuleCategory category) {
        List<Module> found = new ArrayList<>();

        for (Module module : modules) {
            if (module.getCategory() == category) {
                found.add(module);
            }
        }

        return found;
    }

    @SuppressWarnings("unchecked")
    public <T extends Module> T getModule(Class<T> type) {
        for (Module module : modules) {
            if (type.isInstance(module)) {
                return (T) module;
            }
        }

        return null;
    }

    public Module getModule(String label) {
        // should i do smthn better for spaces?
        String wanted = label.replace(" ", "");

        for (Module module : modules) {
            if (module.getLabel().replace(" ", "").equalsIgnoreCase(wanted)) {
                return module;
            }
        }

        return null;
    }

    public boolean isEnabled(Class<? extends Module> type) {
        Module module = getModule(type);
        return module != null && module.isEnabled();
    }

    public static <T extends Module> T getInstance(Class<T> type) {
        return Focus.INSTANCE.getModuleManager().getModule(type);
    }
}
