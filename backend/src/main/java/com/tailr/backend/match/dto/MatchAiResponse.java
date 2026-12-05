package com.tailr.backend.match.dto;

import java.util.List;

public record MatchAiResponse(
        String jobTitle,
        List<MatchResponse.Dealbreaker> dealbreakers,
        MatchResponse.ExperienceFit experienceFit,
        List<MatchResponse.Rewrite> rewrites,
        boolean available // If false = AI couldn't answer; show the notice instead
) {
}