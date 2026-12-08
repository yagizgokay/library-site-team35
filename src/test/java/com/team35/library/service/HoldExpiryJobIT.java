package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;

/** LIB-37: the scheduled hold expiry is on by configuration (SR-09); the long interval keeps it from running during the test. */
@SpringBootTest(properties = {"library.hold-expiry.enabled=true", "library.hold-expiry.initial-delay=PT24H"})
class HoldExpiryJobIT {

    @Autowired
    private ApplicationContext context;

    @Test
    void theHoldExpiryJobIsScheduledWhenEnabled() {
        assertThat(context.getBeansOfType(HoldExpiryJob.class)).hasSize(1);
        assertThat(context.getBean(ScheduledAnnotationBeanPostProcessor.class).getScheduledTasks())
                .anySatisfy(task -> assertThat(task.getTask().toString()).contains("HoldExpiryJob.expireHolds"));
    }
}
