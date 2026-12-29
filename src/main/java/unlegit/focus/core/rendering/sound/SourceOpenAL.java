package unlegit.focus.core.rendering.sound;

import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL10;
import paulscode.sound.Channel;
import paulscode.sound.FilenameURL;
import paulscode.sound.SoundBuffer;
import paulscode.sound.SoundSystemConfig;
import paulscode.sound.Source;

import javax.sound.sampled.AudioFormat;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.LinkedList;

/** One sound being played through OpenAL. LWJGL 3 port of paulscode's SourceLWJGLOpenAL. */
public class SourceOpenAL extends Source
{
    private ChannelOpenAL channelOpenAL;
    private IntBuffer myBuffer;
    private FloatBuffer listenerPosition;
    private FloatBuffer sourcePosition;
    private FloatBuffer sourceVelocity;

    public SourceOpenAL(FloatBuffer listenerPosition, IntBuffer myBuffer, boolean priority, boolean toStream, boolean toLoop,
                        String sourcename, FilenameURL filenameURL, SoundBuffer soundBuffer, float x, float y, float z,
                        int attModel, float distOrRoll, boolean temporary)
    {
        super(priority, toStream, toLoop, sourcename, filenameURL, soundBuffer, x, y, z, attModel, distOrRoll, temporary);
        this.channelOpenAL = (ChannelOpenAL)this.channel;

        if (this.codec != null)
        {
            this.codec.reverseByteOrder(true);
        }

        this.listenerPosition = listenerPosition;
        this.myBuffer = myBuffer;
        this.libraryType = LibraryOpenAL.class;
        this.pitch = 1.0F;
        this.resetALInformation();
    }

    public SourceOpenAL(FloatBuffer listenerPosition, IntBuffer myBuffer, Source old, SoundBuffer soundBuffer)
    {
        super(old, soundBuffer);
        this.channelOpenAL = (ChannelOpenAL)this.channel;

        if (this.codec != null)
        {
            this.codec.reverseByteOrder(true);
        }

        this.listenerPosition = listenerPosition;
        this.myBuffer = myBuffer;
        this.libraryType = LibraryOpenAL.class;
        this.pitch = 1.0F;
        this.resetALInformation();
    }

    public SourceOpenAL(FloatBuffer listenerPosition, AudioFormat audioFormat, boolean priority, String sourcename,
                        float x, float y, float z, int attModel, float distOrRoll)
    {
        super(audioFormat, priority, sourcename, x, y, z, attModel, distOrRoll);
        this.channelOpenAL = (ChannelOpenAL)this.channel;
        this.listenerPosition = listenerPosition;
        this.libraryType = LibraryOpenAL.class;
        this.pitch = 1.0F;
        this.resetALInformation();
    }

    @Override
    public void cleanup()
    {
        super.cleanup();
    }

    public void changeSource(FloatBuffer listenerPosition, IntBuffer myBuffer, boolean priority, boolean toStream, boolean toLoop,
                             String sourcename, FilenameURL filenameURL, SoundBuffer soundBuffer, float x, float y, float z,
                             int attModel, float distOrRoll, boolean temporary)
    {
        super.changeSource(priority, toStream, toLoop, sourcename, filenameURL, soundBuffer, x, y, z, attModel, distOrRoll, temporary);
        this.listenerPosition = listenerPosition;
        this.myBuffer = myBuffer;
        this.pitch = 1.0F;
        this.resetALInformation();
    }

    @Override
    public boolean incrementSoundSequence()
    {
        if (!this.toStream)
        {
            this.errorMessage("Method 'incrementSoundSequence' may only be used for streaming sources.");
            return false;
        }

        synchronized (this.soundSequenceLock)
        {
            if (this.soundSequenceQueue != null && this.soundSequenceQueue.size() > 0)
            {
                this.filenameURL = (FilenameURL)this.soundSequenceQueue.remove(0);

                if (this.codec != null)
                {
                    this.codec.cleanup();
                }

                this.codec = SoundSystemConfig.getCodec(this.filenameURL.getFilename());

                if (this.codec != null)
                {
                    this.codec.reverseByteOrder(true);

                    if (this.codec.getAudioFormat() == null)
                    {
                        this.codec.initialize(this.filenameURL.getURL());
                    }

                    AudioFormat audioFormat = this.codec.getAudioFormat();

                    if (audioFormat == null)
                    {
                        this.errorMessage("Audio Format null in method 'incrementSoundSequence'");
                        return false;
                    }

                    int soundFormat = LibraryOpenAL.alFormat(audioFormat);

                    if (soundFormat == 0)
                    {
                        this.errorMessage("Unsupported audio format in method 'incrementSoundSequence'");
                        return false;
                    }

                    this.channelOpenAL.setFormat(soundFormat, (int)audioFormat.getSampleRate());
                    this.preLoad = true;
                }

                return true;
            }

            return false;
        }
    }

    @Override
    public void listenerMoved()
    {
        this.positionChanged();
    }

    @Override
    public void setPosition(float x, float y, float z)
    {
        super.setPosition(x, y, z);

        if (this.sourcePosition == null)
        {
            this.resetALInformation();
        }
        else
        {
            this.positionChanged();
        }

        this.sourcePosition.put(0, x);
        this.sourcePosition.put(1, y);
        this.sourcePosition.put(2, z);

        if (this.attached())
        {
            AL10.alSourcefv(this.channelOpenAL.ALSource.get(0), AL10.AL_POSITION, this.sourcePosition);
            this.checkALError();
        }
    }

    @Override
    public void positionChanged()
    {
        this.calculateDistance();
        this.calculateGain();

        if (this.attached())
        {
            AL10.alSourcef(this.channelOpenAL.ALSource.get(0), AL10.AL_GAIN,
                    this.gain * this.sourceVolume * Math.abs(this.fadeOutGain) * this.fadeInGain);
            this.checkALError();
        }

        this.checkPitch();
    }

    private void checkPitch()
    {
        if (this.attached() && LibraryOpenAL.alPitchSupported())
        {
            AL10.alSourcef(this.channelOpenAL.ALSource.get(0), AL10.AL_PITCH, this.pitch);
            this.checkALError();
        }
    }

    @Override
    public void setLooping(boolean lp)
    {
        super.setLooping(lp);

        if (this.attached())
        {
            AL10.alSourcei(this.channelOpenAL.ALSource.get(0), AL10.AL_LOOPING, lp ? 1 : 0);
            this.checkALError();
        }
    }

    @Override
    public void setAttenuation(int model)
    {
        super.setAttenuation(model);

        if (this.attached())
        {
            AL10.alSourcef(this.channelOpenAL.ALSource.get(0), AL10.AL_ROLLOFF_FACTOR, model == 1 ? this.distOrRoll : 0.0F);
            this.checkALError();
        }
    }

    @Override
    public void setDistOrRoll(float dr)
    {
        super.setDistOrRoll(dr);

        if (this.attached())
        {
            AL10.alSourcef(this.channelOpenAL.ALSource.get(0), AL10.AL_ROLLOFF_FACTOR, this.attModel == 1 ? dr : 0.0F);
            this.checkALError();
        }
    }

    @Override
    public void setVelocity(float x, float y, float z)
    {
        super.setVelocity(x, y, z);
        this.sourceVelocity = BufferUtils.createFloatBuffer(3).put(new float[] {x, y, z});
        this.sourceVelocity.flip();

        if (this.attached())
        {
            AL10.alSourcefv(this.channelOpenAL.ALSource.get(0), AL10.AL_VELOCITY, this.sourceVelocity);
            this.checkALError();
        }
    }

    @Override
    public void setPitch(float value)
    {
        super.setPitch(value);
        this.checkPitch();
    }

    @Override
    public void play(Channel c)
    {
        if (!this.active())
        {
            if (this.toLoop)
            {
                this.toPlay = true;
            }

            return;
        }

        if (c == null)
        {
            this.errorMessage("Unable to play source, because channel was null");
            return;
        }

        boolean newChannel = this.channel != c;

        if (this.channel != null && this.channel.attachedSource != this)
        {
            newChannel = true;
        }

        boolean wasPaused = this.paused();
        super.play(c);
        this.channelOpenAL = (ChannelOpenAL)this.channel;

        if (newChannel)
        {
            this.setPosition(this.position.x, this.position.y, this.position.z);
            this.checkPitch();

            if (this.channelOpenAL != null && this.channelOpenAL.ALSource != null)
            {
                if (LibraryOpenAL.alPitchSupported())
                {
                    AL10.alSourcef(this.channelOpenAL.ALSource.get(0), AL10.AL_PITCH, this.pitch);
                    this.checkALError();
                }

                AL10.alSourcefv(this.channelOpenAL.ALSource.get(0), AL10.AL_POSITION, this.sourcePosition);
                this.checkALError();
                AL10.alSourcefv(this.channelOpenAL.ALSource.get(0), AL10.AL_VELOCITY, this.sourceVelocity);
                this.checkALError();
                AL10.alSourcef(this.channelOpenAL.ALSource.get(0), AL10.AL_ROLLOFF_FACTOR, this.attModel == 1 ? this.distOrRoll : 0.0F);
                this.checkALError();
                AL10.alSourcei(this.channelOpenAL.ALSource.get(0), AL10.AL_LOOPING, this.toLoop && !this.toStream ? 1 : 0);
                this.checkALError();
            }

            if (!this.toStream)
            {
                if (this.myBuffer == null)
                {
                    this.errorMessage("No sound buffer to play");
                    return;
                }

                this.channelOpenAL.attachBuffer(this.myBuffer);
            }
        }

        if (!this.playing())
        {
            if (this.toStream && !wasPaused)
            {
                if (this.codec == null)
                {
                    this.errorMessage("Decoder null in method 'play'");
                    return;
                }

                if (this.codec.getAudioFormat() == null)
                {
                    this.codec.initialize(this.filenameURL.getURL());
                }

                AudioFormat audioFormat = this.codec.getAudioFormat();

                if (audioFormat == null)
                {
                    this.errorMessage("Audio Format null in method 'play'");
                    return;
                }

                int soundFormat = LibraryOpenAL.alFormat(audioFormat);

                if (soundFormat == 0)
                {
                    this.errorMessage("Unsupported audio format in method 'play'");
                    return;
                }

                this.channelOpenAL.setFormat(soundFormat, (int)audioFormat.getSampleRate());
                this.preLoad = true;
            }

            this.channel.play();

            if (this.pitch != 1.0F)
            {
                this.checkPitch();
            }
        }
    }

    @Override
    public boolean preLoad()
    {
        if (this.codec == null)
        {
            return false;
        }

        this.codec.initialize(this.filenameURL.getURL());
        LinkedList<byte[]> preLoadBuffers = new LinkedList<byte[]>();

        for (int i = 0; i < SoundSystemConfig.getNumberStreamingBuffers(); ++i)
        {
            this.soundBuffer = this.codec.read();

            if (this.soundBuffer == null || this.soundBuffer.audioData == null)
            {
                break;
            }

            preLoadBuffers.add(this.soundBuffer.audioData);
        }

        this.positionChanged();
        this.channel.preLoadBuffers(preLoadBuffers);
        this.preLoad = false;
        return true;
    }

    // true when this source currently owns an OpenAL voice we can talk to
    private boolean attached()
    {
        return this.channel != null && this.channel.attachedSource == this && this.channelOpenAL != null && this.channelOpenAL.ALSource != null;
    }

    private void resetALInformation()
    {
        this.sourcePosition = BufferUtils.createFloatBuffer(3).put(new float[] {this.position.x, this.position.y, this.position.z});
        this.sourceVelocity = BufferUtils.createFloatBuffer(3).put(new float[] {this.velocity.x, this.velocity.y, this.velocity.z});
        this.sourcePosition.flip();
        this.sourceVelocity.flip();
        this.positionChanged();
    }

    private void calculateDistance()
    {
        if (this.listenerPosition != null)
        {
            double dX = (double)(this.position.x - this.listenerPosition.get(0));
            double dY = (double)(this.position.y - this.listenerPosition.get(1));
            double dZ = (double)(this.position.z - this.listenerPosition.get(2));
            this.distanceFromListener = (float)Math.sqrt(dX * dX + dY * dY + dZ * dZ);
        }
    }

    private void calculateGain()
    {
        if (this.attModel == 2)
        {
            if (this.distanceFromListener <= 0.0F)
            {
                this.gain = 1.0F;
            }
            else if (this.distanceFromListener >= this.distOrRoll)
            {
                this.gain = 0.0F;
            }
            else
            {
                this.gain = 1.0F - this.distanceFromListener / this.distOrRoll;
            }

            if (this.gain > 1.0F)
            {
                this.gain = 1.0F;
            }

            if (this.gain < 0.0F)
            {
                this.gain = 0.0F;
            }
        }
        else
        {
            this.gain = 1.0F;
        }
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
