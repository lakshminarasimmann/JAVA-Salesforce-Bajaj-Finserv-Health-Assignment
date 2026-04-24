package com.quiz.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.quiz.model.LeaderboardEntry;
import com.quiz.model.SubmitRequest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/**
 * Submits the final leaderboard to the validator API via POST.
 */
public class ResultSubmitter {

    private static final String SUBMIT_URL = "https://devapigw.vidalhealthtpa.com/srm-quiz-task/quiz/submit";

    private static final ObjectMapper objectMapper = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT);

    /**
     * Submits the leaderboard via POST and prints the validation result.
     *
     * @param regNo       the registration number
     * @param leaderboard the sorted leaderboard to submit
     */
    public static void submit(String regNo, List<LeaderboardEntry> leaderboard) {
        try {
            SubmitRequest submitRequest = new SubmitRequest(regNo, leaderboard);
            String requestBody = objectMapper.writeValueAsString(submitRequest);

            System.out.println("=== Submitting Leaderboard ===");
            System.out.println("Request body:");
            System.out.println(requestBody);
            System.out.println();

            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(30))
                    .build();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(SUBMIT_URL))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(30))
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            System.out.println("=== Submit Response ===");
            System.out.printf("HTTP Status: %d%n", response.statusCode());
            System.out.println("Response body:");
            System.out.println(response.body());
            System.out.println();

        } catch (Exception e) {
            System.err.println("ERROR submitting leaderboard: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
