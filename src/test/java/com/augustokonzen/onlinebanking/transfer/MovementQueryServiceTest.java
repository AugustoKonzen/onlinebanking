package com.augustokonzen.onlinebanking.transfer;

import com.augustokonzen.onlinebanking.account.AccountRepository;
import com.augustokonzen.onlinebanking.shared.AccountNotFoundException;
import com.augustokonzen.onlinebanking.shared.InvalidRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MovementQueryServiceTest {

    private AccountRepository accountRepository;
    private LedgerEntryRepository ledgerEntryRepository;
    private MovementQueryService movementQueryService;

    @BeforeEach
    void setUp() {
        accountRepository = mock(AccountRepository.class);
        ledgerEntryRepository = mock(LedgerEntryRepository.class);
        movementQueryService = new MovementQueryService(accountRepository, ledgerEntryRepository);
    }

    @Test
    void returnsTheAccountStatement() {
        LedgerEntry entry = new LedgerEntry(1L, 8L, EntryType.DEBIT, new BigDecimal("25.00"), new BigDecimal("975.00"));
        ReflectionTestUtils.setField(entry, "id", 3L);
        ReflectionTestUtils.setField(entry, "createdAt", Instant.parse("2026-12-01T15:00:00Z"));
        when(accountRepository.existsById(1L)).thenReturn(true);
        when(ledgerEntryRepository.findByAccountIdOrderByCreatedAtDescIdDesc(eq(1L), any()))
                .thenReturn(new PageImpl<>(List.of(entry), PageRequest.of(0, 20), 1));

        MovementPageResponse response = movementQueryService.list(1L, 0, 20);

        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(20);
        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.totalPages()).isEqualTo(1);
        assertThat(response.content()).containsExactly(new MovementResponse(
                3L, "DEBIT", new BigDecimal("25.00"), new BigDecimal("975.00"), 8L,
                Instant.parse("2026-12-01T15:00:00Z")));
    }

    @Test
    void returnsAnEmptyStatement() {
        when(accountRepository.existsById(1L)).thenReturn(true);
        when(ledgerEntryRepository.findByAccountIdOrderByCreatedAtDescIdDesc(eq(1L), any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        MovementPageResponse response = movementQueryService.list(1L, 0, 20);

        assertThat(response.content()).isEmpty();
        assertThat(response.totalElements()).isZero();
    }

    @Test
    void acceptsTheSmallestAndLargestPageSize() {
        when(accountRepository.existsById(1L)).thenReturn(true);
        when(ledgerEntryRepository.findByAccountIdOrderByCreatedAtDescIdDesc(eq(1L), any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 1), 0));

        movementQueryService.list(1L, 0, 1);
        movementQueryService.list(1L, 0, 100);

        verify(ledgerEntryRepository).findByAccountIdOrderByCreatedAtDescIdDesc(1L, PageRequest.of(0, 1));
        verify(ledgerEntryRepository).findByAccountIdOrderByCreatedAtDescIdDesc(1L, PageRequest.of(0, 100));
    }

    @Test
    void rejectsANegativePage() {
        assertThatThrownBy(() -> movementQueryService.list(1L, -1, 20))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("Paginação inválida. Use page >= 0 e size entre 1 e 100.");
        verify(accountRepository, never()).existsById(any());
    }

    @Test
    void rejectsAPageSizeBelowOne() {
        assertThatThrownBy(() -> movementQueryService.list(1L, 0, 0))
                .isInstanceOf(InvalidRequestException.class);
        verify(accountRepository, never()).existsById(any());
    }

    @Test
    void rejectsAPageSizeAboveOneHundred() {
        assertThatThrownBy(() -> movementQueryService.list(1L, 0, 101))
                .isInstanceOf(InvalidRequestException.class);
        verify(ledgerEntryRepository, never()).findByAccountIdOrderByCreatedAtDescIdDesc(any(), any(Pageable.class));
    }

    @Test
    void rejectsTheStatementOfAMissingAccount() {
        when(accountRepository.existsById(9L)).thenReturn(false);

        assertThatThrownBy(() -> movementQueryService.list(9L, 0, 20))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessage("Conta 9 não encontrada.");
        verify(ledgerEntryRepository, never()).findByAccountIdOrderByCreatedAtDescIdDesc(any(), any(Pageable.class));
    }
}
