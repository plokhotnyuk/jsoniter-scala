# Benchmarks of real-world messages

These are the numbers behind the chart on [the main page](../index.md). Each library parses and serializes the same 5
messages.

```scala mdoc:reset-object:invisible
import com.github.plokhotnyuk.jsoniter_scala.docs.Speed
```

## How to read the tables

- **Parse** and **Serialize** are thousands of messages per second, in one thread. More is better
- **Memory** is kilobytes that the operation on the left allocates for one message. Less is better
- A dash means that there is no such benchmark for the library

Libraries are sorted by the speed of parsing.

## Results

```scala mdoc:passthrough
println(Speed.details)
```

## How it was measured

- Oracle GraalVM 25 on Intel Core Ultra 9 285K, by [JMH](https://github.com/openjdk/jmh) with its `gc` profiler
- Data is parsed from bytes to case classes, and serialized from case classes to bytes
- "circe with jsoniter-scala" and "play-json with jsoniter-scala" use their own data types and codecs, but parse and print
  JSON by jsoniter-scala

Speed depends on your messages, JVM, and hardware. So please [run benchmarks](https://github.com/plokhotnyuk/jsoniter-scala#run-jvm-benchmarks)
on your own hardware. Results for other JVMs, Scala.js, and Scala Native, and for synthetic messages, are in
[the `gh-pages` branch](https://github.com/plokhotnyuk/jsoniter-scala/tree/gh-pages).

To make your code faster, see [how to squeeze more performance](../docs/how-tos/performance.md).
