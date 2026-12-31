# Squeeze more performance

Defaults are fast already. Measure before and after each step, on your messages.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

## Use bytes

Strings are converted to bytes and back. Use `readFromArray`, `readFromByteBuffer`, or `readFromStream`, that take what
came from the network, and don't create a `String` between.

## Write to a prepared buffer

`writeToArray` allocates an array for each result. If your server gives a buffer, then write to it:

```scala mdoc:silent
case class Location(city: String, lat: Double, lon: Double)

given JsonValueCodec[Location] = JsonCodecMaker.make

val buffer = new Array[Byte](4096)
val end = writeToSubArray(Location("Lviv", 49.84, 24.03), buffer, 0, buffer.length)
```

```scala mdoc
println(new String(buffer, 0, end, "UTF-8"))
```

Leave [spare space](../reference/routines.md#byte-buffers-and-parts-of-arrays) at its end.

## Set sizes of internal buffers

Each thread keeps a buffer. When a message is larger, the buffer grows, then is replaced by a new one of the preferred
size after the call. So set the preferred size to the size of most messages:

```scala mdoc:silent
val writerConfig = WriterConfig.withPreferredBufSize(128 * 1024)
```

It takes that memory for each thread that writes JSON.

## Select fast types

- `Array` or `IArray` instead of `List` for numbers: no boxing
- [`Opt`](../tutorials/opt.md) instead of `Option`: no wrappers
- [`Decimal64`](../tutorials/decimal64.md) instead of `BigDecimal`
- `java.time` types and `UUID` instead of `String`, when you convert them later: they are parsed from bytes directly
- Enums and [unions of literals](unions-and-refined-types.md#unions-of-literals) instead of `String`

Remove fields that you don't use from classes: skipping is faster than parsing.

## Avoid slow options

- Send discriminators first, and don't use `withRequireDiscriminatorFirst(false)`
- `withAllowStringifiedNumbers`, `withAllowDecimalNotationForIntegers`, and `makeCirceLike` are slower
- `withCheckFieldDuplication(false)` makes parsing faster, but use it for trusted input only
- Indentation makes messages larger

## Measure

- Compare variants by [JMH](https://github.com/sbt/sbt-jmh), with real messages. See [how to run benchmarks](run-benchmarks.md). A simple loop with a timer gives wrong results
- Find what is slow in your service by [async-profiler](https://github.com/async-profiler/async-profiler). Often it isn't
  JSON
