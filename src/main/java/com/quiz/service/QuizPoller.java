package com.quiz.service;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quiz.model.PollResponse;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles polling the validator API 10 times (poll indices 0–9)
 * with a mandatory 5-second delay between each request.
 */
public class QuizPoller {

    private static final String BASE_URL = "https://devapigw.vidalhealthtpa.com/srm-quiz-task/quiz/messages";
    private static final int TOTAL_POLLS = 10;
    private static final long POLL_DELAY_MS = 5000; // 5 seconds

    private static final ObjectMapper objectMapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /**
     * Polls the quiz API 10 times and returns all responses.
     *
     * @param regNo the registration number
     * @return list of all poll responses
     */
    public static List<PollResponse> pollAll(String regNo) {
        List<PollResponse> responses = new ArrayList<>();

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .build();

        for (int poll = 0; poll < TOTAL_POLLS; poll++) {
            try {
                String url = String.format("%s?regNo=%s&poll=%d", BASE_URL, regNo, poll);
                System.out.printf("[Poll %d/9] Requesting: %s%n", poll, url);

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .header("Accept", "application/json")
                        .timeout(Duration.ofSeconds(30))
                        .GET()
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() == 200) {
                    PollResponse pollResponse = objectMapper.readValue(response.body(), PollResponse.class);
                    responses.add(pollResponse);
                    System.out.printf("[Poll %d/9] Received %d events (setId: %s)%n",
                            poll,
                            pollResponse.getEvents() != null ? pollResponse.getEvents().size() : 0,
                            pollResponse.getSetId());
                } else {
                    System.err.printf("[Poll %d/9] ERROR: HTTP %d - %s%n",
                            poll, response.statusCode(), response.body());
                }

                // Mandatory 5-second delay between polls (skip after last poll)
                if (poll < TOTAL_POLLS - 1) {
                    System.out.printf("[Poll %d/9] Waiting 5 seconds before next poll...%n", poll);
                    Thread.sleep(POLL_DELAY_MS);
                }

            } catch (Exception e) {
                System.err.printf("[Poll %d/9] EXCEPTION: %s%n", poll, e.getMessage());
                e.printStackTrace();
            }
        }

        System.out.printf("%n=== Polling complete. Received %d responses ===%n%n", responses.size());
        return responses;
    }
}
