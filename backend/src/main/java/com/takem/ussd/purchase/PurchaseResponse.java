package com.takem.ussd.purchase;

import java.time.Instant;
import java.util.UUID;

public record PurchaseResponse(UUID reference, UUID accountId, String recipientPhone,
        long amountXaf, String status, long balanceAfterXaf, String responseText, Instant createdAt) {}
