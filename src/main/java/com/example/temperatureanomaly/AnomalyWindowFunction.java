package com.example.temperatureanomaly;

import org.apache.flink.streaming.api.functions.windowing.ProcessWindowFunction;
import org.apache.flink.streaming.api.windowing.windows.TimeWindow;
import org.apache.flink.util.Collector;

import java.util.ArrayList;
import java.util.List;

public final class AnomalyWindowFunction
        extends ProcessWindowFunction<
                TemperatureReading,
                TemperatureAnomaly,
                String,
                TimeWindow> {

    private static final AnomalyDetector ANOMALY_DETECTOR = new AnomalyDetector();

    @Override
    public void process(
            String deviceId,
            Context context,
            Iterable<TemperatureReading> readings,
            Collector<TemperatureAnomaly> output
    ) {
        List<TemperatureReading> windowReadings = new ArrayList<>();
        readings.forEach(windowReadings::add);

        ANOMALY_DETECTOR.detectAnomalies(windowReadings).forEach(output::collect);
    }
}
