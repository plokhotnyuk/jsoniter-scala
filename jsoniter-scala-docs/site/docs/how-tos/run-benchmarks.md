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
| Which instructions are hot? | `-prof perfasm`, `-prof dtraceasm`, or `-prof xperfasm` | Linux, macOS, or Windows accordingly, needs [hsdis](https://builds.shipilev.net/hsdis/) |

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

On macOS use `dtraceasm` instead. It runs `dtrace` by `sudo` without asking for a password, so enter it in the same
terminal before that:

```sh
sudo -v
sbt 'jsoniter-scala-benchmarkJVM/Jmh/run -prof dtraceasm -wi 10 -i 10 -p size=128 BigIntReading.jsoniterScala'
```

If `dtrace` is blocked by System Integrity Protection, then allow it by running `csrutil enable --without dtrace` in
recovery mode. This weakens protection of the system, so restore it by `csrutil enable` after profiling.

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

## Run in browsers

Open ready benchmarks, that are built from the latest `master`, no installation is needed:

- [JS](https://plokhotnyuk.github.io/jsoniter-scala/scala-3-fullopt.html)
- [Wasm + JS](https://plokhotnyuk.github.io/jsoniter-scala/scala-3-fulllink.html), where JS is used for dependencies

The batch mode stores results to a `.zip` file.

To build them from sources, use JDK 17 or later. The first command builds JS, and the second one builds Wasm that uses
[own modules](../reference/modules.md#wasm):

```sh
sbt -DassemblyJSBenchmarks ++3.9.0 jsoniter-scala-benchmarkJS/fullOptJS
sbt ++3.9.0 jsoniter-scala-benchmarkWASM/fullLinkJS
```

Run both even for Wasm only, because its page loads JS dependencies from the first build.

Then install [Binaryen](https://github.com/WebAssembly/binaryen) 134 or later, optimize Wasm by it, and collect both pages to one
directory. It can be published by any hosting of static files to measure on other devices:

```sh
jsoniter-scala-benchmark/collect-browser-pages.sh target/browser-benchmarks
python3 -m http.server 8001 --bind 127.0.0.1 -d target/browser-benchmarks
```

Open the page for [JS](http://localhost:8001/scala-3-fullopt.html), or for [Wasm + JS](http://localhost:8001/scala-3-fulllink.html),
which also loads React from the Internet. Compare them in the same browser with the same parameters, and keep the tab visible,
because browsers slow down hidden ones.

Merge unpacked results to one file:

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

## Measure start-up time

Build [a small program](platforms.md#build-a-small-program) for each platform, then run it 100 times by `perf` on Linux. On
Ubuntu it is in `linux-tools-common` and `linux-tools-generic` packages:

```sh
sudo sysctl kernel.perf_event_paranoid=1
perf stat -r 100 java --sun-misc-unsafe-memory-access=allow -jar main.jar >/dev/null
perf stat -r 100 node main.js >/dev/null
perf stat -r 100 node main-wasm/main.js >/dev/null
perf stat -r 100 ./main-graalvm >/dev/null
perf stat -r 100 ./main-native >/dev/null
```

Examples of results from one Linux machine, with versions that were the latest at that time:

| Program | Time, ms | CPU time, ms |
|---|---|---|
| JVM, Oracle GraalVM 25 early access | 92.8 | 205.7 |
| Scala.js to JS, Node.js 22 | 17.7 | 17.6 |
| Scala.js to Wasm, Node.js 22 | 26.8 | 27.4 |
| Native image, Oracle GraalVM 24 | 1.1 | 1.0 |
| Scala Native 0.5.7 | 1.0 | 0.8 |

## Measure a command-line tool

Build [the validator of JSON](platforms.md#build-a-command-line-tool), and get a huge file. This one takes
15.6 GB compressed, and much more after unpacking:

```sh
wget https://webtpa-public-access.s3.us-west-2.amazonaws.com/subfolder/2023_06_430_65B0_in_network_rates.json.gz
gunzip 2023_06_430_65B0_in_network_rates.json.gz
mv 2023_06_430_65B0_in_network_rates.json data.json
```

For a quick check use [a file of 26 MB](https://raw.githubusercontent.com/json-iterator/test-data/master/large-file.json).

Reading of files can be the slowest part, so check the speed of your disk first. Replace the name of the device by yours:

```sh
sudo hdparm -Tt /dev/nvme0n1p4
time java -XX:+UnlockExperimentalVMOptions -XX:+UseEpsilonGC -Xms8m -Xmx8m -XX:+AlwaysPreTouch -jar validate.jar < data.json
time ./validate-graalvm < data.json
time ./validate-native < data.json
```

Examples of results with a disk that reads 2.9 GB per second:

| Program | Time, s |
|---|---|
| JVM, Oracle GraalVM 25 early access | 36.8 |
| Native image, Oracle GraalVM 24 | 45.9 |
| Scala Native | 49.8 |

Native programs start faster, but JVM wins on long runs, because it optimizes code for the actual data.

## Compare one operation

Parsers and serializers of numbers depend on `Math.multiplyHigh`. Check how fast it is on your platform by
`multiply-high.scala`:

```scala mdoc:compile-only
object Main {
  def main(args: Array[String]): Unit = {
    var r = 0x3333333333333333L
    var i = 1L
    while (i <= 10000000000L) {
      r += Math.multiplyHigh(r, i)
      i += 1L
    }
    println(r)
  }
}
```

```sh
scala-cli --power package --assembly multiply-high.scala -f -o multiply-high.jar
time java -jar multiply-high.jar
scala-cli --power package --native --native-version 0.5.14 --native-mode release-full --native-gc none --native-lto thin --native-multithreading=false multiply-high.scala -f -o multiply-high-native
time ./multiply-high-native
```

Both print `9223372036854775806`. In our run it took 11.0 seconds with OpenJDK 21, and 16.7 seconds with Scala Native.

## Measure compilation time

- [circe-argonaut-compile-times](https://github.com/stephennancekivell/circe-argonaut-compile-times) compares deeply
  nested classes with argonaut, circe, and play-json
- [scala3-compile-tests](https://github.com/pme123/scala3-compile-tests) compares Scala 3 enums with circe
- [A talk of Mateusz Kubuszok](https://www.youtube.com/watch?v=scWvlO_fb78), co-author of
  [Chimney](https://github.com/scalalandio/chimney), explains how a trick from jsoniter-scala makes derivation faster

To make your code compile faster, see [the how-to](compilation-time.md).

## Go further

- Apply [ways to squeeze more performance](performance.md), and measure again
- Compare with our results for [JSON](../../benchmarks/index.md) and [`Decimal64`](../../benchmarks/decimal64.md)
- [Add your own benchmark](../project/contributing.md#add-a-benchmark) to the repository

## See other comparisons

- [kostya/benchmarks](https://github.com/kostya/benchmarks/tree/master#json): parsers for many programming languages
- [simdjson-java](https://github.com/simdjson/simdjson-java/pull/31): the fastest parsers for Java
- [borer](https://github.com/sirthias/borer/pull/30): parsers for Scala, with messages of real APIs
- [scala-serialization](https://github.com/dkomanov/scala-serialization/pull/8) and
  [serialization-benchmark](https://github.com/saint1991/serialization-benchmark): binary and text formats for Scala
- [json-bench](https://github.com/tkrs/json-bench): serializers for Scala, with synthetic messages
- [scala-json-parsers-performance](https://github.com/yanns/scala-json-parsers-performance): parsing from strings
- [mison](https://github.com/guillaumebort/mison/pull/1): a filter that finds fields without parsing of everything
