package com.upc.quadrapp.parkingsensing.interfaces.scheduling;

import com.upc.quadrapp.parkingsensing.domain.services.DeviceHealthService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Detects the devices that stopped reporting (TS10), every 30 seconds on one replica. */
@Component
public class DeviceHealthScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(DeviceHealthScheduler.class);

    private final DeviceHealthService health;

    public DeviceHealthScheduler(DeviceHealthService health) {
        this.health = health;
    }

    @Scheduled(cron = "20,50 * * * * *")
    @SchedulerLock(name = "device-health-monitor", lockAtMostFor = "PT5M", lockAtLeastFor = "PT5S")
    public void detectSilentDevices() {
        int marked = health.detectSilentDevices();
        if (marked > 0) {
            LOGGER.warn("{} device(s) stopped reporting and are now UNREACHABLE.", marked);
        }
    }
}
