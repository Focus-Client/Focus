package unlegit.focus.core.gui.alt.comp;

import lombok.Getter;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Session;

import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class AltRepository {

    private static final AltRepository INSTANCE = new AltRepository();

    // kept only so older alts.txt files (which stored a repository column) still load.
    private static final String LEGACY_REPO = "Default";

    private final List<Alt> alts = new ArrayList<>();
    private Alt sessionAlt;
    @Getter
    private Session launcherSession;

    private AltRepository() {
        load();
    }

    public static AltRepository get() {
        return INSTANCE;
    }

    public List<Alt> getAlts() {
        return alts;
    }

    public List<Alt> getDisplayedAlts() {
        if (sessionAlt == null) return alts;
        List<Alt> all = new ArrayList<>(alts.size() + 1);
        all.add(sessionAlt);
        all.addAll(alts);
        return all;
    }

    public boolean isSessionAlt(Alt alt) {
        return alt != null && alt == sessionAlt;
    }

    public void registerSession(Session session) {
        if (session == null || session.getUsername() == null || session.getUsername().isEmpty()) return;

        String token = session.getToken();
        if (token == null || token.isEmpty() || token.equals("0") || token.equals("-")) return;

        String uuid = normalizeUuid(session.getPlayerID());
        if (uuid == null) return;

        Alt alt = new Alt(session.getUsername(), uuid, token, Alt.Type.LAUNCHER);
        alt.addedBy = "launcher";
        sessionAlt = alt;
        launcherSession = session;
    }

    private static String normalizeUuid(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        if (trimmed.length() == 32) {
            trimmed = trimmed.substring(0, 8) +
                    "-" +
                    trimmed.substring(8, 12) +
                    "-" +
                    trimmed.substring(12, 16) +
                    "-" +
                    trimmed.substring(16, 20) +
                    "-" +
                    trimmed.substring(20);
        }
        try {
            return UUID.fromString(trimmed).toString();
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public void addAlt(Alt alt) {
        alts.add(alt);
        save();
    }

    public void removeAlt(Alt alt) {
        if (alt == sessionAlt) {
            sessionAlt = null;
            return;
        }
        alts.remove(alt);
        save();
    }

    private File getDir() {
        File dir = new File(Minecraft.getMinecraft().mcDataDir, "Focus/alts");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public synchronized void save() {
        File altsFile = new File(getDir(), "alts.txt");
        File tokensFile = new File(getDir(), "tokens.txt");
        try (PrintWriter altsOut = new PrintWriter(altsFile);
             PrintWriter tokensOut = new PrintWriter(tokensFile)) {
            for (Alt alt : new ArrayList<>(alts)) {
                String line;
                switch (alt.type) {
                    case CRACKED:
                        line = "cracked|" + LEGACY_REPO + "|" + alt.username + "|" + alt.addedTimestamp + validationSuffix(alt);
                        break;
                    case MICROSOFT:
                    case BROWSER:
                        line = "microsoftOAuth|" + LEGACY_REPO + "|" + alt.username + "|" + alt.addedTimestamp + validationSuffix(alt);
                        if (alt.refreshToken != null) {
                            tokensOut.println(alt.username + "|" + TokenEncryption.encrypt(alt.refreshToken));
                        }
                        break;
                    case TOKEN:
                    case SESSION:
                        line = "token|" + LEGACY_REPO + "|" + alt.username + "|" + (alt.uuid != null ? alt.uuid : "")
                                + "|" + (alt.token != null ? alt.token : "") + "|" + alt.addedTimestamp + validationSuffix(alt);
                        if (alt.refreshToken != null && !alt.refreshToken.isEmpty()) {
                            tokensOut.println(alt.username + "|" + TokenEncryption.encrypt(alt.refreshToken));
                        }
                        break;
                    case COOKIE:
                        line = "cookie|" + LEGACY_REPO + "|" + alt.username + "|" + alt.addedTimestamp + validationSuffix(alt);
                        if (alt.refreshToken != null) {
                            tokensOut.println(alt.username + "|" + TokenEncryption.encrypt(alt.refreshToken));
                        }
                        break;
                    default:
                        continue;
                }
                altsOut.println(line);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static String validationSuffix(Alt alt) {
        if (alt.lastValid == null) return "";
        return "|" + alt.lastValidated + "|" + (alt.lastValid ? "1" : "0");
    }

    private static void loadValidation(Alt alt, String[] parts, int index) {
        if (parts.length > index) {
            try {
                alt.lastValidated = Long.parseLong(parts[index]);
            } catch (NumberFormatException ignored) {
            }
        }

        if (parts.length > index + 1) {
            String value = parts[index + 1].trim();
            if (value.equals("1") || value.equalsIgnoreCase("true")) {
                alt.lastValid = true;
            } else if (value.equals("0") || value.equalsIgnoreCase("false")) {
                alt.lastValid = false;
            }
        }
    }

    public synchronized void load() {
        File altsFile = new File(getDir(), "alts.txt");
        if (!altsFile.exists()) return;

        alts.clear();

        try (BufferedReader br = new BufferedReader(new FileReader(altsFile))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;

                String[] parts = line.split("\\|");
                if (parts.length < 3) continue;

                String kind = parts[0];

                Alt alt;
                switch (kind) {
                    case "cracked":
                        alt = new Alt(parts[2], Alt.Type.CRACKED);
                        if (parts.length > 3) try { alt.addedTimestamp = Long.parseLong(parts[3]); } catch (Exception ignored) {}
                        loadValidation(alt, parts, 4);
                        break;
                    case "microsoftOAuth":
                        alt = new Alt(parts[2], Alt.Type.MICROSOFT);
                        if (parts.length > 3) try { alt.addedTimestamp = Long.parseLong(parts[3]); } catch (Exception ignored) {}
                        alt.refreshToken = loadRefreshToken(parts[2]);
                        loadValidation(alt, parts, 4);
                        break;
                    case "token":
                        alt = new Alt(parts[2], parts.length > 3 ? parts[3] : "", parts.length > 4 ? parts[4] : "", Alt.Type.TOKEN);
                        if (parts.length > 5) try { alt.addedTimestamp = Long.parseLong(parts[5]); } catch (Exception ignored) {}
                        alt.refreshToken = loadRefreshToken(parts[2]);
                        loadValidation(alt, parts, 6);
                        break;
                    case "cookie":
                        alt = new Alt(parts[2], Alt.Type.COOKIE);
                        if (parts.length > 3) try { alt.addedTimestamp = Long.parseLong(parts[3]); } catch (Exception ignored) {}
                        alt.refreshToken = loadRefreshToken(parts[2]);
                        loadValidation(alt, parts, 4);
                        break;
                    default:
                        continue;
                }
                alts.add(alt);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private String loadRefreshToken(String username) {
        File file = new File(getDir(), "tokens.txt");
        if (!file.exists()) return null;
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split("\\|");
                if (parts.length == 2 && parts[0].equals(username)) {
                    return TokenEncryption.decrypt(parts[1]);
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return null;
    }
}
