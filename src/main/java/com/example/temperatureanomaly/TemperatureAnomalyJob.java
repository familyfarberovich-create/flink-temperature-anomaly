package com.example.temperatureanomaly;

import org.apache.flink.api.common.eventtime.WatermarkStrategy;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.streaming.api.windowing.assigners.TumblingEventTimeWindows;

import java.time.Duration;
import java.util.Locale;

public final class TemperatureAnomalyJob {

    private TemperatureAnomalyJob() {
    }

    public static void main(String[] args) throws Exception {
        // Create the local Flink runtime and the DataStream execution plan.
        StreamExecutionEnvironment environment =
                StreamExecutionEnvironment.getExecutionEnvironment();
        environment.setParallelism(1);

        TemperatureGenerator generator = new TemperatureGenerator();

        // Create a bounded source from the deterministic in-memory readings.
        DataStream<TemperatureReading> readings =
                environment.fromCollection(generator.generate());

        // Extract event timestamps and emit watermarks for monotonically ordered events.
        DataStream<TemperatureReading> timestampedReadings = readings
                .assignTimestampsAndWatermarks(
                        WatermarkStrategy
                                .<TemperatureReading>forMonotonousTimestamps()
                                .withTimestampAssigner(
                                        (reading, previousTimestamp) ->
                                                reading.observedAt().toEpochMilli()
                                )
                );

        // Partition the stream so each device is analyzed independently.
        // Group each device's readings into one-minute event-time windows.
        // Run the window function, which delegates anomaly detection to pure Java logic.
        DataStream<TemperatureAnomaly> anomalies = timestampedReadings
                .keyBy(TemperatureReading::deviceId)
                .window(TumblingEventTimeWindows.of(Duration.ofMinutes(1)))
                .process(new AnomalyWindowFunction());

        // Format each anomaly using the assignment's human-readable console format.
        DataStream<String> formattedAnomalies =
                anomalies.map(TemperatureAnomalyJob::formatAnomaly);

        // Write every formatted anomaly to standard output.
        formattedAnomalies.print();

        // Submit the assembled operator graph and wait for the bounded job to finish.
        environment.execute("Temperature Anomaly Detection");
    }

    private static String formatAnomaly(TemperatureAnomaly anomaly) {
        return String.format(
                Locale.ROOT,
                "Device %s, measurement %.1f C, time %d",
                anomaly.deviceId(),
                anomaly.temperatureCelsius(),
                anomaly.observedAt().toEpochMilli()
        );
    }
}
