package com.example.temperatureanomaly;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TemperatureGeneratorTest {

    private static final List<TemperatureReading> DEFAULT_READINGS =
            new TemperatureGenerator().generate();

    @Test
    void defaultConfigurationGeneratesRequiredWorkload() {
        Map<String, Long> readingsPerDevice = DEFAULT_READINGS.stream()
                .collect(Collectors.groupingBy(
                        TemperatureReading::deviceId,
                        Collectors.counting()
                ));

        assertEquals(200_000, DEFAULT_READINGS.size());
        assertEquals(2_000, readingsPerDevice.size());
        assertTrue(readingsPerDevice.values().stream().allMatch(count -> count == 100));
    }

    @Test
    void defaultTimestampsBelongToOneMinuteAndAreGloballyNonDecreasing() {
        Set<Long> eventTimeMinutes = DEFAULT_READINGS.stream()
                .map(reading -> Math.floorDiv(
                        reading.observedAt().toEpochMilli(),
                        60_000
                ))
                .collect(Collectors.toSet());

        assertEquals(1, eventTimeMinutes.size());

        for (int index = 1; index < DEFAULT_READINGS.size(); index++) {
            long previousTimestamp =
                    DEFAULT_READINGS.get(index - 1).observedAt().toEpochMilli();
            long currentTimestamp =
                    DEFAULT_READINGS.get(index).observedAt().toEpochMilli();

            assertTrue(
                    currentTimestamp >= previousTimestamp,
                    "timestamps must be globally non-decreasing"
            );
        }
    }

    @Test
    void outputIsDeterministic() {
        TemperatureGenerator generator = new TemperatureGenerator(10, 20);

        assertEquals(generator.generate(), generator.generate());
    }

    @Test
    void injectsOneHighReadingForEveryHundredthDeviceOnly() {
        List<TemperatureReading> readings =
                new TemperatureGenerator(200, 100).generate();

        Map<String, List<TemperatureReading>> highReadingsByDevice = readings.stream()
                .filter(reading -> reading.temperatureCelsius() >= 80.0)
                .collect(Collectors.groupingBy(TemperatureReading::deviceId));

        assertEquals(Set.of("device-0100", "device-0200"), highReadingsByDevice.keySet());
        assertTrue(highReadingsByDevice.values().stream().allMatch(values -> values.size() == 1));
        assertTrue(readings.stream()
                .filter(reading -> !highReadingsByDevice.containsKey(reading.deviceId()))
                .allMatch(reading -> reading.temperatureCelsius() <= 30.0));
    }
}
