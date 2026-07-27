package com.example.temperatureanomaly;

import java.time.Instant;

public record TemperatureReading(
        String deviceId,
        double temperatureCelsius,
        Instant observedAt
) {
}
