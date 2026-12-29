package unlegit.focus;

import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import unlegit.focus.core.config.BindsConfig;
import unlegit.focus.core.config.ConfigPaths;
import unlegit.focus.core.config.MenuConfig;
import unlegit.focus.core.config.ModuleConfig;
import unlegit.focus.core.config.VisualsConfig;
import unlegit.focus.core.events.EventBus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.GameStartEvent;
import unlegit.focus.core.events.impl.client.GameStopEvent;
import unlegit.focus.core.gui.main.status.DevMessages;
import unlegit.focus.components.ComponentHandler;
import unlegit.focus.modules.ModuleManager;
import unlegit.focus.modules.impl.visual.ClickGuiModule;
import unlegit.focus.utilities.impl.misc.Date;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;

// ONLY init managers within ComponentHandler, do not init managers in this class, this is only for core stuff
// only exception is the module manager, which is core to the client and needs to be initialized here
// -unlegit :>

public class Focus {

    public static final String NAME = "Focus";
    public static final String BUILD = "Dev";
    public static final String VERSION = "1.0.0";

    public static String USERNAME = null;
    public static String UID = null;
    public static String ROLE = null;

    public static Focus INSTANCE = new Focus();

    private static final ExecutorService PRELOAD_EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "Focus Startup Preload");
        thread.setDaemon(true);
        return thread;
    });

    private static volatile CompletableFuture<Void> preloadFuture;
    private static volatile Thread preloadThread;
    private static volatile boolean modulesPreloaded;

    private EventBus eventBus;
    private volatile ModuleManager moduleManager;
    private ModuleConfig moduleConfig;
    private VisualsConfig visualsConfig;
    private BindsConfig bindsConfig;
    private MenuConfig menuConfig;

    private Focus() {
        getEventBus().subscribe(this);
    }

    public static void startPreload() {
        if (preloadFuture != null) {
            return;
        }

        synchronized (Focus.class) {
            if (preloadFuture == null) {
                preloadFuture = CompletableFuture.runAsync(Focus::preload, PRELOAD_EXECUTOR);
            }
        }
    }

    private static void preload() {
        preloadThread = Thread.currentThread();

        try {

            if (!modulesPreloaded && INSTANCE.moduleManager == null) {
                ModuleManager modules = new ModuleManager();
                INSTANCE.moduleManager = modules;
                modules.postInit();
                modulesPreloaded = true;
            }

            ComponentHandler.preloadScripts();
        } finally {
            preloadThread = null;
            PRELOAD_EXECUTOR.shutdown();
        }
    }

    private static void awaitPreload() {
        CompletableFuture<Void> future = preloadFuture;

        if (future == null || Thread.currentThread() == preloadThread) {
            return;
        }

        try {
            future.join();
        } catch (RuntimeException ignored) {
        }
    }

    @EventLink
    public void onGameStart(GameStartEvent event) {
        awaitPreload();

        DevMessages.post("Dev Build", "You are using a unreleased dev build of Focus, expect bugs and instability.");

        if (!modulesPreloaded) {
            getModuleManager().postInit();
        }

        ComponentHandler.init();
        ComponentHandler.subscribe(getEventBus());

        getModuleConfig().loadFromFile();
        getVisualsConfig().loadFromFile();
        getBindsConfig().loadFromFile();
        getMenuConfig().loadFromFile();

        disableClickGui();

    }

    @EventLink
    public void onGameStop(GameStopEvent event) {
        disableClickGui();

        getModuleConfig().saveToFile();
        getVisualsConfig().saveToFile();
        getBindsConfig().saveToFile();
        getMenuConfig().saveToFile();
    }

    private void disableClickGui() {
        ClickGuiModule module = getModuleManager().getModule(ClickGuiModule.class);

        if (module != null && module.isEnabled()) {
            module.setEnabled(false);
        }
    }

    public EventBus getEventBus() {
        if (eventBus == null) {
            eventBus = new EventBus();
        }

        return eventBus;
    }

    public ModuleManager getModuleManager() {
        awaitPreload();

        ModuleManager manager = moduleManager;

        if (manager == null) {
            synchronized (Focus.class) {
                manager = moduleManager;

                if (manager == null) {
                    manager = new ModuleManager();
                    moduleManager = manager;
                }
            }
        }

        return manager;
    }

    public ModuleConfig getModuleConfig() {
        if (moduleConfig == null) {
            moduleConfig = new ModuleConfig(ConfigPaths.DEFAULT_PROFILE);
        }

        return moduleConfig;
    }

    public VisualsConfig getVisualsConfig() {
        if (visualsConfig == null) {
            visualsConfig = new VisualsConfig(ConfigPaths.DEFAULT_PROFILE);
        }

        return visualsConfig;
    }

    public BindsConfig getBindsConfig() {
        if (bindsConfig == null) {
            bindsConfig = new BindsConfig();
        }

        return bindsConfig;
    }

    public MenuConfig getMenuConfig() {
        if (menuConfig == null) {
            menuConfig = new MenuConfig();
        }

        return menuConfig;
    }

    public static class Logger {
        public static void chatLog(String input) {
            ChatComponentText prefix = new ChatComponentText("Focus ");
            prefix.getChatStyle().setBold(true).setColor(EnumChatFormatting.FOCUS);

            ChatComponentText body = new ChatComponentText(input);
            body.getChatStyle().setBold(false).setColor(EnumChatFormatting.WHITE);

            prefix.appendSibling(body);
            mc.thePlayer.addChatMessage(prefix);
        }

        public static void systemLog(String input) {
            System.out.println("[Focus] " + "(" + Date.getDate() + ")" + " " + input);
        }
    }
}
