package com.upc.quadrapp.analytics.domain.model.valueobjects;

/** File format of an exported analytics report. Only {@link #CSV} can be produced for now. */
public enum ReportFormat {
    CSV,
    PDF
}
