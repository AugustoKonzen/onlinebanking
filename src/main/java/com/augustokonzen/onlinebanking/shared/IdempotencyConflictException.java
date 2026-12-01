package com.augustokonzen.onlinebanking.shared;

public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException() {
        super("A chave de idempotência já foi usada com outros dados de transferência.");
    }
}
