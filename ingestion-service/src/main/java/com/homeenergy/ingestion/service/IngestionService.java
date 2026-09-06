package com.homeenergy.ingestion.service;

import com.homeenergy.ingestion.dto.EnergyUsageDto;
import com.homeenergy.ingestion.kafka.event.EnergyUsageEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@Slf4j
public class IngestionService {

    private static final String ENERGY_USAGE_TOPIC = "energy-usage";

    private final KafkaTemplate<String, EnergyUsageEvent> kafkaTemplate;

    public IngestionService(
            KafkaTemplate<String, EnergyUsageEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void ingestEnergyUsage(EnergyUsageDto input) {

        Instant timestamp =
                input.timestamp() != null
                        ? input.timestamp()
                        : Instant.now();

        EnergyUsageEvent event = EnergyUsageEvent.from(
                input.deviceId(),
                input.energyConsumed(),
                timestamp
        );

        kafkaTemplate.send(
                ENERGY_USAGE_TOPIC,
                input.deviceId().toString(),
                event
        );

        log.info(
                "Published energy usage event: eventId={}, deviceId={}, energyConsumed={}",
                event.eventId(),
                event.deviceId(),
                event.energyConsumed()
        );
    }
}