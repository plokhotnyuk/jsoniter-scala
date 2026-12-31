# Derive codecs for algebraic data types

Serialize Scala 3 enums, and choose how JSON shows which case was used. Sealed traits with case classes and objects work
in the same way.

Dependencies are the same as in [Getting started](getting-started.md).

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._

enum Payment:
  case Card(number: String, months: Int = 1)
  case Transfer(iban: String)
  case Cash

val payments = List(Payment.Card("4111"), Payment.Transfer("PL61"), Payment.Cash)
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

To rename one case, use an annotation: `@named("wire") case Transfer(iban: String)`.

## Use wrappers instead

Without a discriminator, the name is a key of a wrapper object, and cases without fields are strings:

```scala mdoc:silent
val wrapperCodec: JsonValueCodec[List[Payment]] = JsonCodecMaker.makeWithoutDiscriminator
```

```scala mdoc
println(writeToString(payments)(using wrapperCodec))
```

It is the best form for enums that have no fields at all, because all values are strings:

```scala mdoc:silent
enum Color:
  case Red, Green

val colorsCodec: JsonValueCodec[List[Color]] = JsonCodecMaker.makeWithoutDiscriminator
```

```scala mdoc
println(writeToString(List(Color.Red, Color.Green))(using colorsCodec))
```

If you also need them as keys of maps, define `enum Color extends java.lang.Enum[Color]`. Such enums are strings with any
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
enum Expr:
  case Num(value: Int)
  case Add(left: Expr, right: Expr)

val exprCodec: JsonValueCodec[Expr] = JsonCodecMaker.make(CodecMakerConfig.withAllowRecursiveTypes(true))
```

```scala mdoc
println(writeToString(Expr.Add(Expr.Num(1), Expr.Num(2)))(using exprCodec))
```

See [how to choose a representation](../how-tos/adt-representations.md) for unknown cases, and JSON without discriminators.

## Challenge

- **Warm-up.** Add `case Crypto(wallet: String)` to `Payment`, and make its type `"to-the-moon"` in JSON
- **Twist.** Give the same `@named` value to 2 cases. Who finds that first: you, your users, or the compiler?
- **Boss level.** Turn `Expr` into a calculator: add multiplication, parse `(2 + 3) * 4` from JSON, and calculate it

<details>
<summary>Show a solution of the boss level</summary>

```scala mdoc:silent
enum Calc:
  case Num(value: Int)
  case Add(left: Calc, right: Calc)
  case Mul(left: Calc, right: Calc)

  def result: Int = this match
    case Num(x) => x
    case Add(x, y) => x.result + y.result
    case Mul(x, y) => x.result * y.result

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
