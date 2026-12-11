package com.ramya.shop.reportingservice.concurrency;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ConcurrentReportRegistrationTest {

    public static void main(String[] args) {

        Long executionId = 2L;

        String url =
                "http://localhost:8083/api/reports/executions/"
                        + executionId;

        String requestBody = """
                {
                    "reportType": "DETAILED",
                    "requestedBy": 1
                }
                """;

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        requestBody))
                .build();

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch latch = new CountDownLatch(1);

        try {

            CompletableFuture<Void> requestOne =
                    CompletableFuture.runAsync(
                            () -> sendRequest(
                                    client, request, latch, "User 1"
                            ),
                            executor
                    );

            CompletableFuture<Void> requestTwo =
                    CompletableFuture.runAsync(
                            () -> sendRequest(
                                    client, request, latch, "User 2"
                            ),
                            executor
                    );

            latch.countDown();

            CompletableFuture.allOf(
                    requestOne, requestTwo
            ).join();

        } finally {

            executor.shutdown();
        }
    }

    private static void sendRequest(
            HttpClient client,
            HttpRequest request,
            CountDownLatch latch,
            String user) {

        try {

            latch.await();

            HttpResponse<String> response =
                    client.send(
                            request,
                            HttpResponse.BodyHandlers.ofString()
                    );

            System.out.println(
                    user + " HTTP Status: "
                            + response.statusCode()
            );

            System.out.println(
                    user + " Response: "
                            + response.body()
            );

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();
            throw new RuntimeException(exception);

        } catch (Exception exception) {

            throw new RuntimeException(exception);
        }
    }
}