package unlegit.focus.utilities.impl.client;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

public final class NetworkUtils {

    private NetworkUtils() {}

    public static class Response {
        public final int code;
        public final String body;

        public Response(int code, String body) {
            this.code = code;
            this.body = body;
        }

        public boolean isOk() {
            return code >= 200 && code < 300;
        }
    }

    public static String postExternal(String url, String body, boolean json) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);
            if (json) {
                conn.setRequestProperty("Content-Type", "application/json");
            } else {
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            }
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            BufferedReader reader = new BufferedReader(new InputStreamReader(
                    code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream(),
                    StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            reader.close();
            return sb.toString();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static String getBearerResponse(String url, String bearer) {
        Response response = request("GET", url, bearer, null, null);
        return response.body;
    }

    /**
     * Performs a request and keeps the status code so callers can tell a rejected
     * request (bad name, expired token, ...) apart from a successful one.
     */
    public static Response request(String method, String url, String bearer, String contentType, byte[] body) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            if (bearer != null) {
                conn.setRequestProperty("Authorization", "Bearer " + bearer);
            }
            if (body != null) {
                conn.setDoOutput(true);
                if (contentType != null) {
                    conn.setRequestProperty("Content-Type", contentType);
                }
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body);
                }
            }

            int code = conn.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            String response = stream == null ? "" : readAll(stream);
            return new Response(code, response);
        } catch (Exception e) {
            return new Response(-1, e.getMessage() != null ? e.getMessage() : e.toString());
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    public static Response putBearer(String url, String bearer) {
        return request("PUT", url, bearer, null, null);
    }

    public static Response putBearerJson(String url, String json, String bearer) {
        return request("PUT", url, bearer, "application/json",
                json == null ? null : json.getBytes(StandardCharsets.UTF_8));
    }

    public static Response postBearerJson(String url, String json, String bearer) {
        return request("POST", url, bearer, "application/json",
                json == null ? null : json.getBytes(StandardCharsets.UTF_8));
    }

    public static Response postBearerMultipart(String url, String bearer, Map<String, String> fields,
                                               String fileField, File file) {
        String boundary = "----FocusBoundary" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        try {
            if (fields != null) {
                for (Map.Entry<String, String> entry : fields.entrySet()) {
                    write(out, "--" + boundary + "\r\n");
                    write(out, "Content-Disposition: form-data; name=\"" + entry.getKey() + "\"\r\n\r\n");
                    write(out, entry.getValue() + "\r\n");
                }
            }

            if (file != null) {
                write(out, "--" + boundary + "\r\n");
                write(out, "Content-Disposition: form-data; name=\"" + fileField
                        + "\"; filename=\"" + file.getName() + "\"\r\n");
                write(out, "Content-Type: image/png\r\n\r\n");
                try (FileInputStream in = new FileInputStream(file)) {
                    byte[] buffer = new byte[4096];
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        out.write(buffer, 0, read);
                    }
                }
                write(out, "\r\n");
            }

            write(out, "--" + boundary + "--\r\n");
        } catch (Exception e) {
            return new Response(-1, e.getMessage() != null ? e.getMessage() : e.toString());
        }

        return request("POST", url, bearer, "multipart/form-data; boundary=" + boundary, out.toByteArray());
    }

    private static void write(ByteArrayOutputStream out, String value) {
        try {
            out.write(value.getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
        }
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        in.close();
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
