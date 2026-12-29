package unlegit.focus.core.rendering.lwjgl.math;

/**
 * Source-compatible replacement for LWJGL 2's {@code org.lwjgl.util.vector.Vector4f}.
 */
public class Vector4f
{
    public float x;
    public float y;
    public float z;
    public float w;

    public Vector4f()
    {
    }

    public Vector4f(float x, float y, float z, float w)
    {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
    }

    public Vector4f(Vector4f src)
    {
        this(src.x, src.y, src.z, src.w);
    }

    public Vector4f set(float x, float y, float z, float w)
    {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
        return this;
    }

    public float lengthSquared()
    {
        return x * x + y * y + z * z + w * w;
    }

    public float length()
    {
        return (float) Math.sqrt(this.lengthSquared());
    }

    public Vector4f normalise()
    {
        float length = this.length();

        if (length != 0.0F)
        {
            x /= length;
            y /= length;
            z /= length;
            w /= length;
        }

        return this;
    }

    public Vector4f scale(float factor)
    {
        x *= factor;
        y *= factor;
        z *= factor;
        w *= factor;
        return this;
    }

    public Vector4f negate()
    {
        x = -x;
        y = -y;
        z = -z;
        w = -w;
        return this;
    }

    public float getX()
    {
        return x;
    }

    public float getY()
    {
        return y;
    }

    public float getZ()
    {
        return z;
    }

    public float getW()
    {
        return w;
    }

    public void setX(float value)
    {
        this.x = value;
    }

    public void setY(float value)
    {
        this.y = value;
    }

    public void setZ(float value)
    {
        this.z = value;
    }

    public void setW(float value)
    {
        this.w = value;
    }
}