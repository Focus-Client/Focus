package unlegit.focus.core.rendering.lwjgl.math;

/**
 * Source-compatible replacement for LWJGL 2's {@code org.lwjgl.util.vector.Vector2f}.
 */
public class Vector2f
{
    public float x;
    public float y;

    public Vector2f()
    {
    }

    public Vector2f(float x, float y)
    {
        this.x = x;
        this.y = y;
    }

    public Vector2f(Vector2f src)
    {
        this(src.x, src.y);
    }

    public Vector2f set(float x, float y)
    {
        this.x = x;
        this.y = y;
        return this;
    }

    public float lengthSquared()
    {
        return x * x + y * y;
    }

    public float length()
    {
        return (float) Math.sqrt(this.lengthSquared());
    }

    public Vector2f normalise()
    {
        float length = this.length();

        if (length != 0.0F)
        {
            x /= length;
            y /= length;
        }

        return this;
    }

    public Vector2f negate()
    {
        x = -x;
        y = -y;
        return this;
    }

    public Vector2f scale(float factor)
    {
        x *= factor;
        y *= factor;
        return this;
    }

    public Vector2f translate(float dx, float dy)
    {
        x += dx;
        y += dy;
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

    public void setX(float x)
    {
        this.x = x;
    }

    public void setY(float y)
    {
        this.y = y;
    }

    public static float dot(Vector2f left, Vector2f right)
    {
        return left.x * right.x + left.y * right.y;
    }

    public static Vector2f add(Vector2f left, Vector2f right, Vector2f dest)
    {
        if (dest == null)
        {
            dest = new Vector2f();
        }

        return dest.set(left.x + right.x, left.y + right.y);
    }

    public static Vector2f sub(Vector2f left, Vector2f right, Vector2f dest)
    {
        if (dest == null)
        {
            dest = new Vector2f();
        }

        return dest.set(left.x - right.x, left.y - right.y);
    }
}