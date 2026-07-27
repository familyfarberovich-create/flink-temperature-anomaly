package com.example.temperatureanomaly;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnomalyDetectorTest {

    private static final Instant BASE_TIME = Instant.parse("2025-01-01T00:00:00Z");

    private final AnomalyDetector anomalyDetector = new AnomalyDetector();

    @Test
    void returnsNoAnomaliesForEmptyInput() {
        List<TemperatureAnomaly> anomalies = anomalyDetector.detectAnomalies(List.of());

        assertTrue(anomalies.isEmpty());
    }

    @Test
    void returnsNoAnomaliesForOneReading() {
        List<TemperatureReading> readings = List.of(reading(0, 21.5));

        List<TemperatureAnomaly> anomalies = anomalyDetector.detectAnomalies(readings);

        assertTrue(anomalies.isEmpty());
    }

    @Test
    void returnsNoAnomaliesForIdenticalReadings() {
        List<TemperatureReading> readings = List.of(
                reading(0, 20.0),
                reading(1, 20.0),
                reading(2, 20.0),
                reading(3, 20.0)
        );

        List<TemperatureAnomaly> anomalies = anomalyDetector.detectAnomalies(readings);

        assertTrue(anomalies.isEmpty());
    }

    @Test
    void returnsNoAnomaliesForNormalReadings() {
        List<TemperatureReading> readings = List.of(
                reading(0, 19.8),
                reading(1, 20.1),
                reading(2, 20.0),
                reading(3, 20.3),
                reading(4, 19.9),
                reading(5, 20.2)
        );

        List<TemperatureAnomaly> anomalies = anomalyDetector.detectAnomalies(readings);

        assertTrue(anomalies.isEmpty());
    }

    @Test
    void detectsOneObviousPositiveOutlier() {
        List<TemperatureReading> readings = readingsWithOutlier(100.0);

        List<TemperatureAnomaly> anomalies = anomalyDetector.detectAnomalies(readings);

        assertEquals(1, anomalies.size());
        assertEquals("device-0001", anomalies.get(0).deviceId());
        assertEquals(100.0, anomalies.get(0).temperatureCelsius());
        assertEquals(BASE_TIME.plusSeconds(10), anomalies.get(0).observedAt());
    }

    @Test
    void detectsOneObviousNegativeOutlier() {
        List<TemperatureReading> readings = readingsWithOutlier(-100.0);

        List<TemperatureAnomaly> anomalies = anomalyDetector.detectAnomalies(readings);

        assertEquals(1, anomalies.size());
        assertEquals("device-0001", anomalies.get(0).deviceId());
        assertEquals(-100.0, anomalies.get(0).temperatureCelsius());
        assertEquals(BASE_TIME.plusSeconds(10), anomalies.get(0).observedAt());
    }

    @Test
    void doesNotFlagReadingExactlyThreeStandardDeviationsFromMean() {
        List<TemperatureReading> readings = new ArrayList<>();
        for (int index = 0; index < 9; index++) {
            readings.add(reading(index, 0.0));
        }
        readings.add(reading(9, 100.0));

        List<TemperatureAnomaly> anomalies = anomalyDetector.detectAnomalies(readings);

        assertTrue(anomalies.isEmpty());
    }

    private static List<TemperatureReading> readingsWithOutlier(double outlierTemperature) {
        List<TemperatureReading> readings = new ArrayList<>();

        for (int index = 0; index < 10; index++) {
            readings.add(reading(index, 0.0));
        }
        readings.add(reading(10, outlierTemperature));

        return readings;
    }

    private static TemperatureReading reading(int index, double temperatureCelsius) {
        return new TemperatureReading(
                "device-0001",
                temperatureCelsius,
                BASE_TIME.plusSeconds(index)
        );
    }
}
