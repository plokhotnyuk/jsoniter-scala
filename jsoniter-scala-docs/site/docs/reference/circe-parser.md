# circe booster: parser and printer

The `jsoniter-scala-circe` module parses and prints the JSON AST of [circe](https://circe.github.io/circe/) by
jsoniter-scala. Your circe codecs stay the same. It works without `circe-parser` and `circe-jawn`.

Together with [codecs of the booster](circe-codecs.md) it is 1.1-2.2 times faster than circe, 1.6 times on average, in
parsing and serialization of the 5 real-world messages from [the main page](../../index.md), on Oracle GraalVM 25.

```scala mdoc:invisible
import com.github.plokhotnyuk.jsoniter_scala.docs.SbtSyntax._
```

```scala mdoc:silent
libraryDependencies += "com.github.plokhotnyuk.jsoniter-scala" %% "jsoniter-scala-circe" % "@VERSION@"
```

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.circe.JsoniterScalaCodec._
import com.github.plokhotnyuk.jsoniter_scala.core._
import io.circe._
import io.circe.syntax._

case class Device(id: Int, model: String, note: Option[String] = None) derives Codec.AsObject
```

## Replace the parser and printer

| circe | With the booster |
|---|---|
| `parser.parse(s)` | `readFromString[Json](s)` |
| `parser.decode[A](s)` | `readFromString[Json](s).as[A]` |
| `x.asJson.noSpaces` | `writeToString(x.asJson)` |
| `x.asJson.deepDropNullValues.noSpaces` | `writeToString(x.asJson)(using jsonCodec(doSerialize = _ ne Json.Null))` |
| `x.asJson.noSpacesSortKeys` | `writeToString(x.asJson)(using jsonCodec(sortKeys = true))` |

```scala mdoc
println(readFromString[Json]("""{"id":1,"model":"HTC One X"}""").as[Device])
println(writeToString(Device(2, "iPhone X").asJson))
```

Use byte arrays, byte buffers, or streams instead of strings by [other routines](routines.md), for more speed.

Illegal JSON throws `JsonReaderException` instead of returning `Left(ParsingFailure)`.

## Options

`JsoniterScalaCodec.jsonCodec` creates a codec with other settings:

| Parameter | Default | Effect |
|---|---|---|
| `maxDepth` | 128 | Maximum depth of nested arrays and objects, for parsing and printing |
| `initialSize` | 8 | Initial size of maps for fields of objects |
| `doSerialize` | `_ => true` | Skips fields of objects when it returns `false` for their values |
| `numberParser` | `defaultNumberParser` | Parses numbers. The default one keeps them exact |
| `numberSerializer` | `defaultNumberSerializer` | Prints numbers |
| `sortKeys` | `false` | Sorts keys of objects |

```scala mdoc:silent
val customCodec = jsonCodec(doSerialize = _ ne Json.Null, sortKeys = true)
```

```scala mdoc
println(writeToString(Device(1, "HTC One X").asJson))
println(writeToString(Device(1, "HTC One X").asJson)(using customCodec))
```

Other parsers and serializers of numbers are in `io.circe.JsoniterScalaCodec`:

- `numberParser(mc, scaleLimit, digitsLimit)` rounds numbers, or changes their limits
- `jsCompatibleNumberSerializer` prints numbers as strings when JavaScript can lose their digits:

```scala mdoc:silent
val jsCodec = jsonCodec(numberSerializer = io.circe.JsoniterScalaCodec.jsCompatibleNumberSerializer)
```

```scala mdoc
println(writeToString(Json.obj("id" -> 9007199254740993L.asJson))(using jsCodec))
```

## Differences from circe

| Input | circe | Booster |
|---|---|---|
| Numbers with 308 digits or more | Parsed | Error, see `digitsLimit` |
| Numbers with the absolute scale of 6178 or more, like `1e7000` | Parsed | Error, see `scaleLimit` |
| More than 128 nested levels | Parsed | Error, see `maxDepth` |
| Strings with broken surrogate pairs, like `"\ud800"` | Parsed | Error |

These limits protect from [untrusted input](security.md). The number of fields in objects isn't limited, so limit the
length of input.

## JSON of circe in derived codecs

The implicit codec from `JsoniterScalaCodec` is also used by `JsonCodecMaker`, so a field can hold any JSON:

```scala mdoc:silent
import com.github.plokhotnyuk.jsoniter_scala.macros._

case class Event(id: Long, payload: Json)

given JsonValueCodec[Event] = JsonCodecMaker.make
```

```scala mdoc
println(readFromString[Event]("""{"id":1,"payload":{"tags":["a","b"]}}"""))
```
