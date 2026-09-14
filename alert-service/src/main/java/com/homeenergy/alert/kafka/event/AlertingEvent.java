package com.homeenergy.alert.kafka.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AlertingEvent {

    private String eventId;
    private Long userId;
    private String message;
    private double threshold;
    private double energyConsumed;
    private String email;
}