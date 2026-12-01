package com.augustokonzen.onlinebanking.auth;

import com.augustokonzen.onlinebanking.account.AccountResponse;
import com.augustokonzen.onlinebanking.account.AccountService;
import com.augustokonzen.onlinebanking.shared.InvalidRequestException;
import com.augustokonzen.onlinebanking.shared.UsernameAlreadyExistsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private AccountService accountService;
    private AccountCredentialRepository accountCredentialRepository;
    private PasswordEncoder passwordEncoder;
    private TokenService tokenService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        accountService = mock(AccountService.class);
        accountCredentialRepository = mock(AccountCredentialRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();
        tokenService = new TokenService(new SecurityProperties(
                "online-banking-demo-jwt-secret-key",
                Duration.ofHours(2)));
        authService = new AuthService(accountService, accountCredentialRepository, passwordEncoder, tokenService);
    }

    @Test
    void registersAccountAndStoresThePasswordAsAHash() {
        when(accountService.create(" Diego ", new BigDecimal("10.50")))
                .thenReturn(new AccountResponse(4L, "Diego", new BigDecimal("10.50")));
        when(accountCredentialRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        AccountResponse response = authService.register(" Diego ", new BigDecimal("10.50"), " diego ", "senha123");

        assertThat(response.id()).isEqualTo(4L);
        ArgumentCaptor<AccountCredential> user = ArgumentCaptor.forClass(AccountCredential.class);
        verify(accountCredentialRepository).saveAndFlush(user.capture());
        assertThat(user.getValue().getAccountId()).isEqualTo(4L);
        assertThat(user.getValue().getUsername()).isEqualTo("diego");
        assertThat(user.getValue().getPassword()).isNotEqualTo("senha123");
        assertThat(passwordEncoder.matches("senha123", user.getValue().getPassword())).isTrue();
    }

    @Test
    void rejectsAUsernameThatAlreadyExistsBeforeCreatingTheAccount() {
        when(accountCredentialRepository.existsByUsername("ana")).thenReturn(true);

        assertThatThrownBy(() -> authService.register("Ana", new BigDecimal("1.00"), "ana", "senha123"))
                .isInstanceOf(UsernameAlreadyExistsException.class);
        verify(accountService, never()).create(any(), any());
    }

    @Test
    void rejectsADuplicateUsernameDetectedByTheDatabase() {
        when(accountService.create("Ana", new BigDecimal("1.00")))
                .thenReturn(new AccountResponse(8L, "Ana", new BigDecimal("1.00")));
        when(accountCredentialRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException(
                "could not execute",
                new RuntimeException("Duplicate entry 'ana' for key 'uk_credentials_username'")));

        assertThatThrownBy(() -> authService.register("Ana", new BigDecimal("1.00"), "ana", "senha123"))
                .isInstanceOf(UsernameAlreadyExistsException.class);
    }

    @Test
    void rejectsAShortPassword() {
        assertThatThrownBy(() -> authService.register("Ana", new BigDecimal("1.00"), "ana", "curta"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("A senha deve ter entre 8 e 72 caracteres.");
        verify(accountService, never()).create(any(), any());
    }

    @Test
    void rejectsAnInvalidUsername() {
        assertThatThrownBy(() -> authService.register("Ana", new BigDecimal("1.00"), "a", "senha123"))
                .isInstanceOf(InvalidRequestException.class);
        verify(accountCredentialRepository, never()).existsByUsername(any());
    }

    @Test
    void loginReturnsATokenBoundToTheAccount() {
        AccountCredential ana = new AccountCredential(1L, "ana", passwordEncoder.encode("senha123"));
        when(accountCredentialRepository.findByUsername("ana")).thenReturn(Optional.of(ana));

        LoginResponse response = authService.login(" ana ", "senha123");

        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresInSeconds()).isEqualTo(7200);
        assertThat(response.accountId()).isEqualTo(1L);
        assertThat(response.username()).isEqualTo("ana");
        Jwt jwt = NimbusJwtDecoder.withSecretKey(tokenService.secretKey()).build().decode(response.token());
        assertThat(jwt.getSubject()).isEqualTo("ana");
        assertThat(((Number) jwt.getClaim("accountId")).longValue()).isEqualTo(1L);
    }

    @Test
    void rejectsAWrongPassword() {
        AccountCredential ana = new AccountCredential(1L, "ana", passwordEncoder.encode("senha123"));
        when(accountCredentialRepository.findByUsername("ana")).thenReturn(Optional.of(ana));

        assertThatThrownBy(() -> authService.login("ana", "outra-senha"))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void rejectsAnUnknownUser() {
        when(accountCredentialRepository.findByUsername("ninguem")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login("ninguem", "senha123"))
                .isInstanceOf(BadCredentialsException.class);
    }
}
