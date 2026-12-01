package com.augustokonzen.onlinebanking.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "banking.security")
public record SecurityProperties(String jwtSecret, Duration jwtTtl) {
}
