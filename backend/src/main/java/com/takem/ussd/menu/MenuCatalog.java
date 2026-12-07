package com.takem.ussd.menu;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class MenuCatalog {

    private final String mainMenu;
    private final String airtimeMenu;
    private final String helpMenu;
    private final String numberPrompt;
    private final String amountPrompt;
    private final String confirmation;

    public MenuCatalog() throws IOException {
        mainMenu = load("main");
        airtimeMenu = load("airtime");
        helpMenu = load("help");
        numberPrompt = load("number");
        amountPrompt = load("amount");
        confirmation = load("confirmation");
    }

    public String mainMenu() {
        return mainMenu;
    }

    public String airtimeMenu() {
        return airtimeMenu;
    }

    public String helpMenu() {
        return helpMenu;
    }
    public String numberPrompt() { return numberPrompt; }
    public String amountPrompt() { return amountPrompt; }
    public String confirmation(String recipient, int amount) { return confirmation.formatted(recipient, amount); }

    private String load(String name) throws IOException {
        ClassPathResource resource = new ClassPathResource("menus/" + name + ".txt");

        try (InputStream input = resource.getInputStream()) {
            return new String(
                    input.readAllBytes(),
                    StandardCharsets.UTF_8).strip();
        }
    }
}
