package com.augustokonzen.onlinebanking.shared;

public class TransferNotFoundException extends RuntimeException {

    public TransferNotFoundException(Long transferId) {
        super("Transferência %d não encontrada.".formatted(transferId));
    }
}
