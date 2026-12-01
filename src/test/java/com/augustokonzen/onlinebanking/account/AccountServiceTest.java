package com.augustokonzen.onlinebanking.account;

import com.augustokonzen.onlinebanking.shared.AccountNotFoundException;
import com.augustokonzen.onlinebanking.shared.InvalidRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    private AccountRepository accountRepository;
    private AccountService accountService;

    @BeforeEach
    void setUp() {
        accountRepository = mock(AccountRepository.class);
        accountService = new AccountService(accountRepository);
    }

    @Test
    void createsAccountTrimmingNameAndNormalizingScale() {
        when(accountRepository.save(any())).thenAnswer(invocation -> {
            Account account = invocation.getArgument(0);
            ReflectionTestUtils.setField(account, "id", 4L);
            return account;
        });

        AccountResponse response = accountService.create("  Diego  ", new BigDecimal("10.5"));

        assertThat(response.id()).isEqualTo(4L);
        assertThat(response.name()).isEqualTo("Diego");
        assertThat(response.balance()).isEqualByComparingTo("10.50");
    }

    @Test
    void acceptsZeroInitialBalance() {
        when(accountRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        AccountResponse response = accountService.create("Ana", BigDecimal.ZERO);

        assertThat(response.balance()).isEqualByComparingTo("0.00");
    }

    @Test
    void acceptsNameAtTheMaximumLength() {
        when(accountRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        AccountResponse response = accountService.create("n".repeat(120), new BigDecimal("1.00"));

        assertThat(response.name()).hasSize(120);
    }

    @Test
    void rejectsNullName() {
        assertThatThrownBy(() -> accountService.create(null, new BigDecimal("1.00")))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("O nome é obrigatório e deve ter no máximo 120 caracteres.");
        verify(accountRepository, never()).save(any());
    }

    @Test
    void rejectsBlankName() {
        assertThatThrownBy(() -> accountService.create("   ", new BigDecimal("1.00")))
                .isInstanceOf(InvalidRequestException.class);
        verify(accountRepository, never()).save(any());
    }

    @Test
    void rejectsNameLongerThan120Characters() {
        assertThatThrownBy(() -> accountService.create("n".repeat(121), new BigDecimal("1.00")))
                .isInstanceOf(InvalidRequestException.class);
        verify(accountRepository, never()).save(any());
    }

    @Test
    void rejectsNullInitialBalance() {
        assertThatThrownBy(() -> accountService.create("Ana", null))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("O saldo inicial não pode ser negativo e deve ter no máximo duas casas decimais.");
        verify(accountRepository, never()).save(any());
    }

    @Test
    void rejectsNegativeInitialBalance() {
        assertThatThrownBy(() -> accountService.create("Ana", new BigDecimal("-0.01")))
                .isInstanceOf(InvalidRequestException.class);
        verify(accountRepository, never()).save(any());
    }

    @Test
    void rejectsInitialBalanceWithMoreThanTwoDecimalPlaces() {
        assertThatThrownBy(() -> accountService.create("Ana", new BigDecimal("10.555")))
                .isInstanceOf(InvalidRequestException.class);
        verify(accountRepository, never()).save(any());
    }

    @Test
    void returnsAccountById() {
        Account account = new Account("Ana", new BigDecimal("1000.00"));
        ReflectionTestUtils.setField(account, "id", 1L);
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account));

        AccountResponse response = accountService.getById(1L);

        assertThat(response).isEqualTo(new AccountResponse(1L, "Ana", new BigDecimal("1000.00")));
    }

    @Test
    void rejectsMissingAccount() {
        when(accountRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.getById(9L))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessage("Conta 9 não encontrada.");
    }

    @Test
    void listsAccountsInRepositoryOrder() {
        Account ana = new Account("Ana", new BigDecimal("10.00"));
        Account bruno = new Account("Bruno", new BigDecimal("20.00"));
        ReflectionTestUtils.setField(ana, "id", 1L);
        ReflectionTestUtils.setField(bruno, "id", 2L);
        when(accountRepository.findAllByOrderByIdAsc()).thenReturn(List.of(ana, bruno));

        assertThat(accountService.list()).extracting(AccountResponse::id).containsExactly(1L, 2L);
    }

    @Test
    void listsNoAccountsWhenTheRepositoryIsEmpty() {
        when(accountRepository.findAllByOrderByIdAsc()).thenReturn(List.of());

        assertThat(accountService.list()).isEmpty();
    }
}
