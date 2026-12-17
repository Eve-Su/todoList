package com.zz.aiplatform.infrastructure.llm.dto;

import java.util.List;

import lombok.Data;

@Data
public class ChatCompletionResponse {

    private String id;
    private String model;
    private List<ChatCompletionChoice> choices;
    private ChatCompletionUsage usage;
}
