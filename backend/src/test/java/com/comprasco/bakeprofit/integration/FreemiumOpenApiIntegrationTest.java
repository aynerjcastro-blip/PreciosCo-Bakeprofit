package com.comprasco.bakeprofit.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Tag("integration")
@EnabledIfEnvironmentVariable(named = "SPRING_DATASOURCE_URL", matches = ".+")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FreemiumOpenApiIntegrationTest {
    @LocalServerPort private int port;
    @Autowired private ObjectMapper mapper;

    @Test
    void liveSpecificationDescribesPlanLimitsAndAuthentication() throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/v3/api-docs")).GET().build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode document = mapper.readTree(response.body());
        JsonNode paths = document.path("paths");

        for (String path : List.of("/api/ai/chat", "/api/ai/chat/stream", "/api/ai/cuidado-facial",
                "/api/ai/supermercados/cotizar", "/api/ai/supermercados/receta")) {
            JsonNode responses = protectedResponses(paths, path, "post");
            assertThat(responses.has("400")).as(path).isTrue();
            assertThat(responses.path("429").path("description").asString())
                .as(path).contains("AI_QUOTA_EXCEEDED", "RATE_LIMITED");
            assertErrorSchema(responses.path("429"));
        }
        JsonNode quota = protectedResponses(paths, "/api/ai/quota", "get");
        assertThat(quota.path("429").path("description").asString())
            .contains("RATE_LIMITED").doesNotContain("AI_QUOTA_EXCEEDED");

        JsonNode accountPlan = protectedResponses(paths, "/api/account/plan", "get");
        assertThat(accountPlan.path("200").path("headers").has("Cache-Control")).isTrue();
        for (String status : List.of("401", "403", "404", "429")) {
            assertErrorSchema(accountPlan.path(status));
        }
        assertThat(accountPlan.path("429").path("description").asString()).contains("RATE_LIMITED");

        JsonNode create = protectedResponses(paths, "/api/follows", "post");
        assertThat(create.path("403").path("description").asString()).contains("PLAN_LIMIT_REACHED");
        assertErrorSchema(create.path("403"));
        assertThat(create.has("409")).isTrue();
        protectedResponses(paths, "/api/follows", "get");
        protectedResponses(paths, "/api/follows/product/{productId}", "get");
        protectedResponses(paths, "/api/follows/{id}", "put");
        protectedResponses(paths, "/api/follows/{id}", "delete");
        assertThat(document.at("/components/schemas/ErrorResponse/properties/code").isMissingNode()).isFalse();
    }

    private JsonNode protectedResponses(JsonNode paths, String path, String method) {
        JsonNode operation = paths.path(path).path(method);
        assertThat(operation.path("summary").asString()).as(path).isNotBlank();
        assertThat(operation.path("description").asString()).as(path).isNotBlank();
        assertThat(operation.path("security").path(0).has("bearerAuth")).as(path).isTrue();
        JsonNode responses = operation.path("responses");
        assertThat(responses.has("401")).as(path).isTrue();
        return responses;
    }

    private void assertErrorSchema(JsonNode response) {
        assertThat(response.path("content").path("application/json").path("schema").path("$ref").asString())
            .isEqualTo("#/components/schemas/ErrorResponse");
    }
}
