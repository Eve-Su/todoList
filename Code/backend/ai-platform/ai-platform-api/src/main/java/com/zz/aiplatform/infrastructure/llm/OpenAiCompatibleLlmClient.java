package com.zz.aiplatform.infrastructure.llm;

import java.util.List;

import com.zz.aiplatform.config.LlmProperties;
import com.zz.aiplatform.infrastructure.llm.dto.ChatCompletionMessage;
import com.zz.aiplatform.infrastructure.llm.dto.ChatCompletionRequest;
import com.zz.aiplatform.infrastructure.llm.dto.ChatCompletionResponse;
import com.zz.aiplatform.infrastructure.llm.dto.ChatCompletionTool;
import com.zz.aiplatform.runtime.prompt.PromptMessage;
import com.zz.platform.common.exception.BaseBizException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Slf4j
@Component
public class OpenAiCompatibleLlmClient implements LlmClient {

    private final RestTemplate restTemplate;
    private final LlmProperties llmProperties;

    public OpenAiCompatibleLlmClient(RestTemplate restTemplate, LlmProperties llmProperties) {
        this.restTemplate = restTemplate;
        this.llmProperties = llmProperties;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(llmProperties.getConnectTimeoutMs());
        requestFactory.setReadTimeout(llmProperties.getReadTimeoutMs());
        this.restTemplate.setRequestFactory(requestFactory);
    }

    @Override
    public String chat(List<PromptMessage> messages) {
        validateConfig();
        String url = trimTrailingSlash(llmProperties.getBaseUrl()) + "/v1/chat/completions";
        ChatCompletionRequest request = ChatCompletionRequest.builder()
                .model(llmProperties.getModel())
                .temperature(llmProperties.getTemperature())
                .messages(messages.stream()
                        .map(message -> ChatCompletionMessage.builder()
                                .role(message.getRole())
                                .content(message.getContent())
                                .build())
                        .toList())
                .tools(resolveTools())
                .build();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(llmProperties.getApiKey());
        try {
            long start = System.currentTimeMillis();
            ResponseEntity<ChatCompletionResponse> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    new HttpEntity<>(request, headers),
                    ChatCompletionResponse.class);
            String answer = extractAnswer(response.getBody());
            long latencyMs = System.currentTimeMillis() - start;
            log.info("LLM chat success, model={}, latencyMs={}, answerLength={}",
                    llmProperties.getModel(), latencyMs, answer.length());
            return answer;
        } catch (BaseBizException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("LLM chat failed, model={}, url={}", llmProperties.getModel(), url, ex);
            throw new BaseBizException("LLM_CALL_ERROR", "LLM调用失败", ex);
        }
    }

    private void validateConfig() {
        if (llmProperties.getBaseUrl() == null || llmProperties.getBaseUrl().isBlank()) {
            throw new BaseBizException("LLM_NOT_CONFIGURED", "LLM baseUrl未配置");
        }
        if (llmProperties.getApiKey() == null || llmProperties.getApiKey().isBlank()) {
            throw new BaseBizException("LLM_NOT_CONFIGURED", "LLM apiKey未配置");
        }
        if (llmProperties.getModel() == null || llmProperties.getModel().isBlank()) {
            throw new BaseBizException("LLM_NOT_CONFIGURED", "LLM model未配置");
        }
    }

    private String extractAnswer(ChatCompletionResponse body) {
        if (body == null || body.getChoices() == null || body.getChoices().isEmpty()) {
            throw new BaseBizException("LLM_EMPTY_RESPONSE", "LLM返回内容为空");
        }
        ChatCompletionMessage message = body.getChoices().get(0).getMessage();
        if (message == null || message.getContent() == null || message.getContent().isBlank()) {
            throw new BaseBizException("LLM_EMPTY_RESPONSE", "LLM返回答案为空");
        }
        return message.getContent().trim();
    }

    private String trimTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    private List<ChatCompletionTool> resolveTools() {
        if (!Boolean.TRUE.equals(llmProperties.getWebSearchEnabled())) {
            return null;
        }
        return List.of(ChatCompletionTool.builder()
                .type("web_search")
                .build());
    }
}
