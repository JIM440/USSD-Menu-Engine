package com.takem.ussd;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
public class UssdApplication {

	public static void main(String[] args) {
		SpringApplication.run(UssdApplication.class, args);
	}

}
