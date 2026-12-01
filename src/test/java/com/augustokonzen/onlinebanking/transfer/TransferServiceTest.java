package com.augustokonzen.onlinebanking.transfer;

import com.augustokonzen.onlinebanking.account.Account;
import com.augustokonzen.onlinebanking.account.AccountRepository;
import com.augustokonzen.onlinebanking.shared.AccountNotFoundException;
import com.augustokonzen.onlinebanking.shared.IdempotencyConflictException;
import com.augustokonzen.onlinebanking.shared.InsufficientBalanceException;
import com.augustokonzen.onlinebanking.shared.InvalidRequestException;
import com.augustokonzen.onlinebanking.shared.SameAccountTransferException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransferRepository transferRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private TransferService transferService;

    @BeforeEach
    void setUp() {
        transferService = new TransferService(
                accountRepository,
                transferRepository,
                ledgerEntryRepository,
                eventPublisher,
                new ImmediateTransactionManager());
    }

    @Test
    void transfersBetweenDistinctAccountsAndRecordsBothEntries() {
        Account ana = account(1L, "1000.00");
        Account bruno = account(2L, "500.00");
        when(transferRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(ana));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(bruno));
        when(transferRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            Transfer transfer = invocation.getArgument(0);
            ReflectionTestUtils.setField(transfer, "id", 99L);
            return transfer;
        });

        TransferResult result = transferService.transfer(
                new TransferCommand("key-1", 2L, 1L, new BigDecimal("100.5")));

        assertThat(result.created()).isTrue();
        assertThat(result.transfer().id()).isEqualTo(99L);
        assertThat(result.transfer().amount()).isEqualByComparingTo("100.50");
        assertThat(bruno.getBalance()).isEqualByComparingTo("399.50");
        assertThat(ana.getBalance()).isEqualByComparingTo("1100.50");

        InOrder locks = inOrder(accountRepository);
        locks.verify(accountRepository).findByIdForUpdate(1L);
        locks.verify(accountRepository).findByIdForUpdate(2L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<LedgerEntry>> entries = ArgumentCaptor.forClass(List.class);
        verify(ledgerEntryRepository).saveAll(entries.capture());
        assertThat(entries.getValue()).hasSize(2);
        assertThat(entries.getValue()).anySatisfy(entry -> {
            assertThat(entry.getEntryType()).isEqualTo(EntryType.DEBIT);
            assertThat(entry.getAccountId()).isEqualTo(2L);
            assertThat(entry.getBalanceAfter()).isEqualByComparingTo("399.50");
        });
        assertThat(entries.getValue()).anySatisfy(entry -> {
            assertThat(entry.getEntryType()).isEqualTo(EntryType.CREDIT);
            assertThat(entry.getAccountId()).isEqualTo(1L);
            assertThat(entry.getBalanceAfter()).isEqualByComparingTo("1100.50");
        });

        ArgumentCaptor<TransferCompletedEvent> event = ArgumentCaptor.forClass(TransferCompletedEvent.class);
        verify(eventPublisher).publishEvent(event.capture());
        assertThat(event.getValue().transferId()).isEqualTo(99L);
        assertThat(event.getValue().fromAccountId()).isEqualTo(2L);
        assertThat(event.getValue().toAccountId()).isEqualTo(1L);
        assertThat(event.getValue().amount()).isEqualByComparingTo("100.50");
    }

    @Test
    void rejectsInsufficientBalance() {
        Account ana = account(1L, "10.00");
        Account bruno = account(2L, "500.00");
        when(transferRepository.findByIdempotencyKey("key-2")).thenReturn(Optional.empty());
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(ana));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(bruno));

        assertThatThrownBy(() -> transferService.transfer(
                new TransferCommand("key-2", 1L, 2L, new BigDecimal("50.00"))))
                .isInstanceOf(InsufficientBalanceException.class);

        assertThat(ana.getBalance()).isEqualByComparingTo("10.00");
        assertThat(bruno.getBalance()).isEqualByComparingTo("500.00");
        verify(transferRepository, never()).saveAndFlush(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void rejectsTransferToTheSameAccount() {
        assertThatThrownBy(() -> transferService.transfer(
                new TransferCommand("key-3", 1L, 1L, new BigDecimal("10.00"))))
                .isInstanceOf(SameAccountTransferException.class);

        verify(accountRepository, never()).findByIdForUpdate(any());
        verify(transferRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsMissingAccount() {
        when(transferRepository.findByIdempotencyKey("key-4")).thenReturn(Optional.empty());
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transferService.transfer(
                new TransferCommand("key-4", 1L, 2L, new BigDecimal("10.00"))))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessage("Conta 1 não encontrada.");

        verify(accountRepository, never()).findByIdForUpdate(2L);
        verify(transferRepository, never()).saveAndFlush(any());
    }

    @Test
    void replaysTransferWhenIdempotencyKeyAndPayloadMatch() {
        Transfer stored = storedTransfer(7L, "key-5", 1L, 2L, "10.00");
        when(transferRepository.findByIdempotencyKey("key-5")).thenReturn(Optional.of(stored));

        TransferResult result = transferService.transfer(
                new TransferCommand(" key-5 ", 1L, 2L, new BigDecimal("10.0")));

        assertThat(result.created()).isFalse();
        assertThat(result.transfer().id()).isEqualTo(7L);
        verify(accountRepository, never()).findByIdForUpdate(any());
        verify(transferRepository, never()).saveAndFlush(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void rejectsReuseOfIdempotencyKeyWithDifferentPayload() {
        Transfer stored = storedTransfer(7L, "key-6", 1L, 2L, "10.00");
        when(transferRepository.findByIdempotencyKey("key-6")).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> transferService.transfer(
                new TransferCommand("key-6", 1L, 2L, new BigDecimal("11.00"))))
                .isInstanceOf(IdempotencyConflictException.class);

        verify(transferRepository, never()).saveAndFlush(any());
    }

    @Test
    void returnsExistingTransferWhenConcurrentInsertHitsUniqueKey() {
        Account ana = account(1L, "1000.00");
        Account bruno = account(2L, "500.00");
        Transfer stored = storedTransfer(8L, "key-7", 1L, 2L, "10.00");
        when(transferRepository.findByIdempotencyKey("key-7"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(stored));
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(ana));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(bruno));
        when(transferRepository.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        TransferResult result = transferService.transfer(
                new TransferCommand("key-7", 1L, 2L, new BigDecimal("10.00")));

        assertThat(result.created()).isFalse();
        assertThat(result.transfer().id()).isEqualTo(8L);
        assertThat(ana.getBalance()).isEqualByComparingTo("1000.00");
        assertThat(bruno.getBalance()).isEqualByComparingTo("500.00");
        verify(ledgerEntryRepository, never()).saveAll(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void rejectsAmountWithMoreThanTwoDecimalPlaces() {
        assertThatThrownBy(() -> transferService.transfer(
                new TransferCommand("key-8", 1L, 2L, new BigDecimal("10.555"))))
                .isInstanceOf(InvalidRequestException.class);

        verify(transferRepository, never()).findByIdempotencyKey(any());
    }

    private Account account(long id, String balance) {
        Account account = new Account("holder", new BigDecimal(balance));
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }

    private Transfer storedTransfer(long id, String key, long from, long to, String amount) {
        Transfer transfer = new Transfer(key, from, to, new BigDecimal(amount));
        ReflectionTestUtils.setField(transfer, "id", id);
        return transfer;
    }

    private static final class ImmediateTransactionManager extends AbstractPlatformTransactionManager {

        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
        }
    }
}
