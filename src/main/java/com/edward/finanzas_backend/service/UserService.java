package com.edward.finanzas_backend.service;

import com.edward.finanzas_backend.dto.request.ChangePasswordRequest;
import com.edward.finanzas_backend.dto.request.UpdateProfileRequest;
import com.edward.finanzas_backend.dto.request.UpdateUserConfigRequest;
import com.edward.finanzas_backend.dto.response.AuthResponse;
import com.edward.finanzas_backend.dto.response.UserConfigResponse;
import com.edward.finanzas_backend.dto.response.UserResponse;
import com.edward.finanzas_backend.exception.BusinessRuleException;
import com.edward.finanzas_backend.exception.InvalidCurrentPasswordException;
import com.edward.finanzas_backend.exception.InvalidPreferencesException;
import com.edward.finanzas_backend.exception.ResourceNotFoundException;
import com.edward.finanzas_backend.mapper.UserMapper;
import com.edward.finanzas_backend.model.User;
import com.edward.finanzas_backend.model.UserConfig;
import com.edward.finanzas_backend.repository.UserConfigRepository;
import com.edward.finanzas_backend.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional
public class UserService {

    // Unconfirmed product assumption: easy-to-change limits for the merged preferences.
    static final int MAX_PREFERENCES_BYTES = 8 * 1024;
    static final int MAX_PREFERENCES_DEPTH = 5;
    static final String DEFAULT_TIMEZONE = "America/Santiago";

    private final UserRepository userRepository;
    private final UserConfigRepository userConfigRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final AuthService authService;

    public UserService(UserRepository userRepository,
                       UserConfigRepository userConfigRepository,
                       UserMapper userMapper,
                       PasswordEncoder passwordEncoder,
                       TokenService tokenService,
                       AuthService authService) {
        this.userRepository = userRepository;
        this.userConfigRepository = userConfigRepository;
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.authService = authService;
    }

    public UserResponse getProfile(UUID userId) {
        User user = findUser(userId);
        return userMapper.toResponse(user, getOrCreateConfig(userId));
    }

    public UserResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        User user = findUser(userId);

        if (request.name() != null) {
            user.setName(request.name());
        }
        // Omitted (null or undefined) keeps the value; present (even null) overwrites it.
        if (request.avatar() != null && request.avatar().isPresent()) {
            user.setAvatar(request.avatar().get());
        }

        User saved = userRepository.save(user);
        return userMapper.toResponse(saved, getOrCreateConfig(userId));
    }

    public AuthResponse changePassword(UUID userId, ChangePasswordRequest request) {
        User user = findUser(userId);

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new InvalidCurrentPasswordException();
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw new BusinessRuleException("PASSWORD_UNCHANGED",
                    "New password must be different from the current password");
        }

        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);

        // Order matters: revokeAllForUser runs a bulk JPQL DELETE, so issuing first would delete the new token.
        tokenService.revokeAllForUser(userId);
        return authService.issueTokens(user);
    }

    /**
     * Resolves the user's time zone without creating any row. Falls back to
     * {@code America/Santiago} when there is no configuration or the stored zone is invalid.
     */
    @Transactional(readOnly = true)
    public ZoneId resolveZoneId(UUID userId) {
        return userConfigRepository.findByUserId(userId)
                .map(UserConfig::getTimezone)
                .map(UserService::parseZoneOrNull)
                .orElseGet(() -> ZoneId.of(DEFAULT_TIMEZONE));
    }

    private static ZoneId parseZoneOrNull(String timezone) {
        try {
            return ZoneId.of(timezone);
        } catch (DateTimeException | NullPointerException ex) {
            return null;
        }
    }

    public UserConfigResponse getConfig(UUID userId) {
        return userMapper.toConfigResponse(getOrCreateConfig(userId));
    }

    public UserConfigResponse updateConfig(UUID userId, UpdateUserConfigRequest request) {
        UserConfig config = getOrCreateConfig(userId);

        // Compute and validate the merge before mutating the entity so a rejection changes nothing.
        JsonNode mergedPreferences = null;
        if (request.preferences() != null) {
            JsonNode patch = request.preferences();
            if (!patch.isObject()) {
                throw new InvalidPreferencesException("preferences must be a JSON object");
            }
            ObjectNode merged = mergePatch(userMapper.readPreferences(config.getPreferences()), (ObjectNode) patch);
            validatePreferencesLimits(merged);
            mergedPreferences = merged;
        }

        if (request.currency() != null) {
            config.setCurrency(request.currency());
        }
        if (request.language() != null) {
            config.setLanguage(request.language());
        }
        if (request.timezone() != null) {
            config.setTimezone(request.timezone());
        }
        if (mergedPreferences != null) {
            config.setPreferences(userMapper.writePreferences(mergedPreferences));
        }

        return userMapper.toConfigResponse(userConfigRepository.save(config));
    }

    /** JSON Merge Patch (RFC 7386) applied on a deep copy of the target. */
    static ObjectNode mergePatch(JsonNode target, ObjectNode patch) {
        ObjectNode result = target != null && target.isObject()
                ? ((ObjectNode) target).deepCopy()
                : patch.objectNode();
        Iterator<Map.Entry<String, JsonNode>> fields = patch.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            JsonNode value = entry.getValue();
            if (value.isNull()) {
                result.remove(entry.getKey());
            } else if (value.isObject()) {
                result.set(entry.getKey(), mergePatch(result.get(entry.getKey()), (ObjectNode) value));
            } else {
                result.set(entry.getKey(), value.deepCopy());
            }
        }
        return result;
    }

    private void validatePreferencesLimits(JsonNode merged) {
        if (depth(merged) > MAX_PREFERENCES_DEPTH) {
            throw new InvalidPreferencesException(
                    "preferences exceeds the maximum depth of " + MAX_PREFERENCES_DEPTH);
        }
        if (userMapper.writePreferences(merged).getBytes(StandardCharsets.UTF_8).length > MAX_PREFERENCES_BYTES) {
            throw new InvalidPreferencesException(
                    "preferences exceeds the maximum size of " + MAX_PREFERENCES_BYTES + " bytes");
        }
    }

    /** Root object has depth 1; each nested object or array adds one level. */
    private static int depth(JsonNode node) {
        if (!node.isContainerNode()) {
            return 0;
        }
        int max = 0;
        for (JsonNode child : node) {
            max = Math.max(max, depth(child));
        }
        return max + 1;
    }

    private User findUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
    }

    private UserConfig getOrCreateConfig(UUID userId) {
        return userConfigRepository.findByUserId(userId).orElseGet(() -> {
            UserConfig config = new UserConfig();
            config.setUserId(userId);
            config.setCurrency("CLP");
            config.setLanguage("es");
            config.setTimezone("America/Santiago");
            config.setPreferences("{}");
            return userConfigRepository.save(config);
        });
    }
}
