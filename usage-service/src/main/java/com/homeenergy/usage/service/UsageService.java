package com.homeenergy.usage.service;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.QueryApi;
import com.influxdb.client.domain.WritePrecision;
import com.influxdb.client.write.Point;
import com.influxdb.query.FluxRecord;
import com.influxdb.query.FluxTable;
import com.homeenergy.usage.client.DeviceClient;
import com.homeenergy.usage.client.UserClient;
import com.homeenergy.usage.dto.DeviceDto;
import com.homeenergy.usage.dto.UsageDto;
import com.homeenergy.usage.dto.UserDto;
import com.homeenergy.usage.kafka.event.AlertingEvent;
import com.homeenergy.usage.kafka.event.EnergyUsageEvent;
import com.homeenergy.usage.model.Device;
import com.homeenergy.usage.model.DeviceEnergy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@Slf4j
public class UsageService {

    private final InfluxDBClient influxDBClient;
    private final DeviceClient deviceClient;
    private final UserClient userClient;
    private final KafkaTemplate<String, AlertingEvent> kafkaTemplate;

    @Value("${influx.bucket}")
    private String influxBucket;

    @Value("${influx.org}")
    private String influxOrg;

    public UsageService(
            InfluxDBClient influxDBClient,
            DeviceClient deviceClient,
            UserClient userClient,
            KafkaTemplate<String, AlertingEvent> kafkaTemplate) {

        this.influxDBClient = influxDBClient;
        this.deviceClient = deviceClient;
        this.userClient = userClient;
        this.kafkaTemplate = kafkaTemplate;
    }

    @KafkaListener(
            topics = "energy-usage",
            groupId = "usage-service",
            containerFactory = "energyUsageKafkaListenerContainerFactory"
    )
    public void energyUsageEvent(EnergyUsageEvent energyUsageEvent) {

        log.info("Received energy usage event: {}", energyUsageEvent);

        Point point = Point.measurement("energy_usage")
                .addTag(
                        "deviceId",
                        String.valueOf(energyUsageEvent.deviceId())
                )
                .addField(
                        "energyConsumed",
                        energyUsageEvent.energyConsumed()
                )
                .time(
                        energyUsageEvent.timestamp(),
                        WritePrecision.MS
                );

        influxDBClient
                .getWriteApiBlocking()
                .writePoint(influxBucket, influxOrg, point);
    }

    @Scheduled(cron = "*/10 * * * * *")
    public void aggregateDeviceEnergyUsage() {

        final Instant now = Instant.now();
        final Instant oneHourAgo = now.minusSeconds(3600);

        String fluxQuery = String.format("""
                from(bucket: "%s")
                  |> range(start: time(v: "%s"), stop: time(v: "%s"))
                  |> filter(fn: (r) => r["_measurement"] == "energy_usage")
                  |> filter(fn: (r) => r["_field"] == "energyConsumed")
                  |> group(columns: ["deviceId"])
                  |> sum(column: "_value")
                """,
                influxBucket,
                oneHourAgo,
                now
        );

        QueryApi queryApi = influxDBClient.getQueryApi();

        List<FluxTable> tables =
                queryApi.query(fluxQuery, influxOrg);

        List<DeviceEnergy> deviceEnergies = new ArrayList<>();

        for (FluxTable table : tables) {

            for (FluxRecord record : table.getRecords()) {

                String deviceIdStr =
                        String.valueOf(record.getValueByKey("deviceId"));

                double energyConsumed =
                        record.getValueByKey("_value") instanceof Number
                                ? ((Number) record.getValueByKey("_value")).doubleValue()
                                : 0.0;

                deviceEnergies.add(
                        DeviceEnergy.builder()
                                .deviceId(Long.valueOf(deviceIdStr))
                                .energyConsumed(energyConsumed)
                                .build()
                );
            }
        }

        log.info(
                "Aggregated device energies over past hour: {}",
                deviceEnergies
        );

        for (DeviceEnergy deviceEnergy : deviceEnergies) {

            try {

                DeviceDto deviceResponse =
                        deviceClient.getDeviceById(
                                deviceEnergy.getDeviceId()
                        );

                if (deviceResponse == null ||
                        deviceResponse.id() == null) {

                    log.warn(
                            "Device not found for ID: {}",
                            deviceEnergy.getDeviceId()
                    );

                    continue;
                }

                deviceEnergy.setUserId(deviceResponse.userId());

            } catch (Exception e) {

                log.warn(
                        "Failed to fetch device for ID: {}",
                        deviceEnergy.getDeviceId(),
                        e
                );
            }
        }

        deviceEnergies.removeIf(
                deviceEnergy -> deviceEnergy.getUserId() == null
        );

        Map<Long, List<DeviceEnergy>> userDeviceEnergyMap =
                deviceEnergies.stream()
                        .collect(
                                Collectors.groupingBy(
                                        DeviceEnergy::getUserId
                                )
                        );

        List<Long> userIds =
                new ArrayList<>(userDeviceEnergyMap.keySet());

        Map<Long, Double> userThresholdMap = new HashMap<>();
        Map<Long, String> userEmailMap = new HashMap<>();

        for (Long userId : userIds) {

            try {

                UserDto user =
                        userClient.getUserById(userId);

                if (user == null ||
                        user.id() == null ||
                        !user.alerting()) {

                    log.warn(
                            "User not found or alerting disabled for ID: {}",
                            userId
                    );

                    continue;
                }

                userThresholdMap.put(
                        userId,
                        user.energyAlertingThreshold()
                );

                userEmailMap.put(
                        userId,
                        user.email()
                );

            } catch (Exception e) {

                log.warn(
                        "Failed to fetch user for ID: {}",
                        userId,
                        e
                );
            }
        }

        for (Long userId : userThresholdMap.keySet()) {

            Double threshold =
                    userThresholdMap.get(userId);

            List<DeviceEnergy> devices =
                    userDeviceEnergyMap.get(userId);

            double totalConsumption =
                    devices.stream()
                            .mapToDouble(DeviceEnergy::getEnergyConsumed)
                            .sum();

            if (totalConsumption > threshold) {

                log.info(
                        "ALERT: User {} exceeded threshold. Consumption={}, Threshold={}",
                        userId,
                        totalConsumption,
                        threshold
                );

                AlertingEvent alertingEvent =
                        AlertingEvent.builder()
                                .userId(userId)
                                .message(
                                        "Energy consumption threshold exceeded"
                                )
                                .threshold(threshold)
                                .energyConsumed(totalConsumption)
                                .email(userEmailMap.get(userId))
                                .build();

                kafkaTemplate.send(
                        "energy-alerts",
                        alertingEvent
                );

            } else {

                log.info(
                        "User {} is within threshold. Consumption={}, Threshold={}",
                        userId,
                        totalConsumption,
                        threshold
                );
            }
        }
    }

    public UsageDto getXDaysUsageForUser(
            Long userId,
            int days) {

        log.info(
                "Getting usage for userId {} over past {} days",
                userId,
                days
        );

        List<DeviceDto> devicesDto =
                deviceClient.getAllDevicesForUser(userId);

        List<Device> devices = new ArrayList<>();

        for (DeviceDto deviceDto : devicesDto) {

            devices.add(
                    Device.builder()
                            .id(deviceDto.id())
                            .name(deviceDto.name())
                            .type(deviceDto.type())
                            .location(deviceDto.location())
                            .userId(deviceDto.userId())
                            .build()
            );
        }

        if (devices.isEmpty()) {

            return UsageDto.builder()
                    .userId(userId)
                    .devices(List.of())
                    .build();
        }

        List<String> deviceIdStrings =
                devices.stream()
                        .map(Device::getId)
                        .filter(Objects::nonNull)
                        .map(String::valueOf)
                        .toList();

        final Instant now = Instant.now();

        final Instant start =
                now.minusSeconds(
                        (long) days * 24 * 3600
                );

        String deviceFilter =
                deviceIdStrings.stream()
                        .map(id ->
                                String.format(
                                        "r[\"deviceId\"] == \"%s\"",
                                        id
                                )
                        )
                        .collect(
                                Collectors.joining(" or ")
                        );

        String fluxQuery = String.format("""
                from(bucket: "%s")
                  |> range(start: time(v: "%s"), stop: time(v: "%s"))
                  |> filter(fn: (r) => r["_measurement"] == "energy_usage")
                  |> filter(fn: (r) => r["_field"] == "energyConsumed")
                  |> filter(fn: (r) => %s)
                  |> group(columns: ["deviceId"])
                  |> sum(column: "_value")
                """,
                influxBucket,
                start,
                now,
                deviceFilter
        );

        Map<Long, Double> aggregatedMap =
                new HashMap<>();

        try {

            QueryApi queryApi =
                    influxDBClient.getQueryApi();

            List<FluxTable> tables =
                    queryApi.query(
                            fluxQuery,
                            influxOrg
                    );

            for (FluxTable table : tables) {

                for (FluxRecord record :
                        table.getRecords()) {

                    Object deviceIdObj =
                            record.getValueByKey("deviceId");

                    if (deviceIdObj == null) {
                        continue;
                    }

                    String deviceIdStr =
                            deviceIdObj.toString();

                    double energyConsumed =
                            record.getValueByKey("_value")
                                    instanceof Number
                                    ? ((Number) record.getValueByKey("_value"))
                                    .doubleValue()
                                    : 0.0;

                    try {

                        Long deviceId =
                                Long.valueOf(deviceIdStr);

                        aggregatedMap.put(
                                deviceId,
                                aggregatedMap.getOrDefault(
                                        deviceId,
                                        0.0
                                ) + energyConsumed
                        );

                    } catch (NumberFormatException e) {

                        log.warn(
                                "Failed to parse deviceId: {}",
                                deviceIdStr
                        );
                    }
                }
            }

        } catch (Exception e) {

            log.error(
                    "Failed to query InfluxDB for user {}",
                    userId,
                    e
            );

            devices.forEach(
                    device -> device.setEnergyConsumed(0.0)
            );

            return UsageDto.builder()
                    .userId(userId)
                    .devices(List.of())
                    .build();
        }

        for (Device device : devices) {

            if (device == null ||
                    device.getId() == null) {
                continue;
            }

            device.setEnergyConsumed(
                    aggregatedMap.getOrDefault(
                            device.getId(),
                            0.0
                    )
            );
        }

        List<DeviceDto> resultDevices =
                devices.stream()
                        .map(device ->
                                DeviceDto.builder()
                                        .id(device.getId())
                                        .name(device.getName())
                                        .type(device.getType())
                                        .location(device.getLocation())
                                        .userId(device.getUserId())
                                        .energyConsumed(
                                                device.getEnergyConsumed()
                                        )
                                        .build()
                        )
                        .toList();

        return UsageDto.builder()
                .userId(userId)
                .devices(resultDevices)
                .build();
    }
}