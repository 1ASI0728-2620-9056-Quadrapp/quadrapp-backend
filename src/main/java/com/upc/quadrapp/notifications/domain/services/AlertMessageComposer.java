package com.upc.quadrapp.notifications.domain.services;

import com.upc.quadrapp.notifications.domain.model.valueobjects.AlertType;
import com.upc.quadrapp.notifications.domain.model.valueobjects.NotificationLocale;
import com.upc.quadrapp.notifications.domain.model.valueobjects.PushMessage;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

/** Writes the alert texts in the user's language. Only minutes and percentages travel, never a location. */
public class AlertMessageComposer {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_ES = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es"));
    private static final DateTimeFormatter DATE_EN = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH);

    public PushMessage saturation(NotificationLocale locale, Long parkingLotId, String lotName,
                                  LocalDateTime expectedAt, BigDecimal expectedOccupancyPct) {
        String pct = percent(expectedOccupancyPct);
        return switch (locale) {
            case ES_419 -> message(AlertType.SATURATION, parkingLotId, "Estacionamiento casi lleno",
                    lotName + " podría llenarse hacia las " + TIME.format(expectedAt) + " (" + pct + " % previsto).");
            case EN_US -> message(AlertType.SATURATION, parkingLotId, "Parking almost full",
                    lotName + " may fill up around " + TIME.format(expectedAt) + " (" + pct + "% expected).");
        };
    }

    /** {@code probabilityOfSpace} is between 0 and 1. */
    public PushMessage lowArrival(NotificationLocale locale, Long parkingLotId, String lotName, int etaMinutes,
                                  BigDecimal probabilityOfSpace) {
        String pct = percent(probabilityOfSpace.multiply(BigDecimal.valueOf(100)));
        return switch (locale) {
            case ES_419 -> message(AlertType.LOW_ARRIVAL, parkingLotId, "Baja probabilidad de espacio",
                    "Si llegas a " + lotName + " en " + etaMinutes + " min, la probabilidad de encontrar espacio es "
                            + pct + " %.");
            case EN_US -> message(AlertType.LOW_ARRIVAL, parkingLotId, "Low chance of a space",
                    "If you reach " + lotName + " in " + etaMinutes + " min, the chance of finding a space is "
                            + pct + "%.");
        };
    }

    public PushMessage campusEvent(NotificationLocale locale, Long parkingLotId, String lotName,
                                   LocalDateTime startAt, String impact) {
        return switch (locale) {
            case ES_419 -> message(AlertType.CAMPUS_EVENT, parkingLotId, "Evento en el campus",
                    "Un evento de impacto " + impactEs(impact) + " afectará " + lotName + " el "
                            + DATE_ES.format(startAt) + " desde las " + TIME.format(startAt) + ".");
            case EN_US -> message(AlertType.CAMPUS_EVENT, parkingLotId, "Campus event",
                    "An event with " + impact.toLowerCase(Locale.ROOT) + " impact will affect " + lotName + " on "
                            + DATE_EN.format(startAt) + " from " + TIME.format(startAt) + ".");
        };
    }

    private static PushMessage message(AlertType type, Long parkingLotId, String title, String body) {
        return new PushMessage(title, body, Map.of("type", type.name(), "lotId", String.valueOf(parkingLotId)));
    }

    private static String percent(BigDecimal value) {
        return value.setScale(0, RoundingMode.HALF_UP).toPlainString();
    }

    private static String impactEs(String impact) {
        return switch (impact) {
            case "HIGH" -> "alto";
            case "LOW" -> "bajo";
            default -> "medio";
        };
    }
}
