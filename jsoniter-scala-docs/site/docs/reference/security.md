# Security limits and defaults

Default settings protect from the threats below when you parse untrusted input. The total length of JSON isn't limited, so
limit it yourself.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

## What is limited

| Threat | Protection by default | Option |
|---|---|---|
| Long numbers that overuse CPU | Less than 308 digits, `BigDecimal` scale below 6178 | [`bigIntDigitsLimit`, `bigDecimal...`](codec-options.md#limits-for-untrusted-input) |
| Collisions of hash codes | Up to 1024 inserts to maps and sets | [`mapMaxInsertNumber`, `setMaxInsertNumber`](codec-options.md#limits-for-untrusted-input) |
| Small numbers that allocate huge bit sets | Values below 1024 | [`bitSetValueLimit`](codec-options.md#limits-for-untrusted-input) |
| Long strings | Up to 4194304 chars | [`maxCharBufSize`](runtime-configuration.md) |
| Values that should be held in the input buffer, like raw ones | Up to 32 MB | [`maxBufSize`](runtime-configuration.md) |
| Stack overflow by nested values | Recursive types aren't compiled, unknown values are skipped without recursion | [`allowRecursiveTypes`](codec-options.md#limits-for-untrusted-input) |
| Scans for the discriminator | It should be the first field | [`requireDiscriminatorFirst`](codec-options.md#adts) |
| Smuggling by duplicated fields | They are errors | [`checkFieldDuplication`](codec-options.md#parsing-of-fields) |
| Smuggling by illegal encoding | Malformed UTF-8 is an error | Can't be turned off |
| Creation of unexpected classes | Codecs can create only classes that were known in compile time | Can't be turned off |

Exceptions have no stack traces by default, so errors are cheap when you are attacked by broken messages.

## Limit the length of input

Check the length before parsing. If it is unknown, wrap the stream to throw an exception. Don't just end it, because that
can silently cut numbers:

```scala mdoc:silent
import java.io.{ByteArrayInputStream, IOException, InputStream}

final class LimitedInputStream(in: InputStream, limit: Long) extends InputStream {
  private var count = 0L

  override def read(): Int = {
    val b = in.read()
    if (b >= 0) add(1)
    b
  }

  override def read(bs: Array[Byte], from: Int, len: Int): Int = {
    val n = in.read(bs, from, len)
    if (n > 0) add(n)
    n
  }

  override def close(): Unit = in.close()

  private def add(n: Int): Unit = {
    count += n
    if (count > limit) throw new IOException("too long input")
  }
}

given JsonValueCodec[List[Int]] = JsonCodecMaker.make

val in = new LimitedInputStream(new ByteArrayInputStream("[1,2,3,4,5]".getBytes), 10)
```

```scala mdoc
try println(readFromStream[List[Int]](in))
catch { case ex: IOException => println(ex.getMessage) }
```

Lists, arrays, and other sequences have no limits of their size, so only the length of input limits them. Use
[`scan...` routines](routines.md#streams) to process long arrays without holding them in memory.

## Keep data out of errors

Hex dumps in errors show a part of the input, that can be private. Turn them off if errors are logged or returned to
clients:

```scala mdoc:silent
val config = ReaderConfig.withAppendHexDumpToParseException(false)
```

```scala mdoc:crash
readFromString[List[Int]]("[1,2,secret]", config)
```

## Options that need care

- `withAllowRecursiveTypes(true)`: deeply nested input can cause a stack overflow
- `withRequireDiscriminatorFirst(false)`: nested objects with the discriminator at the end can overuse CPU
- Higher limits of numbers, maps, and sets
- `makeCirceLike` and `makeOpenapiLike` methods [change some of these defaults](make-methods.md#things-to-know)
- Custom codecs should have [own limits](reader-and-writer.md#rules-for-safe-codecs)
- The codec for the JSON AST of circe accepts up to 128 nested levels, use the `maxDepth` parameter of `jsonCodec` to
  change that
