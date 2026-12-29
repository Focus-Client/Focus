package unlegit.focus.components.impl;

import net.minecraft.scoreboard.ScoreObjective;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.GameStopEvent;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.utilities.Utility;

import java.util.Locale;

public final class GameComponent extends Utility {

    public enum Server {
        NONE, HYPIXEL, REWOUND
    }

    public enum GameState {
        NONE, BEDWARS, SKYWARS, PIT
    }

    private static Server server = Server.NONE;
    private static GameState hypixelState = GameState.NONE;
    private static GameState rewoundState = GameState.NONE;
    private static String scoreboardTitle = "";

    @EventLink
    public void onTick(TickEvent event) {
        update();
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        reset();
    }

    @EventLink
    public void onGameStop(GameStopEvent event) {
        reset();
    }

    public static void update() {
        server = detectServer();
        scoreboardTitle = detectScoreboardTitle();

        hypixelState = server == Server.HYPIXEL ? stateFromTitle(scoreboardTitle) : GameState.NONE;
        rewoundState = server == Server.REWOUND ? stateFromTitle(scoreboardTitle) : GameState.NONE;
    }

    public static void reset() {
        server = Server.NONE;
        hypixelState = GameState.NONE;
        rewoundState = GameState.NONE;
        scoreboardTitle = "";
    }

    public static Server server() {
        return server;
    }

    public static boolean isHypixel() {
        return server == Server.HYPIXEL;
    }

    public static boolean isRewound() {
        return server == Server.REWOUND;
    }

    public static GameState hypixelState() {
        return hypixelState;
    }

    public static GameState rewoundState() {
        return rewoundState;
    }

    public static GameState state() {
        return switch (server) {
            case HYPIXEL -> hypixelState;
            case REWOUND -> rewoundState;
            default -> GameState.NONE;
        };
    }

    public static boolean is(GameState state) {
        return state() == state;
    }

    public static String scoreboardTitle() {
        return scoreboardTitle;
    }

    private static Server detectServer() {
        if (mc.getCurrentServerData() == null || mc.getCurrentServerData().serverIP == null) {
            return Server.NONE;
        }

        String ip = mc.getCurrentServerData().serverIP.toLowerCase(Locale.ROOT);

        if (ip.contains("hypixel.net")) {
            return Server.HYPIXEL;
        }

        return ip.contains("rewound.cc") ? Server.REWOUND : Server.NONE;
    }

    private static String detectScoreboardTitle() {
        if (mc.theWorld == null || mc.thePlayer == null) {
            return "";
        }

        ScoreObjective objective = mc.theWorld.getScoreboard().getObjectiveInDisplaySlot(1);

        if (objective == null || objective.getDisplayName() == null) {
            return "";
        }

        return objective.getDisplayName().toLowerCase(Locale.ROOT);
    }

    private static GameState stateFromTitle(String title) {
        if (title.isEmpty()) {
            return GameState.NONE;
        }

        if (title.contains("bed wars") || title.contains("bedwars")) {
            return GameState.BEDWARS;
        }

        if (title.contains("skywars")) {
            return GameState.SKYWARS;
        }

        return title.contains("pit") ? GameState.PIT : GameState.NONE;
    }
}
