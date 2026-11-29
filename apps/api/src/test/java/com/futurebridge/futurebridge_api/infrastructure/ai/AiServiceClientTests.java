package com.futurebridge.futurebridge_api.infrastructure.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.SocketTimeoutException;

import com.futurebridge.futurebridge_api.system.DependencyStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class AiServiceClientTests {

    private MockRestServiceServer server;
    private AiServiceClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://ai-service:8000");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new AiServiceClient(builder.build());
    }

    @Test
    void returnsUpForValidReadinessResponse() {
        server.expect(once(), requestTo("http://ai-service:8000/ready"))
                .andRespond(withSuccess("""
                        {"status":"UP","service":"futurebridge-ai-service",
                         "dependencies":{"knowledgeDatabase":"UP","pgvector":"UP"}}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.checkReadiness()).isEqualTo(AiDependencyStatus.up());
        server.verify();
    }

    @Test
    void separatesReachableAiServiceFromUnavailableKnowledgeDatabase() {
        server.expect(once(), requestTo("http://ai-service:8000/ready"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"status":"DOWN","service":"futurebridge-ai-service",
                                 "dependencies":{"knowledgeDatabase":"DOWN","pgvector":"UNKNOWN"}}
                                """));

        assertThat(client.checkReadiness()).isEqualTo(AiDependencyStatus.knowledgeDatabaseDown());
    }

    @Test
    void reportsUnavailableForTimeout() {
        server.expect(once(), requestTo("http://ai-service:8000/ready"))
                .andRespond(withException(new SocketTimeoutException("timed out")));

        assertThat(client.checkReadiness()).isEqualTo(AiDependencyStatus.unavailable());
    }

    @Test
    void reportsUnavailableForHttpFailure() {
        server.expect(once(), requestTo("http://ai-service:8000/ready"))
                .andRespond(withServerError());

        assertThat(client.checkReadiness()).isEqualTo(AiDependencyStatus.unavailable());
    }

    @Test
    void reportsUnavailableForInvalidResponse() {
        server.expect(once(), requestTo("http://ai-service:8000/ready"))
                .andRespond(withSuccess("not-json", MediaType.APPLICATION_JSON));

        assertThat(client.checkReadiness()).isEqualTo(AiDependencyStatus.unavailable());
    }

    @Test
    void rejectsUnexpectedSuccessfulContract() {
        server.expect(once(), requestTo("http://ai-service:8000/ready"))
                .andRespond(withSuccess("""
                        {"status":"UP","service":"unexpected","dependencies":{}}
                        """, MediaType.APPLICATION_JSON));

        AiDependencyStatus result = client.checkReadiness();

        assertThat(result.aiService()).isEqualTo(DependencyStatus.DOWN);
        assertThat(result.knowledgeDatabase()).isEqualTo(DependencyStatus.UNKNOWN);
    }
}
