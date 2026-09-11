package com.homeenergy.usage.dto;

import com.homeenergy.usage.model.DeviceType;
import lombok.Builder;

@Builder
public record DeviceDto(
        Long id,
        String name,
        DeviceType type,
        String location,
        Long userId,
        String manufacturer,
        String model,
        boolean active,
        Double energyConsumed
) {}