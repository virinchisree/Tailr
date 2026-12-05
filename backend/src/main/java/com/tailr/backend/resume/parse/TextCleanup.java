package com.tailr.backend.resume.parse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Optional tidy-up after extraction. If anything goes wrong, the original text
 * is returned unchanged.
 */
public final class TextCleanup {

    private static final Logger log = LoggerFactory.getLogger(TextCleanup.class);

    private TextCleanup() {
    }

    public static String apply(String text) {
        try {
            String cleaned = fixBullets(text);
            // Never return less than we started with; a fix that empties the resume is a
            // big
            return cleaned.isBlank() ? text : cleaned;
        } catch (RuntimeException e) {
            log.warn("Text cleanup failed, us the original text", e);
            return text;
        }
    }

    // step 1 only: "∙​" and similar bullet symbols at the start of a line become "•
    // "
    static String fixBullets(String text) {
        return text
                .replace("\u200B", "") // zero-width space
                .replaceAll("(?m)^[ \\t]*[\u2219\uF0B7\uF0A7●▪◦][ \\t]*", "• ");
    }
}
