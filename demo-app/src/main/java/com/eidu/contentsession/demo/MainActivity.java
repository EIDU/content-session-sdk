package com.eidu.contentsession.demo;

import android.app.Activity;
import android.os.Bundle;

/**
 * What a teacher sees when they open the app from the home screen. Count with Twiga only plays
 * inside a content session, which the Trellis school app or the provider test tool starts.
 */
public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        Ui.padForSystemBars(findViewById(R.id.launcher_content));
    }
}
