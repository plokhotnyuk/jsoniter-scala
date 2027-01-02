# JSON benchmarks

These are the numbers behind the chart on [the main page](../index.md). Each library parses and serializes the same 5
real-world messages.

```scala mdoc:reset-object:invisible
import com.github.plokhotnyuk.jsoniter_scala.docs.Speed
```

## How to read the tables

- **Parse** and **Serialize** are thousands of messages per second, in one thread. More is better
- **Memory** is kilobytes that the operation on the left allocates for one message. Less is better
- A dash means that there is no such benchmark for the library

Libraries are sorted by the speed of parsing. Tables show the top 5, and the button below each one shows all of them.

## Compared libraries

[borer](https://github.com/sirthias/borer), [circe](https://github.com/circe/circe),
[fory-json-scala](https://fory.apache.org/docs/next/json/scala),
[jackson-module-scala](https://github.com/FasterXML/jackson-module-scala), [json4s](https://github.com/json4s/json4s) with
its Jackson and native parsers, [play-json](https://github.com/playframework/play-json),
[smithy4s-json](https://github.com/disneystreaming/smithy4s), [spray-json](https://github.com/spray/spray-json),
[uPickle](https://github.com/com-lihaoyi/upickle), [weePickle](https://github.com/rallyhealth/weePickle),
[zio-blocks](https://github.com/zio/zio-blocks), [zio-json](https://github.com/zio/zio-json), and
[zio-schema-json](https://github.com/zio/zio-schema).

circe and play-json are also measured with jsoniter-scala: they keep their own data types and codecs, but parse and print
JSON by [our module for circe](../docs/how-tos/circe.md), or by
[play-json-jsoniter](https://github.com/evolution-gaming/play-json-tools).

## Results

```scala mdoc:passthrough
println(Speed.details)
```

## What changed

Since the previous results jsoniter-scala became 1.2 times faster on average, and fory-json-scala 1.4 times:

- **jsoniter-scala** after 2.46.0 reads and creates strings by
  [direct access to their internals](../docs/how-tos/performance.md#keep-direct-access-to-strings). GeoJSON is mostly numbers, so its
  speed is almost the same. circe and play-json with jsoniter-scala, and smithy4s-json, which is based on it, got a part of that
- **fory-json-scala** has the same version, but the JAR with benchmarks has the `Multi-Release` attribute now, so Fory runs
  its classes for newer JDKs. Only parsing of Twitter API is slower with them

## How it was measured

- Oracle GraalVM 25 on Intel Core Ultra 9 285K (up to 5.7 GHz) with 64 GB of DDR5-6400, and Ubuntu 26.04
- Scala 3.9.0 with options `-opt -opt-inline:**,!java.**`, which optimize and inline code
- [JMH](https://github.com/openjdk/jmh) with its `gc` profiler
- Data is parsed from bytes to case classes, and serialized from case classes to bytes

Speed depends on your messages, JVM, and hardware. So please [run benchmarks](../docs/how-tos/run-benchmarks.md) on your own.
To make your code faster, see [how to squeeze more performance](../docs/how-tos/performance.md).

## All results

**These results are outdated.** They were measured before [the changes in access to strings](#what-changed), so they show lower
speed of jsoniter-scala and fory-json-scala than the tables above. New ones for all JVMs and platforms will be published
later.

They have other JVMs, and many synthetic messages, like arrays of numbers.

| Platform | How it was measured |
|---|---|
| [JVM](https://plokhotnyuk.github.io/jsoniter-scala/index-jvm.html) | JDK 17, 21, 25, and 29 early access, GraalVM Community and Oracle GraalVM 17, 21, and 25. [Summary](https://docs.google.com/spreadsheets/d/1IxIvLoLlLb0bxUaRgSsaaRuXV0RUQ3I04vFqhDc2Bt8/edit?usp=sharing) |
| [Browsers](https://plokhotnyuk.github.io/jsoniter-scala/index-scalajs-arm.html) | Latest versions on Apple M5 Pro, Scala.js 1.23.0 with optimizations of the Closure compiler |
| [Scala Native](https://jmh.morethan.io/?source=https://raw.githubusercontent.com/plokhotnyuk/jsoniter-scala/refs/heads/gh-pages/scala-native.json) | Scala Native 0.5.13 with LLVM 21 and `-march=native`, on the same machine as JVM |

## Run in your browser

Measure Scala.js benchmarks on your own device, no installation is needed:

- [JS](https://plokhotnyuk.github.io/jsoniter-scala/scala-3-fullopt.html)
- [Wasm + JS](https://plokhotnyuk.github.io/jsoniter-scala/scala-3-fulllink.html), where JS is used for dependencies

See also [how to build them and merge their results](../docs/how-tos/run-benchmarks.md#run-in-browsers).
