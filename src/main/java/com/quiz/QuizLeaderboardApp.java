package com.quiz;

import com.quiz.model.LeaderboardEntry;
import com.quiz.model.PollResponse;
import com.quiz.model.QuizEvent;
import com.quiz.service.EventDeduplicator;
import com.quiz.service.QuizPoller;
import com.quiz.service.ResultSubmitter;
import com.quiz.service.ScoreAggregator;

import java.util.List;
import java.util.Set;

/**
 * Quiz Leaderboard System — Main Application
 *
 * Orchestrates the full flow:
 * 1. Poll the validator API 10 times (with 5s delay between each)
 * 2. Collect and deduplicate events by (roundId, participant)
 * 3. Aggregate scores per participant
 * 4. Generate sorted leaderboard
 * 5. Compute total score
 * 6. Submit leaderboard once
 */
public class QuizLeaderboardApp {

    // ============================================================
    // UPDATE THIS WITH YOUR ACTUAL REGISTRATION NUMBER
    // ============================================================
    private static final String REG_NO = "2024CS101";

    public static void main(String[] args) {
        System.out.println("╔══════════════════════════════════════════════╗");
        System.out.println("║       Quiz Leaderboard System v1.0          ║");
        System.out.println("╚══════════════════════════════════════════════╝");
        System.out.printf("Registration Number: %s%n%n", REG_NO);

        // Step 1: Poll the API 10 times
        System.out.println(">>> Step 1: Polling API (10 times, 5s delay between each)...\n");
        List<PollResponse> responses = QuizPoller.pollAll(REG_NO);

        if (responses.isEmpty()) {
            System.err.println("ERROR: No responses received. Exiting.");
            return;
        }

        // Step 2: Deduplicate events
        System.out.println(">>> Step 2: Deduplicating events...\n");
        Set<QuizEvent> uniqueEvents = EventDeduplicator.deduplicate(responses);

        if (uniqueEvents.isEmpty()) {
            System.err.println("ERROR: No events found after deduplication. Exiting.");
            return;
        }

        // Step 3: Aggregate scores per participant
        System.out.println(">>> Step 3: Aggregating scores...\n");
        List<LeaderboardEntry> leaderboard = ScoreAggregator.aggregate(uniqueEvents);

        // Step 4: Display leaderboard
        int totalScore = leaderboard.stream().mapToInt(LeaderboardEntry::getTotalScore).sum();

        System.out.println("╔══════════════════════════════════════════════╗");
        System.out.println("║              FINAL LEADERBOARD              ║");
        System.out.println("╠══════════════════════════════════════════════╣");
        System.out.printf("║  %-4s %-20s %10s      ║%n", "Rank", "Participant", "Score");
        System.out.println("╠══════════════════════════════════════════════╣");

        for (int i = 0; i < leaderboard.size(); i++) {
            LeaderboardEntry entry = leaderboard.get(i);
            System.out.printf("║  %-4d %-20s %10d      ║%n",
                    i + 1, entry.getParticipant(), entry.getTotalScore());
        }

        System.out.println("╠══════════════════════════════════════════════╣");
        System.out.printf("║  TOTAL SCORE: %-30d ║%n", totalScore);
        System.out.println("╚══════════════════════════════════════════════╝");
        System.out.println();

        // Step 5: Submit leaderboard
        System.out.println(">>> Step 5: Submitting leaderboard...\n");
        ResultSubmitter.submit(REG_NO, leaderboard);

        System.out.println(">>> Done!");
    }
}
