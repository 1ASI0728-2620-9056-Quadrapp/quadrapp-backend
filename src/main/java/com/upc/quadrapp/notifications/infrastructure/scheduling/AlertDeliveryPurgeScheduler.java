package com.upc.quadrapp.notifications.infrastructure.scheduling;

import com.upc.quadrapp.notifications.domain.services.AlertDispatchService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Deletes the delivery log older than 30 days, once a day on one replica. */
@Component
public class AlertDeliveryPurgeScheduler {

    private final AlertDispatchService dispatch;

    public AlertDeliveryPurgeScheduler(AlertDispatchService dispatch) {
        this.dispatch = dispatch;
    }

    @Scheduled(cron = "0 30 3 * * *")
    @SchedulerLock(name = "alert-delivery-purge", lockAtMostFor = "PT10M", lockAtLeastFor = "PT1M")
    public void purge() {
        dispatch.purgeOldDeliveries();
    }
}
