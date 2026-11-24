package com.eidu.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class ContentSessionOutcomeTest {

    @Test
    void findsEveryOutcomeByName() {
        for (ContentSessionOutcome outcome : ContentSessionOutcome.values())
            assertEquals(outcome, ContentSessionOutcome.fromName(outcome.name()));
    }

    @Test
    void returnsNullForUnknownNames() {
        assertNull(ContentSessionOutcome.fromName(null));
        assertNull(ContentSessionOutcome.fromName(""));
        assertNull(ContentSessionOutcome.fromName("timeup"));
        assertNull(ContentSessionOutcome.fromName("Success"));
    }

    @Test
    void namesMatchTheSpec() {
        // These names travel in the result intent; renaming one breaks the contract.
        assertEquals("TimeUp", ContentSessionOutcome.TimeUp.name());
        assertEquals("TimeoutInactivity", ContentSessionOutcome.TimeoutInactivity.name());
        assertEquals("Abort", ContentSessionOutcome.Abort.name());
        assertEquals("ContentComplete", ContentSessionOutcome.ContentComplete.name());
        assertEquals("Error", ContentSessionOutcome.Error.name());
        assertEquals(5, ContentSessionOutcome.values().length);
    }
}
