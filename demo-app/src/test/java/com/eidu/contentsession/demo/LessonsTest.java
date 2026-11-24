package com.eidu.contentsession.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.json.JSONException;
import org.junit.jupiter.api.Test;

class LessonsTest {

    /** The real file the app bundles. Unit tests run in the module's folder. */
    static Lessons bundledLessons() throws IOException, JSONException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream in = new FileInputStream("src/main/assets/lessons/lessons.json")) {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) != -1) bytes.write(buffer, 0, read);
        }
        return Lessons.parse(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
    }

    @Test
    void theBundledLessonsMatchTheDesign() throws Exception {
        Lessons lessons = bundledLessons();
        assertEquals(20_000, lessons.roundDurationInMs);
        assertEquals(5, lessons.correctToPass);
        assertEquals(6, lessons.lessons.size());
        int[] max = {3, 5, 7, 10, 7, 10};
        Lessons.Kind[] kinds = {
            Lessons.Kind.count,
            Lessons.Kind.count,
            Lessons.Kind.count,
            Lessons.Kind.count,
            Lessons.Kind.more,
            Lessons.Kind.add
        };
        for (int i = 0; i < 6; i++) {
            Lessons.Lesson lesson = lessons.lesson(i + 1);
            assertEquals("lesson-" + (i + 1), lesson.id);
            assertEquals(i + 1, lesson.number);
            assertEquals(max[i], lesson.max);
            assertEquals(kinds[i], lesson.kind);
        }
    }

    @Test
    void everyPictureALessonUsesIsBundled() throws Exception {
        for (Lessons.Lesson lesson : bundledLessons().lessons)
            for (String picture : lesson.pictures)
                assertTrue(
                        new File("src/main/assets/lessons/pictures/" + picture + ".webp").isFile(),
                        picture);
    }

    @Test
    void aBrokenFileIsRejected() {
        assertThrows(JSONException.class, () -> Lessons.parse("{}"));
        assertThrows(
                JSONException.class,
                () ->
                        Lessons.parse(
                                "{\"roundDurationInMs\":1,\"correctToPass\":1,\"lessons\":[]}"));
    }
}
