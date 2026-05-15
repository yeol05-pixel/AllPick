package com.allpick.dto;

import java.util.List;

public record TournamentBuildResponse(
        String category,
        int size,
        List<Participant> participants,
        int sourceVideoCount
) {
    public record Participant(
            String ko,
            String en,
            String image,
            int mentionCount
    ) {}
}
