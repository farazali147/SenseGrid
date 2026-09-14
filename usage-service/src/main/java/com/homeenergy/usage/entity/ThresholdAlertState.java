package com.homeenergy.usage.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "threshold_alert_state")
public class ThresholdAlertState {

    @Id
    private Long userId;

    private double threshold;

    private boolean active;
}