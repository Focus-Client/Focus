package unlegit.focus.core.rendering.lwjgl;

/**
 * LWJGL 2 compatible immutable display mode description.
 */
public final class DisplayMode
{
    private final int width;
    private final int height;
    private final int bitsPerPixel;
    private final int frequency;

    public DisplayMode(int width, int height)
    {
        this(width, height, 32, 60);
    }

    public DisplayMode(int width, int height, int bitsPerPixel, int frequency)
    {
        this.width = width;
        this.height = height;
        this.bitsPerPixel = bitsPerPixel;
        this.frequency = frequency;
    }

    public int getWidth()
    {
        return this.width;
    }

    public int getHeight()
    {
        return this.height;
    }

    public int getBitsPerPixel()
    {
        return this.bitsPerPixel;
    }

    public int getFrequency()
    {
        return this.frequency;
    }

    @Override
    public String toString()
    {
        return this.width + "x" + this.height + "x" + this.bitsPerPixel + "@" + this.frequency;
    }
}