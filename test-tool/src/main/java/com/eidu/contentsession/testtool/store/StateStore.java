package com.eidu.contentsession.testtool.store;

import android.content.Context;
import android.util.AtomicFile;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eidu.contentsession.testtool.model.TestToolState;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import org.json.JSONException;

/**
 * Keeps the test tool's state in memory and in one JSON file in the app's private storage. All
 * screens share one instance; call {@link #save} after every change.
 */
public final class StateStore {

    private static final String TAG = "StateStore";
    private static final Charset UTF_8 = Charset.forName("UTF-8");

    @Nullable private static StateStore instance;

    @NonNull private final AtomicFile file;
    @Nullable private TestToolState state;

    StateStore(@NonNull File file) {
        this.file = new AtomicFile(file);
    }

    /** The store of this app. */
    @NonNull
    public static synchronized StateStore get(@NonNull Context context) {
        if (instance == null)
            instance =
                    new StateStore(
                            new File(context.getApplicationContext().getFilesDir(), "state.json"));
        return instance;
    }

    /** The state, read from the file on first use. A missing or unreadable file starts afresh. */
    @NonNull
    public synchronized TestToolState state() {
        if (state == null) state = load();
        return state;
    }

    /** Writes the state to the file. */
    public synchronized void save() {
        if (state == null) return;
        FileOutputStream out = null;
        try {
            out = file.startWrite();
            out.write(StateJson.write(state).getBytes(UTF_8));
            file.finishWrite(out);
        } catch (IOException e) {
            if (out != null) file.failWrite(out);
            Log.e(TAG, "Couldn't save the test tool's state", e);
        }
    }

    @NonNull
    private TestToolState load() {
        if (!file.getBaseFile().exists()) return TestToolState.initial();
        try {
            return StateJson.read(new String(file.readFully(), UTF_8));
        } catch (IOException | JSONException | RuntimeException e) {
            Log.e(TAG, "Couldn't read the test tool's state; starting afresh", e);
            return TestToolState.initial();
        }
    }
}
