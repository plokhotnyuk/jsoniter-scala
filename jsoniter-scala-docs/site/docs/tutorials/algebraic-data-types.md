# Derive codecs for algebraic data types

Serialize sealed traits with case classes and objects, and choose how JSON shows which case was used. Scala 3 enums work
in the same way.

Dependencies are the same as in [Getting started](getting-started.md).

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._

sealed trait Payment

object Payment {
  case class Card(number: String, months: Int = 1) extends Payment
  case class Transfer(iban: String) extends Payment
  case object Cash extends Payment
}

val payments = List[Payment](Payment.Card("4111"), Payment.Transfer("PL61"), Payment.Cash)
```

## Use a discriminator field

By default, the `type` field has the name of the case:

```scala mdoc:silent
val codec: JsonValueCodec[List[Payment]] = JsonCodecMaker.make
```

```scala mdoc
println(writeToString(payments)(using codec))
println(readFromString("""[{"type":"Card","number":"4111","months":3}]""")(using codec))
```

The codec is for `Payment`, not for its cases. A codec for `Payment.Card` alone doesn't write the discriminator, because
the type is already known.

## Change its name and values

```scala mdoc:silent
val renamedCodec: JsonValueCodec[List[Payment]] = JsonCodecMaker.make(CodecMakerConfig
  .withDiscriminatorFieldName(Some("method"))
  .withAdtLeafClassNameMapper(x => JsonCodecMaker.enforce_snake_case(JsonCodecMaker.simpleClassName(x))))
```

```scala mdoc
println(writeToString(payments)(using renamedCodec))
```

To rename one case, use an annotation: `@named("wire") case class Transfer(iban: String) extends Payment`.

## Use wrappers instead

Without a discriminator, the name is a key of a wrapper object, and cases without fields are strings:

```scala mdoc:silent
val wrapperCodec: JsonValueCodec[List[Payment]] = JsonCodecMaker.makeWithoutDiscriminator
```

```scala mdoc
println(writeToString(payments)(using wrapperCodec))
```

It is the best form for types that have no fields at all, because all values are strings:

```scala mdoc:silent
sealed trait Color

object Color {
  case object Red extends Color
  case object Green extends Color
}

val colorsCodec: JsonValueCodec[List[Color]] = JsonCodecMaker.makeWithoutDiscriminator
```

```scala mdoc
println(writeToString(List[Color](Color.Red, Color.Green))(using colorsCodec))
```

If you also need them as keys of maps in Scala 3, define `enum Color extends java.lang.Enum[Color]`. Such enums are strings with any
configuration.

## See what happens with wrong input

```scala mdoc:silent
val shortErrors = ReaderConfig.withAppendHexDumpToParseException(false)
```

An unknown case is an error:

```scala mdoc:crash
readFromString("""[{"type":"Crypto","wallet":"x"}]""", shortErrors)(using codec)
```

And so is a discriminator that isn't the first field:

```scala mdoc:crash
readFromString("""[{"iban":"PL61","type":"Transfer"}]""", shortErrors)(using codec)
```

If other systems send it in another order, allow that by `withRequireDiscriminatorFirst(false)`. Read
[why it needs care](../reference/security.md#options-that-need-care) for untrusted input.

## Allow recursive types

Trees and similar types are rejected by the compiler until you allow them, because deeply nested input can overflow the
stack:

```scala mdoc:silent
sealed trait Expr

object Expr {
  case class Num(value: Int) extends Expr
  case class Add(left: Expr, right: Expr) extends Expr
}

val exprCodec: JsonValueCodec[Expr] = JsonCodecMaker.make(CodecMakerConfig.withAllowRecursiveTypes(true))
```

```scala mdoc
println(writeToString[Expr](Expr.Add(Expr.Num(1), Expr.Num(2)))(using exprCodec))
```

See [how to choose a representation](../how-tos/adt-representations.md) for unknown cases, and JSON without discriminators.

## Challenge

- **Warm-up.** Add `case class Crypto(wallet: String)` to `Payment`, and make its type `"to-the-moon"` in JSON
- **Twist.** Give the same `@named` value to 2 cases. Who finds that first: you, your users, or the compiler?
- **Boss level.** Turn `Expr` into a calculator: add multiplication, parse `(2 + 3) * 4` from JSON, and calculate it

<details>
<summary>Show a solution of the boss level</summary>

```scala mdoc:silent
sealed trait Calc {
  def result: Int = this match {
    case Calc.Num(x) => x
    case Calc.Add(x, y) => x.result + y.result
    case Calc.Mul(x, y) => x.result * y.result
  }
}

object Calc {
  case class Num(value: Int) extends Calc
  case class Add(left: Calc, right: Calc) extends Calc
  case class Mul(left: Calc, right: Calc) extends Calc
}

val calcCodec: JsonValueCodec[Calc] = JsonCodecMaker.make(CodecMakerConfig.withAllowRecursiveTypes(true))

val task = """{
  "type": "Mul",
  "left": {"type": "Add", "left": {"type": "Num", "value": 2}, "right": {"type": "Num", "value": 3}},
  "right": {"type": "Num", "value": 4}
}"""
```

```scala mdoc
println(readFromString(task)(using calcCodec).result)
```

</details>
