package unlegit.focus.core.rendering.lwjgl;

/**
 * Unchecked counterpart of {@link LWJGLException}, mirroring LWJGL 2's
 * {@code org.lwjgl.opengl.OpenGLException}.
 */
public class OpenGLException extends RuntimeException
{
    private static final long serialVersionUID = 1L;

    public OpenGLException(String message)
    {
        super(message);
    }

    public OpenGLException(String message, Throwable cause)
    {
        super(message, cause);
    }
}