package com.augustokonzen.onlinebanking.auth;

public record LoginResponse(
        String token,
        String tokenType,
        long expiresInSeconds,
        Long accountId,
        String username
) {
}
