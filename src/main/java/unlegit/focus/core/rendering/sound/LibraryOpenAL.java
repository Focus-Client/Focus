package unlegit.focus.core.rendering.sound;

import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALCCapabilities;
import paulscode.sound.Channel;
import paulscode.sound.FilenameURL;
import paulscode.sound.ICodec;
import paulscode.sound.Library;
import paulscode.sound.ListenerData;
import paulscode.sound.SoundBuffer;
import paulscode.sound.SoundSystemConfig;
import paulscode.sound.SoundSystemException;
import paulscode.sound.Source;

import javax.sound.sampled.AudioFormat;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.HashMap;

/**
 * paulscode SoundSystem library backed by OpenAL through LWJGL 3.
 *
 * <p>LWJGL 3 port of {@code paulscode.sound.libraries.LibraryLWJGLOpenAL}. The only real difference is how OpenAL is
 * started: LWJGL 2 had {@code AL.create()}, LWJGL 3 needs the device and context opened by hand.</p>
 */
public class LibraryOpenAL extends Library
{
    private static final Object CONTEXT_LOCK = new Object();
    private static long device;
    private static long context;

    private FloatBuffer listenerPositionAL = null;
    private FloatBuffer listenerOrientation = null;
    private FloatBuffer listenerVelocity = null;
    private HashMap<String, IntBuffer> ALBufferMap = null;
    private static boolean alPitchSupported = true;

    public LibraryOpenAL() throws SoundSystemException
    {
        this.ALBufferMap = new HashMap<String, IntBuffer>();
        this.reverseByteOrder = true;
    }

    /** Opens the default device and makes a context current. Safe to call when one is already open. */
    private static void createContext() throws Exception
    {
        synchronized (CONTEXT_LOCK)
        {
            if (context != 0L)
            {
                return;
            }

            try
            {
                ALC.create();
            }
            catch (IllegalStateException alreadyCreated)
            {
                // ALC was already loaded
            }

            device = ALC10.alcOpenDevice((ByteBuffer)null);

            if (device == 0L)
            {
                throw new Exception("No OpenAL device could be opened");
            }

            ALCCapabilities deviceCaps = ALC.createCapabilities(device);
            context = ALC10.alcCreateContext(device, (IntBuffer)null);

            if (context == 0L)
            {
                ALC10.alcCloseDevice(device);
                device = 0L;
                throw new Exception("OpenAL context could not be created");
            }

            ALC10.alcMakeContextCurrent(context);
            AL.createCapabilities(deviceCaps);
        }
    }

    private static void destroyContext()
    {
        synchronized (CONTEXT_LOCK)
        {
            if (context != 0L)
            {
                ALC10.alcMakeContextCurrent(0L);
                ALC10.alcDestroyContext(context);
                context = 0L;
            }

            if (device != 0L)
            {
                ALC10.alcCloseDevice(device);
                device = 0L;
            }
        }
    }

    @Override
    public void init() throws SoundSystemException
    {
        boolean errors = false;

        try
        {
            createContext();
            errors = this.checkALError();
        }
        catch (Throwable throwable)
        {
            this.errorMessage("Unable to initialize OpenAL.  Probable cause: OpenAL not supported.");
            this.printStackTrace(throwable instanceof java.lang.Exception ? (java.lang.Exception)throwable : new java.lang.Exception(throwable));
            throw new LibraryOpenAL.Exception(String.valueOf(throwable.getMessage()), 101);
        }

        if (errors)
        {
            this.importantMessage("OpenAL did not initialize properly!");
        }
        else
        {
            this.message("OpenAL initialized.");
        }

        this.listenerPositionAL = BufferUtils.createFloatBuffer(3).put(new float[] {this.listener.position.x, this.listener.position.y, this.listener.position.z});
        this.listenerOrientation = BufferUtils.createFloatBuffer(6).put(new float[] {this.listener.lookAt.x, this.listener.lookAt.y, this.listener.lookAt.z, this.listener.up.x, this.listener.up.y, this.listener.up.z});
        this.listenerVelocity = BufferUtils.createFloatBuffer(3).put(new float[] {0.0F, 0.0F, 0.0F});
        this.listenerPositionAL.flip();
        this.listenerOrientation.flip();
        this.listenerVelocity.flip();

        AL10.alListenerfv(AL10.AL_POSITION, this.listenerPositionAL);
        errors = this.checkALError() || errors;
        AL10.alListenerfv(AL10.AL_ORIENTATION, this.listenerOrientation);
        errors = this.checkALError() || errors;
        AL10.alListenerfv(AL10.AL_VELOCITY, this.listenerVelocity);
        errors = this.checkALError() || errors;
        AL10.alDopplerFactor(SoundSystemConfig.getDopplerFactor());
        errors = this.checkALError() || errors;
        AL10.alDopplerVelocity(SoundSystemConfig.getDopplerVelocity());
        errors = this.checkALError() || errors;

        if (errors)
        {
            this.importantMessage("OpenAL did not initialize properly!");
            throw new LibraryOpenAL.Exception("Problem encountered while loading OpenAL or creating the listener.  Probable cause:  OpenAL not supported", 101);
        }

        super.init();
        ChannelOpenAL channel = (ChannelOpenAL)this.normalChannels.get(1);

        try
        {
            AL10.alSourcef(channel.ALSource.get(0), AL10.AL_PITCH, 1.0F);

            if (this.checkALError())
            {
                alPitchSupported(true, false);
                throw new LibraryOpenAL.Exception("OpenAL: AL_PITCH not supported.", 108);
            }

            alPitchSupported(true, true);
        }
        catch (LibraryOpenAL.Exception e)
        {
            throw e;
        }
        catch (java.lang.Exception e)
        {
            alPitchSupported(true, false);
            throw new LibraryOpenAL.Exception("OpenAL: AL_PITCH not supported.", 108);
        }
    }

    public static boolean libraryCompatible()
    {
        synchronized (CONTEXT_LOCK)
        {
            if (context != 0L)
            {
                return true;
            }

            try
            {
                createContext();
            }
            catch (Throwable throwable)
            {
                destroyContext();
                return false;
            }

            destroyContext();
            return true;
        }
    }

    @Override
    protected Channel createChannel(int type)
    {
        IntBuffer ALSource = BufferUtils.createIntBuffer(1);

        try
        {
            AL10.alGenSources(ALSource);
        }
        catch (java.lang.Exception e)
        {
            AL10.alGetError();
            return null;
        }

        if (AL10.alGetError() != AL10.AL_NO_ERROR)
        {
            return null;
        }

        return new ChannelOpenAL(type, ALSource);
    }

    @Override
    public void cleanup()
    {
        super.cleanup();

        if (this.bufferMap != null)
        {
            for (String filename : this.bufferMap.keySet())
            {
                IntBuffer buffer = this.ALBufferMap.get(filename);

                if (buffer != null)
                {
                    AL10.alDeleteBuffers(buffer);
                    this.checkALError();
                    buffer.clear();
                }
            }

            this.bufferMap.clear();
        }

        destroyContext();
        this.bufferMap = null;
        this.listenerPositionAL = null;
        this.listenerOrientation = null;
        this.listenerVelocity = null;
    }

    @Override
    public boolean loadSound(FilenameURL filenameURL)
    {
        if (this.bufferMap == null)
        {
            this.bufferMap = new HashMap<String, SoundBuffer>();
            this.importantMessage("Buffer Map was null in method 'loadSound'");
        }

        if (this.ALBufferMap == null)
        {
            this.ALBufferMap = new HashMap<String, IntBuffer>();
            this.importantMessage("Open AL Buffer Map was null in method'loadSound'");
        }

        if (this.errorCheck(filenameURL == null, "Filename/URL not specified in method 'loadSound'"))
        {
            return false;
        }

        if (this.bufferMap.get(filenameURL.getFilename()) != null)
        {
            return true;
        }

        ICodec codec = SoundSystemConfig.getCodec(filenameURL.getFilename());

        if (this.errorCheck(codec == null, "No codec found for file '" + filenameURL.getFilename() + "' in method 'loadSound'"))
        {
            return false;
        }

        codec.reverseByteOrder(true);
        URL url = filenameURL.getURL();

        if (this.errorCheck(url == null, "Unable to open file '" + filenameURL.getFilename() + "' in method 'loadSound'"))
        {
            return false;
        }

        codec.initialize(url);
        SoundBuffer buffer = codec.readAll();
        codec.cleanup();

        if (this.errorCheck(buffer == null, "Sound buffer null in method 'loadSound'"))
        {
            return false;
        }

        this.bufferMap.put(filenameURL.getFilename(), buffer);
        return this.uploadBuffer(buffer, filenameURL.getFilename(), "loading");
    }

    @Override
    public boolean loadSound(SoundBuffer buffer, String identifier)
    {
        if (this.bufferMap == null)
        {
            this.bufferMap = new HashMap<String, SoundBuffer>();
            this.importantMessage("Buffer Map was null in method 'loadSound'");
        }

        if (this.ALBufferMap == null)
        {
            this.ALBufferMap = new HashMap<String, IntBuffer>();
            this.importantMessage("Open AL Buffer Map was null in method'loadSound'");
        }

        if (this.errorCheck(identifier == null, "Identifier not specified in method 'loadSound'"))
        {
            return false;
        }

        if (this.bufferMap.get(identifier) != null)
        {
            return true;
        }

        if (this.errorCheck(buffer == null, "Sound buffer null in method 'loadSound'"))
        {
            return false;
        }

        this.bufferMap.put(identifier, buffer);
        return this.uploadBuffer(buffer, identifier, "saving");
    }

    // creates the AL buffer for decoded audio and remembers it by name
    private boolean uploadBuffer(SoundBuffer buffer, String name, String action)
    {
        int soundFormat = alFormat(buffer.audioFormat);

        if (soundFormat == 0)
        {
            this.errorMessage("Unsupported audio format in method 'loadSound'");
            return false;
        }

        IntBuffer intBuffer = BufferUtils.createIntBuffer(1);
        AL10.alGenBuffers(intBuffer);

        if (this.errorCheck(AL10.alGetError() != AL10.AL_NO_ERROR, "alGenBuffers error when " + action + " " + name))
        {
            return false;
        }

        AL10.alBufferData(intBuffer.get(0), soundFormat, toByteBuffer(buffer.audioData), (int)buffer.audioFormat.getSampleRate());

        if (this.errorCheck(AL10.alGetError() != AL10.AL_NO_ERROR, "alBufferData error when " + action + " " + name))
        {
            return false;
        }

        this.ALBufferMap.put(name, intBuffer);
        return true;
    }

    @Override
    public void unloadSound(String filename)
    {
        this.ALBufferMap.remove(filename);
        super.unloadSound(filename);
    }

    @Override
    public void setMasterVolume(float value)
    {
        super.setMasterVolume(value);
        AL10.alListenerf(AL10.AL_GAIN, value);
        this.checkALError();
    }

    @Override
    public void newSource(boolean priority, boolean toStream, boolean toLoop, String sourcename, FilenameURL filenameURL,
                          float x, float y, float z, int attModel, float distOrRoll)
    {
        IntBuffer myBuffer = null;

        if (!toStream)
        {
            myBuffer = this.ALBufferMap.get(filenameURL.getFilename());

            if (myBuffer == null && !this.loadSound(filenameURL))
            {
                this.errorMessage("Source '" + sourcename + "' was not created because an error occurred while loading " + filenameURL.getFilename());
                return;
            }

            myBuffer = this.ALBufferMap.get(filenameURL.getFilename());

            if (myBuffer == null)
            {
                this.errorMessage("Source '" + sourcename + "' was not created because a sound buffer was not found for " + filenameURL.getFilename());
                return;
            }
        }

        SoundBuffer buffer = null;

        if (!toStream)
        {
            buffer = this.bufferMap.get(filenameURL.getFilename());

            if (buffer == null && !this.loadSound(filenameURL))
            {
                this.errorMessage("Source '" + sourcename + "' was not created because an error occurred while loading " + filenameURL.getFilename());
                return;
            }

            buffer = this.bufferMap.get(filenameURL.getFilename());

            if (buffer == null)
            {
                this.errorMessage("Source '" + sourcename + "' was not created because audio data was not found for " + filenameURL.getFilename());
                return;
            }
        }

        this.sourceMap.put(sourcename, new SourceOpenAL(this.listenerPositionAL, myBuffer, priority, toStream, toLoop,
                sourcename, filenameURL, buffer, x, y, z, attModel, distOrRoll, false));
    }

    @Override
    public void rawDataStream(AudioFormat audioFormat, boolean priority, String sourcename, float x, float y, float z,
                              int attModel, float distOrRoll)
    {
        this.sourceMap.put(sourcename, new SourceOpenAL(this.listenerPositionAL, audioFormat, priority, sourcename,
                x, y, z, attModel, distOrRoll));
    }

    @Override
    public void quickPlay(boolean priority, boolean toStream, boolean toLoop, String sourcename, FilenameURL filenameURL,
                          float x, float y, float z, int attModel, float distOrRoll, boolean temporary)
    {
        IntBuffer myBuffer = null;

        if (!toStream)
        {
            myBuffer = this.ALBufferMap.get(filenameURL.getFilename());

            if (myBuffer == null)
            {
                this.loadSound(filenameURL);
            }

            myBuffer = this.ALBufferMap.get(filenameURL.getFilename());

            if (myBuffer == null)
            {
                this.errorMessage("Sound buffer was not created for " + filenameURL.getFilename());
                return;
            }
        }

        SoundBuffer buffer = null;

        if (!toStream)
        {
            buffer = this.bufferMap.get(filenameURL.getFilename());

            if (buffer == null && !this.loadSound(filenameURL))
            {
                this.errorMessage("Source '" + sourcename + "' was not created because an error occurred while loading " + filenameURL.getFilename());
                return;
            }

            buffer = this.bufferMap.get(filenameURL.getFilename());

            if (buffer == null)
            {
                this.errorMessage("Source '" + sourcename + "' was not created because audio data was not found for " + filenameURL.getFilename());
                return;
            }
        }

        SourceOpenAL s = new SourceOpenAL(this.listenerPositionAL, myBuffer, priority, toStream, toLoop, sourcename,
                filenameURL, buffer, x, y, z, attModel, distOrRoll, false);
        this.sourceMap.put(sourcename, s);
        this.play(s);

        if (temporary)
        {
            s.setTemporary(true);
        }
    }

    @Override
    public void copySources(HashMap<String, Source> srcMap)
    {
        if (srcMap == null)
        {
            return;
        }

        if (this.bufferMap == null)
        {
            this.bufferMap = new HashMap<String, SoundBuffer>();
            this.importantMessage("Buffer Map was null in method 'copySources'");
        }

        if (this.ALBufferMap == null)
        {
            this.ALBufferMap = new HashMap<String, IntBuffer>();
            this.importantMessage("Open AL Buffer Map was null in method'copySources'");
        }

        this.sourceMap.clear();

        for (String sourcename : srcMap.keySet())
        {
            Source source = srcMap.get(sourcename);

            if (source != null)
            {
                SoundBuffer buffer = null;

                if (!source.toStream)
                {
                    this.loadSound(source.filenameURL);
                    buffer = this.bufferMap.get(source.filenameURL.getFilename());
                }

                if (source.toStream || buffer != null)
                {
                    this.sourceMap.put(sourcename, new SourceOpenAL(this.listenerPositionAL,
                            this.ALBufferMap.get(source.filenameURL.getFilename()), source, buffer));
                }
            }
        }
    }

    @Override
    public void setListenerPosition(float x, float y, float z)
    {
        super.setListenerPosition(x, y, z);
        this.listenerPositionAL.put(0, x);
        this.listenerPositionAL.put(1, y);
        this.listenerPositionAL.put(2, z);
        AL10.alListenerfv(AL10.AL_POSITION, this.listenerPositionAL);
        this.checkALError();
    }

    @Override
    public void setListenerAngle(float angle)
    {
        super.setListenerAngle(angle);
        this.listenerOrientation.put(0, this.listener.lookAt.x);
        this.listenerOrientation.put(2, this.listener.lookAt.z);
        AL10.alListenerfv(AL10.AL_ORIENTATION, this.listenerOrientation);
        this.checkALError();
    }

    @Override
    public void setListenerOrientation(float lookX, float lookY, float lookZ, float upX, float upY, float upZ)
    {
        super.setListenerOrientation(lookX, lookY, lookZ, upX, upY, upZ);
        this.listenerOrientation.put(0, lookX);
        this.listenerOrientation.put(1, lookY);
        this.listenerOrientation.put(2, lookZ);
        this.listenerOrientation.put(3, upX);
        this.listenerOrientation.put(4, upY);
        this.listenerOrientation.put(5, upZ);
        AL10.alListenerfv(AL10.AL_ORIENTATION, this.listenerOrientation);
        this.checkALError();
    }

    @Override
    public void setListenerData(ListenerData l)
    {
        super.setListenerData(l);
        this.listenerPositionAL.put(0, l.position.x);
        this.listenerPositionAL.put(1, l.position.y);
        this.listenerPositionAL.put(2, l.position.z);
        AL10.alListenerfv(AL10.AL_POSITION, this.listenerPositionAL);
        this.checkALError();
        this.listenerOrientation.put(0, l.lookAt.x);
        this.listenerOrientation.put(1, l.lookAt.y);
        this.listenerOrientation.put(2, l.lookAt.z);
        this.listenerOrientation.put(3, l.up.x);
        this.listenerOrientation.put(4, l.up.y);
        this.listenerOrientation.put(5, l.up.z);
        AL10.alListenerfv(AL10.AL_ORIENTATION, this.listenerOrientation);
        this.checkALError();
        this.listenerVelocity.put(0, l.velocity.x);
        this.listenerVelocity.put(1, l.velocity.y);
        this.listenerVelocity.put(2, l.velocity.z);
        AL10.alListenerfv(AL10.AL_VELOCITY, this.listenerVelocity);
        this.checkALError();
    }

    @Override
    public void setListenerVelocity(float x, float y, float z)
    {
        super.setListenerVelocity(x, y, z);
        this.listenerVelocity.put(0, this.listener.velocity.x);
        this.listenerVelocity.put(1, this.listener.velocity.y);
        this.listenerVelocity.put(2, this.listener.velocity.z);
        AL10.alListenerfv(AL10.AL_VELOCITY, this.listenerVelocity);
    }

    @Override
    public void dopplerChanged()
    {
        super.dopplerChanged();
        AL10.alDopplerFactor(SoundSystemConfig.getDopplerFactor());
        this.checkALError();
        AL10.alDopplerVelocity(SoundSystemConfig.getDopplerVelocity());
        this.checkALError();
    }

    private boolean checkALError()
    {
        String error = alErrorMessage(AL10.alGetError());

        if (error == null)
        {
            return false;
        }

        this.errorMessage(error);
        return true;
    }

    /** @return a description of the AL error code, or null for AL_NO_ERROR */
    static String alErrorMessage(int error)
    {
        switch (error)
        {
            case AL10.AL_NO_ERROR:
                return null;
            case AL10.AL_INVALID_NAME:
                return "Invalid name parameter.";
            case AL10.AL_INVALID_ENUM:
                return "Invalid enumerated parameter value.";
            case AL10.AL_INVALID_VALUE:
                return "Invalid parameter.";
            case AL10.AL_INVALID_OPERATION:
                return "Illegal call.";
            case AL10.AL_OUT_OF_MEMORY:
                return "Unable to allocate memory.";
            default:
                return "An unrecognized error occurred.";
        }
    }

    /** @return the AL format for the decoded audio, or 0 if it is not 8/16 bit mono/stereo */
    static int alFormat(AudioFormat audioFormat)
    {
        if (audioFormat == null)
        {
            return 0;
        }

        int bits = audioFormat.getSampleSizeInBits();

        if (audioFormat.getChannels() == 1)
        {
            return bits == 8 ? AL10.AL_FORMAT_MONO8 : (bits == 16 ? AL10.AL_FORMAT_MONO16 : 0);
        }

        if (audioFormat.getChannels() == 2)
        {
            return bits == 8 ? AL10.AL_FORMAT_STEREO8 : (bits == 16 ? AL10.AL_FORMAT_STEREO16 : 0);
        }

        return 0;
    }

    static ByteBuffer toByteBuffer(byte[] data)
    {
        ByteBuffer buffer = BufferUtils.createByteBuffer(data.length);
        buffer.put(data).flip();
        return buffer;
    }

    public static boolean alPitchSupported()
    {
        return alPitchSupported(false, false);
    }

    private static synchronized boolean alPitchSupported(boolean action, boolean value)
    {
        if (action)
        {
            alPitchSupported = value;
        }

        return alPitchSupported;
    }

    public static String getTitle()
    {
        return "LWJGL 3 OpenAL";
    }

    public static String getDescription()
    {
        return "OpenAL through LWJGL 3.  For more information, see http://www.lwjgl.org";
    }

    @Override
    public String getClassName()
    {
        return "LibraryOpenAL";
    }

    public static class Exception extends SoundSystemException
    {
        public static final int CREATE = 101;
        public static final int INVALID_NAME = 102;
        public static final int INVALID_ENUM = 103;
        public static final int INVALID_VALUE = 104;
        public static final int INVALID_OPERATION = 105;
        public static final int OUT_OF_MEMORY = 106;
        public static final int LISTENER = 107;
        public static final int NO_AL_PITCH = 108;

        public Exception(String message)
        {
            super(message);
        }

        public Exception(String message, int type)
        {
            super(message, type);
        }
    }
}
