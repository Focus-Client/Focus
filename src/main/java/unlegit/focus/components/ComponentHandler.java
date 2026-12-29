package unlegit.focus.components;

import unlegit.focus.components.impl.*;
import unlegit.focus.core.events.EventBus;
import unlegit.focus.modules.impl.visual.HudModule;
import unlegit.focus.utilities.impl.render.culling.EntityVisibilityTask;

public final class ComponentHandler {

    // there's gonna be a lot of managers here.

    private static BadPacketsComponent badPackets;
    private static BlinkComponent blink;
    private static LagComponent lag;
    private static RotationComponent rotation;
    private static CommandComponent command;
    private static NotificationComponent notification;
    private static RewoundModApiComponent rewoundModApi;
    private static BedNukerWhitelistComponent bedNukerWhitelist;
    private static ScriptComponent script;
    private static FadeComponent fade;
    private static GameComponent game;
    private static StasisComponent stasis;
    private static HealthTrackerComponent healthTracker;
    private static boolean initialized;

    private ComponentHandler() {
    }

    public static void preloadScripts() {
        if (script == null) {
            script = new ScriptComponent();
        }
    }

    public static ScriptComponent getScriptComponent() {
        return script;
    }

    public static StasisComponent getStasisComponent() {
        return stasis;
    }

    public static void renderNotifications() {
        if (notification != null) {
            notification.renderScreen();
        }
    }

    public static void init() {
        command = CommandComponent.INSTANCE;
        rewoundModApi = RewoundModApiComponent.INSTANCE;
        rewoundModApi.init();
        preloadScripts();

        if (initialized) {
            return;
        }

        badPackets = new BadPacketsComponent();
        blink = new BlinkComponent();
        lag = new LagComponent();
        rotation = new RotationComponent();
        notification = new NotificationComponent();
        bedNukerWhitelist = new BedNukerWhitelistComponent();
        fade = new FadeComponent();
        game = new GameComponent();
        stasis = new StasisComponent();
        healthTracker = new HealthTrackerComponent();
        EntityVisibilityTask.start();
        initialized = true;
    }

    public static void subscribe(EventBus eventBus) {
        if (eventBus == null || !initialized) {
            return;
        }

        eventBus.subscribe(badPackets, blink, lag, rotation, command, notification,
                rewoundModApi, bedNukerWhitelist, fade, game, stasis, healthTracker);
        eventBus.subscribe(HudModule.instance().getElements());
    }
}
