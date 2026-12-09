package com.edward.finanzas_backend.mapper;

import com.edward.finanzas_backend.dto.response.UserConfigResponse;
import com.edward.finanzas_backend.dto.response.UserResponse;
import com.edward.finanzas_backend.dto.response.UserSummary;
import com.edward.finanzas_backend.model.User;
import com.edward.finanzas_backend.model.UserConfig;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    private final ObjectMapper objectMapper;

    public UserMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public UserSummary toSummary(User user) {
        return new UserSummary(user.getId(), user.getName(), user.getEmail());
    }

    public UserResponse toResponse(User user, UserConfig config) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getAvatar(),
                user.isActive(),
                user.getCreatedAt(),
                toConfigResponse(config));
    }

    public UserConfigResponse toConfigResponse(UserConfig config) {
        return new UserConfigResponse(
                config.getCurrency(),
                config.getLanguage(),
                config.getTimezone(),
                readPreferences(config.getPreferences()));
    }

    /**
     * Parses the stored preferences. Tolerates double-encoded values (a JSON string
     * containing JSON), which some drivers return for JSON columns.
     */
    public JsonNode readPreferences(String raw) {
        if (raw == null || raw.isBlank()) {
            return JsonNodeFactory.instance.objectNode();
        }
        try {
            JsonNode node = objectMapper.readTree(raw);
            if (node != null && node.isTextual()) {
                node = objectMapper.readTree(node.asText());
            }
            return node == null ? JsonNodeFactory.instance.objectNode() : node;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Stored preferences are not valid JSON", e);
        }
    }

    public String writePreferences(JsonNode preferences) {
        try {
            return objectMapper.writeValueAsString(preferences);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize preferences", e);
        }
    }
}
