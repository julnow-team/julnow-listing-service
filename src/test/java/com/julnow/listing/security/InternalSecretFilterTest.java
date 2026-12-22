package com.julnow.listing.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class InternalSecretFilterTest {

    @Test
    void shortSecretIsRejected() {
        assertThrows(IllegalStateException.class, () -> new InternalSecretFilter(""));
        assertThrows(IllegalStateException.class, () -> new InternalSecretFilter("a".repeat(31)));
        assertDoesNotThrow(() -> new InternalSecretFilter("a".repeat(32)));
    }
}
