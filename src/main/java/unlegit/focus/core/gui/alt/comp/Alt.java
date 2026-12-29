package unlegit.focus.core.gui.alt.comp;

import unlegit.focus.Focus;

public class Alt {

    public static final long VALIDATION_INTERVAL_MS = 12L * 60L * 60L * 1000L;

    public enum Type {
        CRACKED,
        MICROSOFT,
        TOKEN,
        SESSION,
        BROWSER,
        COOKIE,
        // sunsuke what are we doing here
        LAUNCHER
    }

    public String username;
    public String uuid;
    public String token;
    public String refreshToken;
    public Type type;
    public long addedTimestamp;
    public long lastValidated;
    public Boolean lastValid;
    public String addedBy = Focus.USERNAME;

    public Alt(String username, Type type) {
        this.username = username;
        this.type = type;
        this.addedTimestamp = System.currentTimeMillis();
    }

    public Alt(String username, String uuid, String token, Type type) {
        this(username, type);
        this.uuid = uuid;
        this.token = token;
    }

    public String getDisplayName() {
        return username != null ? username : "Unknown";
    }

    public boolean hasFreshValidation() {
        return lastValid != null
                && lastValidated > 0
                && System.currentTimeMillis() - lastValidated < VALIDATION_INTERVAL_MS;
    }

    public void setValidationResult(boolean valid) {
        this.lastValid = valid;
        this.lastValidated = System.currentTimeMillis();
    }

    public String getTypeLabel() {
        switch (type) {
            case MICROSOFT:
            case BROWSER:
                return "Microsoft";
            case TOKEN:
            case SESSION:
                return "Token";
            case COOKIE:
                return "Cookie";
            case LAUNCHER:
                return "Launcher";
            default:
                return "Cracked";
        }
    }

    public String getRelativeTime() {
        long diff = System.currentTimeMillis() - addedTimestamp;
        long seconds = diff / 1000;
        if (seconds < 60) return seconds + " seconds ago";
        long minutes = seconds / 60;
        if (minutes < 60) return minutes + " minutes ago";
        long hours = minutes / 60;
        if (hours < 24) return hours + " hours ago";
        long days = hours / 24;
        return days + " days ago";
    }
}