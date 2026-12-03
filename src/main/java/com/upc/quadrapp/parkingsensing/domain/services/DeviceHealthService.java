package com.upc.quadrapp.parkingsensing.domain.services;

public interface DeviceHealthService {

    /**
     * Marks as UNREACHABLE every device that stopped reporting, opens its incident and announces
     * the space sensors among them. Returns how many devices it marked. System job: it does not
     * check the caller.
     */
    int detectSilentDevices();
}
