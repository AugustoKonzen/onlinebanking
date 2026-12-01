package com.augustokonzen.onlinebanking.shared;

public class AccountNotFoundException extends RuntimeException {

    public AccountNotFoundException(Long accountId) {
        super("Conta %d não encontrada.".formatted(accountId));
    }
}
