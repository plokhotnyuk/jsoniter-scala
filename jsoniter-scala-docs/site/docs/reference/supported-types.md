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

Tuples can have any size. Types that are calculated from tuples are supported too, like `Tuple.Concat[A, B]` or
`Tuple.Map[A, Option]`.

All standard collections are supported: immutable and mutable, sorted and not. An implicit `Ordering` from the scope of
the `make` call is used for sorted ones.

Keys of maps can be numbers, booleans, strings, enums, `java.util.UUID`, `java.time.*`, literal types, and value classes
of them. For other keys define a `JsonKeyCodec`, or use the [`mapAsArray`](codec-options.md#maps) option.

## Named tuples

They are written as JSON objects, like case classes, but don't need a definition. Use them for small messages that are
needed in one place. Scala 3.7 or later is required:

```scala mdoc:silent
type Flight = (number: String, from: String, to: String, gate: Option[String])

implicit val flightCodec: JsonValueCodec[Flight] = JsonCodecMaker.make
```

```scala mdoc:silent
val flight = readFromString[Flight]("""{"to":"WAW","from":"KBP","number":"PS 101"}""")
```

```scala mdoc
println(s"${flight.number} to ${flight.to}, gate ${flight.gate.getOrElse("is unknown")}")
```

Add fields to a value without a new class:

```scala mdoc
println(writeToString(flight ++ (delay = 45, isBoarding = false))(using JsonCodecMaker.make))
```

Or let the compiler calculate the type from a class. Here all fields of `Profile` become optional, to accept partial updates:

```scala mdoc:silent
case class Profile(name: String, city: String, age: Int)

type ProfilePatch = NamedTuple.Map[NamedTuple.From[Profile], Option]

implicit val patchCodec: JsonValueCodec[ProfilePatch] = JsonCodecMaker.make

def update(x: Profile, patch: ProfilePatch): Profile =
  Profile(patch.name.getOrElse(x.name), patch.city.getOrElse(x.city), patch.age.getOrElse(x.age))
```

```scala mdoc
println(update(Profile("Ann", "Kyiv", 30), readFromString[ProfilePatch]("""{"city":"Lviv"}""")))
```

- Other operations work too: `Concat`, `Take`, `Drop`, `Zip`, and more. `NamedTuple.DropNames` gives an array instead of an object
- Options of codecs are applied as for classes: names are mapped, `None` and empty collections are skipped, and missing
  required fields are errors
- There are no default values and annotations. Use case classes if you need them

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
- [Generic and higher-kinded types](#generic-classes)
- Recursive types, when [`allowRecursiveTypes`](codec-options.md#limits-for-untrusted-input) is on

## Generic classes

Define a wrapper once, and derive codecs for each type of its elements:

```scala mdoc:silent
case class Page[A](items: List[A], next: Option[String] = None)

case class Track(title: String, seconds: Int)

implicit val tracksCodec: JsonValueCodec[Page[Track]] = JsonCodecMaker.make
```

```scala mdoc
println(writeToString(Page(List(Track("Shchedryk", 74), Track("Oi u luzi", 185)), Some("p2"))))
```

When there are many types of elements, use a method that takes their codec. The code of `Page` is generated once, and the
compiler reports an error if the codec of elements is missing:

```scala mdoc:silent
def pageCodec[A](implicit codec: JsonValueCodec[A]): JsonValueCodec[Page[A]] = JsonCodecMaker.make

case class Artist(name: String, country: String)

implicit val artistCodec: JsonValueCodec[Artist] = JsonCodecMaker.make
implicit val artistsCodec: JsonValueCodec[Page[Artist]] = pageCodec
```

```scala mdoc
println(readFromString[Page[Artist]]("""{"items":[{"name":"DakhaBrakha","country":"UA"}]}"""))
```

Each call of the method creates a new codec, so keep results in `val`s, as above.

Sealed traits can be generic too, like a reply of an API with any result:

```scala mdoc:silent
sealed trait Reply[+A]

object Reply {
  case class Done[A](result: A) extends Reply[A]
  case class Failed(reason: String) extends Reply[Nothing]
}

implicit val replyCodec: JsonValueCodec[Reply[Track]] = JsonCodecMaker.make
```

```scala mdoc
println(writeToString[Reply[Track]](Reply.Done(Track("Shchedryk", 74))))
println(writeToString[Reply[Track]](Reply.Failed("not found")))
```

A parameter can be a type with its own parameter (a higher-kinded type). So one class describes both a draft, where anything
can be missing, and a published book:

```scala mdoc:silent
type Id[A] = A

case class Book[F[_]](title: F[String], year: F[Int])

val draftCodec: JsonValueCodec[Book[Option]] = JsonCodecMaker.make
val bookCodec: JsonValueCodec[Book[Id]] = JsonCodecMaker.make
```

```scala mdoc
println(readFromString("""{"title":"Tygrolovy"}""")(using draftCodec))
println(readFromString("""{"title":"Tygrolovy","year":1944}""")(using bookCodec))
```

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

## Scala 3 types

[Named tuples](#named-tuples) and [enums](#enums-and-adts) are described above. Here are others, all in one ticket:

```scala mdoc:silent
object Train {
  opaque type Seat = Int

  object Seat {
    def apply(x: Int): Seat = x
  }
}

case class Ticket(
  seat: Train.Seat,           // an opaque type is written as its underlying type
  wagon: "sleeper" | "couch", // only these values are accepted
  extras: IArray[String],     // an immutable array without wrappers
  discount: Int | Null,       // null without Option
  stops: String *: (String, String) // the same as (String, String, String)
)

implicit val ticketCodec: JsonValueCodec[Ticket] = JsonCodecMaker.make
```

```scala mdoc
println(writeToString(Ticket(Train.Seat(17), "couch", IArray("tea"), null, ("Kyiv", "Lviv", "Przemysl"))))
```

- Checks of opaque types aren't called by derived codecs, see [how to add them](../how-tos/unions-and-refined-types.md#opaque-types-with-checks)
- Opaque types can have parameters, like `opaque type Id[T] = Long` that differs for users and orders
- [`Opt`](opt.md) and [`Decimal64`](decimal64.md) replace `Option` and `BigDecimal` without allocations

## Not supported

These types need [a custom codec](../how-tos/unions-and-refined-types.md):

- Unions of different types, like `Int | String`
- `Option[T] | Null`, `Option[Opt[T]]`, and similar types with different empty values, which are the same `null` in JSON
- Classes without getters for constructor arguments, like `java.io.File`
- Graphs of instances with cycles
