package com.example.temperatureanomaly;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class AnomalyDetector {

    private static final double STANDARD_DEVIATION_MULTIPLIER = 3.0;

    public List<TemperatureAnomaly> detectAnomalies(List<TemperatureReading> readings) {
        Objects.requireNonNull(readings, "readings must not be null");

        if (readings.isEmpty()) {
            return List.of();
        }

        // First pass: calculate the arithmetic mean of all temperature values.
        double temperatureSum = 0.0;
        for (TemperatureReading reading : readings) {
            temperatureSum += reading.temperatureCelsius();
        }
        double meanTemperature = temperatureSum / readings.size();

        // Second pass: calculate population variance. Population variance divides
        // by N because the input list represents the complete window being examined.
        double squaredDifferenceSum = 0.0;
        for (TemperatureReading reading : readings) {
            double differenceFromMean = reading.temperatureCelsius() - meanTemperature;
            squaredDifferenceSum += differenceFromMean * differenceFromMean;
        }
        double populationVariance = squaredDifferenceSum / readings.size();
        double populationStandardDeviation = Math.sqrt(populationVariance);

        // A single value and a set of identical values both have zero deviation,
        // so none of their readings can be more than three deviations from the mean.
        if (populationStandardDeviation == 0.0) {
            return List.of();
        }

        double anomalyThreshold =
                STANDARD_DEVIATION_MULTIPLIER * populationStandardDeviation;
        List<TemperatureAnomaly> anomalies = new ArrayList<>();

        // Third pass: preserve input order and report only values strictly outside
        // the three-standard-deviation boundary.
        for (TemperatureReading reading : readings) {
            double distanceFromMean =
                    Math.abs(reading.temperatureCelsius() - meanTemperature);

            if (distanceFromMean > anomalyThreshold) {
                anomalies.add(new TemperatureAnomaly(
                        reading.deviceId(),
                        reading.temperatureCelsius(),
                        meanTemperature,
                        reading.observedAt()
                ));
            }
        }

        return List.copyOf(anomalies);
    }
}
