package com.takem.ussd.service;

import com.takem.ussd.account.AccountResponse;
import com.takem.ussd.account.AccountService;
import com.takem.ussd.menu.MenuCatalog;
import com.takem.ussd.session.MenuState;
import com.takem.ussd.session.DurableSessionStore;
import com.takem.ussd.purchase.PurchaseService;
import com.takem.ussd.session.UssdSession;

import org.springframework.stereotype.Service;

@Service
public class UssdService {

    private final MenuCatalog menus;
    private final DurableSessionStore sessions;
    private final AccountService accounts;
    private final PurchaseService purchases;

    public UssdService(
            MenuCatalog menus,
            DurableSessionStore sessions,
            AccountService accounts, PurchaseService purchases) {

        this.menus = menus;
        this.sessions = sessions;
        this.accounts = accounts;
        this.purchases = purchases;
    }

    public String handleRequest(
            String sessionId,
            String phoneNumber,
            String serviceCode,
            String text) {

        if (!"*123#".equals(serviceCode)) {
            return "END Unsupported service code.";
        }

        UssdSession session = sessions.find(sessionId).orElse(null);

        // Only an initial request can create a session.
        if (session == null) {
            if (!text.isEmpty()) {
                return "END Session expired or not found. Please dial again.";
            }

            if (purchases.bySession(sessionId).isPresent()) {
                return "END Session has ended. Please use a new session ID.";
            }

            // Verify that the caller has an active PostgreSQL account.
            AccountResponse account = accounts
                    .findActiveByPhoneNumber(phoneNumber)
                    .orElse(null);

            if (account == null) {
                return "END No active demo account exists for this number.";
            }

            String response = "CON " + menus.mainMenu();

            sessions.save(UssdSession.start(
                    sessionId,
                    phoneNumber,
                    serviceCode,
                    response
            ));

            return response;
        }

        // A session remains associated with its original caller and service.
        if (!session.phoneNumber().equals(phoneNumber)
                || !session.serviceCode().equals(serviceCode)) {

            return "END Session details do not match. Please dial again.";
        }

        // Replay the latest response for an identical repeated request.
        // Duplicate requests do not refresh the session expiry.
        if (text.equals(session.lastText())) {
            return session.lastResponse();
        }

        if (session.state() == MenuState.COMPLETED) {
            return session.lastResponse();
        }

        // Accept exactly one new input appended to the previous history.
        String prefix = session.lastText().isEmpty()
                ? ""
                : session.lastText() + "*";

        if (!text.startsWith(prefix)) {
            return "END Invalid input sequence. Please dial again.";
        }

        String input = text.substring(prefix.length());

        if (input.isEmpty() || input.contains("*")) {
            return "END Invalid input sequence. Please dial again.";
        }

        // Returning home clears any pending purchase inputs.
        if ("00".equals(input)) {
            return respond(
                    session,
                    MenuState.MAIN_MENU,
                    "",
                    "",
                    text,
                    "CON " + menus.mainMenu()
            );
        }

        return switch (session.state()) {
            case MAIN_MENU ->
                    handleMainMenu(session, input, text);

            case AIRTIME_RECIPIENT ->
                    handleRecipientMenu(session, input, text);

            case ENTER_PHONE_NUMBER ->
                    handlePhoneNumber(session, input, text);

            case ENTER_AMOUNT ->
                    handleAmount(session, input, text);

            case CONFIRM_PURCHASE ->
                    handleConfirmation(session, input, text);

            case HELP ->
                    handleHelp(session, input, text);

            case COMPLETED ->
                    "END Session has ended. Please dial again.";
        };
    }

    public String cancel(String id, String phone, String code) {
        if (!"*123#".equals(code)) return "END Unsupported service code.";
        var existing = sessions.find(id).orElse(null);
        if(existing != null && (!existing.phoneNumber().equals(phone) || !existing.serviceCode().equals(code)))
            return "END Session details do not match. Please dial again.";
        if(existing != null && existing.state() == MenuState.COMPLETED) return existing.lastResponse();
        if(existing == null) {
            if(accounts.findActiveByPhoneNumber(phone).isEmpty()) return "END No active demo account exists for this number.";
            if(purchases.bySession(id).isPresent()) return "END Session has ended. Please use a new session ID.";
            existing=UssdSession.start(id,phone,code,"");
        }
        return respond(existing,MenuState.COMPLETED,"","",existing.lastText(),"END Session cancelled. No pending purchase will be processed.");
    }

    private String handleMainMenu(
            UssdSession session,
            String input,
            String text) {

        return switch (input) {
            case "1" -> respond(
                    session,
                    MenuState.AIRTIME_RECIPIENT,
                    "",
                    "",
                    text,
                    "CON " + menus.airtimeMenu()
            );

            case "2" -> handleBalance(session, text);

            case "3" -> respond(
                    session,
                    MenuState.HELP,
                    "",
                    "",
                    text,
                    "CON " + menus.helpMenu()
            );

            case "0" -> finish(
                    session,
                    text,
                    "Goodbye."
            );

            default -> repeat(
                    session,
                    text,
                    "CON Invalid option.\n" + menus.mainMenu()
            );
        };
    }

    private String handleBalance(
            UssdSession session,
            String text) {

        AccountResponse account = accounts
                .findActiveByPhoneNumber(session.phoneNumber())
                .orElse(null);

        if (account == null) {
            return finish(
                    session,
                    text,
                    "Account is unavailable or inactive."
            );
        }

        return finish(
                session,
                text,
                """
                Demo account balance
                Name: %s
                Balance: %d %s
                """.formatted(
                        account.fullName(),
                        account.balanceXaf(),
                        account.currency()
                ).strip()
        );
    }

    private String handleRecipientMenu(
            UssdSession session,
            String input,
            String text) {

        return switch (input) {
            case "1" -> respond(
                    session,
                    MenuState.ENTER_AMOUNT,
                    session.phoneNumber(),
                    "",
                    text,
                    "CON " + menus.amountPrompt()
            );

            case "2" -> respond(
                    session,
                    MenuState.ENTER_PHONE_NUMBER,
                    "",
                    "",
                    text,
                    "CON " + menus.numberPrompt()
            );

            default -> repeat(
                    session,
                    text,
                    "CON Invalid option.\n" + menus.airtimeMenu()
            );
        };
    }

    private String handlePhoneNumber(
            UssdSession session,
            String input,
            String text) {

        String number = input.trim();

        if (number.startsWith("+237")) {
            number = number.substring(4);
        } else if (number.startsWith("237")) {
            number = number.substring(3);
        }

        // Demo format validation; this does not verify an active SIM.
        if (!number.matches("6[0-9]{8}")) {
            return repeat(
                    session,
                    text,
                    "CON Invalid number. Enter 9 digits starting with 6.\n"
                            + "00. Main menu"
            );
        }

        return respond(
                session,
                MenuState.ENTER_AMOUNT,
                "+237" + number,
                "",
                text,
                "CON " + menus.amountPrompt()
        );
    }

    private String handleAmount(
            UssdSession session,
            String input,
            String text) {

        // Restrict length before parsing to prevent integer overflow.
        if (!input.matches("[0-9]{1,5}")) {
            return repeat(
                    session,
                    text,
                    "CON Enter a whole amount from 100 to 50000 XAF.\n"
                            + "00. Main menu"
            );
        }

        int amount = Integer.parseInt(input);

        if (amount < 100 || amount > 50000) {
            return repeat(
                    session,
                    text,
                    "CON Amount must be from 100 to 50000 XAF.\n"
                            + "00. Main menu"
            );
        }

        String response = "CON " + menus.confirmation(session.recipient(), amount);

        return respond(
                session,
                MenuState.CONFIRM_PURCHASE,
                session.recipient(),
                Integer.toString(amount),
                text,
                response
        );
    }

    private String handleConfirmation(
            UssdSession session,
            String input,
            String text) {

        return switch (input) {
            case "1" -> {
                String outcome = purchases.purchase(session.sessionId(), session.phoneNumber(), session.recipient(), Long.parseLong(session.amountXaf()));
                yield respond(session, MenuState.COMPLETED, session.recipient(), session.amountXaf(), text, outcome);
            }

            case "2" -> finish(
                    session,
                    text,
                    "Purchase cancelled. No balance was deducted."
            );

            default -> repeat(
                    session,
                    text,
                    """
                    CON Invalid option.
                    Recipient: %s
                    Amount: %s XAF
                    1. Confirm
                    2. Cancel
                    00. Main menu
                    """.formatted(
                            session.recipient(),
                            session.amountXaf()
                    ).strip()
            );
        };
    }

    private String handleHelp(
            UssdSession session,
            String input,
            String text) {

        if ("0".equals(input)) {
            return finish(session, text, "Goodbye.");
        }

        return repeat(
                session,
                text,
                "CON Invalid option.\n" + menus.helpMenu()
        );
    }

    private String finish(
            UssdSession session,
            String text,
            String message) {

        return respond(
                session,
                MenuState.COMPLETED,
                session.recipient(),
                session.amountXaf(),
                text,
                "END " + message
        );
    }

    private String repeat(
            UssdSession session,
            String text,
            String response) {

        return respond(
                session,
                session.state(),
                session.recipient(),
                session.amountXaf(),
                text,
                response
        );
    }

    private String respond(
            UssdSession session,
            MenuState state,
            String recipient,
            String amountXaf,
            String text,
            String response) {

        sessions.save(new UssdSession(
                session.sessionId(),
                session.phoneNumber(),
                session.serviceCode(),
                state,
                recipient,
                amountXaf,
                text,
                response
        ));

        return response;
    }
}