package com.nexusbank.service;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Collects Kameti dues on their due date. Each group runs in its own database transaction. */
@Component
@EnableScheduling
public class KametiScheduler {
    private static final Logger log = LoggerFactory.getLogger(KametiScheduler.class);
    private final KametiService kametiService;

    public KametiScheduler(KametiService kametiService) {
        this.kametiService = kametiService;
    }

    /** Also runs at startup, to catch up on any run missed while the server was down. */
    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "${nexusbank.kameti.collection-cron:0 5 0 * * *}")
    public void collectDueContributions() {
        for (UUID circleId : kametiService.activeCircleIds()) {
            try {
                kametiService.processDueCycle(circleId);
            } catch (RuntimeException ex) {
                log.error("Kameti collection failed for circle {}", circleId, ex);
            }
        }
    }
}
