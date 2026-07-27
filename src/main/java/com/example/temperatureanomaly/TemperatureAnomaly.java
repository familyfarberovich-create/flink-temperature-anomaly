package com.example.temperatureanomaly;

import java.time.Instant;

public record TemperatureAnomaly(
        String deviceId,
        double temperatureCelsius,
        double baselineCelsius,
        Instant observedAt
) {
}
