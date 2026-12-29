package unlegit.focus.core.rendering.lwjgl.math;

/**
 * Source-compatible replacement for LWJGL 2's {@code org.lwjgl.util.vector.Vector3f}.
 */
public class Vector3f
{
    public float x;
    public float y;
    public float z;

    public Vector3f()
    {
    }

    public Vector3f(float x, float y, float z)
    {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public Vector3f(Vector3f src)
    {
        this(src.x, src.y, src.z);
    }

    public Vector3f set(float x, float y, float z)
    {
        this.x = x;
        this.y = y;
        this.z = z;
        return this;
    }

    public float lengthSquared()
    {
        return x * x + y * y + z * z;
    }

    public float length()
    {
        return (float) Math.sqrt(this.lengthSquared());
    }

    public Vector3f normalise()
    {
        float length = this.length();

        if (length != 0.0F)
        {
            x /= length;
            y /= length;
            z /= length;
        }

        return this;
    }

    public Vector3f negate()
    {
        x = -x;
        y = -y;
        z = -z;
        return this;
    }

    public Vector3f scale(float factor)
    {
        x *= factor;
        y *= factor;
        z *= factor;
        return this;
    }

    public Vector3f translate(float dx, float dy, float dz)
    {
        x += dx;
        y += dy;
        z += dz;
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

    public void setX(float x)
    {
        this.x = x;
    }

    public void setY(float y)
    {
        this.y = y;
    }

    public void setZ(float z)
    {
        this.z = z;
    }

    public static float dot(Vector3f left, Vector3f right)
    {
        return left.x * right.x + left.y * right.y + left.z * right.z;
    }

    public static Vector3f add(Vector3f left, Vector3f right, Vector3f dest)
    {
        if (dest == null)
        {
            dest = new Vector3f();
        }

        return dest.set(left.x + right.x, left.y + right.y, left.z + right.z);
    }

    public static Vector3f sub(Vector3f left, Vector3f right, Vector3f dest)
    {
        if (dest == null)
        {
            dest = new Vector3f();
        }

        return dest.set(left.x - right.x, left.y - right.y, left.z - right.z);
    }

    public static Vector3f cross(Vector3f left, Vector3f right, Vector3f dest)
    {
        if (dest == null)
        {
            dest = new Vector3f();
        }

        return dest.set(
                left.y * right.z - left.z * right.y,
                left.z * right.x - left.x * right.z,
                left.x * right.y - left.y * right.x);
    }
}