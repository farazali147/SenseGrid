package com.homeenergy.ingestion.kafka.event;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record EnergyUsageEvent(

        String eventId,

        Long deviceId,

        double energyConsumed,

        @JsonFormat(shape = JsonFormat.Shape.STRING)
        Instant timestamp

) {

    public static EnergyUsageEvent from(
            Long deviceId,
    double energyConsumed,
    Instant timestamp) {

        return EnergyUsageEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .deviceId(deviceId)
                .energyConsumed(energyConsumed)
                .timestamp(timestamp)
                .build();
    }
}