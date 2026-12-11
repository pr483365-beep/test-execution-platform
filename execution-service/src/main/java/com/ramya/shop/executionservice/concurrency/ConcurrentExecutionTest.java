package com.ramya.shop.executionservice.concurrency;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ConcurrentExecutionTest {

    private static final HttpClient httpClient =
            HttpClient.newHttpClient();

    private static final String BASE_URL =
            "http://localhost:8082/api/executions";

    public static void main(String[] args) {

        Long executionId = 2L;
        Long firstResultId = 1L;
        Long secondResultId = 2L;

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch latch = new CountDownLatch(1);

        try {

            CompletableFuture<Void> firstTask =
                    CompletableFuture.runAsync(() -> {

                        submitResult(executionId,
                                firstResultId, "PASS", latch);

                    }, executor);

            CompletableFuture<Void> secondTask =
                    CompletableFuture.runAsync(() -> {

                        submitResult(executionId,
                                secondResultId, "FAIL", latch);

                    }, executor);

            latch.countDown();

            CompletableFuture.allOf(
                    firstTask, secondTask).join();

            System.out.println("Both requests completed");

        } finally {
            executor.shutdown();
        }
    }

    private static void submitResult(
            Long executionId,
            Long resultId,
            String status,
            CountDownLatch latch) {

        try {

            latch.await();

            String requestBody = """
                    {
                        "status": "%s",
                        "actualResult": "Concurrency testing",
                        "comments": "Concurrent API request",
                        "executedBy": 1
                    }
                    """.formatted(status);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL
                            + "/" + executionId
                            + "/results/" + resultId))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/json")
                    .method("PATCH",
                            HttpRequest.BodyPublishers
                                    .ofString(requestBody))
                    .build();

            HttpResponse<String> response =
                    httpClient.send(request,
                            HttpResponse.BodyHandlers.ofString());

            System.out.println(
                    Thread.currentThread().getName()
                            + " | Result ID: " + resultId
                            + " | HTTP Status: "
                            + response.statusCode()
                            + " | Response: " + response.body());

            if (response.statusCode() != 200) {
                throw new IllegalStateException(
                        "Result submission failed: " + resultId);
            }

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();
            throw new RuntimeException(exception);

        } catch (Exception exception) {

            throw new RuntimeException(exception);
        }
    }
}