# Flink Temperature Anomaly Detection

A Java 17 application built with the Apache Flink DataStream API that detects anomalous temperature readings from IoT devices using one-minute event-time tumbling windows.

The project generates a deterministic in-memory stream of temperature readings, computes statistics independently for each device, and reports measurements that are more than three population standard deviations away from the mean. It is fully self-contained and runs locally without requiring an external Flink cluster.

---

## Requirements

- Java 17
- IntelliJ IDEA (recommended)

The project includes the Maven Wrapper, so a local Maven installation is not required. Internet access is only needed during the first build to download Maven dependencies.

---

## Running from IntelliJ IDEA

1. Open the project in IntelliJ IDEA.
2. Wait for Maven to import the project.
3. Configure JDK 17 as the Project SDK.
4. Open `TemperatureAnomalyJob.java`.
5. Run the `main()` method.

The application starts a local Flink MiniCluster, processes the generated input stream, prints detected anomalies to the console, and terminates automatically.

No external Flink installation is required.

---

## Build

### Linux / macOS

```bash
./mvnw clean package
```

### Windows

```powershell
.\mvnw.cmd clean package
```

---

## Run

After building the project:

```bash
java -jar target/flink-temperature-anomaly-1.0-SNAPSHOT.jar
```

---

## Run Tests

### Linux / macOS

```bash
./mvnw test
```

### Windows

```powershell
.\mvnw.cmd test
```

---

## Processing Pipeline

```text
TemperatureGenerator
        │
        ▼
Assign timestamps & watermarks
        │
        ▼
keyBy(deviceId)
        │
        ▼
1-minute tumbling event-time window
        │
        ▼
AnomalyWindowFunction
        │
        ▼
AnomalyDetector
        │
        ▼
Console output
```

---

## Architecture

The application separates Flink-specific infrastructure from the anomaly detection logic.

| Component | Responsibility |
|----------|----------------|
| `TemperatureAnomalyJob` | Builds the Flink pipeline and configures event-time processing. |
| `TemperatureGenerator` | Generates deterministic temperature readings. |
| `AnomalyWindowFunction` | Converts completed Flink windows into a domain-level collection and delegates anomaly detection. |
| `AnomalyDetector` | Performs all statistical calculations independently of Flink. |
| `TemperatureReading` | Immutable input record. |
| `TemperatureAnomaly` | Immutable anomaly result. |

Keeping the statistical logic independent of the Flink API makes it straightforward to unit test and reuse.

---

## Event-Time Processing

Measurements are assigned to windows according to their event timestamps rather than processing time.

The generated input is globally ordered by timestamp, making `WatermarkStrategy.forMonotonousTimestamps()` appropriate for this deterministic workload.

Readings are partitioned using `keyBy(deviceId)`, ensuring that each device is analyzed independently. One-minute tumbling event-time windows are then used to compute statistics for each device.

The demo runs with parallelism set to `1` to produce deterministic and easy-to-read console output. A real out-of-order stream would require a bounded-out-of-orderness watermark strategy and an explicit late-event policy.

---

## Anomaly Detection

For every device within each one-minute event-time window, the detector:

1. Calculates the arithmetic mean.
2. Calculates the population variance and population standard deviation.
3. Reports every reading satisfying:

```text
abs(value - mean) > 3 * standardDeviation
```

Population variance divides by `N` rather than `N - 1` because each window is treated as the complete population for that time interval. The comparison is strict, so values exactly three standard deviations from the mean are not considered anomalous. Windows with zero standard deviation naturally produce no anomalies.

---

## Default Dataset

The default configuration generates:

- 2,000 devices
- 100 readings per device
- 200,000 readings in total
- one one-minute event-time window

Normal temperatures are generated deterministically in the **20–30 °C** range using a fixed random seed (`42`).

Every 100th device receives one injected **95 °C** reading as its final measurement, producing **20 expected anomalies** in the default run.

Example output (one line per detected anomaly):

```text
Device device-0100, measurement 95.0 C, time 1735689659400
```

---

## Design Decisions

- Separate business logic from the Flink API.
- Use event-time processing instead of processing time.
- Generate deterministic input for reproducible execution and stable unit tests.
- Use `ProcessWindowFunction` to analyze complete windows with straightforward implementation.
- Package the application as a self-contained executable JAR for reproducible local execution.

---

## Trade-offs

This implementation is intentionally designed as a take-home assignment rather than a production streaming application.

Notable trade-offs include:

- `ProcessWindowFunction` buffers the contents of each completed window in memory.
- `WatermarkStrategy.forMonotonousTimestamps()` assumes globally ordered input.
- Late events are not handled because the generated source is deterministic and ordered.
- Console output is used instead of a durable production sink.
- The in-memory generator provides deterministic, reproducible input rather than simulating a real streaming source.
