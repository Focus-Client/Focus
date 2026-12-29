package unlegit.focus.core.rendering.lwjgl;

/**
 * Raised when the window/context layer cannot be initialised.
 *
 * <p>Mirrors {@code org.lwjgl.LWJGLException} from LWJGL 2 so existing
 * {@code throws LWJGLException} declarations and {@code catch} blocks keep
 * working after the move to LWJGL 3.</p>
 */
public class LWJGLException extends Exception
{
    private static final long serialVersionUID = 1L;

    public LWJGLException(String message)
    {
        super(message);
    }

    public LWJGLException(String message, Throwable cause)
    {
        super(message, cause);
    }
}