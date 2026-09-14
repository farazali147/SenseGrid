package com.homeenergy.usage.repository;

import com.homeenergy.usage.entity.ThresholdAlertState;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface ThresholdAlertStateRepository
        extends JpaRepository<ThresholdAlertState, Long> {

    @Modifying
    @Query(value = "INSERT IGNORE INTO threshold_alert_state "
            + "(user_id, threshold, active) VALUES (:userId, :threshold, false)",
            nativeQuery = true)
    void insertIfAbsent(Long userId, double threshold);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ThresholdAlertState> findByUserId(Long userId);
}