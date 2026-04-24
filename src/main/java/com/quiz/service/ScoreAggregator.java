package com.quiz.service;

import com.quiz.model.LeaderboardEntry;
import com.quiz.model.QuizEvent;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Aggregates scores per participant from deduplicated events
 * and produces a sorted leaderboard.
 */
public class ScoreAggregator {

    /**
     * Aggregates scores by participant and returns a leaderboard
     * sorted by totalScore in descending order.
     *
     * @param uniqueEvents set of deduplicated quiz events
     * @return sorted leaderboard
     */
    public static List<LeaderboardEntry> aggregate(Set<QuizEvent> uniqueEvents) {
        // Group by participant and sum scores
        Map<String, Integer> scoreMap = new LinkedHashMap<>();

        for (QuizEvent event : uniqueEvents) {
            scoreMap.merge(event.getParticipant(), event.getScore(), Integer::sum);
        }

        // Convert to leaderboard entries and sort descending by totalScore
        List<LeaderboardEntry> leaderboard = scoreMap.entrySet().stream()
                .map(entry -> new LeaderboardEntry(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingInt(LeaderboardEntry::getTotalScore).reversed())
                .collect(Collectors.toList());

        System.out.printf("=== Score Aggregation ===%n");
        System.out.printf("  Unique participants: %d%n%n", leaderboard.size());

        return leaderboard;
    }
}
