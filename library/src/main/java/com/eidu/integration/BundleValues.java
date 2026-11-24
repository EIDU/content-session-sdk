package com.eidu.integration;

import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RestrictTo;

/**
 * Reads raw values from a bundle, so callers can tell a missing extra from one of another type.
 *
 * <p>Public only so {@code com.eidu.integration.host} can use it; not part of the library's API.
 */
@RestrictTo(RestrictTo.Scope.LIBRARY)
public final class BundleValues {

    private BundleValues() {}

    @Nullable
    @SuppressWarnings("deprecation") // Bundle.get is the only way to read a value of unknown type.
    public static Object get(@Nullable Bundle bundle, @NonNull String key) {
        return bundle == null ? null : bundle.get(key);
    }
}
