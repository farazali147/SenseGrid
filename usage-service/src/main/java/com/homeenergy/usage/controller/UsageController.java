package com.homeenergy.usage.controller;

import com.homeenergy.usage.dto.UsageDto;
import com.homeenergy.usage.service.UsageService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/usage")
public class UsageController {

    private final UsageService usageService;

    public UsageController(UsageService usageService) {
        this.usageService = usageService;
    }

    @GetMapping("/{userId}")
    public UsageDto getUserUsage(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "1") int days) {

        return usageService.getXDaysUsageForUser(userId, days);
    }
}