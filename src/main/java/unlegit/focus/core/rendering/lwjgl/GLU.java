package unlegit.focus.core.rendering.lwjgl;

import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/**
 * Compatibility subset of the LWJGL 2 {@code org.lwjgl.util.glu.GLU} helpers
 * the client relies on, implemented in plain Java.
 *
 * <p>Used by world picking ({@code gluUnProject}), ESP and nametag projection
 * ({@code gluProject}), the panorama and FOV code ({@code gluPerspective}) and
 * the GL error formatter ({@code gluErrorString}).</p>
 *
 * <p>Matrices are read in the column-major order OpenGL produces, matching the
 * layout LWJGL 2 supplied.</p>
 */
public final class GLU
{
    private GLU()
    {
    }

    public static String gluErrorString(int error)
    {
        switch (error)
        {
            case 0:
                return "No error";
            case 1280:
                return "Invalid enum";
            case 1281:
                return "Invalid value";
            case 1282:
                return "Invalid operation";
            case 1283:
                return "Stack overflow";
            case 1284:
                return "Stack underflow";
            case 1285:
                return "Out of memory";
            default:
                return null;
        }
    }

    public static void gluPerspective(float fovy, float aspect, float zNear, float zFar)
    {
        float ymax = zNear * (float) Math.tan(Math.toRadians(fovy) / 2.0D);
        float xmax = ymax * aspect;
        GL11.glFrustum(-xmax, xmax, -ymax, ymax, zNear, zFar);
    }

    public static boolean gluProject(float x, float y, float z, FloatBuffer model, FloatBuffer projection,
                                     IntBuffer viewport, FloatBuffer win)
    {
        float[] clip = transform(mul(projection, model), new float[] {x, y, z, 1.0F});
        float w = clip[3];

        if (w == 0.0F)
        {
            return false;
        }

        clip[0] /= w;
        clip[1] /= w;
        clip[2] /= w;

        win.put(0, viewport.get(0) + (1.0F + clip[0]) * viewport.get(2) / 2.0F);
        win.put(1, viewport.get(1) + (1.0F + clip[1]) * viewport.get(3) / 2.0F);
        win.put(2, (1.0F + clip[2]) / 2.0F);
        return true;
    }

    public static boolean gluUnProject(float x, float y, float z, FloatBuffer model, FloatBuffer projection,
                                       IntBuffer viewport, FloatBuffer obj)
    {
        float[] inverse = invert(mul(projection, model));

        if (inverse == null)
        {
            return false;
        }

        float[] eye = {
                (x - viewport.get(0)) * 2.0F / viewport.get(2) - 1.0F,
                (y - viewport.get(1)) * 2.0F / viewport.get(3) - 1.0F,
                2.0F * z - 1.0F,
                1.0F
        };

        float[] world = transform(inverse, eye);

        if (world[3] == 0.0F)
        {
            return false;
        }

        obj.put(0, world[0] / world[3]);
        obj.put(1, world[1] / world[3]);
        obj.put(2, world[2] / world[3]);
        return true;
    }

    private static float[] mul(FloatBuffer a, FloatBuffer b)
    {
        float[] left = new float[16];
        float[] right = new float[16];

        for (int i = 0; i < 16; i++)
        {
            left[i] = a.get(i);
            right[i] = b.get(i);
        }

        return mul(left, right);
    }

    /** Column-major multiply: {@code result = left * right}. */
    private static float[] mul(float[] left, float[] right)
    {
        float[] result = new float[16];

        for (int column = 0; column < 4; column++)
        {
            for (int row = 0; row < 4; row++)
            {
                float value = 0.0F;

                for (int k = 0; k < 4; k++)
                {
                    value += left[k * 4 + row] * right[column * 4 + k];
                }

                result[column * 4 + row] = value;
            }
        }

        return result;
    }

    private static float[] transform(float[] matrix, float[] vector)
    {
        float[] result = new float[4];

        for (int row = 0; row < 4; row++)
        {
            for (int column = 0; column < 4; column++)
            {
                result[row] += matrix[column * 4 + row] * vector[column];
            }
        }

        return result;
    }

    /** Gauss-Jordan inversion of a column-major 4x4 matrix. */
    private static float[] invert(float[] matrix)
    {
        float[][] work = new float[4][8];

        for (int row = 0; row < 4; row++)
        {
            for (int column = 0; column < 4; column++)
            {
                work[row][column] = matrix[column * 4 + row];
            }

            work[row][row + 4] = 1.0F;
        }

        for (int column = 0; column < 4; column++)
        {
            int pivot = column;

            for (int row = column + 1; row < 4; row++)
            {
                if (Math.abs(work[row][column]) > Math.abs(work[pivot][column]))
                {
                    pivot = row;
                }
            }

            if (Math.abs(work[pivot][column]) < 1e-7F)
            {
                return null;
            }

            float[] swap = work[column];
            work[column] = work[pivot];
            work[pivot] = swap;

            float divisor = work[column][column];

            for (int j = 0; j < 8; j++)
            {
                work[column][j] /= divisor;
            }

            for (int row = 0; row < 4; row++)
            {
                if (row != column)
                {
                    float factor = work[row][column];

                    for (int j = 0; j < 8; j++)
                    {
                        work[row][j] -= factor * work[column][j];
                    }
                }
            }
        }

        float[] result = new float[16];

        for (int row = 0; row < 4; row++)
        {
            for (int column = 0; column < 4; column++)
            {
                result[column * 4 + row] = work[row][column + 4];
            }
        }

        return result;
    }
}