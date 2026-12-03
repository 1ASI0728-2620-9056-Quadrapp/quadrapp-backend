package com.upc.quadrapp.analytics.application.internal.outboundservices.mail;

/** Sends an exported analytics report to the person who requested it. */
public interface ReportDeliveryService {

    /**
     * Emails the report as a CSV attachment.
     *
     * @param email    recipient address
     * @param fileName name of the attachment, ending in {@code .csv}
     * @param csv      UTF-8 content of the attachment
     */
    void send(String email, String fileName, String csv);
}
