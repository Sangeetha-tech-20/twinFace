package com.twinspace.service;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiFaceClientTest {
    @Test
    void sendsAuthenticatedMultipartUploadAndParsesEmbeddingResponse() throws IOException {
        AtomicReference<String> apiKey = new AtomicReference<>();
        AtomicReference<String> contentType = new AtomicReference<>();
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/embeddings", exchange -> {
            apiKey.set(exchange.getRequestHeaders().getFirst("X-API-Key"));
            contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, """
                {"embedding":[0.6,0.8],"modelName":"SFace","modelVersion":"2021dec"}
                """);
        });
        server.start();
        try {
            AiFaceClient client = new AiFaceClient(
                "http://127.0.0.1:" + server.getAddress().getPort(), "test-ai-key");

            AiFaceClient.FaceEmbeddingData result =
                client.createEmbedding(new byte[] { 1, 2, 3 }, "image/png");

            assertEquals("SFace", result.modelName());
            assertEquals("2021dec", result.modelVersion());
            assertEquals(2, result.embedding().length);
            assertEquals("test-ai-key", apiKey.get());
            assertTrue(contentType.get().toLowerCase(java.util.Locale.ROOT)
                .startsWith("multipart/form-data"), contentType.get());
            assertTrue(requestBody.get().contains("name=\"file\""));
            assertTrue(requestBody.get().toLowerCase(java.util.Locale.ROOT)
                .contains("content-type: image/png"), requestBody.get());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void sendsSimilarityVectorsAndParsesScore() throws IOException {
        AtomicReference<String> apiKey = new AtomicReference<>();
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/similarity", exchange -> {
            apiKey.set(exchange.getRequestHeaders().getFirst("X-API-Key"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, "{\"similarityScore\":96.5}");
        });
        server.start();
        try {
            AiFaceClient client = new AiFaceClient(
                "http://127.0.0.1:" + server.getAddress().getPort(), "test-ai-key");

            assertEquals(96.5, client.similarity(new float[] { 1.0f, 0.0f },
                new float[] { 0.9f, 0.1f }));
            assertEquals("test-ai-key", apiKey.get());
            assertTrue(requestBody.get().contains("\"embeddingA\":[1.0,0.0]"));
            assertTrue(requestBody.get().contains("\"embeddingB\":[0.9,0.1]"));
        } finally {
            server.stop(0);
        }
    }

    private void respond(com.sun.net.httpserver.HttpExchange exchange, String body) throws IOException {
        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, response.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(response);
        }
    }
}
