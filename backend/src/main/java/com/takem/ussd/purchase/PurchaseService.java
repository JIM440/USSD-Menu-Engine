package com.takem.ussd.purchase;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PurchaseService {
    private final JdbcTemplate db;
    public PurchaseService(JdbcTemplate db) { this.db = db; }

    private static final org.springframework.jdbc.core.RowMapper<PurchaseResponse> ROW = (rs, n) ->
        new PurchaseResponse(rs.getObject("id", UUID.class), rs.getObject("account_id", UUID.class),
            rs.getString("recipient_phone"), rs.getLong("amount_xaf"), rs.getString("status"),
            rs.getLong("balance_after_xaf"), rs.getString("response_text"), rs.getTimestamp("created_at").toInstant());

    public List<PurchaseResponse> latest(UUID accountId) {
        return db.query("SELECT * FROM airtime_purchases WHERE account_id=? ORDER BY created_at DESC, id DESC LIMIT 20", ROW, accountId);
    }
    public Optional<PurchaseResponse> bySession(String sessionId) {
        return db.query("SELECT * FROM airtime_purchases WHERE idempotency_key=?", ROW, "ussd:" + sessionId).stream().findFirst();
    }

    // The caller holds the per-session transaction lock. The account row lock also
    // serializes different sessions spending from the same account.
    @Transactional(propagation = Propagation.MANDATORY)
    public String purchase(String sessionId, String caller, String recipient, long amount) {
        if (amount < 100 || amount > 50000 || !recipient.matches("\\+2376[0-9]{8}"))
            throw new IllegalArgumentException("Invalid purchase details");
        var previous = bySession(sessionId);
        if (previous.isPresent()) return previous.get().responseText();
        var accounts = db.queryForList("SELECT id,balance_xaf FROM accounts WHERE phone_number=? AND active=true FOR UPDATE", caller);
        if (accounts.isEmpty()) return "END Account unavailable. No balance was deducted.";
        var account = accounts.getFirst();
        UUID id = UUID.randomUUID();
        long balance = ((Number)account.get("balance_xaf")).longValue();
        boolean success = balance >= amount;
        long after = success ? balance - amount : balance;
        String status = success ? "SUCCEEDED" : "INSUFFICIENT_FUNDS";
        String response = success
            ? "END Simulated purchase successful\nRecipient: " + recipient + "\nAmount: " + amount + " XAF\nRemaining balance: " + after + " XAF\nReference: " + id
            : "END Insufficient funds\nBalance: " + balance + " XAF\nNo balance was deducted.\nReference: " + id;
        if (success) db.update("UPDATE accounts SET balance_xaf=? WHERE id=?", after, account.get("id"));
        db.update("INSERT INTO airtime_purchases(id,account_id,idempotency_key,recipient_phone,amount_xaf,status,balance_after_xaf,response_text) VALUES (?,?,?,?,?,?,?,?)",
            id, account.get("id"), "ussd:" + sessionId, recipient, amount, status, after, response);
        return response;
    }
}
