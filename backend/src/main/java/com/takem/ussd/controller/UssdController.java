package com.takem.ussd.controller;

import com.takem.ussd.service.SessionCoordinator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ussd")
@Validated
public class UssdController {

    private final SessionCoordinator ussdService;

    public UssdController(SessionCoordinator ussdService) {
        this.ussdService = ussdService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces = MediaType.TEXT_PLAIN_VALUE)
    public String handleRequest(
            @RequestParam("sessionId") @NotBlank @Size(max = 128) String sessionId,

            @RequestParam("phoneNumber") @NotBlank @Size(max = 20) String phoneNumber,

            @RequestParam("serviceCode") @NotBlank @Size(max = 32) String serviceCode,

            @RequestParam(value = "text", defaultValue = "") @Size(max = 512) String text) {

        return ussdService.handle(sessionId, phoneNumber, serviceCode, text, false);
    }
    @PostMapping(value="/cancel", consumes=MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces=MediaType.TEXT_PLAIN_VALUE)
    public String cancel(
            @RequestParam("sessionId") @NotBlank @Size(max=128) String id,
            @RequestParam("phoneNumber") @NotBlank @Size(max=20) String phone,
            @RequestParam("serviceCode") @NotBlank @Size(max=32) String code) {
        return ussdService.handle(id,phone,code,"",true);
    }
}