# Getting started

Serialize orders of a small shop to JSON and parse them back, with one line of code that derives everything needed.

## Prerequisites

- JDK 11 or later
- [Scala CLI](https://scala-cli.virtuslab.org/install) to run the code as a script

Most examples of the docs are accepted by Scala 2 too. `(using codec)` in calls needs Scala 2.13.9 or later, or write
`(codec)` instead.

Create the `getting-started.sc` file, and add all snippets below to it one after another.

## Add dependencies

```scala mdoc:directives
//> using scala 3
//> using repository https://central.sonatype.com/repository/maven-snapshots
//> using dep com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-core::@VERSION@
//> using compileOnly.dep com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-macros::@VERSION@
```

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

Macros work at compile time only, so the second library isn't needed to run your program.

## Define data

These are usual Scala types, without annotations or parent classes from the library:

```scala mdoc:silent
import java.time.Instant

case class Product(id: Long, name: String, price: BigDecimal)

case class Item(product: Product, quantity: Int = 1)

case class Order(
  id: Long,
  items: List[Item],
  created: Instant,
  shipped: Boolean = false,
  comment: Option[String] = None
)
```

Have only a sample of JSON? [quicktype](https://app.quicktype.io/) or
[json2classes](https://chadselph.github.io/json2classes/) can generate the first version of classes from it.

## Derive a codec

```scala mdoc:silent
implicit val orderCodec: JsonValueCodec[Order] = JsonCodecMaker.make
```

This line generates code that parses and serializes `Order` with all types nested in it. Only the type that you pass
to parsing and serialization routines needs a codec, so don't define codecs for `Item` and `Product`.

`given` works too, but it is lazy, and that [can cause deadlocks](../how-tos/performance.md#define-only-top-level-codecs) in
complex code.

## Serialize

```scala mdoc:silent
val order = Order(
  id = 1,
  items = List(
    Item(Product(7, "Stand mixer", BigDecimal("299.99"))),
    Item(Product(9, "Whisk", BigDecimal("4.50")), quantity = 2)
  ),
  created = Instant.parse("2026-12-31T12:30:45Z"),
  shipped = true
)
```

```scala mdoc
println(writeToString(order))
```

There is no `quantity` in the first item and no `comment`, because fields with default values are skipped.
To get JSON for humans, turn on indentation:

```scala mdoc
println(writeToString(order, WriterConfig.withIndentionStep(2)))
```

## Parse

```scala mdoc:silent
val json = """{"id":2,"items":[],"created":"2027-01-01T00:00:00Z"}"""
```

```scala mdoc
println(readFromString[Order](json))
```

Fields with default values are optional in JSON too. All other fields are required, except collections and options.

## Handle errors

Parsing stops at the first error, and throws `JsonReaderException` with its position. Here `id` isn't a number:

```scala mdoc:crash
readFromString[Order]("""{"id":"two","items":[]}""")
```

## Run it

```sh
scala-cli getting-started.sc
```

The last snippet stops the script with an error, so remove it or wrap it by `scala.util.Try`.

For files and network use bytes instead of strings, which is much faster: `readFromArray` and `writeToArray` for byte
arrays, `readFromStream` and `writeToStream` for streams, or `readFromByteBuffer` and `writeToByteBuffer` for byte buffers.

## Challenge

- **Warm-up.** Add `giftWrap: Boolean = false` to `Order`, and wrap your order. How does JSON of other orders change?
- **Twist.** Remove `name` from a product in JSON, and guess the error before you run it. Then do the same with `quantity`
- **Boss level.** Save the recipe of your favorite dish: ingredients with amounts in a map, and cooking time as
  `java.time.Duration`. Then parse it back, and check that nothing is lost

<details>
<summary>Show a solution of the boss level</summary>

```scala mdoc:silent
import java.time.Duration

case class Recipe(dish: String, ingredients: Map[String, BigDecimal], time: Duration)

implicit val recipeCodec: JsonValueCodec[Recipe] = JsonCodecMaker.make

val pancakes = Recipe("Pancakes", Map("eggs" -> 2, "milk, l" -> BigDecimal("0.5")), Duration.ofMinutes(20))
```

```scala mdoc
println(writeToString(pancakes))
println(readFromString[Recipe](writeToString(pancakes)) == pancakes)
```

</details>
