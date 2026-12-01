package com.augustokonzen.onlinebanking.auth;

import com.augustokonzen.onlinebanking.account.AccountResponse;
import com.augustokonzen.onlinebanking.account.AccountService;
import com.augustokonzen.onlinebanking.shared.InvalidRequestException;
import com.augustokonzen.onlinebanking.shared.UsernameAlreadyExistsException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class AuthService {

    private static final String USERNAME_PATTERN = "^[A-Za-z0-9._-]{3,40}$";

    private final AccountService accountService;
    private final AccountCredentialRepository accountCredentialRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AuthService(
            AccountService accountService,
            AccountCredentialRepository accountCredentialRepository,
            PasswordEncoder passwordEncoder,
            TokenService tokenService) {
        this.accountService = accountService;
        this.accountCredentialRepository = accountCredentialRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    @Transactional
    public AccountResponse register(String name, BigDecimal initialBalance, String username, String password) {
        String normalizedUsername = normalizeUsername(username);
        validatePassword(password);
        if (accountCredentialRepository.existsByUsername(normalizedUsername)) {
            throw new UsernameAlreadyExistsException();
        }

        AccountResponse account = accountService.create(name, initialBalance);
        try {
            accountCredentialRepository.saveAndFlush(new AccountCredential(
                    account.id(),
                    normalizedUsername,
                    passwordEncoder.encode(password)));
        } catch (DataIntegrityViolationException exception) {
            if (isUsernameConflict(exception)) {
                throw new UsernameAlreadyExistsException();
            }
            throw exception;
        }
        return account;
    }

    public LoginResponse login(String username, String password) {
        String normalizedUsername = username == null ? "" : username.trim();
        AccountCredential user = accountCredentialRepository.findByUsername(normalizedUsername).orElse(null);
        if (user == null || password == null || !passwordEncoder.matches(password, user.getPassword())) {
            throw new BadCredentialsException("Usuário ou senha inválidos.");
        }
        return new LoginResponse(
                tokenService.issue(user.getUsername(), user.getAccountId()),
                "Bearer",
                tokenService.ttl().toSeconds(),
                user.getAccountId(),
                user.getUsername());
    }

    private String normalizeUsername(String username) {
        String value = username == null ? "" : username.trim();
        if (!value.matches(USERNAME_PATTERN)) {
            throw new InvalidRequestException(
                    "O usuário deve ter entre 3 e 40 caracteres e aceita letras, números, ponto, hífen e sublinhado.");
        }
        return value;
    }

    private void validatePassword(String password) {
        if (password == null || password.length() < 8 || password.length() > 72) {
            throw new InvalidRequestException("A senha deve ter entre 8 e 72 caracteres.");
        }
    }

    private boolean isUsernameConflict(DataIntegrityViolationException exception) {
        String message = exception.getMostSpecificCause().getMessage();
        return message != null && message.contains("uk_credentials_username");
    }
}
