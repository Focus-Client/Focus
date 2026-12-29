package unlegit.focus.core.rendering.lwjgl.math;

import java.nio.FloatBuffer;

/**
 * Source-compatible replacement for LWJGL 2's {@code org.lwjgl.util.vector.Matrix4f}.
 *
 * <p>Field naming and semantics are identical to LWJGL 2 and must not drift:
 * {@code mRC} is <em>row R, column C</em>, while {@link #store(FloatBuffer)} and
 * {@link #load(FloatBuffer)} use the column-major order OpenGL expects.
 * Block model baking, model rotations and shader matrices all depend on that
 * exact pairing.</p>
 */
public class Matrix4f
{
    public float m00, m01, m02, m03;
    public float m10, m11, m12, m13;
    public float m20, m21, m22, m23;
    public float m30, m31, m32, m33;

    public Matrix4f()
    {
        this.setIdentity();
    }

    public Matrix4f(Matrix4f src)
    {
        this.load(src);
    }

    public Matrix4f(float[] values)
    {
        this.load(values);
    }

    public Matrix4f load(float[] values)
    {
        m00 = values[0];
        m01 = values[1];
        m02 = values[2];
        m03 = values[3];
        m10 = values[4];
        m11 = values[5];
        m12 = values[6];
        m13 = values[7];
        m20 = values[8];
        m21 = values[9];
        m22 = values[10];
        m23 = values[11];
        m30 = values[12];
        m31 = values[13];
        m32 = values[14];
        m33 = values[15];
        return this;
    }

    public Matrix4f load(Matrix4f src)
    {
        m00 = src.m00;
        m01 = src.m01;
        m02 = src.m02;
        m03 = src.m03;
        m10 = src.m10;
        m11 = src.m11;
        m12 = src.m12;
        m13 = src.m13;
        m20 = src.m20;
        m21 = src.m21;
        m22 = src.m22;
        m23 = src.m23;
        m30 = src.m30;
        m31 = src.m31;
        m32 = src.m32;
        m33 = src.m33;
        return this;
    }

    public Matrix4f setIdentity()
    {
        m00 = m11 = m22 = m33 = 1.0F;
        m01 = m02 = m03 = m10 = m12 = m13 = m20 = m21 = m23 = m30 = m31 = m32 = 0.0F;
        return this;
    }

    public Matrix4f setZero()
    {
        m00 = m01 = m02 = m03 = m10 = m11 = m12 = m13 = m20 = m21 = m22 = m23 = m30 = m31 = m32 = m33 = 0.0F;
        return this;
    }

    public Matrix4f invert()
    {
        Matrix4f result = invert(this, null);
        return result == null ? null : this.load(result);
    }

    public static Matrix4f invert(Matrix4f src, Matrix4f dest)
    {
        float[] a = toArray(src);
        float[] inv = new float[16];

        inv[0] = a[5] * a[10] * a[15] - a[5] * a[11] * a[14] - a[9] * a[6] * a[15] + a[9] * a[7] * a[14] + a[13] * a[6] * a[11] - a[13] * a[7] * a[10];
        inv[4] = -a[4] * a[10] * a[15] + a[4] * a[11] * a[14] + a[8] * a[6] * a[15] - a[8] * a[7] * a[14] - a[12] * a[6] * a[11] + a[12] * a[7] * a[10];
        inv[8] = a[4] * a[9] * a[15] - a[4] * a[11] * a[13] - a[8] * a[5] * a[15] + a[8] * a[7] * a[13] + a[12] * a[5] * a[11] - a[12] * a[7] * a[9];
        inv[12] = -a[4] * a[9] * a[14] + a[4] * a[10] * a[13] + a[8] * a[5] * a[14] - a[8] * a[6] * a[13] - a[12] * a[5] * a[10] + a[12] * a[6] * a[9];

        inv[1] = -a[1] * a[10] * a[15] + a[1] * a[11] * a[14] + a[9] * a[2] * a[15] - a[9] * a[3] * a[14] - a[13] * a[2] * a[11] + a[13] * a[3] * a[10];
        inv[5] = a[0] * a[10] * a[15] - a[0] * a[11] * a[14] - a[8] * a[2] * a[15] + a[8] * a[3] * a[14] + a[12] * a[2] * a[11] - a[12] * a[3] * a[10];
        inv[9] = -a[0] * a[9] * a[15] + a[0] * a[11] * a[13] + a[8] * a[1] * a[15] - a[8] * a[3] * a[13] - a[12] * a[1] * a[11] + a[12] * a[3] * a[9];
        inv[13] = a[0] * a[9] * a[14] - a[0] * a[10] * a[13] - a[8] * a[1] * a[14] + a[8] * a[2] * a[13] + a[12] * a[1] * a[10] - a[12] * a[2] * a[9];

        inv[2] = a[1] * a[6] * a[15] - a[1] * a[7] * a[14] - a[5] * a[2] * a[15] + a[5] * a[3] * a[14] + a[13] * a[2] * a[7] - a[13] * a[3] * a[6];
        inv[6] = -a[0] * a[6] * a[15] + a[0] * a[7] * a[14] + a[4] * a[2] * a[15] - a[4] * a[3] * a[14] - a[12] * a[2] * a[7] + a[12] * a[3] * a[6];
        inv[10] = a[0] * a[5] * a[15] - a[0] * a[7] * a[13] - a[4] * a[1] * a[15] + a[4] * a[3] * a[13] + a[12] * a[1] * a[7] - a[12] * a[3] * a[5];
        inv[14] = -a[0] * a[5] * a[14] + a[0] * a[6] * a[13] + a[4] * a[1] * a[14] - a[4] * a[2] * a[13] - a[12] * a[1] * a[6] + a[12] * a[2] * a[5];

        inv[3] = -a[1] * a[6] * a[11] + a[1] * a[7] * a[10] + a[5] * a[2] * a[11] - a[5] * a[3] * a[10] - a[9] * a[2] * a[7] + a[9] * a[3] * a[6];
        inv[7] = a[0] * a[6] * a[11] - a[0] * a[7] * a[10] - a[4] * a[2] * a[11] + a[4] * a[3] * a[10] + a[8] * a[2] * a[7] - a[8] * a[3] * a[6];
        inv[11] = -a[0] * a[5] * a[11] + a[0] * a[7] * a[9] + a[4] * a[1] * a[11] - a[4] * a[3] * a[9] - a[8] * a[1] * a[7] + a[8] * a[3] * a[5];
        inv[15] = a[0] * a[5] * a[10] - a[0] * a[6] * a[9] - a[4] * a[1] * a[10] + a[4] * a[2] * a[9] + a[8] * a[1] * a[6] - a[8] * a[2] * a[5];

        float det = a[0] * inv[0] + a[1] * inv[4] + a[2] * inv[8] + a[3] * inv[12];

        if (Math.abs(det) < 1e-7F)
        {
            return null;
        }

        if (dest == null)
        {
            dest = new Matrix4f();
        }

        for (int i = 0; i < 16; i++)
        {
            inv[i] /= det;
        }

        fromArray(dest, inv);
        return dest;
    }

    /** Reads 16 floats in the column-major order OpenGL produces. */
    public Matrix4f load(FloatBuffer buffer)
    {
        m00 = buffer.get();
        m01 = buffer.get();
        m02 = buffer.get();
        m03 = buffer.get();
        m10 = buffer.get();
        m11 = buffer.get();
        m12 = buffer.get();
        m13 = buffer.get();
        m20 = buffer.get();
        m21 = buffer.get();
        m22 = buffer.get();
        m23 = buffer.get();
        m30 = buffer.get();
        m31 = buffer.get();
        m32 = buffer.get();
        m33 = buffer.get();
        return this;
    }

    /** Writes 16 floats in the column-major order OpenGL expects. */
    public FloatBuffer store(FloatBuffer buffer)
    {
        buffer.put(m00).put(m01).put(m02).put(m03)
                .put(m10).put(m11).put(m12).put(m13)
                .put(m20).put(m21).put(m22).put(m23)
                .put(m30).put(m31).put(m32).put(m33);
        return buffer;
    }

    public Matrix4f transpose()
    {
        return transpose(this, this);
    }

    public static Matrix4f transpose(Matrix4f src, Matrix4f dest)
    {
        if (dest == null)
        {
            dest = new Matrix4f();
        }

        float a01 = src.m01, a02 = src.m02, a03 = src.m03;
        float a12 = src.m12, a13 = src.m13, a23 = src.m23;

        dest.m00 = src.m00;
        dest.m01 = src.m10;
        dest.m02 = src.m20;
        dest.m03 = src.m30;
        dest.m10 = a01;
        dest.m11 = src.m11;
        dest.m12 = src.m21;
        dest.m13 = src.m31;
        dest.m20 = a02;
        dest.m21 = a12;
        dest.m22 = src.m22;
        dest.m23 = src.m32;
        dest.m30 = a03;
        dest.m31 = a13;
        dest.m32 = a23;
        dest.m33 = src.m33;
        return dest;
    }

    public static Matrix4f mul(Matrix4f left, Matrix4f right, Matrix4f dest)
    {
        if (dest == null)
        {
            dest = new Matrix4f();
        }

        float[] l = toArray(left);
        float[] r = toArray(right);
        float[] result = new float[16];

        for (int column = 0; column < 4; column++)
        {
            for (int row = 0; row < 4; row++)
            {
                float value = 0.0F;

                for (int k = 0; k < 4; k++)
                {
                    value += l[k * 4 + row] * r[column * 4 + k];
                }

                result[column * 4 + row] = value;
            }
        }

        fromArray(dest, result);
        return dest;
    }

    public Matrix4f translate(Vector3f vector)
    {
        return translate(vector, this, this);
    }

    public Matrix4f translate(Vector2f vector)
    {
        return translate(vector, this, this);
    }

    public static Matrix4f translate(Vector3f vector, Matrix4f src, Matrix4f dest)
    {
        Matrix4f temp = new Matrix4f();
        temp.m30 = vector.x;
        temp.m31 = vector.y;
        temp.m32 = vector.z;
        return mul(src, temp, dest);
    }

    public static Matrix4f translate(Vector2f vector, Matrix4f src, Matrix4f dest)
    {
        Matrix4f temp = new Matrix4f();
        temp.m30 = vector.x;
        temp.m31 = vector.y;
        return mul(src, temp, dest);
    }

    public Matrix4f scale(Vector3f vector)
    {
        return scale(vector, this, this);
    }

    public static Matrix4f scale(Vector3f vector, Matrix4f src, Matrix4f dest)
    {
        Matrix4f temp = new Matrix4f();
        temp.m00 = vector.x;
        temp.m11 = vector.y;
        temp.m22 = vector.z;
        return mul(src, temp, dest);
    }

    public Matrix4f rotate(float angle, Vector3f axis)
    {
        return rotate(angle, axis, this, this);
    }

    public static Matrix4f rotate(float angle, Vector3f axis, Matrix4f src, Matrix4f dest)
    {
        float c = (float) Math.cos(angle);
        float q = 1.0F - c;
        float s = (float) Math.sin(angle);
        float x = axis.x, y = axis.y, z = axis.z;

        Matrix4f rotation = new Matrix4f();
        rotation.m00 = x * x * q + c;
        rotation.m01 = y * x * q + z * s;
        rotation.m02 = x * z * q - y * s;
        rotation.m10 = x * y * q - z * s;
        rotation.m11 = y * y * q + c;
        rotation.m12 = y * z * q + x * s;
        rotation.m20 = x * z * q + y * s;
        rotation.m21 = y * z * q - x * s;
        rotation.m22 = z * z * q + c;

        return mul(src, rotation, dest);
    }

    public static Vector4f transform(Matrix4f matrix, Vector4f vector, Vector4f dest)
    {
        if (dest == null)
        {
            dest = new Vector4f();
        }

        float x = vector.x, y = vector.y, z = vector.z, w = vector.w;
        return dest.set(
                matrix.m00 * x + matrix.m10 * y + matrix.m20 * z + matrix.m30 * w,
                matrix.m01 * x + matrix.m11 * y + matrix.m21 * z + matrix.m31 * w,
                matrix.m02 * x + matrix.m12 * y + matrix.m22 * z + matrix.m32 * w,
                matrix.m03 * x + matrix.m13 * y + matrix.m23 * z + matrix.m33 * w);
    }

    public static Matrix4f add(Matrix4f left, Matrix4f right, Matrix4f dest)
    {
        if (dest == null)
        {
            dest = new Matrix4f();
        }

        dest.m00 = left.m00 + right.m00;
        dest.m01 = left.m01 + right.m01;
        dest.m02 = left.m02 + right.m02;
        dest.m03 = left.m03 + right.m03;
        dest.m10 = left.m10 + right.m10;
        dest.m11 = left.m11 + right.m11;
        dest.m12 = left.m12 + right.m12;
        dest.m13 = left.m13 + right.m13;
        dest.m20 = left.m20 + right.m20;
        dest.m21 = left.m21 + right.m21;
        dest.m22 = left.m22 + right.m22;
        dest.m23 = left.m23 + right.m23;
        dest.m30 = left.m30 + right.m30;
        dest.m31 = left.m31 + right.m31;
        dest.m32 = left.m32 + right.m32;
        dest.m33 = left.m33 + right.m33;
        return dest;
    }

    private static float[] toArray(Matrix4f matrix)
    {
        return new float[] {
                matrix.m00, matrix.m01, matrix.m02, matrix.m03,
                matrix.m10, matrix.m11, matrix.m12, matrix.m13,
                matrix.m20, matrix.m21, matrix.m22, matrix.m23,
                matrix.m30, matrix.m31, matrix.m32, matrix.m33
        };
    }

    private static void fromArray(Matrix4f matrix, float[] values)
    {
        matrix.m00 = values[0];
        matrix.m01 = values[1];
        matrix.m02 = values[2];
        matrix.m03 = values[3];
        matrix.m10 = values[4];
        matrix.m11 = values[5];
        matrix.m12 = values[6];
        matrix.m13 = values[7];
        matrix.m20 = values[8];
        matrix.m21 = values[9];
        matrix.m22 = values[10];
        matrix.m23 = values[11];
        matrix.m30 = values[12];
        matrix.m31 = values[13];
        matrix.m32 = values[14];
        matrix.m33 = values[15];
    }
}