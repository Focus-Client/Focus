package unlegit.focus.core.gui.alt.comp;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class NetscapeCookie {

    private static final String[] MICROSOFT_DOMAINS = {
            "live.com", "xboxlive.com", "microsoft.com", "microsoftonline.com",
            "microsoftonline.us", "msftauth.net", "msauth.net", "office.com", "office365.com", "msn.com"
    };

    public final String domain;
    public final String path;
    public final String name;
    public final String value;
    public final boolean secure;
    public final boolean httpOnly;
    public final long expires;

    private NetscapeCookie(String domain, String path, String name, String value,
                           boolean secure, boolean httpOnly, long expires) {
        this.domain = domain;
        this.path = path;
        this.name = name;
        this.value = value;
        this.secure = secure;
        this.httpOnly = httpOnly;
        this.expires = expires;
    }

    public static List<NetscapeCookie> read(File file) throws IOException {
        return parse(readText(file));
    }

    public static List<NetscapeCookie> parse(String text) {
        List<NetscapeCookie> cookies = new ArrayList<>();
        if (text == null) return cookies;

        for (String rawLine : text.split("\\r?\\n")) {
            int start = 0;
            while (start < rawLine.length() && (rawLine.charAt(start) == ' ' || rawLine.charAt(start) == '\t')) {
                start++;
            }
            String line = rawLine.substring(start);
            if (line.isEmpty()) continue;

            boolean httpOnly = false;
            if (line.startsWith("#HttpOnly_")) {
                httpOnly = true;
                line = line.substring("#HttpOnly_".length());
            } else if (line.startsWith("#")) {
                continue;
            }

            String[] parts = line.split("\t", -1);
            if (parts.length < 7) parts = line.split("\\s+");
            if (parts.length < 7) continue;

            String domain = parts[0].trim().toLowerCase(Locale.ROOT);
            String path = parts[2].trim();
            String name = parts[5].trim();
            String value = parts[6];
            if (domain.isEmpty() || name.isEmpty()) continue;
            if (!isMicrosoft(domain)) continue;

            long expires;
            try {
                expires = Long.parseLong(parts[4].trim());
            } catch (Exception e) {
                expires = 0;
            }

            cookies.add(new NetscapeCookie(domain, path.isEmpty() ? "/" : path, name, value,
                    parts[3].trim().equalsIgnoreCase("TRUE"), httpOnly, expires));
        }

        return cookies;
    }

    private static boolean isMicrosoft(String domain) {
        String host = domain.startsWith(".") ? domain.substring(1) : domain;
        for (String suffix : MICROSOFT_DOMAINS) {
            if (host.equals(suffix) || host.endsWith("." + suffix)) return true;
        }
        return false;
    }

    private static String readText(File file) throws IOException {
        String name = file.getName().toLowerCase(Locale.ROOT);

        if (name.endsWith(".zip")) {
            try (ZipInputStream zip = new ZipInputStream(new FileInputStream(file))) {
                ZipEntry entry;
                String fallback = null;
                byte[] buffer = new byte[4096];
                while ((entry = zip.getNextEntry()) != null) {
                    if (entry.isDirectory()) continue;
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    int read;
                    while ((read = zip.read(buffer)) != -1) {
                        out.write(buffer, 0, read);
                    }
                    String content = new String(out.toByteArray(), StandardCharsets.UTF_8);
                    if (entry.getName().toLowerCase(Locale.ROOT).endsWith(".txt")) {
                        return content;
                    }
                    if (fallback == null) fallback = content;
                }
                return fallback != null ? fallback : "";
            }
        }

        try (InputStream in = new FileInputStream(file)) {
            return new String(readAll(in), StandardCharsets.UTF_8);
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }
}
