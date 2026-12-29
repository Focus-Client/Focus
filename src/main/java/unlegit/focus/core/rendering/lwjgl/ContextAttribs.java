package unlegit.focus.core.rendering.lwjgl;

/**
 * LWJGL 2 compatible {@code ContextAttribs} used only for debug contexts.
 */
public final class ContextAttribs
{
    private boolean debug;
    private int majorVersion = 2;
    private int minorVersion = 1;

    public ContextAttribs withDebug(boolean value)
    {
        this.debug = value;
        return this;
    }

    public ContextAttribs withContext(int major, int minor)
    {
        this.majorVersion = major;
        this.minorVersion = minor;
        return this;
    }

    boolean debug()
    {
        return this.debug;
    }

    int majorVersion()
    {
        return this.majorVersion;
    }

    int minorVersion()
    {
        return this.minorVersion;
    }
}