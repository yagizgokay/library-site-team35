package com.team35.library;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class LibrarySiteApplication {

    public static void main(String[] args) {
        SpringApplication.run(LibrarySiteApplication.class, args);
    }

    /**
     * Business rules must read time only from this Clock, so tests can use a fixed clock
     * (Clock.fixed(...)) to check due dates, hold windows and deadline boundaries exactly.
     */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
