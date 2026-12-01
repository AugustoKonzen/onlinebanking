package com.augustokonzen.onlinebanking.account;

public record AccountDirectoryResponse(Long id, String name) {

    public static AccountDirectoryResponse from(AccountResponse account) {
        return new AccountDirectoryResponse(account.id(), account.name());
    }
}
