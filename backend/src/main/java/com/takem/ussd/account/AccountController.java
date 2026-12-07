package com.takem.ussd.account;

import java.util.List;
import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/demo/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    public ResponseEntity<List<AccountResponse>> listAccounts() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(accountService.listActiveAccounts());
    }

    @GetMapping("/{id}")
    public ResponseEntity<AccountResponse> getAccount(
            @PathVariable("id") UUID id) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(accountService.getActiveAccount(id));
    }
}