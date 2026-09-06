package com.homeenergy.device.dto;

import com.homeenergy.device.model.DeviceType;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeviceDto {

    private Long id;
    private String name;
    private DeviceType type;
    private String location;
    private Long userId;
    private String manufacturer;
    private String model;
    private boolean active;
}