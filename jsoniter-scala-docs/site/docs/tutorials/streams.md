# Parse streams of JSON values and huge JSON arrays

Write and read files that are larger than memory: values are processed one by one.

Dependencies are the same as in [Getting started](getting-started.md).

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import java.io._
import java.nio.file.{Files, Path}
import scala.util.Using

case class Reading(sensorId: Int, value: Double)

given readingCodec: JsonValueCodec[Reading] = JsonCodecMaker.make

def readings: Iterator[Reading] = Iterator.tabulate(100000)(i => Reading(i % 10, i / 10.0))
```

## Write a stream of values

JSON values separated by new lines are a common format for logs and exports. Values are created by the iterator while they
are written:

```scala mdoc:silent
val lines: Path = Files.createTempFile("readings", ".jsonl")

Using.resource(new BufferedOutputStream(Files.newOutputStream(lines))) { out =>
  readings.foreach { x =>
    writeToStream(x, out)
    out.write('\n')
  }
}
```

```scala mdoc
println(s"${Files.size(lines)} bytes")
```

Here `BufferedOutputStream` helps, because values are small, and each of them is written by a separate call.

## Read it

Pass a function that handles one value. It returns `true` to continue:

```scala mdoc:silent
var count = 0
var max = 0.0

Using.resource(Files.newInputStream(lines)) { in =>
  scanJsonValuesFromStream[Reading](in) { x =>
    count += 1
    max = Math.max(max, x.value)
    true
  }
}
```

```scala mdoc
println(s"$count values, max is $max")
```

Input doesn't need buffering, because the reader has its own buffer.

## Stop early

Return `false` when you found what you need, and the rest of the file isn't parsed:

```scala mdoc:silent
var found: Option[Reading] = None

Using.resource(Files.newInputStream(lines)) { in =>
  scanJsonValuesFromStream[Reading](in) { x =>
    if (x.value > 100) found = Some(x)
    found.isEmpty
  }
}
```

```scala mdoc
println(found)
```

## Write a huge array

When a single valid JSON is required, write an array. The codec for `Iterator` doesn't hold values in memory:

```scala mdoc:silent
given readingsCodec: JsonValueCodec[Iterator[Reading]] = JsonCodecMaker.make

val array: Path = Files.createTempFile("readings", ".json")

Using.resource(Files.newOutputStream(array))(out => writeToStream(readings, out))
```

## Read it

Use `scanJsonArrayFromStream` with the codec for one element. `readFromStream` would hold the whole array in memory:

```scala mdoc:silent
val sums = new Array[Double](10)

Using.resource(Files.newInputStream(array)) { in =>
  scanJsonArrayFromStream[Reading](in) { x =>
    sums(x.sensorId) += x.value
    true
  }
}
```

```scala mdoc
println(sums.take(3).toList)
```

## Handle errors

An error in one value stops parsing, and the rest of the stream can't be parsed. Values before it are already
handled, so use a transaction or a temporary file if you need all or nothing:

```scala mdoc:silent
val cut = new ByteArrayInputStream("""{"sensorId":1,"value":1.5} {"sensorId":2,"val""".getBytes)
```

```scala mdoc:crash
scanJsonValuesFromStream[Reading](cut, ReaderConfig.withAppendHexDumpToParseException(false)) { x =>
  println(x)
  true
}
```

Don't call other parsing routines from the function, or use [`...Reentrant` versions](../reference/routines.md#nested-calls).

```scala mdoc:invisible
Files.delete(lines)
Files.delete(array)
```

## Challenge

Increase the number of values to 10 million (it takes about 600 MB on disk), and run the script with 64 MB of heap: add `//> using javaOpt -Xmx64m`.
