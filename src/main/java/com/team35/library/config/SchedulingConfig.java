package com.team35.library.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Turns on scheduled jobs, at present only hold expiry (LIB-37); off when {@code library.hold-expiry.enabled=false}. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "library.hold-expiry.enabled", havingValue = "true", matchIfMissing = true)
class SchedulingConfig {
}
