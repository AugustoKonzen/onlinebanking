package com.augustokonzen.onlinebanking.transfer;

import java.math.BigDecimal;

public record TransferCompletedEvent(
        Long transferId,
        Long fromAccountId,
        Long toAccountId,
        BigDecimal amount
) {
}
