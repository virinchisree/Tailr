package com.tailr.backend.ai;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Never trust a model's output as-is. */
public class AiOutputCleaner {

    static final int MAX_REWRITES = 6;
    private static final Set<String> STATUSES = Set.of("MET", "MISSING", "UNCLEAR");
    private static final Pattern LEADING_BULLET = Pattern.compile("^[\\s\\-•*▪●◦–]+");

    private AiOutputCleaner() {
    }

    static AiAnalysis clean(AiAnalysis a, String resumeText) {
        String title = a.jobTitle() == null ? "" : a.jobTitle().strip();

        var e = a.experience();
        var experience = e == null ? new AiAnalysis.Experience(0, 0, 0, 0)
                : new AiAnalysis.Experience(years(e.requiredMinYears()), years(e.requiredMaxYears()),
                        years(e.fullTimeYears()), years(e.freelanceYears()));

        var dealbreakers = a.dealbreakers() == null ? List.<AiAnalysis.Dealbreaker>of()
                : a.dealbreakers().stream()
                        .filter(d -> d.label() != null && !d.label().isBlank())
                        .map(d -> {
                            String status = d.status() == null ? "" : d.status().strip().toLowerCase(Locale.ROOT);
                            return new AiAnalysis.Dealbreaker(d.label().strip(),
                                    STATUSES.contains(status) ? status : "UNCLEAR",
                                    d.detail() == null ? "" : d.detail().strip());
                        }).toList();

        var rewrites = a.rewrites() == null ? List.<AiAnalysis.Rewrite>of()
                : a.rewrites().stream()
                        .filter(r -> r.original() != null && r.suggestion() != null)
                        .flatMap(r -> locate(LEADING_BULLET.matcher(r.original()).replaceFirst(""), resumeText)
                                // use the resume's own text (line breaks included), so the frontend can replace
                                // it exactly
                                .map(exact -> new AiAnalysis.Rewrite(exact, r.suggestion().strip(),
                                        r.reason() == null ? "" : r.reason().strip()))
                                .stream())
                        .filter(r -> !r.suggestion().isEmpty() && !squash(r.suggestion()).equals(squash(r.original())))
                        .limit(MAX_REWRITES)
                        .toList();

        return new AiAnalysis(title, experience, dealbreakers, rewrites);
    }

    /**
     * Finds the bullet in the resume even if the PDF split it across lines; returns
     * the exact resume text.
     */
    private static Optional<String> locate(String original, String resumeText) {
        String[] words = original.strip().split("\\s+");
        if (words.length == 0 || words[0].isEmpty())
            return Optional.empty();
        String pattern = Arrays.stream(words).map(Pattern::quote).collect(Collectors.joining("\\s+"));
        Matcher m = Pattern.compile(pattern).matcher(resumeText);
        return m.find() ? Optional.of(m.group()) : Optional.empty();
    }

    private static double years(double y) {
        return Double.isFinite(y) ? Math.round(Math.max(0, Math.min(y, 50)) * 10) / 10.0 : 0;
    }

    private static String squash(String s) {
        return s.replaceAll("\\s+", " ").strip().toLowerCase(Locale.ROOT);
    }
}