package com.eidu.contentsession.testtool.model;

import androidx.annotation.NonNull;

/** A progress record as a simulated device or the simulated server holds it. */
public final class StoredRecord {
    /** The launch that returned the record, or {@code manual-…} for one added by hand. */
    @NonNull public final String contentSessionId;

    @NonNull public String record;

    /** The phone's clock when the result arrived, in ms since the epoch. Orders the records. */
    public long endedAt;

    /** Whether the record has reached the simulated server. */
    public boolean synced;

    public StoredRecord(
            @NonNull String contentSessionId,
            @NonNull String record,
            long endedAt,
            boolean synced) {
        this.contentSessionId = contentSessionId;
        this.record = record;
        this.endedAt = endedAt;
        this.synced = synced;
    }

    @NonNull
    public StoredRecord copy(boolean synced) {
        return new StoredRecord(contentSessionId, record, endedAt, synced);
    }
}
