# Use runtime configuration

Print readable JSON, tune errors, and tune buffers. These settings are passed with each call, so one codec can be used with
different ones.

Dependencies are the same as in [Getting started](getting-started.md).

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._

case class Server(host: String, ports: List[Int], description: String = "")

given JsonValueCodec[Server] = JsonCodecMaker.make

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

Data after the value is an error, that protects from cut or merged messages. To ignore it:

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

Write a server with the `"café"` description by `writeToString`, convert it to bytes by `getBytes("ISO-8859-1")`, and parse
them by `readFromArray`. Is the error helpful?
