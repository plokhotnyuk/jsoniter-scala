# circe booster: codecs

`CirceCodecs` from the `jsoniter-scala-circe` [module](modules.md) has implicit circe codecs for numbers and `java.time`
types, that replace the standard ones. Use them together with [the parser and printer](circe-parser.md).

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.circe.CirceCodecs._
import com.github.plokhotnyuk.jsoniter_scala.circe.JsoniterScalaCodec._
import com.github.plokhotnyuk.jsoniter_scala.core._
import io.circe._
import io.circe.syntax._
import java.time._

case class Payment(id: Long, amount: BigDecimal, date: LocalDate) derives Codec.AsObject
```

```scala mdoc
println(writeToString(Payment(1, BigDecimal("19.99"), LocalDate.of(2026, 12, 31)).asJson))
println(readFromString[Json]("""{"id":1,"amount":19.99,"date":"2026-12-31"}""").as[Payment])
```

Import `CirceCodecs._` where circe codecs are derived, because it doesn't change already derived ones.

## Types

| Types | JSON |
|---|---|
| `Byte`, `Short`, `Int`, `Long` | Number. Whole numbers like `1.0` or `1e2`, and strings with them, are also decoded |
| `Float`, `Double` | Number, or `null` for `NaN` and infinity. `null` is decoded to `NaN` |
| `BigInt`, `BigDecimal` | Number. Strings are also decoded |
| `Duration`, `Instant`, `LocalDate`, `LocalDateTime`, `LocalTime`, `MonthDay`, `OffsetDateTime`, `OffsetTime`, `Period`, `Year`, `YearMonth`, `ZonedDateTime` | String in the ISO-8601 format |

`ZoneId` and `ZoneOffset` are handled by codecs of circe.

## Differences from circe

JSON of values is the same, but decoding is stricter:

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
