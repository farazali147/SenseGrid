package com.homeenergy.alert.service;

import com.homeenergy.alert.kafka.event.AlertingEvent;
import com.homeenergy.alert.repository.AlertRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlertServiceTest {

    @Mock
    private EmailService emailService;

    @Mock
    private AlertRepository alertRepository;

    @InjectMocks
    private AlertService alertService;

    @Test
    void duplicateEventIsNotEmailedAgain() {
        AlertingEvent event = event("event-1");
        when(alertRepository.saveAndFlush(any())).thenThrow(
                new org.springframework.dao.DataIntegrityViolationException("duplicate"));

        alertService.energyUsageAlertEvent(event);

        verify(emailService, never()).sendEmail(any(), any(), any(), any());
    }

    @Test
    void newEventIsEmailedAndRecorded() {
        AlertingEvent event = event("event-1");

        alertService.energyUsageAlertEvent(event);

        verify(emailService).sendEmail(any(), any(), any(), any());
        verify(alertRepository).saveAndFlush(any());
        verify(alertRepository).save(any());
    }

    private AlertingEvent event(String eventId) {
        return AlertingEvent.builder()
                .eventId(eventId)
                .userId(1L)
                .email("user@example.com")
                .message("threshold exceeded")
                .threshold(5.0)
                .energyConsumed(6.0)
                .build();
    }
}