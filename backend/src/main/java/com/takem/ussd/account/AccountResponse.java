package com.takem.ussd.account;

import java.util.UUID;

public record AccountResponse(
        UUID id,
        String fullName,
        String phoneNumber,
        long balanceXaf,
        String currency
) {
    public static AccountResponse from(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getFullName(),
                account.getPhoneNumber(),
                account.getBalanceXaf(),
                "XAF"
        );
    }
}