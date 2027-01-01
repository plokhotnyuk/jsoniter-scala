# Validate JSON

Check that text is valid JSON when you have no classes for it.

## Parse it to an AST

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.circe.JsoniterScalaCodec._
import com.github.plokhotnyuk.jsoniter_scala.core._
import io.circe.Json

def error(bytes: Array[Byte]): Option[String] =
  try {
    readFromArray[Json](bytes, ReaderConfig.withAppendHexDumpToParseException(false))
    None
  } catch { case ex: JsonReaderException => Some(ex.getMessage) }
```

```scala mdoc
println(error("""{"a":[1,2.5,null]}""".getBytes))
println(error("[1.2.3]".getBytes))
println(error("[1,]".getBytes))
println(error("{a:1}".getBytes))
println(error("[01]".getBytes))
println(error("\"\\x\"".getBytes))
println(error(Array('"', 0xFF, '"').map(_.toByte)))
```

It needs the `jsoniter-scala-circe` [module](../reference/modules.md). The JSON standard allows parsers to differ in two things.
Here they are:

- Duplicated keys are accepted, and the last value wins
- Very long numbers and deep nesting are errors, see [limits](../reference/circe.md#differences-from-circe)

## Validate without an AST

To check gigabytes with a small heap, use [the codec that reads values and forgets them](platforms.md#build-a-command-line-tool).
It needs only the core module.

## Don't use skip

A codec that calls only `in.skip()` is faster, but accepts broken JSON:

```scala mdoc:silent
val skipCodec = new JsonValueCodec[Unit] {
  def decodeValue(in: JsonReader, default: Unit): Unit = in.skip()

  def encodeValue(x: Unit, out: JsonWriter): Unit = ()

  def nullValue: Unit = ()
}
```

```scala mdoc
println(readFromString("[1.2.3,}]")(using skipCodec))
```

## Validate the structure too

If you know the structure, then parsing by a derived codec with `withSkipUnexpectedFields(false)` checks types and names of
fields, and duplicated fields.
