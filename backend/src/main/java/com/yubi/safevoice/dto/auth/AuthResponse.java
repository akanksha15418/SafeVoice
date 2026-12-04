package com.yubi.safevoice.dto.auth;

import com.yubi.safevoice.entity.enums.UserRole;
import java.util.UUID;

public record AuthResponse(
        String token,
        String tokenType,
        UUID userId,
        String username,
        String email,
        UserRole role
) {
}
