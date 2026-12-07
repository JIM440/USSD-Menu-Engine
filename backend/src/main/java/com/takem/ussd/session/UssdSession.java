package com.takem.ussd.session;

public record UssdSession(
        String sessionId,
        String phoneNumber,
        String serviceCode,
        MenuState state,
        String recipient,
        String amountXaf,
        String lastText,
        String lastResponse) {
    public static UssdSession start(
            String sessionId,
            String phoneNumber,
            String serviceCode,
            String welcomeResponse) {

        return new UssdSession(
                sessionId,
                phoneNumber,
                serviceCode,
                MenuState.MAIN_MENU,
                "",
                "",
                "",
                welcomeResponse);
    }
}