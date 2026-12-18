package com.nexusbank.service;

import com.nexusbank.domain.entity.Transaction;
import com.nexusbank.domain.enums.TraceEventType;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class NotificationAdapter {
    private static final Logger log = LoggerFactory.getLogger(NotificationAdapter.class);
    private final TraceService traceService;

    public NotificationAdapter(TraceService traceService) {
        this.traceService = traceService;
    }

    public void notifyStatus(Transaction tx, String message) {
        log.info("Notification dispatched for tx={} status={} traceId={}", tx.getTxCode(), tx.getStatus(), tx.getTraceId());
        traceService.recordEvent(
                tx,
                TraceEventType.NOTIFICATION_DISPATCHED,
                "notification-adapter@nexusbank.internal",
                "SYSTEM",
                Map.of("channel", "IN_APP", "status", tx.getStatus().name(), "summary", message)
        );
    }
}