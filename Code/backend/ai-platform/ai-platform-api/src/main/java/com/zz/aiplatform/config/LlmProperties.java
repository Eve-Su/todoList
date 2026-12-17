package com.zz.aiplatform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

@Data
@Component
@ConfigurationProperties(prefix = "platform.llm")
public class LlmProperties {

    private String baseUrl;
    private String apiKey;
    private String model;
    private Double temperature = 0.2D;
    private Integer connectTimeoutMs = 5000;
    private Integer readTimeoutMs = 60000;
    private String systemPrompt;
    private Boolean webSearchEnabled = Boolean.FALSE;
}
