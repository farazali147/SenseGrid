package com.homeenergy.usage.service;

import com.homeenergy.usage.entity.ThresholdAlertState;
import com.homeenergy.usage.kafka.event.AlertingEvent;
import com.homeenergy.usage.repository.ThresholdAlertStateRepository;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ThresholdAlertService {

    private final ThresholdAlertStateRepository stateRepository;
    private final KafkaTemplate<String, AlertingEvent> kafkaTemplate;

    public ThresholdAlertService(
            ThresholdAlertStateRepository stateRepository,
            KafkaTemplate<String, AlertingEvent> kafkaTemplate) {
        this.stateRepository = stateRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Transactional
    public void evaluate(
            Long userId,
            String email,
            double threshold,
            double energyConsumed) {

        stateRepository.insertIfAbsent(userId, threshold);
        ThresholdAlertState state = stateRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException(
                        "Alert state was not created for user " + userId));

        if (energyConsumed <= threshold) {
            if (state.isActive()) {
                state.setActive(false);
                stateRepository.save(state);
            }
            return;
        }

        boolean newBreach = !state.isActive()
                || Double.compare(state.getThreshold(), threshold) != 0;
        if (!newBreach) {
            return;
        }

        state.setActive(true);
        state.setThreshold(threshold);
        stateRepository.saveAndFlush(state);

        kafkaTemplate.send(
                "energy-alerts",
                AlertingEvent.builder()
                        .eventId(UUID.randomUUID().toString())
                        .userId(userId)
                        .message("Energy consumption threshold exceeded")
                        .threshold(threshold)
                        .energyConsumed(energyConsumed)
                        .email(email)
                        .build());
    }
}