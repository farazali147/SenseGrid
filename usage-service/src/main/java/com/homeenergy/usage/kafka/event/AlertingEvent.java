package com.homeenergy.usage.kafka.event;

import lombok.Builder;

@Builder
public record AlertingEvent(
        String eventId,
        Long userId,
        String message,
        double threshold,
        double energyConsumed,
        String email
) {
}