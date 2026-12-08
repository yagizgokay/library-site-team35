package com.team35.library;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.boot.SpringApplication;
import org.springframework.beans.factory.annotation.Value;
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
     *
     * <p>The clock runs in library time ({@code library.time-zone}, Europe/Istanbul, OQ-07), never in the time zone
     * of the machine or container, which is UTC in the Docker image (LIB-69). Every policy takes its zone from here.
     */
    @Bean
    Clock clock(@Value("${library.time-zone}") ZoneId libraryTimeZone) {
        return Clock.system(libraryTimeZone);
    }
}
