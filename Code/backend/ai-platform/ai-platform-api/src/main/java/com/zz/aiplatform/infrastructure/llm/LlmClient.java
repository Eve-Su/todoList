package com.zz.aiplatform.infrastructure.llm;

import java.util.List;

import com.zz.aiplatform.runtime.prompt.PromptMessage;

public interface LlmClient {

    String chat(List<PromptMessage> messages);
}
