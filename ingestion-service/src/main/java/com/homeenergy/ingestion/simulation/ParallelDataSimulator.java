package com.homeenergy.ingestion.simulation;

import com.homeenergy.ingestion.dto.EnergyUsageDto;
import jakarta.annotation.PreDestroy;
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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@Component
@ConditionalOnProperty(
        name = "simulation.mode",
        havingValue = "parallel"
)
public class ParallelDataSimulator
        implements CommandLineRunner {

    private final RestTemplate restTemplate =
            new RestTemplate();

    private final Random random =
            new Random();

    private ExecutorService executorService;

    @Value("${simulation.parallel-threads}")
    private int parallelThreads;

    @Value("${simulation.requests-per-interval}")
    private int requestsPerInterval;

    @Value("${simulation.endpoint}")
    private String ingestionEndpoint;

    @Value("${simulation.device-count}")
    private long deviceCount;

    @Override
    public void run(String... args) {

        executorService =
                Executors.newFixedThreadPool(
                        parallelThreads
                );

        log.info(
                "Parallel simulator started with {} threads",
                parallelThreads
        );
    }

    @Scheduled(
            fixedRateString = "${simulation.interval-ms}"
    )
    public void sendMockData() {

        int batchSize =
                requestsPerInterval
                        / parallelThreads;

        int remainder =
                requestsPerInterval
                        % parallelThreads;

        for (
                int i = 0;
                i < parallelThreads;
                i++
        ) {

            int requestsForThread =
                    batchSize
                            + (i < remainder ? 1 : 0);

            executorService.submit(() -> {

                for (
                        int j = 0;
                        j < requestsForThread;
                        j++
                ) {

                    EnergyUsageDto dto =
                            createMockReading();

                    send(dto);
                }
            });
        }
    }

    private EnergyUsageDto createMockReading() {

        return EnergyUsageDto.builder()
                .deviceId(
                        random.nextLong(
                                1,
                                deviceCount + 1
                        )
                )
                .energyConsumed(
                        Math.round(
                                random.nextDouble(
                                        0.05,
                                        2.5
                                )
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

            log.debug(
                    "Parallel simulator sent: {}",
                    dto
            );

        } catch (Exception e) {

            log.error(
                    "Failed to send simulated reading: {}",
                    e.getMessage()
            );
        }
    }

    @PreDestroy
    public void shutdown() {

        if (executorService != null) {

            executorService.shutdown();

            log.info(
                    "Parallel simulator shut down"
            );
        }
    }
}