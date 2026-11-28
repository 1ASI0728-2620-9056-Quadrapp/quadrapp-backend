package com.upc.quadrapp.notifications.interfaces.rest.resources;

import java.util.List;

/** Validated by the domain, which answers 400 naming the field. */
public record CreateAlertSubscriptionResource(Long lotId, List<Integer> days, String from, String to) {}
