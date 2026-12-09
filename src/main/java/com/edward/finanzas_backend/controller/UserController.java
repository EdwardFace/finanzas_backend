package com.edward.finanzas_backend.controller;

import com.edward.finanzas_backend.dto.request.ChangePasswordRequest;
import com.edward.finanzas_backend.dto.request.UpdateProfileRequest;
import com.edward.finanzas_backend.dto.request.UpdateUserConfigRequest;
import com.edward.finanzas_backend.dto.response.AuthResponse;
import com.edward.finanzas_backend.dto.response.UserConfigResponse;
import com.edward.finanzas_backend.dto.response.UserResponse;
import com.edward.finanzas_backend.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/users/me")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public ResponseEntity<UserResponse> getProfile() {
        return ResponseEntity.ok(userService.getProfile(getCurrentUserId()));
    }

    @PutMapping
    public ResponseEntity<UserResponse> updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(userService.updateProfile(getCurrentUserId(), request));
    }

    @PutMapping("/password")
    public ResponseEntity<AuthResponse> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        return ResponseEntity.ok(userService.changePassword(getCurrentUserId(), request));
    }

    @GetMapping("/config")
    public ResponseEntity<UserConfigResponse> getConfig() {
        return ResponseEntity.ok(userService.getConfig(getCurrentUserId()));
    }

    @PutMapping("/config")
    public ResponseEntity<UserConfigResponse> updateConfig(@Valid @RequestBody UpdateUserConfigRequest request) {
        return ResponseEntity.ok(userService.updateConfig(getCurrentUserId(), request));
    }

    private UUID getCurrentUserId() {
        return UUID.fromString(SecurityContextHolder.getContext().getAuthentication().getName());
    }
}
