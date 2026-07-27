package com.example.temperatureanomaly;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class TemperatureGenerator {

    public static final int DEFAULT_NUMBER_OF_DEVICES = 2_000;
    public static final int DEFAULT_MEASUREMENTS_PER_DEVICE = 100;

    private static final long RANDOM_SEED = 42L;
    private static final Instant WINDOW_START = Instant.parse("2025-01-01T00:00:00Z");
    private static final int WINDOW_LENGTH_MILLIS = 60_000;

    private static final double MINIMUM_NORMAL_CELSIUS = 20.0;
    private static final double MAXIMUM_NORMAL_CELSIUS = 30.0;
    private static final double ANOMALOUS_TEMPERATURE_CELSIUS = 95.0;
    private static final int ANOMALOUS_DEVICE_INTERVAL = 100;

    private final int numberOfDevices;
    private final int measurementsPerDevice;

    public TemperatureGenerator() {
        this(DEFAULT_NUMBER_OF_DEVICES, DEFAULT_MEASUREMENTS_PER_DEVICE);
    }

    public TemperatureGenerator(int numberOfDevices, int measurementsPerDevice) {
        if (numberOfDevices <= 0) {
            throw new IllegalArgumentException("numberOfDevices must be greater than zero");
        }
        if (measurementsPerDevice <= 0) {
            throw new IllegalArgumentException(
                    "measurementsPerDevice must be greater than zero"
            );
        }

        this.numberOfDevices = numberOfDevices;
        this.measurementsPerDevice = measurementsPerDevice;
    }

    public List<TemperatureReading> generate() {
        // A new seeded generator makes every invocation produce identical output.
        Random random = new Random(RANDOM_SEED);
        int totalMeasurements = Math.multiplyExact(numberOfDevices, measurementsPerDevice);
        List<TemperatureReading> readings = new ArrayList<>(totalMeasurements);

        // Emit one reading per device at each timestamp. This keeps timestamps
        // globally non-decreasing while distributing every device across the minute.
        for (int measurementIndex = 0;
             measurementIndex < measurementsPerDevice;
             measurementIndex++) {
            long timestampOffsetMillis =
                    (long) measurementIndex * WINDOW_LENGTH_MILLIS
                            / measurementsPerDevice;
            Instant observedAt = WINDOW_START.plusMillis(timestampOffsetMillis);

            for (int deviceIndex = 1; deviceIndex <= numberOfDevices; deviceIndex++) {
                String deviceId = "device-%04d".formatted(deviceIndex);
                double temperatureCelsius =
                        isAnomalousReading(deviceIndex, measurementIndex)
                        ? generateAnomalousTemperature()
                        : generateNormalTemperature(random);

                readings.add(new TemperatureReading(
                        deviceId,
                        temperatureCelsius,
                        observedAt
                ));
            }
        }

        return List.copyOf(readings);
    }

    private boolean isAnomalousReading(int deviceIndex, int measurementIndex) {
        return deviceIndex % ANOMALOUS_DEVICE_INTERVAL == 0
                && measurementIndex == measurementsPerDevice - 1;
    }

    private static double generateNormalTemperature(Random random) {
        return MINIMUM_NORMAL_CELSIUS
                + random.nextDouble()
                        * (MAXIMUM_NORMAL_CELSIUS - MINIMUM_NORMAL_CELSIUS);
    }

    private static double generateAnomalousTemperature() {
        return ANOMALOUS_TEMPERATURE_CELSIUS;
    }
}
