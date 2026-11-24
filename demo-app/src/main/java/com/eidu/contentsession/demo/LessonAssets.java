package com.eidu.contentsession.demo;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import androidx.annotation.NonNull;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONException;

/**
 * Loads the lesson content bundled in {@code assets/lessons/}: {@code lessons.json} and the
 * pictures. A file that can't be loaded is an {@link IOException}, which the session ends with
 * outcome {@code Error}.
 */
final class LessonAssets {

    private static final String FOLDER = "lessons/";

    /** A picture that doesn't exist, used by "Simulate a problem". */
    static final String MISSING_PICTURE = "missing-on-purpose";

    @NonNull private final AssetManager assets;

    LessonAssets(@NonNull AssetManager assets) {
        this.assets = assets;
    }

    /**
     * Reads {@code lessons.json}.
     *
     * @return The lessons.
     * @throws IOException If the file is missing or broken.
     */
    @NonNull
    Lessons loadLessons() throws IOException {
        try (InputStream in = assets.open(FOLDER + "lessons.json")) {
            return Lessons.parse(readText(in));
        } catch (JSONException e) {
            throw new IOException("lessons.json is broken", e);
        }
    }

    /**
     * Loads a lesson's pictures.
     *
     * @param lesson The lesson.
     * @param breakOnPurpose True to also load a picture that doesn't exist, for "Simulate a
     *     problem".
     * @return The pictures by name.
     * @throws IOException If a picture is missing or can't be decoded.
     */
    @NonNull
    Map<String, Bitmap> loadPictures(@NonNull Lessons.Lesson lesson, boolean breakOnPurpose)
            throws IOException {
        Map<String, Bitmap> pictures = new HashMap<>();
        for (String name : lesson.pictures) pictures.put(name, loadPicture(name));
        if (breakOnPurpose) loadPicture(MISSING_PICTURE);
        return pictures;
    }

    @NonNull
    private Bitmap loadPicture(@NonNull String name) throws IOException {
        String path = FOLDER + "pictures/" + name + ".webp";
        try (InputStream in = assets.open(path)) {
            Bitmap bitmap = BitmapFactory.decodeStream(in);
            if (bitmap == null) throw new IOException("Can't decode " + path);
            return bitmap;
        } catch (FileNotFoundException e) {
            throw new FileNotFoundException("Lesson picture missing: " + path);
        }
    }

    private static String readText(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
