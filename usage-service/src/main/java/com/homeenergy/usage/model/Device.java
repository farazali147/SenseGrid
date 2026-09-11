package com.homeenergy.usage.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Device {

    private Long id;
    private String name;
    private DeviceType type;
    private String location;
    private Long userId;
    private double energyConsumed;
}