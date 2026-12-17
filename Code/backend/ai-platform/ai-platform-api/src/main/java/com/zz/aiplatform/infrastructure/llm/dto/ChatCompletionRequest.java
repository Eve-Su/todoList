package com.zz.aiplatform.infrastructure.llm.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatCompletionRequest {

    private String model;
    private Double temperature;
    private List<ChatCompletionMessage> messages;
    private List<ChatCompletionTool> tools;
}
