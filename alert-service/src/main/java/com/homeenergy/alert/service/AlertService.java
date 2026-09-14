package com.homeenergy.alert.service;

import com.homeenergy.alert.entity.Alert;
import com.homeenergy.alert.kafka.event.AlertingEvent;
import com.homeenergy.alert.repository.AlertRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Slf4j
@Service
public class AlertService {

    private final EmailService emailService;
        private final AlertRepository alertRepository;

        public AlertService(EmailService emailService, AlertRepository alertRepository) {
        this.emailService = emailService;
                this.alertRepository = alertRepository;
    }

    @KafkaListener(
            topics = "energy-alerts",
            groupId = "alert-service",
            containerFactory = "alertingKafkaListenerContainerFactory"
    )
    public void energyUsageAlertEvent(AlertingEvent alertingEvent) {

        log.info("Received alert event: {}", alertingEvent);

                if (alertingEvent.getEventId() == null || alertingEvent.getEventId().isBlank()) {
                        log.warn("Ignoring alert event without eventId for user {}", alertingEvent.getUserId());
                        return;
                }

                Alert alert = Alert.builder()
                                .eventId(alertingEvent.getEventId())
                                .userId(alertingEvent.getUserId())
                                .createdAt(LocalDateTime.now())
                                .sent(false)
                                .build();

                try {
                        alertRepository.saveAndFlush(alert);
                } catch (DataIntegrityViolationException duplicateEvent) {
                        log.info("Skipping duplicate alert event {}", alertingEvent.getEventId());
                        return;
                }

        String subject =
                "Energy Usage Alert for User "
                        + alertingEvent.getUserId();

        String message =
                "Alert: " + alertingEvent.getMessage()
                        + "\nThreshold: " + alertingEvent.getThreshold()
                        + "\nEnergy Consumed: "
                        + alertingEvent.getEnergyConsumed();

                try {
                        emailService.sendEmail(
                                        alertingEvent.getEmail(),
                                        subject,
                                        message,
                                        alertingEvent.getUserId()
                        );
                        alert.setSent(true);
                } catch (MailException mailException) {
                        log.error("Failed to send email for alert event {}", alertingEvent.getEventId(), mailException);
                }

                alertRepository.save(alert);
    }
}