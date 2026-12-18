package com.nexusbank.controller;

import com.nexusbank.dto.AuthDtos.*;
import com.nexusbank.security.SecurityUtils;
import com.nexusbank.service.AuthService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final SecurityUtils securityUtils;

    public AuthController(AuthService authService, SecurityUtils securityUtils) {
        this.authService = authService;
        this.securityUtils = securityUtils;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @GetMapping("/me")
    public UserProfileDto me() {
        return authService.getProfile(securityUtils.currentPrincipal().getUserId());
    }

    @PostMapping("/change-password")
    public Map<String, String> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(securityUtils.currentPrincipal().getUserId(), request);
        return Map.of("message", "Password updated securely");
    }

    @PatchMapping("/two-factor")
    public UserProfileDto toggleTwoFactor(@RequestBody Map<String, Boolean> body) {
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        return authService.toggleTwoFactor(securityUtils.currentPrincipal().getUserId(), enabled);
    }
}