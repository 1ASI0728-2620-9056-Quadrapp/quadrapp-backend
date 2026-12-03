package com.upc.quadrapp.analytics.interfaces.rest.resources;

/** Where the report was sent, masked so the answer does not reveal the full address. */
public record ReportDeliveryResource(String sentTo) {

    public static ReportDeliveryResource from(String email) {
        return new ReportDeliveryResource(mask(email));
    }

    /** {@code piero@upc.edu.pe} becomes {@code p***@upc.edu.pe}. */
    static String mask(String email) {
        int at = email.lastIndexOf('@');
        if (at <= 0) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
