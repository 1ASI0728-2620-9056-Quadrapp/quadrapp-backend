package com.upc.quadrapp.analytics.infrastructure.mail.smtp.services;

import com.upc.quadrapp.analytics.application.internal.outboundservices.mail.ReportDeliveryService;
import jakarta.mail.MessagingException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/** Sends the report through the same SMTP server and sender address as the IAM emails. */
@Component
@ConditionalOnProperty(name = "quadrapp.mail.delivery", havingValue = "smtp", matchIfMissing = true)
public class SmtpReportDeliveryService implements ReportDeliveryService {

    private final JavaMailSender sender;
    private final String from;

    public SmtpReportDeliveryService(JavaMailSender sender, @Value("${quadrapp.mail.from}") String from) {
        this.sender = sender;
        this.from = from;
    }

    @Override
    public void send(String email, String fileName, String csv) {
        var message = sender.createMimeMessage();
        try {
            var helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(from);
            helper.setTo(email);
            helper.setSubject("Quadrapp - Reporte de analítica");
            helper.setText("Adjuntamos el reporte de analítica que solicitaste en Quadrapp.");
            helper.addAttachment(fileName, new ByteArrayResource(csv.getBytes(StandardCharsets.UTF_8)),
                    "text/csv; charset=UTF-8");
        } catch (MessagingException failure) {
            throw new MailPreparationException("Could not prepare the report email.", failure);
        }
        sender.send(message);
    }
}
