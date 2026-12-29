package unlegit.focus.utilities.impl.media;

import java.util.List;

public final class LyricsTrack {

    public enum State {
        LOADING, SYNCED, PLAIN, INSTRUMENTAL, NOT_FOUND
    }

    public record Line(long timeMillis, String text) {
    }

    private static final LyricsTrack LOADING = new LyricsTrack(State.LOADING, List.of());
    private static final LyricsTrack INSTRUMENTAL = new LyricsTrack(State.INSTRUMENTAL, List.of());
    private static final LyricsTrack NOT_FOUND = new LyricsTrack(State.NOT_FOUND, List.of());

    private final State state;
    private final List<Line> lines;

    public LyricsTrack(State state, List<Line> lines) {
        this.state = state;
        this.lines = List.copyOf(lines);
    }

    public static LyricsTrack loading() {
        return LOADING;
    }

    public static LyricsTrack instrumental() {
        return INSTRUMENTAL;
    }

    public static LyricsTrack notFound() {
        return NOT_FOUND;
    }

    public State getState() {
        return state;
    }

    public List<Line> getLines() {
        return lines;
    }

    public boolean isTimed() {
        return state == State.SYNCED || state == State.PLAIN;
    }

    public int indexAt(long positionMillis) {
        int low = 0;
        int high = lines.size() - 1;
        int result = -1;

        while (low <= high) {
            int middle = (low + high) >>> 1;

            if (lines.get(middle).timeMillis() <= positionMillis) {
                result = middle;
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }

        return result;
    }
}
