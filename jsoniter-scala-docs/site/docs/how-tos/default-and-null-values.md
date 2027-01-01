# Control default, empty, and null values

By default JSON is compact: fields with default values, empty collections, and `None` are skipped.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

```scala mdoc:silent
case class Task(id: Int, tags: List[String], owner: Option[String], priority: Int = 1)

val task = Task(1, Nil, None)
```

## Write skipped fields

Each kind has its own option:

```scala mdoc
println(writeToString(task)(using JsonCodecMaker.make))
println(writeToString(task)(using JsonCodecMaker.make(CodecMakerConfig.withTransientDefault(false))))
println(writeToString(task)(using JsonCodecMaker.make(CodecMakerConfig.withTransientEmpty(false))))
println(writeToString(task)(using JsonCodecMaker.make(CodecMakerConfig.withTransientNone(false))))
```

## Write only some empty collections

Options work for the whole codec. To choose for one field, wrap its collection by `Option`: `Some(Nil)` is written, and
`None` isn't:

```scala mdoc:silent
case class Report(errors: Option[List[String]], warnings: List[String])

val reportCodec: JsonValueCodec[Report] = JsonCodecMaker.make
```

```scala mdoc
println(writeToString(Report(Some(Nil), Nil))(using reportCodec))
```

## Never write a field

Mark it by `@transient`. It needs a default value, which is used after parsing: `@transient cache: Int = 0`.

## Require fields that have default values

Default values are sometimes only for tests or documentation. To reject JSON without these fields:

```scala mdoc:silent
val strictCodec: JsonValueCodec[Task] = JsonCodecMaker.makeWithRequiredDefaultFields

val shortErrors = ReaderConfig.withAppendHexDumpToParseException(false)
```

```scala mdoc:crash
readFromString("""{"id":1}""", shortErrors)(using strictCodec)
```

Collections are required by `makeWithRequiredCollectionFields`.

## Reject empty collections

Use the type of non-empty lists, no options are needed. Empty arrays and `null` are errors for it:

```scala mdoc:silent
case class Order(items: ::[Int])

val orderCodec: JsonValueCodec[Order] = JsonCodecMaker.make
```

```scala mdoc:crash
readFromString("""{"items":[]}""", shortErrors)(using orderCodec)
```

## Write calculated fields

Only parameters of the primary constructor are written. Make it private, and calculate values in `apply`:

```scala mdoc:silent
case class Margin private (price: BigDecimal, cost: BigDecimal, amount: BigDecimal)

object Margin {
  def apply(price: BigDecimal, cost: BigDecimal): Margin = new Margin(price, cost, price - cost)

  implicit val marginCodec: JsonValueCodec[Margin] = JsonCodecMaker.make
}
```

```scala mdoc
println(writeToString(Margin(10, 7)))
```

Parsing takes `amount` from JSON and doesn't check it, so don't trust it in input from others.

## Decide what null means

`null` is accepted for options, collections, and fields with default values. But it's an error for fields of numeric
primitives, `Boolean`, `Char`, value classes, and literal types, even when they have default values.

`null` gives the default value of the field, if there is one:

```scala mdoc:silent
case class Settings(sizes: List[Int] = List(10), theme: Option[String] = Some("dark"))

val json = """{"sizes":null,"theme":null}"""
```

```scala mdoc
println(readFromString(json)(using JsonCodecMaker.make[Settings]))
println(readFromString(json)(using JsonCodecMaker.make[Settings](CodecMakerConfig.withUseDefaultForNullOrEmpty(false))))
```

To reject `null` for collections, use `withAllowNullForCollections(false)`:

```scala mdoc:crash
readFromString(json, shortErrors)(using JsonCodecMaker.make[Settings](CodecMakerConfig.withAllowNullForCollections(false)))
```

If a missing field and `null` should be handled differently, see [the next how-to](missing-and-null-fields.md).
