package com.nexusbank.service;

import com.nexusbank.domain.entity.Account;
import com.nexusbank.domain.entity.Role;
import com.nexusbank.domain.entity.User;
import com.nexusbank.domain.enums.RoleName;
import com.nexusbank.domain.enums.UserStatus;
import com.nexusbank.dto.AuthDtos.*;
import com.nexusbank.exception.NexusException;
import com.nexusbank.repository.AccountRepository;
import com.nexusbank.repository.RoleRepository;
import com.nexusbank.repository.UserRepository;
import com.nexusbank.security.JwtService;
import com.nexusbank.security.LoginRateLimiter;
import com.nexusbank.security.NexusUserDetails;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginRateLimiter rateLimiter;

    public AuthService(
            AuthenticationManager authenticationManager,
            UserRepository userRepository,
            RoleRepository roleRepository,
            AccountRepository accountRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            LoginRateLimiter rateLimiter) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.rateLimiter = rateLimiter;
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        if (rateLimiter.isBlocked(email)) {
            throw new NexusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many failed login attempts. Please wait before trying again.");
        }

        try {
            var auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.password())
            );
            rateLimiter.recordSuccess(email);
            NexusUserDetails details = (NexusUserDetails) auth.getPrincipal();
            User user = userRepository.findById(details.getUserId())
                    .orElseThrow(() -> new NexusException(HttpStatus.UNAUTHORIZED, "User not found"));
            String token = jwtService.generateToken(details);
            return new AuthResponse(token, "Bearer", jwtService.getExpirationMs(), toProfile(user));
        } catch (BadCredentialsException ex) {
            rateLimiter.recordFailure(email);
            throw new NexusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new NexusException(HttpStatus.CONFLICT, "An account with this email already exists");
        }

        Role customerRole = roleRepository.findByName(RoleName.CUSTOMER)
                .orElseThrow(() -> new IllegalStateException("CUSTOMER role missing"));

        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        User user = new User(
                UUID.randomUUID(),
                request.fullName().trim(),
                email,
                passwordEncoder.encode(request.password()),
                customerRole,
                now
        );
        userRepository.save(user);

        String accNum = "NX-" + (1000 + RANDOM.nextInt(9000)) + "-" + (1000 + RANDOM.nextInt(9000));
        Account primaryAccount = new Account(
                UUID.randomUUID(),
                user,
                accNum,
                "Primary Checking Account",
                new BigDecimal("50000.0000"),
                now
        );
        accountRepository.save(primaryAccount);

        NexusUserDetails details = new NexusUserDetails(user);
        String token = jwtService.generateToken(details);
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMs(), toProfile(user));
    }

    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "User not found"));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new NexusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }

    @Transactional
    public UserProfileDto toggleTwoFactor(UUID userId, boolean enabled) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "User not found"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new NexusException(HttpStatus.FORBIDDEN, "Suspended accounts cannot update security settings");
        }
        user.setTwoFactorEnabled(enabled);
        userRepository.save(user);
        return toProfile(user);
    }

    @Transactional(readOnly = true)
    public UserProfileDto getProfile(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "User not found"));
        return toProfile(user);
    }

    public UserProfileDto toProfile(User user) {
        return new UserProfileDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole().getName(),
                user.getStatus(),
                user.isTwoFactorEnabled()
        );
    }
}