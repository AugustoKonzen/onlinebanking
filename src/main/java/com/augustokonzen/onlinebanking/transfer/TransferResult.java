package com.augustokonzen.onlinebanking.transfer;

public record TransferResult(TransferResponse transfer, boolean created) {

    public static TransferResult created(TransferResponse transfer) {
        return new TransferResult(transfer, true);
    }

    public static TransferResult existing(TransferResponse transfer) {
        return new TransferResult(transfer, false);
    }
}
