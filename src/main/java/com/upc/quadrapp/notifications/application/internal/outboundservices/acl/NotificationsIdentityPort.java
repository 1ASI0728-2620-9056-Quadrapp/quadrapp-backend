package com.upc.quadrapp.notifications.application.internal.outboundservices.acl;

/** The authenticated user, as Notifications needs it. */
public interface NotificationsIdentityPort {

    CurrentUser currentUser();

    /** {@code locale} is the IAM language tag of the user (en-US or es-419); {@code role} its IAM role. */
    record CurrentUser(Long userId, Long institutionId, String locale, String role) {}
}
