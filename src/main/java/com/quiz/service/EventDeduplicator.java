package com.quiz.service;

import com.quiz.model.PollResponse;
import com.quiz.model.QuizEvent;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Deduplicates quiz events using the composite key (roundId, participant).
 * Uses a LinkedHashSet to preserve insertion order while removing duplicates.
 */
public class EventDeduplicator {

    /**
     * Collects all events from all poll responses and removes duplicates.
     * Deduplication is based on (roundId, participant) as defined in QuizEvent.equals/hashCode.
     *
     * @param responses list of all poll responses
     * @return set of unique quiz events
     */
    public static Set<QuizEvent> deduplicate(List<PollResponse> responses) {
        int totalRaw = 0;
        Set<QuizEvent> uniqueEvents = new LinkedHashSet<>();

        for (PollResponse response : responses) {
            if (response.getEvents() != null) {
                totalRaw += response.getEvents().size();
                uniqueEvents.addAll(response.getEvents());
            }
        }

        int duplicatesRemoved = totalRaw - uniqueEvents.size();
        System.out.printf("=== Deduplication ===%n");
        System.out.printf("  Total raw events across all polls: %d%n", totalRaw);
        System.out.printf("  Unique events after deduplication: %d%n", uniqueEvents.size());
        System.out.printf("  Duplicates removed: %d%n%n", duplicatesRemoved);

        return uniqueEvents;
    }
}
