package com.augustokonzen.onlinebanking.shared;

public class InsufficientBalanceException extends RuntimeException {

    public InsufficientBalanceException() {
        super("Saldo insuficiente para a transferência.");
    }
}
