package com.augustokonzen.onlinebanking.transfer;

import java.math.BigDecimal;

public record TransferCommand(
        String idempotencyKey,
        Long fromAccountId,
        Long toAccountId,
        BigDecimal amount
) {
}
