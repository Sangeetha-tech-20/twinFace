package com.twinspace.service;

import com.twinspace.domain.User;
import com.twinspace.dto.AuthRequest;
import com.twinspace.dto.AuthResponse;
import com.twinspace.dto.RegisterRequest;
import com.twinspace.dto.UserResponse;
import com.twinspace.exception.ConflictException;
import com.twinspace.exception.ResourceNotFoundException;
import com.twinspace.exception.ValidationException;
import com.twinspace.repository.UserRepository;
import com.twinspace.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("A user with this email already exists.");
        }
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setDisplayName(request.displayName().trim());
        user = users.save(user);
        return toAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(AuthRequest request) {
        User user = users.findByEmailIgnoreCase(request.email().trim().toLowerCase())
            .orElseThrow(() -> new ResourceNotFoundException("Invalid email or password."));
        if (user.getStatus() != User.UserStatus.ACTIVE
            || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ValidationException("Invalid email or password.");
        }
        return toAuthResponse(user);
    }

    private AuthResponse toAuthResponse(User user) {
        String token = jwtService.generateToken(user);
        UserResponse response = new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(),
            user.getRole().name(), user.getStatus().name(), user.getCreatedAt());
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMs() / 1000, response);
    }
}
