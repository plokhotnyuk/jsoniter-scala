# Supported types

`JsonCodecMaker.make` derives codecs for the types below and any combinations of them. JSON in tables is written by
codecs with the default configuration.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

```scala mdoc:invisible
import com.github.plokhotnyuk.jsoniter_scala.decimal64._
import com.github.plokhotnyuk.jsoniter_scala.docs.Types._
import com.github.plokhotnyuk.jsoniter_scala.opt._
import java.time._
import java.util.UUID
import scala.collection.immutable._
```

## Numbers, strings, and booleans

```scala mdoc:passthrough
println(table(
  row("Byte, Short, Int, Long, BigInt", 42),
  row("Float, Double", 0.1),
  row("BigDecimal", BigDecimal("12.50")),
  row("Decimal64, Decimal64Of", Decimal64.fromString("12.5")),
  row("Boolean", true),
  row("Char, String", "a"),
  row("java.util.UUID", new UUID(0x123e4567e89b12d3L, 0xa456426614174000L))
))
```

Boxed Java types, like `java.lang.Integer`, are supported too. `NaN` and infinite values can't be serialized, because
JSON has no numbers for them: serialization throws `JsonWriterException`.

## Date and time

Only ISO-8601 representation is supported:

```scala mdoc:passthrough
println(table(
  row("Instant", Instant.parse("2026-12-31T12:30:45Z")),
  row("LocalDate", LocalDate.of(2026, 12, 31)),
  row("LocalTime", LocalTime.of(12, 30, 45)),
  row("LocalDateTime", LocalDateTime.of(2026, 12, 31, 12, 30, 45)),
  row("OffsetTime", OffsetTime.parse("12:30:45+01:00")),
  row("OffsetDateTime", OffsetDateTime.parse("2026-12-31T12:30:45+01:00")),
  row("ZonedDateTime", ZonedDateTime.parse("2026-12-31T12:30:45+01:00[Europe/Warsaw]")),
  row("Duration", Duration.ofMinutes(90)),
  row("Period", Period.of(1, 2, 3)),
  row("Year", Year.of(2026)),
  row("YearMonth", YearMonth.of(2026, 12)),
  row("MonthDay", MonthDay.of(12, 31)),
  row("ZoneId", ZoneId.of("Europe/Warsaw")),
  row("ZoneOffset", ZoneOffset.ofHours(1))
))
```

On Scala.js and Scala Native time zones other than `UTC` need a
[time zone database](https://cquiroz.github.io/scala-java-time/#time-zones).

## Collections and tuples

```scala mdoc:passthrough
println(table(
  row("List, Vector, Set, Array, IArray, Iterator", List(1, 2)),
  row("BitSet", BitSet(1, 2)),
  row("Map, IntMap, LongMap", Map("a" -> 1, "b" -> 2)),
  row("(Int, String)", (1, "a")),
  row("(id: Int, name: String)", (id = 1, name = "a"))
))
```

Tuples can have any size. Named tuples need Scala 3.7 or later.

All standard collections are supported: immutable and mutable, sorted and not. An implicit `Ordering` from the scope of
the `make` call is used for sorted ones.

Keys of maps can be numbers, booleans, strings, enums, `java.util.UUID`, `java.time.*`, literal types, and value classes
of them. For other keys define a `JsonKeyCodec`, or use the [`mapAsArray`](codec-options.md#maps) option.

## Optional values

```scala mdoc:passthrough
println(table(
  row("Option[Int]", Option(1)),
  row("Option[Int]; for None", None: Option[Int]),
  row("Opt[Int]; for Opt.empty", Opt.empty[Int], JsonCodecMaker.make[Opt[Int]]),
  row("Either[String, Int]", Right(1): Either[String, Int], {
    implicit val eitherCodec: JsonValueCodec[Either[String, Int]] = JsonCodecMaker.make
    eitherCodec
  })
))
```

`T | Null` is serialized as `T` or `null`. Fields with `None` or `Opt.empty` are skipped, unless you turn
[`transientNone`](codec-options.md#output-of-fields) off.

## Classes

```scala mdoc
case class Device(id: Int, model: String = "")

println(writeToString(Device(1, "X"))(using JsonCodecMaker.make))
```

- Case classes, and other classes with getters for all arguments of the primary constructor
- Multiple parameter lists and default values, including those that depend on preceding parameters
- Value classes and opaque types, serialized as their underlying values
- Generic and higher-kinded types, when all their type parameters are known at the `make` call
- Recursive types, when [`allowRecursiveTypes`](codec-options.md#limits-for-untrusted-input) is on

## Enums and ADTs

```scala mdoc
enum Color extends java.lang.Enum[Color]:
  case Red, Green

sealed trait Shape

object Shape {
  case class Circle(radius: Double) extends Shape
  case object Point extends Shape
}

println(writeToString(List(Color.Red, Color.Green))(using JsonCodecMaker.make))
println(writeToString(List[Shape](Shape.Circle(1.5), Shape.Point))(using JsonCodecMaker.make))
println(writeToString(List[Shape](Shape.Circle(1.5), Shape.Point))(using JsonCodecMaker.makeWithoutDiscriminator))
```

- Java enums, Scala 3 enums that extend `java.lang.Enum`, and `scala.Enumeration` values are strings
- Sealed traits and classes, and other Scala 3 enums, are objects with a discriminator field, or
  [without it](make-methods.md)
- Literal types, and unions of literals of the same type, like `"A" | "B"`, are written as their values

## Not supported

These types need [a custom codec](../how-tos/unions-and-refined-types.md):

- Unions of different types, like `Int | String`
- `Option[T] | Null`, `Option[Opt[T]]`, and similar types with different empty values, which are the same `null` in JSON
- Classes without getters for constructor arguments, like `java.io.File`
- Graphs of instances with cycles
