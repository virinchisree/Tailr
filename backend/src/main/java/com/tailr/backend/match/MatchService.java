package com.tailr.backend.match;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.IntStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.tailr.backend.ai.AiAnalysis;
import com.tailr.backend.ai.AiUnavailableException;
import com.tailr.backend.ai.ResumeAiClient;
import com.tailr.backend.ai.RewriteGuard;
import com.tailr.backend.match.dto.MatchAiResponse;
import com.tailr.backend.match.dto.MatchRequest;
import com.tailr.backend.match.dto.MatchResponse;
import com.tailr.backend.match.dto.MatchResponse.CheckStatus;
import com.tailr.backend.match.dto.MatchResponse.Dealbreaker;
import com.tailr.backend.match.dto.MatchResponse.ExperienceFit;
import com.tailr.backend.match.dto.MatchResponse.Verdict;
import com.tailr.backend.scoring.AtsChecker;
import com.tailr.backend.scoring.MatchScorer;
import com.tailr.backend.scoring.ScoreResult;
import com.tailr.backend.scoring.TopFixBuilder;

@Service
public class MatchService {

        private static final Logger log = LoggerFactory.getLogger(MatchService.class);

        private static final ExperienceFit PENDING_FIT = new ExperienceFit(null, null, 0, 0,
                        "Checking your experience…");
        private static final ExperienceFit UNKNOWN_FIT = new ExperienceFit(null, null, 0, 0,
                        "We couldn't estimate your experience this time. Try the check again in a minute.");

        private final MatchScorer scorer;
        private final TopFixBuilder topFixes;
        private final AtsChecker ats;
        private final ResumeAiClient ai;
        private final RewriteGuard guard;

        public MatchService(MatchScorer scorer, TopFixBuilder topFixes, AtsChecker ats,
                        ResumeAiClient ai, RewriteGuard guard) {
                this.scorer = scorer;
                this.topFixes = topFixes;
                this.ats = ats;
                this.ai = ai;
                this.guard = guard;
        }

        /**
         * Fast part (/match and /match/upload): score, skills, fixes, ATS checks. No
         * AI.
         */
        public MatchResponse analyze(MatchRequest request) {
                String resume = request.resumeText();
                String jd = request.jobDescription();

                long start = System.nanoTime();
                ScoreResult s = scorer.score(resume, jd);
                log.info("Scoring took {} ms", (System.nanoTime() - start) / 1_000_000);

                return new MatchResponse(
                                UUID.randomUUID().toString(),
                                firstLine(jd), // the AI part may replace this with a cleaner title
                                resume,
                                s.score(),
                                verdict(s.score()),
                                new MatchResponse.Breakdown(s.requiredSkillsScore(), s.keywordsScore(),
                                                s.impactScore()),
                                s.requiredSkills(),
                                s.matchedSkills(),
                                s.missingSkills(),
                                topFixes.build(s).stream()
                                                .map(f -> new MatchResponse.TopFix(f.title(), f.detail(),
                                                                f.estimatedGain()))
                                                .toList(),
                                List.of(), // dealbreakers: filled in by the AI part
                                PENDING_FIT,
                                s.skillEvidence().stream()
                                                .map(e -> new MatchResponse.SkillEvidence(e.skill(),
                                                                e.usedInExperience()))
                                                .toList(),
                                ats.check(resume).stream()
                                                .map(c -> new MatchResponse.AtsCheck(c.label(), c.passed(), c.detail()))
                                                .toList(),
                                List.of(), // rewrites: filled in by the AI part
                                false);
        }

        /**
         * Slow part (/match/ai): one AI call, checked by the honesty rules. Never
         * throws for AI problems.
         */
        public MatchAiResponse analyzeAi(MatchRequest request) {
                String resume = request.resumeText();
                String jd = request.jobDescription();
                List<String> requiredSkills = scorer.score(resume, jd).requiredSkills(); // ~20 ms, so nothing is stored

                long start = System.nanoTime();
                try {
                        AiAnalysis a = ai.analyze(resume, jd, requiredSkills);
                        log.info("AI part took {} ms", (System.nanoTime() - start) / 1_000_000);
                        return new MatchAiResponse(
                                        a.jobTitle().isBlank() ? firstLine(jd) : a.jobTitle(),
                                        dealbreakers(a),
                                        experienceFit(a.experience()),
                                        rewrites(a),
                                        true);
                } catch (AiUnavailableException e) {
                        log.warn("AI unavailable after {} ms: {}", (System.nanoTime() - start) / 1_000_000,
                                        e.getMessage());
                        return new MatchAiResponse(firstLine(jd), List.of(), UNKNOWN_FIT, List.of(), false);
                }
        }

        static Verdict verdict(int score) {
                return score >= 75 ? Verdict.STRONG : score >= 50 ? Verdict.PARTIAL : Verdict.STRETCH;
        }

        // years come from the AI's numbers, but the MET/MISSING decision is made here
        private static List<Dealbreaker> dealbreakers(AiAnalysis a) {
                List<Dealbreaker> list = new ArrayList<>();
                var e = a.experience();
                double min = e.requiredMinYears();

                if (min > 0) {
                        double full = e.fullTimeYears();
                        CheckStatus status = full >= min ? CheckStatus.MET
                                        : full + e.freelanceYears() >= min ? CheckStatus.UNCLEAR // only with freelance
                                                                                                 // counted
                                                        : CheckStatus.MISSING;
                        list.add(new Dealbreaker(range(min, e.requiredMaxYears()) + " of experience", status,
                                        "Your resume shows " + fmt(full) + " years of full-time experience."));
                }

                a.dealbreakers().stream()
                                .filter(d -> !d.label().toLowerCase(Locale.ROOT).contains("year")) // years is handled
                                                                                                   // above
                                .map(d -> new Dealbreaker(d.label(), CheckStatus.valueOf(d.status()), d.detail()))
                                .forEach(list::add);
                return list;
        }

        private static ExperienceFit experienceFit(AiAnalysis.Experience e) {
                double min = e.requiredMinYears();
                double max = e.requiredMaxYears();
                double full = e.fullTimeYears();
                double free = e.freelanceYears();

                String message;
                if (min == 0) {
                        message = "The job doesn't say how many years of experience it needs.";
                } else if (full >= min) {
                        message = max > 0 && full > max + 2
                                        ? "You have " + fmt(full) + " years, more than the " + range(min, max)
                                                        + " the job asks for. Say briefly why this role still fits you."
                                        : "You have " + fmt(full) + " years of full-time experience. The job asks for "
                                                        + range(min, max) + ".";
                } else if (full + free >= min) {
                        message = "You have " + fmt(full) + " years full-time and " + fmt(full + free)
                                        + " counting freelance work. The job asks for " + range(min, max)
                                        + ", so make your freelance work easy to see.";
                } else {
                        message = "The job asks for " + range(min, max) + ". Your resume shows " + fmt(full)
                                        + " years of full-time experience.";
                }

                Integer reqMin = min > 0 ? (int) Math.round(min) : null;
                Integer reqMax = max > 0 ? (int) Math.round(max) : null;
                return new ExperienceFit(reqMin, reqMax, full, free, message); // the candidate's years stay exact
        }

        private List<MatchResponse.Rewrite> rewrites(AiAnalysis a) {
                List<AiAnalysis.Rewrite> honest = guard.keepHonest(a.rewrites());
                return IntStream.range(0, honest.size())
                                .mapToObj(i -> new MatchResponse.Rewrite("r" + (i + 1), honest.get(i).original(),
                                                honest.get(i).suggestion(), honest.get(i).reason()))
                                .toList();
        }

        private static String range(double min, double max) {
                return max > 0 ? fmt(min) + "–" + fmt(max) + " years" : fmt(min) + "+ years";
        }

        private static String fmt(double years) {
                return years == Math.rint(years) ? String.valueOf((long) years) : String.valueOf(years);
        }

        private static String firstLine(String jd) {
                return jd.lines().map(String::strip).filter(l -> !l.isEmpty()).findFirst()
                                .map(l -> l.length() > 80 ? l.substring(0, 80) : l)
                                .orElse("This job");
        }
}