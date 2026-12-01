package com.augustokonzen.onlinebanking.auth;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

public class TokenService {

    private final Duration ttl;
    private final SecretKey secretKey;

    public TokenService(SecurityProperties properties) {
        if (properties.jwtSecret() == null || properties.jwtSecret().getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("O segredo JWT precisa ter pelo menos 32 bytes.");
        }
        if (properties.jwtTtl() == null || properties.jwtTtl().isZero() || properties.jwtTtl().isNegative()) {
            throw new IllegalStateException("A validade do token precisa ser positiva.");
        }
        this.ttl = properties.jwtTtl();
        this.secretKey = new SecretKeySpec(properties.jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public String issue(String username, Long accountId) {
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(username)
                .claim("accountId", accountId)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(ttl)))
                .build();
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
            jwt.sign(new MACSigner(secretKey));
            return jwt.serialize();
        } catch (JOSEException exception) {
            throw new IllegalStateException("Não foi possível emitir o token.", exception);
        }
    }

    public Duration ttl() {
        return ttl;
    }

    public SecretKey secretKey() {
        return secretKey;
    }
}
