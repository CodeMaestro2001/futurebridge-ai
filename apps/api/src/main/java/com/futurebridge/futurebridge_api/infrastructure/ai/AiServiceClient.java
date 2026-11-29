package com.futurebridge.futurebridge_api.infrastructure.ai;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class AiServiceClient {

    private static final String EXPECTED_SERVICE = "futurebridge-ai-service";
    private static final String KNOWLEDGE_DATABASE = "knowledgeDatabase";
    private static final String PGVECTOR = "pgvector";

    private final RestClient restClient;

    public AiServiceClient(RestClient aiServiceRestClient) {
        this.restClient = aiServiceRestClient;
    }

    public AiDependencyStatus checkReadiness() {
        try {
            AiReadinessResponse response = restClient.get()
                    .uri("/ready")
                    .retrieve()
                    .onStatus(status -> status.value() == 503, (request, downstreamResponse) -> {
                        throw new KnowledgeDatabaseUnavailableException();
                    })
                    .body(AiReadinessResponse.class);

            if (isValidUpResponse(response)) {
                return AiDependencyStatus.up();
            }
            return AiDependencyStatus.unavailable();
        } catch (KnowledgeDatabaseUnavailableException exception) {
            return AiDependencyStatus.knowledgeDatabaseDown();
        } catch (RestClientException exception) {
            return AiDependencyStatus.unavailable();
        }
    }

    private boolean isValidUpResponse(AiReadinessResponse response) {
        return response != null
                && "UP".equals(response.status())
                && EXPECTED_SERVICE.equals(response.service())
                && response.dependencies() != null
                && "UP".equals(response.dependencies().get(KNOWLEDGE_DATABASE))
                && "UP".equals(response.dependencies().get(PGVECTOR));
    }

    private static final class KnowledgeDatabaseUnavailableException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
