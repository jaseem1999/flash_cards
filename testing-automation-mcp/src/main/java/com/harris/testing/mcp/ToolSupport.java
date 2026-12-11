package com.harris.testing.mcp;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.modelcontextprotocol.spec.McpSchema;

import java.util.Map;

/**
 * Shared JSON and MCP tool response helpers.
 */
public final class ToolSupport {

    public static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(SerializationFeature.INDENT_OUTPUT);

    private ToolSupport() {}

    public static McpSchema.CallToolResult okJson(Object payload) {
        try {
            return McpSchema.CallToolResult.builder()
                    .addTextContent(MAPPER.writeValueAsString(payload))
                    .isError(false)
                    .build();
        } catch (JsonProcessingException ex) {
            return error("Failed to serialize result: " + ex.getMessage());
        }
    }

    public static McpSchema.CallToolResult okText(String text) {
        return McpSchema.CallToolResult.builder()
                .addTextContent(text)
                .isError(false)
                .build();
    }

    public static McpSchema.CallToolResult error(String message) {
        return McpSchema.CallToolResult.builder()
                .addTextContent(message)
                .isError(true)
                .build();
    }

    public static String strArg(Map<String, Object> args, String key, String defaultValue) {
        if (args == null) {
            return defaultValue;
        }
        Object val = args.get(key);
        if (val == null) {
            return defaultValue;
        }
        String text = String.valueOf(val).trim();
        return text.isEmpty() ? defaultValue : text;
    }

    public static boolean boolArg(Map<String, Object> args, String key, boolean defaultValue) {
        if (args == null || args.get(key) == null) {
            return defaultValue;
        }
        Object val = args.get(key);
        if (val instanceof Boolean b) {
            return b;
        }
        return Boolean.parseBoolean(String.valueOf(val));
    }

    public static Integer intArg(Map<String, Object> args, String key, Integer defaultValue) {
        if (args == null || args.get(key) == null) {
            return defaultValue;
        }
        Object val = args.get(key);
        if (val instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(val).trim());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    public static Long longArg(Map<String, Object> args, String key) {
        if (args == null || args.get(key) == null) {
            return null;
        }
        Object val = args.get(key);
        if (val instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(val).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
