package com.zz.aiplatform.runtime.prompt;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

import com.zz.aiplatform.config.LlmProperties;
import com.zz.aiplatform.domain.chat.model.AgentMessage;
import com.zz.aiplatform.domain.chat.model.AgentMessageRole;
import com.zz.aiplatform.runtime.context.PromptContext;
import org.springframework.stereotype.Component;

@Component
public class PromptAssembler {

    private final LlmProperties llmProperties;

    public PromptAssembler(LlmProperties llmProperties) {
        this.llmProperties = llmProperties;
    }

    public List<PromptMessage> assemble(PromptContext context) {
        List<PromptMessage> messages = new ArrayList<>();
        messages.add(PromptMessage.builder()
                .role("system")
                .content(resolveSystemPrompt(context))
                .build());

        if (context.getRecentMessages() != null) {
            for (AgentMessage recentMessage : context.getRecentMessages()) {
                String role = toPromptRole(recentMessage.getRole());
                if (role == null || recentMessage.getContent() == null || recentMessage.getContent().isBlank()) {
                    continue;
                }
                messages.add(PromptMessage.builder()
                        .role(role)
                        .content(recentMessage.getContent())
                        .build());
            }
        }
        return messages;
    }

    private String resolveSystemPrompt(PromptContext context) {
        String basePrompt = llmProperties.getSystemPrompt() == null || llmProperties.getSystemPrompt().isBlank()
                ? "You are an enterprise AI assistant. Answer accurately based on provided knowledge and chat context."
                : llmProperties.getSystemPrompt();
        StringJoiner joiner = new StringJoiner("\n\n");
        joiner.add(basePrompt);
        if (context.getSession() != null) {
            joiner.add("Agent Code: " + context.getSession().getAgentCode());
            joiner.add("User Id: " + context.getSession().getUserId());
        }
        if (context.getSummary() != null && !context.getSummary().isBlank()) {
            joiner.add("Conversation Summary:\n" + context.getSummary());
        }
        if (context.getKnowledgeSnippets() != null && !context.getKnowledgeSnippets().isEmpty()) {
            StringBuilder builder = new StringBuilder("Knowledge Snippets:\n");
            for (int i = 0; i < context.getKnowledgeSnippets().size(); i++) {
                builder.append(i + 1)
                        .append(". ")
                        .append(context.getKnowledgeSnippets().get(i))
                        .append('\n');
            }
            joiner.add(builder.toString().trim());
        }
        joiner.add("If the knowledge snippets are insufficient, clearly say the answer may require verification.");
        return joiner.toString();
    }

    private String toPromptRole(AgentMessageRole role) {
        if (role == null) {
            return null;
        }
        return switch (role) {
            case SYSTEM -> "system";
            case USER -> "user";
            case ASSISTANT -> "assistant";
            case TOOL -> "tool";
        };
    }
}
