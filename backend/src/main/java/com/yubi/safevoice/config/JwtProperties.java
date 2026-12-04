package com.yubi.safevoice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "safevoice.jwt")
public record JwtProperties(
        String secret,
        long expirationMs
) {
}
