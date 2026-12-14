# Kestrel Boost (development only)

Not shipped with the launcher and not built by CI. This is a frame-time benchmark for
Minecraft 26.4, used to measure where the game thread spends its time with the Boost FPS mods
installed, before writing any FPS mod of our own.

The mod itself does nothing yet. The benchmark lives in the `gametest` source set:

1. Save a world as `versions/26.4/build/run/bench/saves/bench`.
2. Put the mods to test in `versions/26.4/build/run/bench/mods`.
3. Run `./gradlew -p versions/26.4 runBenchmark` (add `-Dkboost.seconds=40`,
   `-Dkboost.warmup=400` or `-Dkboost.distance=12` through `JAVA_TOOL_OPTIONS`).

It opens the world, waits for chunks to build, turns the camera in a full circle while timing
every frame, prints a `KBOOST_RESULT` line (average FPS, median, 99th percentile, 1% low) and
closes the game. Add `-XX:StartFlightRecording=...` to profile the same run.
