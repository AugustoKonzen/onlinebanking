package com.augustokonzen.onlinebanking.transfer;

import java.math.BigDecimal;
import java.time.Instant;

public record MovementResponse(
        Long id,
        String type,
        BigDecimal amount,
        BigDecimal balanceAfter,
        Long transferId,
        Instant createdAt
) {

    public static MovementResponse from(LedgerEntry entry) {
        return new MovementResponse(
                entry.getId(),
                entry.getEntryType().name(),
                entry.getAmount(),
                entry.getBalanceAfter(),
                entry.getTransferId(),
                entry.getCreatedAt()
        );
    }
}
