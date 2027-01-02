# Squeeze more performance

Defaults are fast already. [Measure](run-benchmarks.md) on your messages before and after each step. The first
2 sections are about data, so they help with other JSON libraries too. The next ones are about jsoniter-scala.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import java.time.Instant
```

## Make messages shorter

Each byte costs time on both sides. Here is the same trade before and after:

```scala mdoc:silent
case class Trade(instrumentId: Long, executedAt: Instant, currency: String, isAggressor: Boolean)

case class ShortTrade(
  @named("i") instrumentId: Long,
  @named("t") executedAt: Long, // in milliseconds
  @named("c") currency: String = "USD",
  @named("a") isAggressor: Boolean = false
)

implicit val tradeCodec: JsonValueCodec[Trade] = JsonCodecMaker.make
implicit val shortTradeCodec: JsonValueCodec[ShortTrade] = JsonCodecMaker.make

val time = Instant.parse("2026-12-31T12:30:45.123Z")
```

```scala mdoc
println(writeToString(Trade(42, time, "USD", false)))
println(writeToString(ShortTrade(42, time.toEpochMilli)))
```

- **Short keys** by `@named`: names in Scala stay readable. Compression hides most of the difference in traffic, but long
  keys still should be parsed and compressed
- **Default values** for the most frequent cases: they aren't written. Both sides should know them, and changing them
  changes the meaning of stored messages
- **Numbers for time**: [milliseconds](timestamps.md#milliseconds) instead of ISO-8601 strings
- **Base64** [for bytes](binary-data.md) instead of arrays of numbers, and for long arrays of `Float`, see below
- **Rounded numbers**: `0.1 + 0.2` is written as `0.30000000000000004`. [Decimal64](replace-double.md) has no such tails
- **Tuples for tiny objects**: `(Double, Double)` is written as `[49.84,24.03]`. New elements break old readers, so use
  them for things that don't change, like coordinates

For long lists of records write columns instead of rows. Keys are written once, and no object is created for each record:

```scala mdoc:silent
case class Candle(time: Long, price: Double)

case class Candles(times: Array[Long], prices: Array[Double])

implicit val rowsCodec: JsonValueCodec[List[Candle]] = JsonCodecMaker.make
implicit val columnsCodec: JsonValueCodec[Candles] = JsonCodecMaker.make

val rows = List.tabulate(1000)(i => Candle(1798720200000L + i * 60000, 100.5 + i))
val columns = Candles(rows.map(_.time).toArray, rows.map(_.price).toArray)
```

```scala mdoc
println(writeToArray(rows).length)
println(writeToArray(columns).length)
```

Long arrays of numbers that people never read, like embeddings of texts or samples of sound, can be sent as bytes in
one Base64 string:

```scala mdoc:silent
import java.nio.{ByteBuffer, ByteOrder}

case class Embedding(text: String, vector: Array[Float])

val plainCodec: JsonValueCodec[Embedding] = JsonCodecMaker.make

val compactCodec: JsonValueCodec[Embedding] = {
  implicit val floatsCodec: JsonValueCodec[Array[Float]] = new JsonValueCodec[Array[Float]] {
    def decodeValue(in: JsonReader, default: Array[Float]): Array[Float] = {
      val bytes = in.readBase64AsBytes(null)
      if ((bytes.length & 3) != 0) in.decodeError("illegal length of vector")
      val xs = new Array[Float](bytes.length >> 2)
      ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer.get(xs)
      xs
    }

    def encodeValue(x: Array[Float], out: JsonWriter): Unit = {
      val bytes = ByteBuffer.allocate(x.length << 2).order(ByteOrder.LITTLE_ENDIAN)
      bytes.asFloatBuffer.put(x)
      out.writeBase64Val(bytes.array, doPadding = true)
    }

    def nullValue: Array[Float] = null
  }
  JsonCodecMaker.make
}

val random = new scala.util.Random(42)
val embedding = Embedding("Hello", Array.fill(1536)(random.nextFloat() * 2 - 1))
```

```scala mdoc
println(writeToArray(embedding)(using plainCodec).length)
println(writeToArray(embedding)(using compactCodec).length)
```

- All bits are kept, also for `NaN` and infinite values, which can't be written as JSON numbers
- Both sides should use the same order of bytes. Little-endian is native for most processors, and for typed
  arrays of JavaScript on them
- `Float` takes 5.3 characters, and `Long` or `Double` 10.7. So short numbers, like `0.5` or `42`, are better as they are

## Do less work

- Remove fields that you don't use from classes: skipping is faster than parsing
- Keep a part that you only forward [as raw bytes](raw-json.md)
- Serialize a part that is the same in many messages once, and write its bytes by `writeRawVal`
- Handle elements of huge arrays [one by one](../tutorials/streams.md), without holding all of them in memory

To route a message, read one field and stop. The rest isn't even looked at, so it
[isn't validated](../reference/security.md#skipped-values-arent-validated) too:

```scala mdoc:silent
val typeCodec = new JsonValueCodec[String] {
  def decodeValue(in: JsonReader, default: String): String =
    if (in.isNextToken('{') && in.skipToKey("type")) in.readString(null)
    else in.decodeError("expected object with type")

  def encodeValue(x: String, out: JsonWriter): Unit = out.encodeError("not supported")

  def nullValue: String = null
}

val message = """{"id":1,"type":"order","items":["many","of","them"]}""".getBytes
```

```scala mdoc
println(readFromArray(message, ReaderConfig.withCheckForEndOfInput(false))(using typeCodec))
```

## Select compact types

Less memory means less work for the garbage collector. This is how much is allocated to parse 1000 values:

```scala mdoc:passthrough
println(com.github.plokhotnyuk.jsoniter_scala.docs.Memory.table)
```

- `Array` and `IArray` are compared by references, also in case classes. Use `immutable.ArraySeq` to compare elements
- [`Opt`](../tutorials/opt.md) and [`Decimal64`](../tutorials/decimal64.md) are for Scala 3 only. `T | Null` is between
  `Opt` and `Option`: it boxes numbers, but has no wrapper
- [Unions of literals](unions-and-refined-types.md#unions-of-literals) don't allocate strings either
- `BitSet` accepts values [below 1024](../reference/codec-options.md#limits-for-untrusted-input) by default
- Use `java.time` types instead of `String` when you convert them later: they are parsed from bytes directly
- Use classes instead of `Map[String, _]` when keys are known

## Help codecs to match names

- **Define fields in the order of JSON.** The codec expects the next field of the class, and compares its name with bytes of
  the key. Keys in other order are decoded and searched
- **Use ASCII names for all keys.** One key with other or escaped characters turns off comparison of bytes for the whole
  class
- **Put frequent cases of enums and ADTs first.** Up to 8 names with up to 64 characters in total are compared one by one,
  in the order of definition. More names are found by hash codes. Cases of ADTs are always checked one by one when they are
  written
- **Send discriminators first.** `withRequireDiscriminatorFirst(false)` allows any position, but scans the object to find it
- **Write cases without fields as strings.** Use `makeWithoutDiscriminator` for ADTs, or enums that extend `java.lang.Enum`:

```scala mdoc:silent
sealed trait Status

object Status {
  case object Filled extends Status // the most frequent is the first
  case object Rejected extends Status
}
```

```scala mdoc
println(writeToString[Status](Status.Filled)(using JsonCodecMaker.make))
println(writeToString[Status](Status.Filled)(using JsonCodecMaker.makeWithoutDiscriminator))
```

## Select options

- `withCheckFieldDuplication(false)` removes the check for duplicated keys. Use it for trusted input only
- `withAllowStringifiedNumbers`, `withAllowDecimalNotationForIntegers`, and `makeCirceLike` are slower
- `withIndentionStep` and `withEscapeUnicode` make messages longer
- `withAppendHexDumpToParseException(false)` makes errors cheaper when they are frequent

## Define only top-level codecs

- **Use `implicit val`** for codecs of whole messages, and don't call `make` for each request. A `given` constant is a
  `lazy val` under the hood: each access checks that it is initialized, and initialization from several threads can end
  with a deadlock in complex code
- **Define codecs before their first use**, and common ones above others. An `implicit val` that isn't initialized yet is
  `null`, and that leads to `NullPointerException`
- **Don't define codecs for nested types**, except large ones that are [common for many messages](compilation-time.md#share-codecs-of-large-nested-types).
  The macro generates private methods for them, which are easier to inline on all platforms, and don't box values of types
  based on primitives
- **Don't combine codecs** of values and keys in [one `JsonCodec`](../reference/reader-and-writer.md#codec-for-keys-of-maps),
  if you use JDK 22 or versions before 21.0.8. It can slow down programs with many threads there

## Use bytes and your own buffers

Strings are converted to bytes and back. Use `readFromArray`, `readFromByteBuffer`, or `readFromStream`, which take what
came from the network, and don't create a `String` between.

`writeToArray` allocates an array for each result. If your server gives a buffer, then write to it:

```scala mdoc:silent
val buffer = new Array[Byte](4096)
val end = writeToSubArray(ShortTrade(42, time.toEpochMilli), buffer, 0, buffer.length)
```

```scala mdoc
println(new String(buffer, 0, end, "UTF-8"))
```

Leave [spare space](../reference/routines.md#byte-buffers-and-parts-of-arrays) at its end.

## Set sizes of internal buffers

Each thread keeps its buffers. When a message is larger, the buffer grows by copying, then is replaced by a new one of the
preferred size after the call. So set preferred sizes to fit most messages:

```scala mdoc:silent
val writerConfig = WriterConfig.withPreferredBufSize(128 * 1024) // for messages over 32 KB
val readerConfig = ReaderConfig.withPreferredCharBufSize(32 * 1024) // for non-ASCII strings over 4096 characters
```

They can take that memory in each thread that uses them.

On JVMs, non-ASCII strings that are fully loaded into the byte buffer skip the buffer for chars. So `preferredCharBufSize`
matters only where long strings can be split between reads:

- **Synchronous streams**: `readFromStream` and `scanJsonValuesFromStream` with a `java.io.InputStream`, including one
  made from an fs2, ZIO, or Pekko stream, read it by parts of the byte buffer
- **Asynchronous streams**: if chunks of fs2, ZIO, or Pekko streams are collected to a whole message or a line, and parsed
  by `readFromArray` as [advised](huge-files.md#work-with-asynchronous-streams), then strings are fully loaded and it
  doesn't matter

On Scala.js and Scala Native the buffer for chars is used for all non-ASCII strings.

## Don't waste buffers of virtual threads

A new thread allocates about 40 KB of buffers for its first parsing, and 32 KB for its first serialization. Virtual
threads are often created for one request, so they never reuse them. For messages of up to several kilobytes use
`...Reentrant` versions, which allocate only what they need:

```scala mdoc:silent
val request = """{"i":42,"t":1798720245123}""".getBytes

def handle(): Array[Byte] = writeToArrayReentrant(readFromArrayReentrant[ShortTrade](request))
```

Or parse and serialize in a pool of platform threads. In usual threads `...Reentrant` versions are slower.

## Keep direct access to strings

On JVMs, versions after 2.46.0 read bytes of strings and create new strings without copying, through internals of `String`. It
works by default. Without it serialization of messages with many strings was 1.3-1.9 times slower on Oracle GraalVM 25.

| JVM | Bytes are read by | Strings are created by |
|---|---|---|
| JDK 11-17 | `sun.misc.Unsafe` | `MethodHandle` |
| JDK 18 or later | `VarHandle` | `MethodHandle` |

**Warning: set the `Multi-Release` attribute when you build an uber JAR.** Classes for JDK 18 or later are in a separate
directory of our JARs, and without this attribute JVM silently ignores them and takes ones for JDK 11-17. They need
`sun.misc.Unsafe`, that will be removed from JDK, so `--add-opens` can't help them. Other libraries can lose speed too: Fory was
1.4 times slower without it in [our benchmarks](../../benchmarks/index.md#what-changed). For
[sbt-assembly](https://github.com/sbt/sbt-assembly) add to settings of your application:

```scala mdoc:invisible
import com.github.plokhotnyuk.jsoniter_scala.docs.SbtSyntax._
```

```scala mdoc:silent
assembly / packageOptions += Package.ManifestAttributes("Multi-Release" -> "true")
```

For other tools find how to add `Multi-Release: true` to the manifest. Then check the built file:

```sh
unzip -p app.jar META-INF/MANIFEST.MF | grep Multi-Release
```

The access is turned off silently, and slower public methods of `String` are used:

- In native images, and on big-endian platforms
- When JVM is started with `--sun-misc-unsafe-memory-access=deny`, or its image has no `jdk.unsupported` module. On JDK 18 or
  later `--add-opens=java.base/java.lang=ALL-UNNAMED` turns the access on again
- With `-XX:-CompactStrings`, only for creating of strings

JDK 24 or later prints a warning about `sun.misc.Unsafe` at the first use. Hide it by the same `--add-opens` option, or by
`--sun-misc-unsafe-memory-access=allow`. Speed is the same with and without them.

## Tune JVM

- Try other JVMs. Oracle GraalVM 25 is the fastest in [our benchmarks](../../benchmarks/index.md#all-results)
- Split classes with more than 150 optional fields to nested ones. HotSpot never compiles methods that are larger than 8000
  bytes, so their codecs can stay interpreted, which is many times slower. If you can't change classes, then add the
  `-XX:-DontCompileHugeMethods` option

## Measure

- Compare variants by [JMH](https://github.com/sbt/sbt-jmh), with real messages. See [how to run benchmarks](run-benchmarks.md). A simple loop with a timer gives wrong results
- Find what is slow in your service by [async-profiler](https://github.com/async-profiler/async-profiler). Often it isn't
  JSON
