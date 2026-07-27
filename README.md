# Flink Temperature Anomaly Detection

A small Apache Flink DataStream application that detects unusual temperature
readings from IoT devices. The project uses Java 17, Maven, event-time windows,
and deterministic in-memory data, so it requires no external infrastructure.

## Architecture

The application separates data generation, domain logic, and Flink integration:

1. `TemperatureGenerator` creates a bounded, deterministic collection of device
   readings.
2. `TemperatureAnomalyJob` builds the Flink topology, assigns event timestamps,
   partitions readings by device, and creates one-minute event-time windows.
3. `AnomalyWindowFunction` adapts each Flink window to the pure Java domain
   layer. It converts the window contents to a list and delegates detection.
4. `AnomalyDetector` performs all statistical calculations without depending
   on Flink.
5. Detected anomalies are formatted and printed to standard output.

This keeps the statistical logic independently testable and prevents Flink
types from leaking into the domain layer.

## Project structure

```text
.
|-- .mvn/wrapper/maven-wrapper.properties
|-- mvnw
|-- mvnw.cmd
|-- pom.xml
|-- README.md
`-- src
    |-- main/java/com/example/temperatureanomaly
    |   |-- AnomalyDetector.java
    |   |-- AnomalyWindowFunction.java
    |   |-- TemperatureAnomaly.java
    |   |-- TemperatureAnomalyJob.java
    |   |-- TemperatureGenerator.java
    |   `-- TemperatureReading.java
    `-- test/java/com/example/temperatureanomaly
        |-- AnomalyDetectorTest.java
        |-- TemperatureAnomalyIntegrationTest.java
        `-- TemperatureGeneratorTest.java
```

`TemperatureReading` and `TemperatureAnomaly` are Java records and therefore
serve as immutable domain DTOs.

## Event time

The job uses event time because an IoT reading belongs to a window according to
when the device observed it, not when Flink happened to process it. Processing
time can change with machine load, network delay, or retries and could place the
same reading into different windows across runs.

The built-in generator emits readings in globally non-decreasing timestamp
order, so the job uses `WatermarkStrategy.forMonotonousTimestamps()`. For each
measurement timestamp, it emits one reading for every device before advancing
event time. Consequently, every device has 100 measurements distributed across
the same minute without event time moving backwards. A real source that can
deliver out-of-order readings would need a bounded-out-of-orderness watermark
strategy and an explicit late-event policy.

## Keyed windows

Temperature behavior is device-specific. Calling `keyBy(deviceId)` creates an
independent logical stream for each device before windowing. Without this
partitioning, the mean and standard deviation would mix unrelated devices, and
a naturally warmer or colder device could be incorrectly reported as
anomalous.

Each keyed stream is divided into one-minute tumbling event-time windows.
Tumbling windows do not overlap, so every reading participates in exactly one
statistical calculation.

The local demo explicitly uses parallelism `1` to keep console output
predictable and easy to read. Increasing the environment parallelism allows
Flink to process different device keys concurrently. The
`keyBy(deviceId)` partitioning still guarantees that all readings for one
device are handled by the same keyed operator instance.

## Anomaly detection

For all readings belonging to one device and one window, the detector:

1. Calculates the arithmetic mean:

   ```text
   mean = sum(temperature) / N
   ```

2. Calculates population variance and population standard deviation:

   ```text
   variance = sum((temperature - mean)^2) / N
   standardDeviation = sqrt(variance)
   ```

3. Marks a reading as anomalous when:

   ```text
   abs(temperature - mean) > 3 * standardDeviation
   ```

This project interprets "3 standard deviations away" as a strict comparison:
a reading is anomalous only when its absolute distance from the mean is greater
than `3 * standardDeviation`. A value exactly on the boundary is not anomalous.
The variance is the population variance and is divided by `N`; sample variance,
which divides by `N - 1`, is not used. Empty input, a single reading, and
identical readings have no reportable anomalies. In particular, zero standard
deviation never produces a false anomaly.

## Default workload and anomaly injection

The default run generates:

- 2,000 unique devices, named `device-0001` through `device-2000`;
- 100 readings per device;
- 200,000 readings in total;
- one shared one-minute event-time interval.

Normal temperatures use deterministic uniform noise in the 20-30 C range,
centered at 25 C. The generator uses the fixed random seed `42`.
Every 100th device receives one 95 C reading as its final measurement. This
creates exactly 20 obvious candidate outliers in the default workload while
keeping console output readable. The device count and measurements per device
remain constructor parameters so tests can use smaller workloads.

## Assumptions

- A one-minute window contains the complete population being analyzed, so
  variance is divided by `N`, not `N - 1`.
- Device identifiers and event timestamps are present on every reading.
- Generated timestamps are globally non-decreasing and fall within one fixed
  minute.
- Normal generated temperatures are between 20 C and 30 C.
- Every 100th device receives one deterministic 95 C reading.
- The fixed random seed (`42`) is for repeatable local runs and tests.
- The input is bounded and small enough to hold each keyed window in memory.

## Design trade-offs

This solution prioritizes readability and correctness over maximum throughput.
`AnomalyDetector` is pure Java and independent from Flink, which makes the
statistical behavior easy to unit test. `ProcessWindowFunction` is used because
the window statistics must be calculated before the original anomalous
readings can be emitted. Keeping approximately 100 readings per device-window
in memory is acceptable for this assignment; much larger production windows
could use incremental aggregation, keyed state, or a two-stage design to reduce
memory usage.

`WatermarkStrategy.forMonotonousTimestamps()` is valid because the deterministic
generator emits globally non-decreasing timestamps. A real IoT stream with late
or out-of-order events would use bounded-out-of-orderness watermarks and an
explicit late-event policy. The shaded JAR provides reproducible local
execution; an existing Flink cluster would normally provide the Flink
dependencies. These choices keep the take-home project focused and do not imply
that it is fully production-ready.

## Prerequisites

- JDK 17
- Internet access on the first Maven Wrapper run

The checked-in Maven Wrapper downloads the pinned Maven distribution when
needed, so a system Maven installation is not required. Verify Java:

```powershell
java -version
```

## Build and test

Compile the project and run all unit tests:

```powershell
.\mvnw.cmd clean test
```

Create the application JAR:

```powershell
.\mvnw.cmd clean package
```

The package phase creates a self-contained executable JAR containing the
application and the dependencies required for local Flink execution.

## Run

Build and run the bounded Flink job locally:

```powershell
.\mvnw.cmd clean package
java -jar target/flink-temperature-anomaly-1.0-SNAPSHOT.jar
```

The job terminates after processing the generated collection and prints every
detected anomaly in this format:

```text
Device device-0100, measurement 95.0 C, time 1735689659400
```

`.\mvnw.cmd exec:java` is intentionally not supported by the current POM.
Local execution uses the shaded JAR command above.

### Why the project uses an executable JAR

The application intentionally does not use `exec-maven-plugin`. Its `java` goal
runs the main class inside Maven's JVM using an isolated plugin classloader.
Flink starts asynchronous runtime components that deserialize job
configuration using a different classloader. As a result, locally available
Flink classes such as `ExecutionConfig` may not be visible to the JobMaster.

The shaded JAR avoids that split classloader model. A normal `java -jar` process
loads the application and its local Flink runtime dependencies from one
application classpath. It also produces a reproducible artifact that can be
inspected and executed independently of Maven.
