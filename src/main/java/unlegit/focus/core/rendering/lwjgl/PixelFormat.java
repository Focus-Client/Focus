package unlegit.focus.core.rendering.lwjgl;

/**
 * LWJGL 2 compatible {@code PixelFormat} builder.
 *
 * <p>Only the subset the client actually requests is modelled: depth bits and
 * MSAA samples. Both map directly onto GLFW window hints.</p>
 */
public final class PixelFormat
{
    private int depthBits = 24;
    private int samples;

    public PixelFormat withDepthBits(int bits)
    {
        this.depthBits = bits;
        return this;
    }

    public PixelFormat withSamples(int value)
    {
        this.samples = value;
        return this;
    }

    int depthBits()
    {
        return this.depthBits;
    }

    int samples()
    {
        return this.samples;
    }
}