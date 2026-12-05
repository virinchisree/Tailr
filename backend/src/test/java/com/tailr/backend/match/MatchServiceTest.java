package com.tailr.backend.match;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.tailr.backend.ai.AiAnalysis;
import com.tailr.backend.ai.AiUnavailableException;
import com.tailr.backend.ai.ResumeAiClient;
import com.tailr.backend.ai.RewriteGuard;
import com.tailr.backend.match.dto.MatchRequest;
import com.tailr.backend.match.dto.MatchResponse;
import com.tailr.backend.match.dto.MatchResponse.CheckStatus;
import com.tailr.backend.scoring.AtsChecker;
import com.tailr.backend.scoring.MatchScorer;
import com.tailr.backend.scoring.SkillCatalog;
import com.tailr.backend.scoring.TopFixBuilder;

class MatchServiceTest {

    private final SkillCatalog catalog = new SkillCatalog();
    private final MatchScorer scorer = new MatchScorer(catalog);
    private String resume;
    private String jd;

    @BeforeEach
    void loadSamples() throws Exception {
        resume = Files.readString(Path.of("src/main/resources/sample/resume.txt"));
        jd = Files.readString(Path.of("src/main/resources/sample/jd.txt"));

    }

    private MatchService service(ResumeAiClient ai) {
        return new MatchService(scorer, new TopFixBuilder(), new AtsChecker(), ai, new RewriteGuard(catalog));
    }

    @Test
    void stillScoresWhenAiIsDown() {
        ResumeAiClient down = (r, j, skills) -> {
            throw new AiUnavailableException("down");
        };

        MatchResponse res = service(down).analyze(new MatchRequest(resume, jd));

        assertThat(res.aiComplete()).isFalse();
        assertThat(res.score()).isEqualTo(scorer.score(resume, jd).score());
        assertThat(res.missingSkills()).contains("Redis");
        assertThat(res.topFixes()).isNotEmpty();
        assertThat(res.rewrites()).isEmpty();
        assertThat(res.jobTitle()).startsWith("Senior Java Developer");
    }

    @Test
    void combinesScoreWithCheckedAiResult() {
        ResumeAiClient fake = (r, j, skills) -> new AiAnalysis(
                "Senior Java Developer",
                new AiAnalysis.Experience(3, 0, 4.5, 0),
                List.of(new AiAnalysis.Dealbreaker("Based in Bengaluru", "UNCLEAR", "The resume says Pune."),
                        new AiAnalysis.Dealbreaker("3+ years", "MET", "Duplicate of the years check.")),
                List.of(new AiAnalysis.Rewrite(
                        "Worked on the team's internal admin dashboard",
                        "Built the team's internal admin dashboard, used by [who used it]", ""),
                        new AiAnalysis.Rewrite(
                                "Migrated the checkout module from the monolith into 3 Microservices",
                                "Migrated the checkout module to 3 microservices, improving scalability", "")));

        MatchResponse res = service(fake).analyze(new MatchRequest(resume, jd));

        assertThat(res.aiComplete()).isTrue();
        // years first (decided in Java), then the AI's own; its duplicate years entry
        // is dropped
        assertThat(res.dealbreakers()).extracting(MatchResponse.Dealbreaker::label)
                .containsExactly("3+ years of experience", "Based in Bengaluru");
        assertThat(res.dealbreakers().get(0).status()).isEqualTo(CheckStatus.MET);
        // the "improving scalability" rewrite is rejected by the honesty check
        assertThat(res.rewrites()).extracting(MatchResponse.Rewrite::id).containsExactly("r1");
        assertThat(res.experienceFit().message()).contains("4.5");
    }
}