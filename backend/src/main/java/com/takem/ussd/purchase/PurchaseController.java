package com.takem.ussd.purchase;

import java.util.List;
import java.util.UUID;
import com.takem.ussd.account.AccountService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/demo/accounts/{id}/purchases")
public class PurchaseController {
    private final PurchaseService purchases;
    private final AccountService accounts;
    public PurchaseController(PurchaseService purchases, AccountService accounts) { this.purchases=purchases; this.accounts=accounts; }
    @GetMapping
    public ResponseEntity<List<PurchaseResponse>> list(@PathVariable UUID id) {
        accounts.getActiveAccount(id);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(purchases.latest(id));
    }
}
