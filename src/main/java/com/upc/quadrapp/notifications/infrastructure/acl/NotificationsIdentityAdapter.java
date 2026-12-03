package com.upc.quadrapp.notifications.infrastructure.acl;

import com.upc.quadrapp.notifications.application.internal.outboundservices.acl.NotificationsIdentityPort;
import com.upc.quadrapp.iam.interfaces.acl.IamContextFacade;
import org.springframework.stereotype.Component;

/** Anticorruption layer to IAM: the authenticated user. */
@Component
public class NotificationsIdentityAdapter implements NotificationsIdentityPort {

    private final IamContextFacade iam;

    public NotificationsIdentityAdapter(IamContextFacade iam) {
        this.iam = iam;
    }

    @Override
    public CurrentUser currentUser() {
        var user = iam.getCurrentUser();
        return new CurrentUser(user.userId(), user.institutionId(), user.locale(), user.role());
    }
}
