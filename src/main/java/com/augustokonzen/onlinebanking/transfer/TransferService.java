package com.augustokonzen.onlinebanking.transfer;

import com.augustokonzen.onlinebanking.account.Account;
import com.augustokonzen.onlinebanking.account.AccountRepository;
import com.augustokonzen.onlinebanking.shared.AccountNotFoundException;
import com.augustokonzen.onlinebanking.shared.IdempotencyConflictException;
import com.augustokonzen.onlinebanking.shared.InsufficientBalanceException;
import com.augustokonzen.onlinebanking.shared.InvalidRequestException;
import com.augustokonzen.onlinebanking.shared.SameAccountTransferException;
import com.augustokonzen.onlinebanking.shared.TransferNotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class TransferService {

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TransactionTemplate transactionTemplate;

    public TransferService(
            AccountRepository accountRepository,
            TransferRepository transferRepository,
            LedgerEntryRepository ledgerEntryRepository,
            ApplicationEventPublisher eventPublisher,
            PlatformTransactionManager transactionManager) {
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.eventPublisher = eventPublisher;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.transactionTemplate.setTimeout(10);
    }

    public TransferResult transfer(TransferCommand command) {
        String idempotencyKey = normalizeKey(command.idempotencyKey());
        BigDecimal amount = normalizeAmount(command.amount());
        if (command.fromAccountId() == null || command.toAccountId() == null) {
            throw new InvalidRequestException("As contas de origem e destino são obrigatórias.");
        }
        if (command.fromAccountId().equals(command.toAccountId())) {
            throw new SameAccountTransferException();
        }

        TransferCommand normalized = new TransferCommand(
                idempotencyKey, command.fromAccountId(), command.toAccountId(), amount);

        return transferRepository.findByIdempotencyKey(idempotencyKey)
                .map(existing -> replay(existing, normalized))
                .orElseGet(() -> createOrReplayOnConflict(normalized));
    }

    public TransferResponse getById(Long id) {
        return transferRepository.findById(id)
                .map(TransferResponse::from)
                .orElseThrow(() -> new TransferNotFoundException(id));
    }

    private TransferResult createOrReplayOnConflict(TransferCommand command) {
        int attempts = 0;
        while (true) {
            try {
                return transactionTemplate.execute(status -> createTransfer(command));
            } catch (DataIntegrityViolationException exception) {
                return transferRepository.findByIdempotencyKey(command.idempotencyKey())
                        .map(existing -> replay(existing, command))
                        .orElseThrow(() -> exception);
            } catch (TransientDataAccessException exception) {
                if (++attempts >= 3) {
                    throw exception;
                }
            }
        }
    }

    private TransferResult createTransfer(TransferCommand command) {
        long firstId = Math.min(command.fromAccountId(), command.toAccountId());
        long secondId = Math.max(command.fromAccountId(), command.toAccountId());

        // Ordem crescente de id: transferências cruzadas não geram deadlock.
        Account first = accountRepository.findByIdForUpdate(firstId)
                .orElseThrow(() -> new AccountNotFoundException(firstId));
        Account second = accountRepository.findByIdForUpdate(secondId)
                .orElseThrow(() -> new AccountNotFoundException(secondId));

        Account from = first.getId().equals(command.fromAccountId()) ? first : second;
        Account to = first.getId().equals(command.toAccountId()) ? first : second;

        if (from.getBalance().compareTo(command.amount()) < 0) {
            throw new InsufficientBalanceException();
        }

        Transfer transfer = transferRepository.saveAndFlush(new Transfer(
                command.idempotencyKey(),
                command.fromAccountId(),
                command.toAccountId(),
                command.amount()));

        from.setBalance(from.getBalance().subtract(command.amount()));
        to.setBalance(to.getBalance().add(command.amount()));
        accountRepository.save(from);
        accountRepository.save(to);

        List<LedgerEntry> entries = new ArrayList<>(List.of(
                new LedgerEntry(from.getId(), transfer.getId(), EntryType.DEBIT, command.amount(), from.getBalance()),
                new LedgerEntry(to.getId(), transfer.getId(), EntryType.CREDIT, command.amount(), to.getBalance())
        ));
        entries.sort(Comparator.comparing(LedgerEntry::getAccountId));
        ledgerEntryRepository.saveAll(entries);
        ledgerEntryRepository.flush();

        eventPublisher.publishEvent(new TransferCompletedEvent(
                transfer.getId(),
                transfer.getFromAccountId(),
                transfer.getToAccountId(),
                transfer.getAmount()));

        return TransferResult.created(TransferResponse.from(transfer));
    }

    private TransferResult replay(Transfer existing, TransferCommand command) {
        boolean samePayload = existing.getFromAccountId().equals(command.fromAccountId())
                && existing.getToAccountId().equals(command.toAccountId())
                && existing.getAmount().compareTo(command.amount()) == 0;
        if (!samePayload) {
            throw new IdempotencyConflictException();
        }
        return TransferResult.existing(TransferResponse.from(existing));
    }

    private String normalizeKey(String idempotencyKey) {
        String key = idempotencyKey == null ? "" : idempotencyKey.trim();
        if (key.isEmpty() || key.length() > 80) {
            throw new InvalidRequestException(
                    "A chave de idempotência é obrigatória e deve ter no máximo 80 caracteres.");
        }
        return key;
    }

    private BigDecimal normalizeAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidRequestException("O valor deve ser maior que zero e ter no máximo duas casas decimais.");
        }
        try {
            return amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new InvalidRequestException("O valor deve ser maior que zero e ter no máximo duas casas decimais.");
        }
    }
}
