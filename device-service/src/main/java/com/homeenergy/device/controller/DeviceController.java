package com.homeenergy.device.controller;

import com.homeenergy.device.dto.DeviceDto;
import com.homeenergy.device.service.DeviceService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/device")
public class DeviceController {

    private final DeviceService deviceService;

    public DeviceController(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @PostMapping
    public ResponseEntity<DeviceDto> createDevice(
            @RequestBody DeviceDto deviceDto) {

        DeviceDto createdDevice =
                deviceService.createDevice(deviceDto);

        return new ResponseEntity<>(
                createdDevice,
                HttpStatus.CREATED
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<DeviceDto> getDeviceById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                deviceService.getDeviceById(id)
        );
    }

    @GetMapping
    public ResponseEntity<List<DeviceDto>> getAllDevices() {

        return ResponseEntity.ok(
                deviceService.getAllDevices()
        );
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<DeviceDto>> getAllDevicesByUserId(
            @PathVariable Long userId) {

        return ResponseEntity.ok(
                deviceService.getAllDevicesByUserId(userId)
        );
    }

    @PutMapping("/{id}")
    public ResponseEntity<DeviceDto> updateDevice(
            @PathVariable Long id,
            @RequestBody DeviceDto deviceDto) {

        return ResponseEntity.ok(
                deviceService.updateDevice(id, deviceDto)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDevice(
            @PathVariable Long id) {

        deviceService.deleteDevice(id);

        return ResponseEntity.noContent().build();
    }
}