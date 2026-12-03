package com.upc.quadrapp.analytics.domain.services;

import com.upc.quadrapp.analytics.domain.model.commands.ExportAnalyticsReportCommand;

/** Exports analytics reports for the parking staff of an institution (roles ADMIN and OPERATOR). */
public interface AnalyticsReportCommandService {

    /**
     * Builds the report and emails it to the authenticated user.
     *
     * @return the email address the report was sent to
     */
    String handle(ExportAnalyticsReportCommand command);
}
