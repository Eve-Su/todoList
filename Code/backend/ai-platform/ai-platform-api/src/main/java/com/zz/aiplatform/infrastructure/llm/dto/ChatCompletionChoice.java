package com.zz.aiplatform.infrastructure.llm.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

@Data
public class ChatCompletionChoice {

    private Integer index;
    private ChatCompletionMessage message;

    @JsonProperty("finish_reason")
    private String finishReason;
}
