package com.yubi.safevoice.service;

import com.yubi.safevoice.dto.auth.AuthResponse;
import com.yubi.safevoice.dto.auth.LoginRequest;
import com.yubi.safevoice.dto.auth.RegisterRequest;
import com.yubi.safevoice.entity.UserAccount;
import com.yubi.safevoice.entity.enums.UserRole;
import com.yubi.safevoice.exception.DuplicateResourceException;
import com.yubi.safevoice.exception.ResourceNotFoundException;
import com.yubi.safevoice.repository.UserAccountRepository;
import com.yubi.safevoice.security.JwtService;
import java.util.Map;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles user registration, authentication, and JWT issuance.
 */
@Service
public class AuthService {

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;

    public AuthService(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            AuditLogService auditLogService
    ) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedUsername = request.username().trim().toLowerCase();
        String normalizedEmail = request.email().trim().toLowerCase();

        if (userAccountRepository.existsByUsername(normalizedUsername)) {
            throw new DuplicateResourceException("Username already exists: " + normalizedUsername);
        }
        if (userAccountRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateResourceException("Email already registered: " + normalizedEmail);
        }

        UserAccount user = new UserAccount();
        user.setUsername(normalizedUsername);
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role() != null ? request.role() : UserRole.ADMIN);

        user = userAccountRepository.save(user);
        auditLogService.record(
                "USER",
                user.getId().toString(),
                "USER_REGISTERED",
                user.getUsername(),
                Map.of("role", user.getRole().name())
        );

        String token = jwtService.generateToken(user);
        return toAuthResponse(user, token);
    }

    public AuthResponse login(LoginRequest request) {
        String normalizedUsername = request.username().trim().toLowerCase();
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedUsername, request.password())
        );

        UserAccount user = userAccountRepository.findByUsername(normalizedUsername)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String token = jwtService.generateToken(user);
        return toAuthResponse(user, token);
    }

    public AuthResponse currentUser(String username) {
        UserAccount user = userAccountRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return new AuthResponse(null, "Bearer", user.getId(), user.getUsername(), user.getEmail(), user.getRole());
    }

    private AuthResponse toAuthResponse(UserAccount user, String token) {
        return new AuthResponse(
                token,
                "Bearer",
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole()
        );
    }
}
