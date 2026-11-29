package com.futurebridge.futurebridge_api.infrastructure.ai;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AiReadinessResponse(String status, String service, Map<String, String> dependencies) {
}
