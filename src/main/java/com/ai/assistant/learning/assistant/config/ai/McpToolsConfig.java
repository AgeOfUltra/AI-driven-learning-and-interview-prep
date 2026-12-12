package com.ai.assistant.learning.assistant.config.ai;

import com.ai.assistant.learning.assistant.mcp.StudyMcpTools;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The MCP server starter picks up every ToolCallbackProvider bean and publishes its tools at /mcp. */
@Configuration
public class McpToolsConfig {

    @Bean
    ToolCallbackProvider studyToolCallbacks(StudyMcpTools tools) {
        return MethodToolCallbackProvider.builder().toolObjects(tools).build();
    }
}
