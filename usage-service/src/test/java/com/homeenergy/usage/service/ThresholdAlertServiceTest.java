package com.homeenergy.usage.service;

import com.homeenergy.usage.entity.ThresholdAlertState;
import com.homeenergy.usage.repository.ThresholdAlertStateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ThresholdAlertServiceTest {

    @Mock
    private ThresholdAlertStateRepository stateRepository;

    @Mock
    private KafkaTemplate<String, com.homeenergy.usage.kafka.event.AlertingEvent> kafkaTemplate;

    private ThresholdAlertService alertService;

    @BeforeEach
    void setUp() {
        alertService = new ThresholdAlertService(stateRepository, kafkaTemplate);
    }

    @Test
    void doesNotPublishBelowThreshold() {
        ThresholdAlertState state = state(false, 5.0);
        when(stateRepository.findByUserId(1L)).thenReturn(Optional.of(state));

        alertService.evaluate(1L, "user@example.com", 5.0, 4.0);

        verify(kafkaTemplate, never()).send(anyString(), any());
        verify(stateRepository, never()).save(any());
    }

    @Test
    void publishesOnlyOnFirstActiveBreach() {
        ThresholdAlertState state = state(false, 5.0);
        when(stateRepository.findByUserId(1L)).thenReturn(Optional.of(state));

        alertService.evaluate(1L, "user@example.com", 5.0, 6.0);
        state.setActive(true);
        alertService.evaluate(1L, "user@example.com", 5.0, 6.0);

        verify(kafkaTemplate, times(1)).send(eq("energy-alerts"), any());
    }

    @Test
    void resetsBelowThresholdAndAllowsLaterBreach() {
        ThresholdAlertState state = state(false, 5.0);
        when(stateRepository.findByUserId(1L)).thenReturn(Optional.of(state));

        alertService.evaluate(1L, "user@example.com", 5.0, 6.0);
        state.setActive(true);
        alertService.evaluate(1L, "user@example.com", 5.0, 4.0);
        alertService.evaluate(1L, "user@example.com", 5.0, 7.0);

        verify(kafkaTemplate, times(2)).send(eq("energy-alerts"), any());
    }

    private ThresholdAlertState state(boolean active, double threshold) {
        return ThresholdAlertState.builder()
                .userId(1L)
                .active(active)
                .threshold(threshold)
                .build();
    }
}