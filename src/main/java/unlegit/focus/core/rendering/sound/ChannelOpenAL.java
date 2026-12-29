package unlegit.focus.core.rendering.sound;

import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import paulscode.sound.Channel;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.LinkedList;

/** One OpenAL source. LWJGL 3 port of paulscode's ChannelLWJGLOpenAL. */
public class ChannelOpenAL extends Channel
{
    public IntBuffer ALSource;
    public int ALformat;
    public int sampleRate;
    public float millisPreviouslyPlayed = 0.0F;

    public ChannelOpenAL(int type, IntBuffer src)
    {
        super(type);
        this.libraryType = LibraryOpenAL.class;
        this.ALSource = src;
    }

    @Override
    public void cleanup()
    {
        if (this.ALSource != null)
        {
            try
            {
                AL10.alSourceStop(this.ALSource.get(0));
                AL10.alGetError();
            }
            catch (Exception ignored)
            {
            }

            try
            {
                AL10.alDeleteSources(this.ALSource);
                AL10.alGetError();
            }
            catch (Exception ignored)
            {
            }

            this.ALSource.clear();
        }

        this.ALSource = null;
        super.cleanup();
    }

    public boolean attachBuffer(IntBuffer buf)
    {
        if (this.errorCheck(this.channelType != 0, "Sound buffers may only be attached to normal sources."))
        {
            return false;
        }

        AL10.alSourcei(this.ALSource.get(0), AL10.AL_BUFFER, buf.get(0));

        if (this.attachedSource != null && this.attachedSource.soundBuffer != null && this.attachedSource.soundBuffer.audioFormat != null)
        {
            this.setAudioFormat(this.attachedSource.soundBuffer.audioFormat);
        }

        return this.checkALError();
    }

    public void setAudioFormat(AudioFormat audioFormat)
    {
        int soundFormat = LibraryOpenAL.alFormat(audioFormat);

        if (soundFormat == 0)
        {
            this.errorMessage("Unsupported audio format in method 'setAudioFormat'");
            return;
        }

        this.ALformat = soundFormat;
        this.sampleRate = (int)audioFormat.getSampleRate();
    }

    public void setFormat(int format, int rate)
    {
        this.ALformat = format;
        this.sampleRate = rate;
    }

    @Override
    public boolean preLoadBuffers(LinkedList<byte[]> bufferList)
    {
        if (this.errorCheck(this.channelType != 1, "Buffers may only be queued for streaming sources."))
        {
            return false;
        }

        if (this.errorCheck(bufferList == null, "Buffer List null in method 'preLoadBuffers'"))
        {
            return false;
        }

        boolean playing = this.playing();

        if (playing)
        {
            AL10.alSourceStop(this.ALSource.get(0));
            this.checkALError();
        }

        int processed = AL10.alGetSourcei(this.ALSource.get(0), AL10.AL_BUFFERS_PROCESSED);

        if (processed > 0)
        {
            IntBuffer streamBuffers = BufferUtils.createIntBuffer(processed);
            AL10.alGenBuffers(streamBuffers);

            if (this.errorCheck(this.checkALError(), "Error clearing stream buffers in method 'preLoadBuffers'"))
            {
                return false;
            }

            AL10.alSourceUnqueueBuffers(this.ALSource.get(0), streamBuffers);

            if (this.errorCheck(this.checkALError(), "Error unqueuing stream buffers in method 'preLoadBuffers'"))
            {
                return false;
            }
        }

        if (playing)
        {
            AL10.alSourcePlay(this.ALSource.get(0));
            this.checkALError();
        }

        IntBuffer streamBuffers = BufferUtils.createIntBuffer(bufferList.size());
        AL10.alGenBuffers(streamBuffers);

        if (this.errorCheck(this.checkALError(), "Error generating stream buffers in method 'preLoadBuffers'"))
        {
            return false;
        }

        for (int i = 0; i < bufferList.size(); ++i)
        {
            ByteBuffer byteBuffer = LibraryOpenAL.toByteBuffer(bufferList.get(i));

            try
            {
                AL10.alBufferData(streamBuffers.get(i), this.ALformat, byteBuffer, this.sampleRate);
            }
            catch (Exception e)
            {
                this.errorMessage("Error creating buffers in method 'preLoadBuffers'");
                this.printStackTrace(e);
                return false;
            }

            if (this.errorCheck(this.checkALError(), "Error creating buffers in method 'preLoadBuffers'"))
            {
                return false;
            }
        }

        try
        {
            AL10.alSourceQueueBuffers(this.ALSource.get(0), streamBuffers);
        }
        catch (Exception e)
        {
            this.errorMessage("Error queuing buffers in method 'preLoadBuffers'");
            this.printStackTrace(e);
            return false;
        }

        if (this.errorCheck(this.checkALError(), "Error queuing buffers in method 'preLoadBuffers'"))
        {
            return false;
        }

        AL10.alSourcePlay(this.ALSource.get(0));
        return !this.errorCheck(this.checkALError(), "Error playing source in method 'preLoadBuffers'");
    }

    @Override
    public boolean queueBuffer(byte[] buffer)
    {
        if (this.errorCheck(this.channelType != 1, "Buffers may only be queued for streaming sources."))
        {
            return false;
        }

        ByteBuffer byteBuffer = LibraryOpenAL.toByteBuffer(buffer);
        IntBuffer intBuffer = BufferUtils.createIntBuffer(1);
        AL10.alSourceUnqueueBuffers(this.ALSource.get(0), intBuffer);

        if (this.checkALError())
        {
            return false;
        }

        if (AL10.alIsBuffer(intBuffer.get(0)))
        {
            this.millisPreviouslyPlayed += this.millisInBuffer(intBuffer.get(0));
        }

        this.checkALError();
        AL10.alBufferData(intBuffer.get(0), this.ALformat, byteBuffer, this.sampleRate);

        if (this.checkALError())
        {
            return false;
        }

        AL10.alSourceQueueBuffers(this.ALSource.get(0), intBuffer);
        return !this.checkALError();
    }

    @Override
    public int feedRawAudioData(byte[] buffer)
    {
        if (this.errorCheck(this.channelType != 1, "Raw audio data can only be fed to streaming sources."))
        {
            return -1;
        }

        ByteBuffer byteBuffer = LibraryOpenAL.toByteBuffer(buffer);
        int processed = AL10.alGetSourcei(this.ALSource.get(0), AL10.AL_BUFFERS_PROCESSED);
        IntBuffer intBuffer;

        if (processed > 0)
        {
            intBuffer = BufferUtils.createIntBuffer(processed);
            AL10.alGenBuffers(intBuffer);

            if (this.errorCheck(this.checkALError(), "Error clearing stream buffers in method 'feedRawAudioData'"))
            {
                return -1;
            }

            AL10.alSourceUnqueueBuffers(this.ALSource.get(0), intBuffer);

            if (this.errorCheck(this.checkALError(), "Error unqueuing stream buffers in method 'feedRawAudioData'"))
            {
                return -1;
            }

            if (AL10.alIsBuffer(intBuffer.get(0)))
            {
                this.millisPreviouslyPlayed += this.millisInBuffer(intBuffer.get(0));
            }

            this.checkALError();
        }
        else
        {
            intBuffer = BufferUtils.createIntBuffer(1);
            AL10.alGenBuffers(intBuffer);

            if (this.errorCheck(this.checkALError(), "Error generating stream buffers in method 'preLoadBuffers'"))
            {
                return -1;
            }
        }

        AL10.alBufferData(intBuffer.get(0), this.ALformat, byteBuffer, this.sampleRate);

        if (this.checkALError())
        {
            return -1;
        }

        AL10.alSourceQueueBuffers(this.ALSource.get(0), intBuffer);

        if (this.checkALError())
        {
            return -1;
        }

        if (this.attachedSource != null && this.attachedSource.channel == this && this.attachedSource.active() && !this.playing())
        {
            AL10.alSourcePlay(this.ALSource.get(0));
            this.checkALError();
        }

        return processed;
    }

    public float millisInBuffer(int alBufferi)
    {
        return (float)AL10.alGetBufferi(alBufferi, AL10.AL_SIZE) / (float)AL10.alGetBufferi(alBufferi, AL10.AL_CHANNELS)
                / ((float)AL10.alGetBufferi(alBufferi, AL10.AL_BITS) / 8.0F) / (float)this.sampleRate * 1000.0F;
    }

    @Override
    public float millisecondsPlayed()
    {
        float offset = (float)AL10.alGetSourcei(this.ALSource.get(0), AL11.AL_BYTE_OFFSET);
        float bytesPerFrame = 1.0F;

        switch (this.ALformat)
        {
            case AL10.AL_FORMAT_MONO8:
                bytesPerFrame = 1.0F;
                break;
            case AL10.AL_FORMAT_MONO16:
            case AL10.AL_FORMAT_STEREO8:
                bytesPerFrame = 2.0F;
                break;
            case AL10.AL_FORMAT_STEREO16:
                bytesPerFrame = 4.0F;
                break;
            default:
                break;
        }

        offset = offset / bytesPerFrame / (float)this.sampleRate * 1000.0F;

        if (this.channelType == 1)
        {
            offset += this.millisPreviouslyPlayed;
        }

        return offset;
    }

    @Override
    public int buffersProcessed()
    {
        if (this.channelType != 1)
        {
            return 0;
        }

        int processed = AL10.alGetSourcei(this.ALSource.get(0), AL10.AL_BUFFERS_PROCESSED);
        return this.checkALError() ? 0 : processed;
    }

    @Override
    public void flush()
    {
        if (this.channelType == 1)
        {
            int queued = AL10.alGetSourcei(this.ALSource.get(0), AL10.AL_BUFFERS_QUEUED);

            if (!this.checkALError())
            {
                IntBuffer intBuffer = BufferUtils.createIntBuffer(1);

                for (; queued > 0; --queued)
                {
                    try
                    {
                        AL10.alSourceUnqueueBuffers(this.ALSource.get(0), intBuffer);
                    }
                    catch (Exception e)
                    {
                        return;
                    }

                    if (this.checkALError())
                    {
                        return;
                    }
                }

                this.millisPreviouslyPlayed = 0.0F;
            }
        }
    }

    @Override
    public void close()
    {
        try
        {
            AL10.alSourceStop(this.ALSource.get(0));
            AL10.alGetError();
        }
        catch (Exception ignored)
        {
        }

        if (this.channelType == 1)
        {
            this.flush();
        }
    }

    @Override
    public void play()
    {
        AL10.alSourcePlay(this.ALSource.get(0));
        this.checkALError();
    }

    @Override
    public void pause()
    {
        AL10.alSourcePause(this.ALSource.get(0));
        this.checkALError();
    }

    @Override
    public void stop()
    {
        AL10.alSourceStop(this.ALSource.get(0));

        if (!this.checkALError())
        {
            this.millisPreviouslyPlayed = 0.0F;
        }
    }

    @Override
    public void rewind()
    {
        if (this.channelType != 1)
        {
            AL10.alSourceRewind(this.ALSource.get(0));

            if (!this.checkALError())
            {
                this.millisPreviouslyPlayed = 0.0F;
            }
        }
    }

    @Override
    public boolean playing()
    {
        int state = AL10.alGetSourcei(this.ALSource.get(0), AL10.AL_SOURCE_STATE);
        return !this.checkALError() && state == AL10.AL_PLAYING;
    }

    private boolean checkALError()
    {
        String error = LibraryOpenAL.alErrorMessage(AL10.alGetError());

        if (error == null)
        {
            return false;
        }

        this.errorMessage(error);
        return true;
    }
}
