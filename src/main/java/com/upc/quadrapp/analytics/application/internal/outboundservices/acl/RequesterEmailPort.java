package com.upc.quadrapp.analytics.application.internal.outboundservices.acl;

/** The email address of the authenticated user, as seen by Analytics. */
public interface RequesterEmailPort {

    /** The email address the authenticated user signed in with. */
    String currentUserEmail();
}
