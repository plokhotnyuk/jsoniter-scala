# Booster for circe

The `jsoniter-scala-circe` module makes [circe](https://circe.github.io/circe/) faster in 2 steps:

1. [Replace the parser and printer](#replace-the-parser-and-printer) of JSON trees. Your codecs stay the same
2. [Import faster codecs](#import-faster-codecs) of numbers and `java.time` types

Together they are 1.1-2.4 times faster than circe, 1.7 times on average, in parsing and serialization of the 5 real-world
messages from [the main page](../../index.md), on Oracle GraalVM 25.

`circe-parser` and `circe-jawn` aren't needed.

```scala mdoc:invisible
import com.github.plokhotnyuk.jsoniter_scala.docs.SbtSyntax._
```

```scala mdoc:silent
resolvers += Resolver.sonatypeCentralSnapshots
libraryDependencies += "com.github.plokhotnyuk.jsoniter-scala" %% "jsoniter-scala-circe" % "@VERSION@"
```

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.circe.JsoniterScalaCodec._
import com.github.plokhotnyuk.jsoniter_scala.core._
import io.circe._
import io.circe.generic.semiauto._
import io.circe.syntax._

case class Device(id: Int, model: String, note: Option[String] = None)

implicit val deviceCodec: Codec[Device] = deriveCodec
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

`deepDropNullValues` also drops `null` elements of arrays, and the codec with `doSerialize` keeps them.

Use byte arrays, byte buffers, or streams instead of strings by [other routines](routines.md), for more speed.

Illegal JSON throws `JsonReaderException` instead of returning `Left(ParsingFailure)`.

## Options of the parser and printer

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

## JSON of circe in derived codecs

The implicit codec from `JsoniterScalaCodec` is also used by `JsonCodecMaker`, so a field can hold any JSON:

```scala mdoc:silent
import com.github.plokhotnyuk.jsoniter_scala.macros._

case class Event(id: Long, payload: Json)

implicit val eventCodec: JsonValueCodec[Event] = JsonCodecMaker.make
```

```scala mdoc
println(readFromString[Event]("""{"id":1,"payload":{"tags":["a","b"]}}"""))
```

## Import faster codecs

`CirceCodecs` has implicit codecs that replace the standard ones of circe. Import them where circe codecs are derived,
because already derived ones aren't changed:

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.circe.CirceCodecs._
import com.github.plokhotnyuk.jsoniter_scala.circe.JsoniterScalaCodec._
import com.github.plokhotnyuk.jsoniter_scala.core._
import io.circe._
import io.circe.generic.semiauto._
import io.circe.syntax._
import java.time._

case class Payment(id: Long, amount: BigDecimal, date: LocalDate)

implicit val paymentCodec: Codec[Payment] = deriveCodec
```

```scala mdoc
println(writeToString(Payment(1, BigDecimal("19.99"), LocalDate.of(2026, 12, 31)).asJson))
println(readFromString[Json]("""{"id":1,"amount":19.99,"date":"2026-12-31"}""").as[Payment])
```

| Types | JSON |
|---|---|
| `Byte`, `Short`, `Int`, `Long` | Number. Whole numbers like `1.0` or `1e2`, and strings with them, are also decoded |
| `Float`, `Double` | Number, or `null` for `NaN` and infinity. `null` is decoded to `NaN` |
| `BigInt`, `BigDecimal` | Number. Strings are also decoded |
| `Duration`, `Instant`, `LocalDate`, `LocalDateTime`, `LocalTime`, `MonthDay`, `OffsetDateTime`, `OffsetTime`, `Period`, `Year`, `YearMonth`, `ZonedDateTime` | String in the ISO-8601 format |

`ZoneId` and `ZoneOffset` are handled by codecs of circe.

## Differences from circe

### Parser

| Input | circe | Booster |
|---|---|---|
| Numbers with 308 digits or more | Parsed | Error, see `digitsLimit` |
| Numbers with the absolute scale of 6178 or more, like `1e7000` | Parsed | Error, see `scaleLimit` |
| More than 128 nested levels | Parsed | Error, see `maxDepth` |
| Strings with broken surrogate pairs, like `"\ud800"` | Parsed | Error |

Values of parsed numbers are the same, but their exponents can be printed in other form: `1E+100` from `1e100`, and `1E-7` from
`0.0000001`. circe prints the original text.

These limits protect from [untrusted input](security.md). The number of fields in objects isn't limited, so limit the
length of input.

### Codecs

JSON of values is the same, except times and dates with times, other than `Instant`. They are written as by their `toString`,
and circe decodes them too:

| Value | circe | Booster |
|---|---|---|
| Without seconds | `"12:30:00"` | `"12:30"` |
| With a fraction of a second | `"12:30:45.12"` | `"12:30:45.120"` |

Decoding is stricter:

| Input | circe | Booster |
|---|---|---|
| `BigDecimal` with more than 34 digits | Exact | Rounded to 34 digits |
| `BigInt` with 308 digits or more, like `1e400` | Decoded | Error |
| `Year` in other formats than `"2026"` or `"+12026"`, like `"1"` or `"12026"` | Decoded | Error |
| `Duration` and `Period` in lower case, like `"p1d"` | Decoded | Error |
| `Instant` with 24 hours, like `"2026-12-31T24:00:00Z"` | Decoded as the next day | Error |

Messages of errors have only the name of the type, without the reason:

```scala mdoc
println(readFromString[Json]("""{"id":1,"amount":19.99,"date":"2026-13-31"}""").as[Payment])
```

To accept longer `BigInt` values, define a codec with your limit by `io.circe.JsoniterScalaCodec.bigIntCodec`.
