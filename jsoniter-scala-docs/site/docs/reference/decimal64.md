# Decimal64

`Decimal64` is a decimal number of up to 16 digits, stored as `Long` without boxing. It suits prices and amounts: `0.1 +
0.2` is `0.3`, and operations with primitive arguments and results don't allocate. It is a decimal64 number of the IEEE 754-2008
standard, for Scala 3 only, from the `jsoniter-scala-decimal64` [module](modules.md).

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.decimal64._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import java.math.RoundingMode
```

```scala mdoc:invisible
java.util.Locale.setDefault(java.util.Locale.US)
```

```scala mdoc:silent
case class Quote(price: Decimal64, quantity: Decimal64)

implicit val quoteCodec: JsonValueCodec[Quote] = JsonCodecMaker.make

val quote = readFromString[Quote]("""{"price":19.99,"quantity":3}""")
```

```scala mdoc
println((quote.price * quote.quantity).show)
```

## When to use it

- Prices, amounts, and rates, where results should be the same on servers and in browsers
- Telemetry, thresholds, and buckets, because most numbers from people and devices are decimal
- Hashes, cache keys, and snapshots of JSON: `1.50`, `1.5`, and `15e-1` have the same bits and are written equally

Use other types for:

- More than 16 significant digits, like large ledger totals or token amounts with 18 decimals: `BigDecimal`
- Numbers where trailing zeros matter, like `1.50` of a lab result: `BigDecimal`
- Trigonometry, logarithms, and heavy number crunching: `Double`

See [how fast it is](../../benchmarks/decimal64.md) in comparison with these types.

The largest number is `9.999999999999999E+384`, and the smallest positive one is `1E-398`. Greater results are infinity,
and smaller ones are rounded.

## Things to know

- Print numbers by `show` or the `d64` interpolator, because `toString` prints bits of `Long`
- Trailing zeros aren't kept: `1.50` is read as `1.5`, so numbers can be compared by `==`
- Elements of a new array are zeros in calculations, but aren't equal to `Decimal64.Zero` by `==`. Use
  `Array.fill(n)(Decimal64.Zero)`
- Values are boxed in generic collections, like `List[Decimal64]`. Use arrays in hot code
- There are no implicit conversions from other numbers, because they can round silently

## Creation

| Method | Argument |
|---|---|
| `fromString`, `fromStringExact` | Number like `-1.23E+4`, or `NaN`, or `Infinity` |
| `fromInt` | `Int`, always exact |
| `fromLong`, `fromLongExact` | `Long` |
| `fromUnscaled`, `fromUnscaledExact` | `Long` digits and a scale: `(1999L, 2)` for `19.99` |
| `fromBigDecimal`, `fromBigDecimalExact` | `java.math.BigDecimal` |
| `fromDoubleLiteral`, `fromFloatLiteral` | `Double` or `Float`, restores decimal numbers: of up to 15 digits for `Double`, and the shortest one for `Float` |
| `fromDouble`, `fromFloat` | `Double` or `Float`, rounds the exact binary value |
| `fromUnderlying` | Bits that were returned by `toUnderlying` |

Constants: `MinusOne`, `Zero`, `One`, `Ten`, `Hundred`, `PositiveInfinity`, `NegativeInfinity`, and `NaN`.

Use `fromDoubleLiteral` for literals, because binary values of most of them aren't exact:

```scala mdoc
println(Decimal64.fromDoubleLiteral(9.95).show)
println(Decimal64.fromDouble(9.95).show)
```

## Operations

| Operations | Notes |
|---|---|
| `+`, `-`, `*`, `/`, `fma`, `sqrt` | Round to 16 digits, half to even by default |
| `%` | Always exact, has the sign of the dividend as for `Double` |
| `abs`, unary `-`, `min`, `max`, `clamp` | Exact |
| `round(scale, mode)` | Rounds to digits after the decimal point |
| `roundTo(tick, mode)` | Rounds to a multiple of the tick, like `0.05` |
| `multiply(y, scale, mode)`, `divide(y, scale, mode)` | Round the exact result once, without double rounding |
| `<`, `<=`, `>`, `>=`, `===`, `=!=`, `compareTo` | Compare numerically |
| `isZero`, `isNaN`, `isFinite`, `signum` | Check the value |
| `xs.total` | Sum of a collection or array without boxing of intermediate sums |

```scala mdoc:silent
val price = Decimal64.fromString("19.99")
val rate = Decimal64.fromString("0.0825")
val tax = price.multiply(rate, 2, RoundingMode.HALF_UP)
val tick = Decimal64.fromString("0.05")
```

```scala mdoc
println(tax.show)
println(price.roundTo(tick, RoundingMode.DOWN).show)
println(List(price, tax).total.show)
```

- Pass a rounding mode as the last argument: `price.*(rate, RoundingMode.UP)`. `RoundingMode.UNNECESSARY` and `...Exact` methods
  throw `ArithmeticException` when rounding is required
- Without a rounding mode operations don't throw: division by zero returns infinity, and `0 / 0` returns `NaN`
- Generic code and methods of collections, like `xs.sorted`, use an implicit `Fractional[Decimal64]`, which boxes values

## Conversions and formatting

| Method | Result |
|---|---|
| `show` | Shortest string, the same as in JSON. Numbers from `10000000`, and below `0.001`, have an exponent, like `1.23E+7` |
| `toPlainString` | String without an exponent |
| `toInt`, `toLong` | Integer part |
| `toIntExact`, `toLongExact` | Throw `ArithmeticException` if the number isn't an integer, or overflows |
| `toDouble`, `toFloat` | Nearest number |
| `toBigDecimal` | Same number |

The `d64` interpolator works as the standard `f` one, and checks formats at compile time:

```scala mdoc
println(d64"$price * $rate = ${price * rate}%.4f")
```

Without a format it prints as `show` does. `%f`, `%e`, and `%g` round half up. They use the default locale on
JVM, and always `.` and `,` on other platforms.

## JSON

Numbers are read with rounding to 16 digits, and written as `show` does. `NaN` and infinity can't be written.
[`@stringified`](annotations.md) and keys of maps are supported.

## Units of measurement

`Decimal64Of[U]` is the same number with a unit, which exists at compile time only and costs nothing at runtime. Any type
can be a unit, for example a string literal:

```scala mdoc:silent
type Price = Decimal64Of["USD/item"]
type Quantity = Decimal64Of["item"]
type Amount = Decimal64Of["USD"]

object Units {
  given amount: UnitProduct["USD/item", "item", "USD"] = UnitProduct.of
}

import Units.given

val unitPrice: Price = Decimal64.fromString("19.99").as["USD/item"]
val quantity: Quantity = Decimal64.fromInt(3).as["item"]
val amount: Amount = unitPrice * quantity
```

```scala mdoc
println(amount.show)
```

Mistakes with units don't compile:

```scala mdoc:fail
unitPrice + quantity
```

- `as["..."]` adds the unit, `toDecimal64` removes it
- Numbers without units can be multiplied and divided by: the unit is kept. Division of numbers with the same unit returns
  `Decimal64`
- `UnitProduct` declares units of a product, and of both divisions: `amount / unitPrice` is `Quantity`. Name the
  instances, and keep all of them in one object
- Units are labels: the compiler doesn't know that `"m^2"` is a product of `"m"` and `"m"` until you declare it
- `sqrt` doesn't compile for numbers with units: call `toDecimal64` first
- `import x._` doesn't import instances, use `import x.given`
- Units can be generic, like `Decimal64Of[("price", C, M)]`, see [how to model a domain](../how-tos/model-units.md)
- Matching by types of numbers doesn't compile, see [how to select behavior by units](../how-tos/select-by-units.md)
- See [known issues](../project/known-issues.md#units-of-decimal64of) for conflicts between products

## Optional numbers

`Decimal64` and [`Opt`](opt.md) work together out of the box, with derived codecs too. `Opt[Decimal64]`, also with units, is
stored as the same `Long`:

```scala mdoc:silent
import com.github.plokhotnyuk.jsoniter_scala.opt._

case class Offer(price: Opt[Price] = Opt.empty, discount: Opt[Decimal64] = Opt.empty)

implicit val offerCodec: JsonValueCodec[Offer] = JsonCodecMaker.make

val offer = readFromString[Offer]("""{"price":19.99}""")
```

```scala mdoc
println(offer.price.map(_ * quantity).fold("no price")(_.show))
println(offer.discount.fold("no discount")(_.show))
println(writeToString(offer))
```

- No instances, conversions, or options are needed: add the `jsoniter-scala-opt` module and its import only
- Nothing is allocated: fields are `Long`, and `Array[Opt[Decimal64]]` is `Array[Long]`. Derived codecs read and write them without
  boxing
- There is no CPU overhead for wrapping: the empty value has bits that no number has, so all numbers can be stored, including
  `NaN`, without checks on creation and parsing. `isDefined` compares one `Long` with a constant
- Methods of `Opt` are inlined, so functions that you pass aren't allocated
