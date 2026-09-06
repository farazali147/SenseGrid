package com.homeenergy.device.service;

import com.homeenergy.device.dto.DeviceDto;
import com.homeenergy.device.entity.Device;
import com.homeenergy.device.exception.DeviceNotFoundException;
import com.homeenergy.device.repository.DeviceRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DeviceService {

    private final DeviceRepository deviceRepository;

    public DeviceService(DeviceRepository deviceRepository) {
        this.deviceRepository = deviceRepository;
    }

    public DeviceDto createDevice(DeviceDto input) {

        Device device = Device.builder()
                .name(input.getName())
                .type(input.getType())
                .location(input.getLocation())
                .userId(input.getUserId())
                .manufacturer(input.getManufacturer())
                .model(input.getModel())
                .active(input.isActive())
                .build();

        Device saved = deviceRepository.save(device);

        return toDto(saved);
    }

    public DeviceDto getDeviceById(Long id) {

        Device device = deviceRepository.findById(id)
                .orElseThrow(() -> new DeviceNotFoundException(id));

        return toDto(device);
    }

    public List<DeviceDto> getAllDevices() {

        return deviceRepository.findAll()
                .stream()
                .map(this::toDto)
                .toList();
    }

    public List<DeviceDto> getAllDevicesByUserId(Long userId) {

        return deviceRepository.findAllByUserId(userId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    public DeviceDto updateDevice(Long id, DeviceDto input) {

        Device device = deviceRepository.findById(id)
                .orElseThrow(() -> new DeviceNotFoundException(id));

        device.setName(input.getName());
        device.setType(input.getType());
        device.setLocation(input.getLocation());
        device.setUserId(input.getUserId());
        device.setManufacturer(input.getManufacturer());
        device.setModel(input.getModel());
        device.setActive(input.isActive());

        Device updated = deviceRepository.save(device);

        return toDto(updated);
    }

    public void deleteDevice(Long id) {

        Device device = deviceRepository.findById(id)
                .orElseThrow(() -> new DeviceNotFoundException(id));

        deviceRepository.delete(device);
    }

    private DeviceDto toDto(Device device) {

        return DeviceDto.builder()
                .id(device.getId())
                .name(device.getName())
                .type(device.getType())
                .location(device.getLocation())
                .userId(device.getUserId())
                .manufacturer(device.getManufacturer())
                .model(device.getModel())
                .active(device.isActive())
                .build();
    }
}