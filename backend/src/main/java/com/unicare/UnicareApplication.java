package com.unicare;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class UnicareApplication {

    public static void main(String[] args) {
        SpringApplication.run(UnicareApplication.class, args);
    }

}
