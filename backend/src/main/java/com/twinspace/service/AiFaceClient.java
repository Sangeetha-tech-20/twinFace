package com.twinspace.service;

import com.twinspace.exception.FaceServiceException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

@Component
public class AiFaceClient {
    private static final Logger log = LoggerFactory.getLogger(AiFaceClient.class);

    private final RestClient restClient;
    private final String apiKey;

    public AiFaceClient(
        @Value("${app.ai.service-url:http://localhost:8000}") String serviceUrl,
        @Value("${app.ai.api-key:}") String apiKey
    ) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("AI_SERVICE_API_KEY must be configured.");
        }
        HttpClient httpClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(3))
            .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(30));
        this.restClient = RestClient.builder()
            .baseUrl(serviceUrl)
            .requestFactory(requestFactory)
            .build();
        this.apiKey = apiKey;
    }

    public FaceEmbeddingData createEmbedding(byte[] image, String contentType) {
        return execute(() -> {
            HttpHeaders partHeaders = new HttpHeaders();
            partHeaders.setContentType(MediaType.parseMediaType(contentType));
            ByteArrayResource imageResource = new ByteArrayResource(image) {
                @Override
                public String getFilename() {
                    return "face-upload";
                }
            };
            MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
            parts.add("file", new HttpEntity<>(imageResource, partHeaders));

            EmbeddingResponse response = restClient.post()
                .uri("/embeddings")
                .header("X-API-Key", apiKey)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(parts)
                .retrieve()
                .body(EmbeddingResponse.class);
            if (response == null || response.embedding() == null
                || response.embedding().isEmpty() || response.embedding().size() > 512
                || response.modelName() == null || response.modelName().isBlank()
                || response.modelVersion() == null || response.modelVersion().isBlank()) {
                throw new FaceServiceException(HttpStatus.BAD_GATEWAY,
                    "Face matching service returned an invalid embedding.");
            }
            float[] vector = new float[response.embedding().size()];
            for (int index = 0; index < vector.length; index++) {
                Double value = response.embedding().get(index);
                if (value == null || !Double.isFinite(value) || Math.abs(value) > Float.MAX_VALUE) {
                    throw new FaceServiceException(HttpStatus.BAD_GATEWAY,
                        "Face matching service returned an invalid embedding.");
                }
                vector[index] = value.floatValue();
            }
            return new FaceEmbeddingData(response.modelName(), response.modelVersion(), vector);
        }, true);
    }

    public double similarity(float[] first, float[] second) {
        SimilarityResponse response = execute(() -> restClient.post()
            .uri("/similarity")
            .header("X-API-Key", apiKey)
            .contentType(MediaType.APPLICATION_JSON)
            .body(new SimilarityRequest(box(first), box(second)))
            .retrieve()
            .body(SimilarityResponse.class), false);
        if (response == null || response.similarityScore() == null
            || !Double.isFinite(response.similarityScore())
            || response.similarityScore() < 0 || response.similarityScore() > 100) {
            throw new FaceServiceException(HttpStatus.BAD_GATEWAY,
                "Face matching service returned an invalid similarity score.");
        }
        return response.similarityScore();
    }

    private <T> T execute(Supplier<T> request, boolean imageRequest) {
        try {
            return request.get();
        } catch (RestClientResponseException exception) {
            log.warn("AI face service returned HTTP {}", exception.getStatusCode().value());
            if (imageRequest) {
                int statusCode = exception.getStatusCode().value();
                if (statusCode == 413) {
                    throw new FaceServiceException(HttpStatus.valueOf(413),
                        "Image exceeds the 10 MB limit.");
                }
                if (statusCode == 415) {
                    throw new FaceServiceException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                        "Supported image formats are JPEG, PNG and WebP.");
                }
                if (statusCode == 400) {
                    throw new FaceServiceException(HttpStatus.BAD_REQUEST,
                        "The uploaded file is not a valid image.");
                }
                if (statusCode == 422) {
                    String aiDetail = exception.getResponseBodyAsString();
                    if (aiDetail.contains("No face detected")) {
                        throw new FaceServiceException(HttpStatus.valueOf(422),
                            "No face was detected. Use a clear, front-facing photo of one person.");
                    }
                    if (aiDetail.contains("Unable to generate a face embedding")) {
                        throw new FaceServiceException(HttpStatus.valueOf(422),
                            "A face was detected, but its features could not be processed. Try a clearer photo.");
                    }
                    throw new FaceServiceException(HttpStatus.valueOf(422),
                        "The image must contain exactly one detectable face.");
                }
            }
            throw new FaceServiceException(HttpStatus.SERVICE_UNAVAILABLE,
                "Face matching service is unavailable.");
        } catch (RestClientException exception) {
            log.error("AI face service request failed", exception);
            throw new FaceServiceException(HttpStatus.SERVICE_UNAVAILABLE,
                "Face matching service is unavailable.");
        }
    }

    private List<Float> box(float[] vector) {
        return Arrays.stream(toDoubleArray(vector)).mapToObj(value -> (float) value).toList();
    }

    private double[] toDoubleArray(float[] vector) {
        double[] values = new double[vector.length];
        for (int index = 0; index < vector.length; index++) {
            values[index] = vector[index];
        }
        return values;
    }

    public record FaceEmbeddingData(String modelName, String modelVersion, float[] embedding) {
    }

    private record EmbeddingResponse(String modelName, String modelVersion, List<Double> embedding) {
    }

    private record SimilarityRequest(List<Float> embeddingA, List<Float> embeddingB) {
    }

    private record SimilarityResponse(Double similarityScore) {
    }
}
