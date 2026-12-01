package com.augustokonzen.onlinebanking.account;

import com.augustokonzen.onlinebanking.shared.AccountNotFoundException;
import com.augustokonzen.onlinebanking.shared.InvalidRequestException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class AccountService {

    private final AccountRepository accountRepository;

    public AccountService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Transactional
    public AccountResponse create(String name, BigDecimal initialBalance) {
        String normalizedName = name == null ? "" : name.trim();
        if (normalizedName.isEmpty() || normalizedName.length() > 120) {
            throw new InvalidRequestException("O nome é obrigatório e deve ter no máximo 120 caracteres.");
        }
        Account account = accountRepository.save(new Account(normalizedName, normalizeNonNegative(initialBalance)));
        return AccountResponse.from(account);
    }

    @Transactional(readOnly = true)
    public AccountResponse getById(Long id) {
        return accountRepository.findById(id)
                .map(AccountResponse::from)
                .orElseThrow(() -> new AccountNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> list() {
        return accountRepository.findAllByOrderByIdAsc().stream()
                .map(AccountResponse::from)
                .toList();
    }

    private BigDecimal normalizeNonNegative(BigDecimal value) {
        if (value == null || value.signum() < 0) {
            throw new InvalidRequestException(
                    "O saldo inicial não pode ser negativo e deve ter no máximo duas casas decimais.");
        }
        try {
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new InvalidRequestException(
                    "O saldo inicial não pode ser negativo e deve ter no máximo duas casas decimais.");
        }
    }
}
