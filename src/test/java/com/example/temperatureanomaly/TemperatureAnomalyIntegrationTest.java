package com.example.temperatureanomaly;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TemperatureAnomalyIntegrationTest {

    @Test
    void detectsInjectedAnomaliesPerDevice() {
        List<TemperatureReading> readings =
                new TemperatureGenerator(200, 100).generate();
        Map<String, List<TemperatureReading>> readingsByDevice = readings.stream()
                .collect(Collectors.groupingBy(TemperatureReading::deviceId));
        AnomalyDetector anomalyDetector = new AnomalyDetector();

        List<TemperatureAnomaly> anomalies = readingsByDevice.values().stream()
                .flatMap(deviceReadings ->
                        anomalyDetector.detectAnomalies(deviceReadings).stream()
                )
                .toList();

        assertEquals(2, anomalies.size());
        assertEquals(
                Set.of("device-0100", "device-0200"),
                anomalies.stream()
                        .map(TemperatureAnomaly::deviceId)
                        .collect(Collectors.toSet())
        );
        assertTrue(anomalies.stream()
                .allMatch(anomaly -> anomaly.temperatureCelsius() == 95.0));
    }
}
