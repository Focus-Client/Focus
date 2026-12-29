package unlegit.focus.core.rendering.lwjgl;

import java.awt.Desktop;
import java.net.URI;

/**
 * LWJGL 2 compatible system helpers.
 *
 * <p>Keeps {@code getVersion}/{@code getTime}/{@code getTimerResolution}/ {@code openURL}
 * callable from unchanged call sites. The version string is read from LWJGL 3
 * itself so the window title cannot drift from the actual dependency.</p>
 */
public final class Sys
{
    private Sys()
    {
    }

    public static String getVersion()
    {
        String version = org.lwjgl.Version.getVersion();

        if (version == null || version.isEmpty())
        {
            return "3.4.3";
        }

        return version;
    }

    public static long getTime()
    {
        return System.nanoTime();
    }

    public static long getTimerResolution()
    {
        return 1_000_000_000L;
    }

    public static void openURL(String url)
    {
        try
        {
            if (Desktop.isDesktopSupported())
            {
                Desktop.getDesktop().browse(new URI(url));
            }
        }
        catch (Exception ignored)
        {
            // Opening a browser is best-effort; failure must not crash the client.
        }
    }
}