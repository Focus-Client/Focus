package unlegit.focus.core.rendering.lwjgl;

/**
 * LWJGL 2 compatible {@code Project} projection helper.
 */
public final class Project
{
    private Project()
    {
    }

    public static void gluPerspective(float fovy, float aspect, float zNear, float zFar)
    {
        GLU.gluPerspective(fovy, aspect, zNear, zFar);
    }
}