package com.quiz.model;

import java.util.Objects;

/**
 * Represents a single quiz event from the API response.
 * Deduplication key: (roundId, participant)
 */
public class QuizEvent {

    private String roundId;
    private String participant;
    private int score;

    public QuizEvent() {
    }

    public QuizEvent(String roundId, String participant, int score) {
        this.roundId = roundId;
        this.participant = participant;
        this.score = score;
    }

    public String getRoundId() {
        return roundId;
    }

    public void setRoundId(String roundId) {
        this.roundId = roundId;
    }

    public String getParticipant() {
        return participant;
    }

    public void setParticipant(String participant) {
        this.participant = participant;
    }

    public int getScore() {
        return score;
    }

    public void setScore(int score) {
        this.score = score;
    }

    /**
     * Two events are equal if they share the same (roundId, participant).
     * This is the deduplication key specified in the problem.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        QuizEvent that = (QuizEvent) o;
        return Objects.equals(roundId, that.roundId) &&
               Objects.equals(participant, that.participant);
    }

    @Override
    public int hashCode() {
        return Objects.hash(roundId, participant);
    }

    @Override
    public String toString() {
        return String.format("QuizEvent{roundId='%s', participant='%s', score=%d}", roundId, participant, score);
    }
}
