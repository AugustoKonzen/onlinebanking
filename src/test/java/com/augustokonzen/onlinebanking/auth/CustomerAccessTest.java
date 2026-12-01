package com.augustokonzen.onlinebanking.auth;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomerAccessTest {

    private final CustomerAccess customerAccess = new CustomerAccess();

    @BeforeEach
    void authenticateAna() {
        authenticate(1);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void readsTheAccountIdFromTheToken() {
        assertThat(customerAccess.currentAccountId()).isEqualTo(1L);
    }

    @Test
    void allowsTheOwnerToReadTheAccountAndRejectsAnotherCustomer() {
        assertThatCode(() -> customerAccess.requireAccount(1L)).doesNotThrowAnyException();
        assertThatThrownBy(() -> customerAccess.requireAccount(2L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage(CustomerAccess.OWN_ACCOUNT);
    }

    @Test
    void allowsADebitOnlyFromTheAuthenticatedAccount() {
        assertThatCode(() -> customerAccess.requireDebit(1L)).doesNotThrowAnyException();
        assertThatThrownBy(() -> customerAccess.requireDebit(2L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage(CustomerAccess.OWN_DEBIT);
    }

    @Test
    void allowsATransferWhenTheCustomerIsEitherSide() {
        assertThatCode(() -> customerAccess.requireParticipant(1L, 2L)).doesNotThrowAnyException();
        assertThatCode(() -> customerAccess.requireParticipant(2L, 1L)).doesNotThrowAnyException();
        assertThatThrownBy(() -> customerAccess.requireParticipant(2L, 3L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage(CustomerAccess.OWN_TRANSFER);
    }

    @Test
    void rejectsATokenWithoutAnAccount() {
        SecurityContextHolder.clearContext();

        assertThatThrownBy(customerAccess::currentAccountId)
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Autenticação necessária.");
    }

    private void authenticate(long accountId) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject("ana")
                .claim("accountId", accountId)
                .issuedAt(Instant.parse("2026-12-01T00:00:00Z"))
                .expiresAt(Instant.parse("2026-12-01T02:00:00Z"))
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
