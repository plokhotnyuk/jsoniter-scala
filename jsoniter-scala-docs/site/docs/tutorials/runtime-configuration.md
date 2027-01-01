# Use runtime configuration

Print readable JSON, tune errors, and tune buffers. These settings are passed with each call, so one codec can be used with
different ones.

Dependencies are the same as in [Getting started](getting-started.md).

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._

case class Server(host: String, ports: List[Int], description: String = "")

implicit val serverCodec: JsonValueCodec[Server] = JsonCodecMaker.make

val server = Server("localhost", List(80, 443), "Тест")
```

## Print readable JSON

```scala mdoc
println(writeToString(server, WriterConfig.withIndentionStep(2)))
```

Parsing needs no settings for that, whitespace is always skipped.

## Escape non-ASCII characters

It is for consumers that support ASCII only:

```scala mdoc
println(writeToString(server, WriterConfig.withEscapeUnicode(true)))
```

## Read errors

By default, an error shows its position, and bytes around it:

```scala mdoc:silent
val broken = """{"host":"localhost","ports":[80,"443"]}"""
```

```scala mdoc:crash
readFromString[Server](broken)
```

The offset is in the hexadecimal format: the row `00000020`, the column `0`. It is the quote before `443`, because a
number was expected.

## Make errors short

In production, a hex dump costs time, and can put private data to logs. Turn it off:

```scala mdoc:silent
val production = ReaderConfig.withAppendHexDumpToParseException(false)
```

```scala mdoc:crash
readFromString[Server](broken, production)
```

There is no stack trace by default. To find which code gets broken JSON, turn it on by
`withThrowReaderExceptionWithStackTrace(true)`.

## Parse a value followed by other data

Data after the value is an error, which protects from cut or merged messages. To ignore it:

```scala mdoc:silent
val prefixOnly = ReaderConfig.withCheckForEndOfInput(false)
```

```scala mdoc
println(readFromString[Server]("""{"host":"localhost","ports":[]} # comment""", prefixOnly))
```

## Limit and tune buffers

Lower limits when you know that messages are small, and strings in them are short:

```scala mdoc:silent
val small = production.withPreferredCharBufSize(64).withMaxCharBufSize(64)
```

```scala mdoc:crash
readFromString[Server](s"""{"host":"${"x" * 100}","ports":[]}""", small)
```

For large messages in streams, increase `preferredBufSize` of `ReaderConfig` and `WriterConfig` to read and write by
larger parts. Measure the speed before and after that.

See [the reference](../reference/runtime-configuration.md) for all options and their defaults.

## Challenge

- **Warm-up.** Launch a server with the `"🚀"` description, and escape it. Why are there 2 codes for one rocket?
- **Twist.** Play a detective: break one byte of JSON, turn off the hex dump, and find the byte only by the offset
- **Boss level.** An old program sends `"café"` in the ISO-8859-1 encoding. Reproduce that by `getBytes("ISO-8859-1")` and
  `readFromArray`. Which byte is guilty?

<details>
<summary>Show a solution of the boss level</summary>

```scala mdoc:silent
val cafe = """{"host":"café","ports":[]}""".getBytes("ISO-8859-1")
```

```scala mdoc:crash
readFromArray[Server](cafe)
```

It is `e9`, which is `é` in ISO-8859-1. In UTF-8, such a byte starts a character of 3 bytes, but the next one is a usual
quote. The reader reports that instead of showing a broken name to your users.

</details>
