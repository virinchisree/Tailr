package com.tailr.backend.resume.parse;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

public class TextCleanupTest {
    @Test
    void fixesBulletOperatorWithZeroWidthSpace() {
        assertThat(TextCleanup.fixBullets("Experience\n\u2219\u200B Built APIs"))
                .isEqualTo("Experience\n• Built APIs");
    }

    @Test
    void neverReturnsEmptyText() {
        assertThat(TextCleanup.apply("Some resume text")).isEqualTo("Some resume text");
    }
}
