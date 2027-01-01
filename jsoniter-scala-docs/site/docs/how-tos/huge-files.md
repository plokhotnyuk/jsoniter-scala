# Process huge files and streams

[The tutorial](../tutorials/streams.md) shows how to read and write streams of values and arrays. Here are answers for special
cases.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import java.io._
import java.util.zip.{GZIPInputStream, GZIPOutputStream}

case class Event(id: Int, name: String = "")

implicit val eventCodec: JsonValueCodec[Event] = JsonCodecMaker.make
```

## Read compressed files

Wrap the stream, nothing else is needed:

```scala mdoc:silent
val compressed = {
  val bytes = new ByteArrayOutputStream
  val out = new GZIPOutputStream(bytes)
  (1 to 3).foreach(i => writeToStream(Event(i), out))
  out.close()
  bytes.toByteArray
}

var count = 0

scanJsonValuesFromStream[Event](new GZIPInputStream(new ByteArrayInputStream(compressed))) { _ =>
  count += 1
  true
}
```

```scala mdoc
println(count)
```

Values can follow each other without new lines.

## Skip broken lines

After an error the rest of the stream can't be parsed. If some lines can be broken, then split lines yourself, and parse each
of them:

```scala mdoc:silent
val lines = """{"id":1}
              |{"id":
              |{"id":3}""".stripMargin

val events = new BufferedReader(new StringReader(lines)).lines.toArray.toList.flatMap { line =>
  try Some(readFromString[Event](line.toString))
  catch { case _: JsonReaderException => None }
}
```

```scala mdoc
println(events)
```

It is slower than `scanJsonValuesFromStream`, because of strings. Count skipped lines, to notice when all of them are broken.

## Use several threads

- Many files: parse each one in its own thread. It is the simplest way, and it scales best
- One file: often reading and decompression are slower than parsing, so measure first
- Slow handling: collect values to batches in the `scan...` function, and pass them to other threads

Readers and writers are kept per thread, so routines are safe to call from many threads.

## Append to an array

`writeToStream` writes a whole value. To add elements one by one, write brackets and commas yourself:

```scala mdoc:silent
final class ArrayWriter(out: OutputStream) {
  private var isEmpty = true

  def add(x: Event): Unit = {
    out.write(if (isEmpty) '[' else ',')
    isEmpty = false
    writeToStream(x, out)
  }

  def close(): Unit = {
    if (isEmpty) out.write('[')
    out.write(']')
    out.close()
  }
}

val out = new ByteArrayOutputStream
val writer = new ArrayWriter(new BufferedOutputStream(out))
writer.add(Event(1))
writer.add(Event(2))
writer.close()
```

```scala mdoc
println(out)
```

If all elements are in an iterator, then use a codec for `Iterator` instead.

## Work with asynchronous streams

Routines block while they wait for data, so with fs2, ZIO, or Pekko streams:

- Collect the whole message, then call `readFromArray`. It is the best way for usual requests
- Split a long stream by new lines, and parse each line
- Or run a `scan...` routine on a virtual thread, with an `InputStream` made from the stream
