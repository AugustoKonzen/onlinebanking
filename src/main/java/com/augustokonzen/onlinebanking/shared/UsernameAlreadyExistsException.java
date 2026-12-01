package com.augustokonzen.onlinebanking.shared;

public class UsernameAlreadyExistsException extends RuntimeException {

    public UsernameAlreadyExistsException() {
        super("Já existe um cliente com esse usuário.");
    }
}
