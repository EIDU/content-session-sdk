package com.eidu.contentsession.demo;

import static org.junit.Assert.assertEquals;

import android.content.res.AssetFileDescriptor;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Every sound opens from the APK the way {@link Sounds} loads it, and is mono Ogg Vorbis. The app
 * skips a sound it can't load without telling anyone, so this is where a missing or compressed file
 * shows up.
 */
@RunWith(AndroidJUnit4.class)
public class SoundsTest {

    @Test
    public void everySoundIsMonoOggVorbis() throws Exception {
        for (Sounds.Sound sound : Sounds.Sound.values()) {
            MediaExtractor extractor = new MediaExtractor();
            try (AssetFileDescriptor file =
                    InstrumentationRegistry.getInstrumentation()
                            .getTargetContext()
                            .getAssets()
                            .openFd("lessons/sounds/" + sound.name() + ".ogg")) {
                extractor.setDataSource(
                        file.getFileDescriptor(), file.getStartOffset(), file.getLength());
                assertEquals(sound.name(), 1, extractor.getTrackCount());
                MediaFormat format = extractor.getTrackFormat(0);
                assertEquals(
                        sound.name(),
                        MediaFormat.MIMETYPE_AUDIO_VORBIS,
                        format.getString(MediaFormat.KEY_MIME));
                assertEquals(sound.name(), 1, format.getInteger(MediaFormat.KEY_CHANNEL_COUNT));
            } finally {
                extractor.release();
            }
        }
    }
}
