package com.takem.ussd.account;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class AccountService {

    private final AccountRepository accounts;

    public AccountService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    public List<AccountResponse> listActiveAccounts() {
        return accounts.findByActiveTrueOrderByFullNameAsc()
                .stream()
                .map(AccountResponse::from)
                .toList();
    }

    public AccountResponse getActiveAccount(UUID id) {
        Account account = accounts.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Active demo account not found"));

        return AccountResponse.from(account);
    }

    public Optional<AccountResponse> findActiveByPhoneNumber(
            String phoneNumber) {

        return accounts.findByPhoneNumberAndActiveTrue(phoneNumber)
                .map(AccountResponse::from);
    }
}