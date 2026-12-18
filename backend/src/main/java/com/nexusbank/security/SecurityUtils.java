package com.nexusbank.security;

import com.nexusbank.domain.entity.User;
import com.nexusbank.exception.NexusException;
import com.nexusbank.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class SecurityUtils {
    private final UserRepository userRepository;

    public SecurityUtils(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public NexusUserDetails currentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof NexusUserDetails details)) {
            throw new NexusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return details;
    }

    public User currentUser() {
        NexusUserDetails details = currentPrincipal();
        return userRepository.findById(details.getUserId())
                .orElseThrow(() -> new NexusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
    }
}