package com.eidu.contentsession.demo;

import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.media.AudioAttributes;
import android.media.SoundPool;
import androidx.annotation.NonNull;
import java.io.IOException;

/**
 * The short sounds in {@code assets/lessons/sounds/}. Sounds are a nice extra: one that can't be
 * loaded is simply not played, and never ends the session.
 */
final class Sounds {

    enum Sound {
        tap,
        right,
        wrong,
        cheer
    }

    @NonNull private final SoundPool pool;
    private final int[] ids = new int[Sound.values().length];

    Sounds(@NonNull AssetManager assets) {
        pool =
                new SoundPool.Builder()
                        .setMaxStreams(3)
                        .setAudioAttributes(
                                new AudioAttributes.Builder()
                                        .setUsage(AudioAttributes.USAGE_GAME)
                                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                        .build())
                        .build();
        for (Sound sound : Sound.values()) {
            try (AssetFileDescriptor file =
                    assets.openFd("lessons/sounds/" + sound.name() + ".ogg")) {
                ids[sound.ordinal()] = pool.load(file, 1);
            } catch (IOException e) {
                ids[sound.ordinal()] = 0;
            }
        }
    }

    void play(@NonNull Sound sound) {
        int id = ids[sound.ordinal()];
        if (id != 0) pool.play(id, 1f, 1f, 1, 0, 1f);
    }

    void release() {
        pool.release();
    }
}
