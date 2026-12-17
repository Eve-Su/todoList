package com.zz.aiplatform.runtime.planner;

import java.util.Collections;

import com.zz.aiplatform.domain.agent.model.AgentAction;
import com.zz.aiplatform.domain.agent.model.AgentActionType;
import com.zz.aiplatform.infrastructure.llm.LlmClient;
import com.zz.aiplatform.runtime.context.PromptContext;
import com.zz.aiplatform.runtime.prompt.PromptAssembler;
import org.springframework.stereotype.Component;

@Component
public class DefaultPlanner implements Planner {

    private final PromptAssembler promptAssembler;
    private final LlmClient llmClient;

    public DefaultPlanner(PromptAssembler promptAssembler, LlmClient llmClient) {
        this.promptAssembler = promptAssembler;
        this.llmClient = llmClient;
    }

    @Override
    public AgentAction decide(PromptContext context) {
        String answer = llmClient.chat(promptAssembler.assemble(context));
        return AgentAction.builder()
                .type(AgentActionType.FINISH)
                .reason("llm answer generated")
                .finalAnswer(answer)
                .toolArgs(Collections.emptyMap())
                .build();
    }
}
