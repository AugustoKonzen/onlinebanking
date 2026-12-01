package com.augustokonzen.onlinebanking.transfer;

import com.augustokonzen.onlinebanking.account.AccountRepository;
import com.augustokonzen.onlinebanking.shared.AccountNotFoundException;
import com.augustokonzen.onlinebanking.shared.InvalidRequestException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MovementQueryService {

    private final AccountRepository accountRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    public MovementQueryService(AccountRepository accountRepository, LedgerEntryRepository ledgerEntryRepository) {
        this.accountRepository = accountRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @Transactional(readOnly = true)
    public MovementPageResponse list(Long accountId, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new InvalidRequestException("Paginação inválida. Use page >= 0 e size entre 1 e 100.");
        }
        if (!accountRepository.existsById(accountId)) {
            throw new AccountNotFoundException(accountId);
        }
        Page<LedgerEntry> entries = ledgerEntryRepository.findByAccountIdOrderByCreatedAtDescIdDesc(
                accountId, PageRequest.of(page, size));
        return new MovementPageResponse(
                entries.stream().map(MovementResponse::from).toList(),
                entries.getNumber(),
                entries.getSize(),
                entries.getTotalElements(),
                entries.getTotalPages()
        );
    }
}
