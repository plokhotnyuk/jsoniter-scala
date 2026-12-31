# Run benchmarks

Get numbers for your own hardware and JVM. Commands start from the root of
[the repository](https://github.com/plokhotnyuk/jsoniter-scala).

## Take the first run

Run one benchmark on JVM:

```sh
sbt 'jsoniter-scala-benchmarkJVM/Jmh/run TwitterAPIReading.jsoniterScala'
```

The score is a number of messages per second. The last argument is a regular expression, so `.*Reading.*` runs all
benchmarks of parsing.

Benchmarks are in 3 packages: `benchmark.json`, `benchmark.decimal64`, and `benchmark.opt`. The last 2 are for Scala 3 only,
so add `++3.9.0!` before the command.

## Prepare the machine

Noise can be larger than a difference that you look for. So stop other programs, and connect a laptop to power. On Linux,
also turn on the `performance` mode of CPU:

```sh
for i in $(ls /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor); do echo performance | sudo tee $i; done
```

Check the frequency:

```sh
cat /proc/cpuinfo | grep -i mhz
```

List running services, and clear caches in memory:

```sh
sudo systemctl list-units --state running
sync && echo 3 | sudo tee /proc/sys/vm/drop_caches
```

## Select data

Many benchmarks have parameters. Set them by `-p`:

```sh
sbt 'jsoniter-scala-benchmarkJVM/Jmh/run -p size=1,10,100,1000 ArrayOf.*'
```

- `size` is a number of values, or of characters
- `digits` is a number of digits in operands of `Decimal64`
- `emptyPercent` is a percent of empty values for `Opt`, 25 by default

For `Decimal64` and `Opt` use more than 10000 values, because the CPU remembers shorter sequences. Also use 3 forks to see
differences between runs of JVM. Build a single file for long runs:

```sh
sbt ++3.9.0! jsoniter-scala-benchmarkJVM/assembly
java -jar jsoniter-scala-benchmark/jvm/target/scala-3.9.0/benchmarks.jar -f 3 -p size=65536 -p digits=4,8,16 -rf json -rff decimal64.json 'benchmark.decimal64.*'
java -jar jsoniter-scala-benchmark/jvm/target/scala-3.9.0/benchmarks.jar -f 3 -p size=65536 -prof gc -rf json -rff opt.json 'benchmark.opt.*'
```

Scores of `Decimal64` are arrays per second. Print them as millions of operations per second:

```sh
jq -r '.[] | .params as $p | [(.benchmark | split(".")[-2:] | join(".")), $p.digits, (.primaryMetric.score * ($p.size | tonumber) / 1e6 | round)] | @tsv' decimal64.json
```

Results in JSON can be plotted by [JMH Visualizer](https://jmh.morethan.io/).

## Find reasons by profilers

| Question | Profiler | Where it works |
|---|---|---|
| How much memory is allocated? | `-prof gc` | Everywhere |
| Which methods are slow? | `-prof async` | Linux and macOS, needs [async-profiler](https://github.com/async-profiler/async-profiler) |
| What happened in JVM? | `-prof jfr` | Everywhere |
| Does CPU wait for memory, or mispredict branches? | `-prof perfnorm` | Linux |
| Which instructions are hot? | `-prof perfasm` | Linux, needs [hsdis](https://builds.shipilev.net/hsdis/) |

Start from allocations:

```sh
sbt 'jsoniter-scala-benchmarkJVM/Jmh/run -prof gc .*Reading.*'
```

Then get flame graphs. On Linux allow to capture frames of the kernel before that:

```sh
sudo sysctl kernel.perf_event_paranoid=1
sudo sysctl kernel.kptr_restrict=0
sbt 'jsoniter-scala-benchmarkJVM/Jmh/run -prof "async:dir=target/async-reports;output=flamegraph;libPath=/opt/async-profiler/lib/libasyncProfiler.so" -jvmArgsAppend "-XX:+UnlockDiagnosticVMOptions -XX:+DebugNonSafepoints" TwitterAPIReading.jsoniterScala'
```

They are in `jsoniter-scala-benchmark/jvm/target/async-reports`. Use JDK 21 or later, because earlier ones have
[a bug](https://bugs.openjdk.org/browse/JDK-8201516) that breaks reports with `DebugNonSafepoints`.

Record events of JVM:

```sh
sbt 'jsoniter-scala-benchmarkJVM/Jmh/run -prof "jfr:dir=target/jfr-reports" -wi 10 -i 60 TwitterAPIReading.jsoniterScala'
```

Count events of CPU per message, and select them from the output of `perf list` when you need others:

```sh
sbt 'jsoniter-scala-benchmarkJVM/Jmh/run -prof perfnorm TwitterAPIReading.jsoniterScala'
sbt 'jsoniter-scala-benchmarkJVM/Jmh/run -t 16 -prof "perfnorm:event=cycles,instructions,cache-misses,cycle_activity.stalls_total,cycle_activity.stalls_mem_any" TwitterAPIReading.jsoniterScala'
```

Print machine code of the hottest methods:

```sh
sbt 'jsoniter-scala-benchmarkJVM/Jmh/run -prof perfasm -wi 10 -i 10 -p size=128 BigIntReading.jsoniterScala'
```

## Learn more options

```sh
sbt 'jsoniter-scala-benchmarkJVM/Jmh/run -h'
sbt 'jsoniter-scala-benchmarkJVM/Jmh/run -lprof'
sbt 'jsoniter-scala-benchmarkJVM/Jmh/run -prof gc:help'
sbt 'jsoniter-scala-benchmarkJVM/Jmh/run -lrf'
```

They print all options, available profilers, options of a profiler, and formats of results. To write your own benchmarks,
read [samples of JMH](https://github.com/openjdk/jmh/tree/master/jmh-samples/src/main/java/org/openjdk/jmh/samples), and
blogs of [Aleksey Shipilёv](https://shipilev.net/) and
[Nitsan Wakart](https://psy-lob-saw.blogspot.com/p/jmh-related-posts.html).

## Run all of them

Scripts run benchmarks on all JVMs, and store results in the `results` directory. They have paths to JVMs of our Linux
machine, so edit them first:

```sh
cd jsoniter-scala-benchmark && ./json.sh
```

`decimal64.sh` and `opt.sh` do the same for other groups.

## Run in browsers

Open ready benchmarks for [JS](https://plokhotnyuk.github.io/jsoniter-scala/scala-3-fullopt.html), or for
[Wasm](https://plokhotnyuk.github.io/jsoniter-scala/scala-3-fulllink.html). The batch mode stores results to a `.zip` file.

To build them from sources, use JDK 17 or later:

```sh
sbt -DassemblyJSBenchmarks ++3.9.0 jsoniter-scala-benchmarkJS/fullOptJS
sbt -DassemblyWASMBenchmarks ++3.9.0 jsoniter-scala-benchmarkJS/fullLinkJS
```

Optimize Wasm by [Binaryen](https://github.com/WebAssembly/binaryen):

```sh
wasm-opt --all-features --disable-custom-descriptors --disable-compact-imports -O3 main.wasm -o main-o3.wasm
```

Publish the page, for example to GitHub Pages, and open it in a browser. Merge unpacked results to one file:

```sh
jq -s '[.[][]]' firefox/*.json >firefox.json
```

## Run with Scala Native

Benchmarks for Scala 3 are run by [Scala MicroBench Harness](https://github.com/wojciechmazur/scala-microbench-harness).
It has the same main options as JMH, but no profilers. Test and build them:

```sh
sbt ++3.9.0! jsoniter-scala-benchmarkNative/test
sbt ++3.9.0! jsoniter-scala-benchmarkNative/nativeLink
```

List them, then run:

```sh
jsoniter-scala-benchmark/native/target/scala-3.9.0/jsoniter-scala-benchmark -l
jsoniter-scala-benchmark/native/target/scala-3.9.0/jsoniter-scala-benchmark -f 1 -t 1 -p size=128 -rf json -rff scala-native.json 'TwitterAPIReading|ArrayOfLongsReading'
```

Merge results with those of JVM by `jq -s '[.[][]]' jvm.json scala-native.json >all.json`.

Compact headers of objects are used on 64-bit platforms. To compare with 16-byte headers, copy the built file, stop the sbt
server, and build again:

```sh
sbt -Dscalanative.internal.compactObjectHeaders=false ++3.9.0! jsoniter-scala-benchmarkNative/nativeLink
```

## Add a benchmark

- Put its class to `jsoniter-scala-benchmark/shared/src/main`, near similar ones
- Add a spec that checks results of each method. Specs of `Decimal64` and `Opt` are shared by all platforms in
  `jsoniter-scala-benchmark/shared/src/test/scala-3`, and others are in the directory of each platform
- For Scala Native, add the class to the list in `Main.scala` of its directory, because classes can't be found in runtime
- Mark methods that use libraries of JVM only by `@Platforms(Array(Platform.JVM))`

## Measure compilation time

- [circe-argonaut-compile-times](https://github.com/stephennancekivell/circe-argonaut-compile-times) compares deeply
  nested classes with argonaut, circe, and play-json
- [scala3-compile-tests](https://github.com/pme123/scala3-compile-tests) compares Scala 3 enums with circe
- [A talk of Mateusz Kubuszok](https://www.youtube.com/watch?v=scWvlO_fb78), co-author of
  [Chimney](https://github.com/scalalandio/chimney), explains how a trick from jsoniter-scala makes derivation faster

To make your code compile faster, see [the how-to](../docs/how-tos/compilation-time.md).

## See other comparisons

- [kostya/benchmarks](https://github.com/kostya/benchmarks/tree/master#json): parsers for many programming languages
- [simdjson-java](https://github.com/simdjson/simdjson-java/pull/31): the fastest parsers for Java
- [borer](https://github.com/sirthias/borer/pull/30): parsers for Scala, with messages of real APIs
- [scala-serialization](https://github.com/dkomanov/scala-serialization/pull/8) and
  [serialization-benchmark](https://github.com/saint1991/serialization-benchmark): binary and text formats for Scala
- [json-bench](https://github.com/tkrs/json-bench): serializers for Scala, with synthetic messages
- [scala-json-parsers-performance](https://github.com/yanns/scala-json-parsers-performance): parsing from strings
- [mison](https://github.com/guillaumebort/mison/pull/1): a filter that finds fields without parsing of everything
