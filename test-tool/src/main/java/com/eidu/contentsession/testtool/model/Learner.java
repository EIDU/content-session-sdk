package com.eidu.contentsession.testtool.model;

import androidx.annotation.NonNull;

/** A learner that exists only in the test tool. The launch never tells the app who it is. */
public final class Learner {
    @NonNull public final String id;
    @NonNull public String name;

    public Learner(@NonNull String id, @NonNull String name) {
        this.id = id;
        this.name = name;
    }
}
