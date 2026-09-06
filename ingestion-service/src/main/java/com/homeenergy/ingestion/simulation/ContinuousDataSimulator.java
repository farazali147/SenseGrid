package com.homeenergy.ingestion.simulation;

import com.homeenergy.ingestion.dto.EnergyUsageDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.Random;

@Slf4j
@Component
@ConditionalOnProperty(
        name = "simulation.mode",
        havingValue = "continuous"
)
public class ContinuousDataSimulator
        implements CommandLineRunner {

    private final RestTemplate restTemplate =
            new RestTemplate();

    private final Random random =
            new Random();

    @Value("${simulation.requests-per-interval}")
    private int requestsPerInterval;

    @Value("${simulation.endpoint}")
    private String ingestionEndpoint;

    @Value("${simulation.device-count}")
    private long deviceCount;

    @Override
    public void run(String... args) {

        log.info(
                "Continuous simulator started. deviceCount={}, requestsPerInterval={}",
                deviceCount,
                requestsPerInterval
        );
    }

    @Scheduled(
            fixedRateString = "${simulation.interval-ms}"
    )
    public void sendMockData() {

        for (int i = 0; i < requestsPerInterval; i++) {

            EnergyUsageDto dto =
                    createMockReading();

            send(dto);
        }
    }

    private EnergyUsageDto createMockReading() {

        return EnergyUsageDto.builder()
                .deviceId(
                        random.nextLong(1, deviceCount + 1)
                )
                .energyConsumed(
                        Math.round(
                                random.nextDouble(0.05, 2.5)
                                        * 100.0
                        ) / 100.0
                )
                .timestamp(Instant.now())
                .build();
    }

    private void send(EnergyUsageDto dto) {

        try {

            HttpHeaders headers =
                    new HttpHeaders();

            headers.setContentType(
                    MediaType.APPLICATION_JSON
            );

            HttpEntity<EnergyUsageDto> request =
                    new HttpEntity<>(
                            dto,
                            headers
                    );

            restTemplate.postForEntity(
                    ingestionEndpoint,
                    request,
                    Void.class
            );

            log.info(
                    "Simulator sent reading: {}",
                    dto
            );

        } catch (Exception e) {

            log.error(
                    "Simulator failed to send reading: {}",
                    e.getMessage()
            );
        }
    }
}